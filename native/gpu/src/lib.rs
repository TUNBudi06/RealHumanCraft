//! Every graphics card of this computer, each with a thread and a queue of its own, so they work at the same time.
//! `card` finds and opens them, `device` runs programs on one, `health` asks
//! how warm and busy they are, and `schedule` divides work between them. Every failure here just means "do it elsewhere".

mod card;
#[cfg(feature = "cuda")]
mod cuda;
mod device;
mod health;
pub mod schedule;

pub use card::{cards, known_cards, set_limit, Card, Outcome, Ticket, FAILED, NEW, READY};

/// A compute program. The last buffer is read and written, and comes back.
pub struct Program {
    pub name: &'static str,
    pub wgsl: &'static str,
    /// The same program for CUDA, with a kernel called "run" that takes the buffers in order.
    pub ptx: Option<&'static str>,
    /// It wants one more buffer, as large as the last, to work in.
    pub work: bool,
}

pub struct Task {
    pub program: &'static Program,
    /// One for each binding, in order.
    pub buffers: Vec<Vec<u8>>,
    pub groups: u32,
}

/// Plain numbers that mean the same to the shader.
///
/// # Safety
/// The type must be `repr(C)`, consist of 4-byte numbers and have no gaps.
pub unsafe trait Plain: Copy + Default {}

// SAFETY: plain numbers.
unsafe impl Plain for u32 {}
// SAFETY: plain numbers.
unsafe impl Plain for f32 {}

pub fn append<T: Plain>(bytes: &mut Vec<u8>, data: &[T]) {
    // SAFETY: Plain types have no gaps, so every byte is initialised.
    bytes.extend_from_slice(unsafe { std::slice::from_raw_parts(data.as_ptr().cast(), size_of_val(data)) });
}

pub fn numbers<T: Plain>(bytes: &[u8]) -> Vec<T> {
    let mut data = vec![T::default(); bytes.len() / size_of::<T>()];
    // SAFETY: any bits are valid for a Plain type, and there is room for exactly these bytes.
    unsafe { std::ptr::copy_nonoverlapping(bytes.as_ptr(), data.as_mut_ptr().cast(), size_of_val(&data[..])) };
    data
}
