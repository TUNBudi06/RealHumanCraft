//! What this computer is made of.

use std::collections::HashSet;
use std::fs::read_to_string;
use std::thread::available_parallelism;

/// Cores with their own arithmetic, and threads the system offers on them.
pub fn cores() -> (usize, usize) {
    let logical = available_parallelism().map_or(1, usize::from);
    let physical = linux_cores().unwrap_or(if cfg!(target_arch = "x86_64") { logical.div_ceil(2) } else { logical });
    (physical.clamp(1, logical), logical)
}

/// Threads of one core name the same list of siblings.
fn linux_cores() -> Option<usize> {
    let siblings = |e: std::io::Result<std::fs::DirEntry>| read_to_string(e.ok()?.path().join("topology/thread_siblings_list")).ok();
    let found: HashSet<String> = std::fs::read_dir("/sys/devices/system/cpu").ok()?.filter_map(siblings).collect();
    (!found.is_empty()).then_some(found.len())
}

/// Megabytes of memory in all, and those still free for programs; `None` where nobody tells.
pub fn memory() -> Option<(f32, f32)> {
    let info = read_to_string("/proc/meminfo").ok()?;
    let megabytes = |name: &str| {
        let line = info.lines().find(|l| l.starts_with(name))?;
        line.split_whitespace().nth(1)?.parse::<f32>().ok().map(|kb| kb / 1024.0)
    };
    Some((megabytes("MemTotal:")?, megabytes("MemAvailable:")?))
}

/// Degrees Celsius of the processor; `None` where nobody tells.
pub fn heat() -> Option<f32> {
    let chips = std::fs::read_dir("/sys/class/hwmon").ok()?.flatten().map(|e| e.path());
    let processor = |name: &str| ["coretemp", "k10temp", "zenpower"].contains(&name.trim());
    let chip = chips.into_iter().find(|p| read_to_string(p.join("name")).is_ok_and(|n| processor(&n)))?;
    read_to_string(chip.join("temp1_input")).ok()?.trim().parse::<f32>().ok().map(|milli| milli / 1000.0)
}

/// The widest vector instructions we could use, by name.
pub fn vectors() -> &'static str {
    #[cfg(target_arch = "x86_64")]
    {
        if is_x86_feature_detected!("avx512f") {
            "AVX-512"
        } else if is_x86_feature_detected!("avx2") {
            "AVX2"
        } else if is_x86_feature_detected!("sse4.1") {
            "SSE4"
        } else {
            "SSE2"
        }
    }
    #[cfg(target_arch = "aarch64")]
    {
        "NEON"
    }
    #[cfg(not(any(target_arch = "x86_64", target_arch = "aarch64")))]
    {
        "-"
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn this_computer_makes_sense() {
        let (physical, logical) = cores();
        println!("{physical} cores, {logical} threads, {}, memory {:?} MB, {:?} degrees", vectors(), memory(), heat());
        assert!(physical >= 1 && physical <= logical && logical <= 8 * physical);
        assert!(memory().is_none_or(|(all, free)| all > 100.0 && free > 0.0 && free <= all));
        assert!(heat().is_none_or(|t| (1.0..120.0).contains(&t)));
    }
}
