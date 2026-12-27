//! Compiled data files on disk, such as anatomies and skeletons. They are mapped into memory instead of being
//! read: the system loads only the pages in use and may drop them again whenever memory is short.

use std::collections::HashMap;
use std::fs::{self, File};
use std::io::{self, Error, ErrorKind};
use std::path::Path;

use memmap2::Mmap;
use rkyv::rancor;
use rkyv::{Archive, Serialize};

/// One data file in its compact form.
#[derive(Archive, Serialize)]
struct Page {
    name: String,
    data: Vec<u8>,
}

#[derive(Archive, Serialize)]
struct Book {
    /// Sorted by name.
    pages: Vec<Page>,
}

/// A book on disk that was checked when it was opened.
struct Mapped(Mmap);

impl Mapped {
    fn open(path: &Path) -> io::Result<Mapped> {
        // SAFETY: our files get their final name only when complete and are never written again.
        let map = unsafe { Mmap::map(&File::open(path)?)? };
        rkyv::access::<ArchivedBook, rancor::Error>(&map).map_err(|e| Error::new(ErrorKind::InvalidData, e.to_string()))?;
        Ok(Mapped(map))
    }

    fn book(&self) -> &ArchivedBook {
        // SAFETY: checked in open, and the mapping can't be written to.
        unsafe { rkyv::access_unchecked::<ArchivedBook>(&self.0) }
    }

    fn page(&self, name: &str) -> Option<&[u8]> {
        let pages = &self.book().pages;
        let at = pages.binary_search_by(|p| p.name.as_str().cmp(name)).ok()?;
        Some(&pages[at].data)
    }
}

/// All open books, by the number Java gave them.
#[derive(Default)]
pub struct Shelves(HashMap<i32, Mapped>);

impl Shelves {
    /// Opens a book in place of the one with the same number. Returns how many pages it has.
    pub fn open(&mut self, shelf: i32, path: &Path) -> io::Result<usize> {
        self.0.remove(&shelf);
        let book = Mapped::open(path)?;
        let count = book.book().pages.len();
        self.0.insert(shelf, book);
        Ok(count)
    }

    /// The names of all pages, one per line.
    pub fn names(&self, shelf: i32) -> String {
        let Some(book) = self.0.get(&shelf) else { return String::new() };
        book.book().pages.iter().map(|p| p.name.as_str()).collect::<Vec<_>>().join("\n")
    }

    pub fn page(&self, shelf: i32, name: &str) -> Option<&[u8]> {
        self.0.get(&shelf)?.page(name)
    }

    /// Bytes on disk of all open books.
    pub fn size(&self) -> usize {
        self.0.values().map(|b| b.0.len()).sum()
    }
}

/// Writes a book. Input: for each page the lengths of its name and data as little-endian integers, then both.
pub fn write(path: &Path, mut input: &[u8]) -> io::Result<usize> {
    let bad = || Error::new(ErrorKind::InvalidInput, "damaged page list");
    let mut take = |count: usize| {
        let (part, rest) = input.split_at_checked(count).ok_or_else(bad)?;
        input = rest;
        Ok::<_, Error>(part)
    };
    let mut pages = vec![];
    while let Ok(lengths) = take(8) {
        let length = |at: usize| u32::from_le_bytes([lengths[at], lengths[at + 1], lengths[at + 2], lengths[at + 3]]) as usize;
        let name = String::from_utf8(take(length(0))?.to_vec()).map_err(|_| bad())?;
        pages.push(Page { name, data: take(length(4))?.to_vec() });
    }
    pages.sort_by(|a, b| a.name.cmp(&b.name));
    let count = pages.len();
    let bytes = rkyv::to_bytes::<rancor::Error>(&Book { pages }).map_err(|e| Error::other(e.to_string()))?;
    // Under another name first, so nobody ever opens half a file.
    let unfinished = path.with_extension(format!("{}.tmp", std::process::id()));
    fs::write(&unfinished, &bytes)?;
    fs::rename(&unfinished, path)?;
    Ok(count)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn packed(pages: &[(&str, &[u8])]) -> Vec<u8> {
        let mut out = vec![];
        for (name, data) in pages {
            out.extend((name.len() as u32).to_le_bytes());
            out.extend((data.len() as u32).to_le_bytes());
            out.extend(name.as_bytes());
            out.extend(*data);
        }
        out
    }

    #[test]
    fn pages_come_back_and_damaged_files_are_refused() {
        let dir = std::env::temp_dir().join(format!("rhc-cache-{}", std::process::id()));
        fs::create_dir_all(&dir).unwrap();
        let path = dir.join("test.bin");
        let big = vec![7; 100_000];
        assert_eq!(write(&path, &packed(&[("zombie", b"brains"), ("cow", &big), ("bee", b"")])).unwrap(), 3);

        let mut shelves = Shelves::default();
        assert_eq!(shelves.open(1, &path).unwrap(), 3);
        assert_eq!(shelves.names(1), "bee\ncow\nzombie");
        assert_eq!(shelves.page(1, "zombie"), Some(&b"brains"[..]));
        assert_eq!(shelves.page(1, "cow"), Some(&big[..]));
        assert_eq!(shelves.page(1, "pig"), None);
        assert_eq!(shelves.page(2, "cow"), None);

        let whole = fs::read(&path).unwrap();
        for damaged in [&whole[..whole.len() / 2], &[][..], &[0xff; 64][..]] {
            let bad = dir.join("bad.bin");
            fs::write(&bad, damaged).unwrap();
            assert!(shelves.open(1, &bad).is_err());
        }
        assert_eq!(shelves.names(1), "", "a book that can't be replaced is closed");
        assert!(write(&path, &[9, 0, 0, 0, 1, 0, 0, 0, 65]).is_err(), "names must be complete");
        fs::remove_dir_all(&dir).unwrap();
    }
}
