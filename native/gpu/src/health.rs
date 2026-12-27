//! How warm the cards are and how busy, by asking the driver. Nothing here ever wakes a sleeping card, and wherever
//! the driver doesn't tell, the answer is "not a number" and the card counts as cool and free.

use std::fs::read_to_string;
use std::path::Path;

/// What one look at a card said.
#[derive(Clone, Copy, Debug)]
pub(crate) struct Look {
    /// Degrees Celsius.
    pub heat: f32,
    /// Share of the time in which it worked for anyone, from 0 to 1.
    pub busy: f32,
}

pub(crate) const UNKNOWN: Look = Look { heat: f32::NAN, busy: f32::NAN };

/// `slot` is the place on the PCI bus as in 0000:01:00.0, `idle` what `idle_millis` said last time and `seconds` how
/// long ago that was.
pub(crate) fn look(slot: &str, idle: &mut Option<f32>, seconds: f32) -> Look {
    let device = Path::new("/sys/bus/pci/devices").join(slot);
    if slot.is_empty() || number(&device.join("vendor")).is_none() {
        return UNKNOWN;
    }
    if read_to_string(device.join("power/runtime_status")).is_ok_and(|s| s.trim() == "suspended") {
        return Look { heat: f32::NAN, busy: 0.0 };
    }
    if let Some(look) = nvidia::look(slot) {
        return look;
    }
    // AMD tells directly, Intel only how long its engines slept.
    let heat = subfolders(&device.join("hwmon")).find_map(|h| number(&h.join("temp1_input"))).map_or(f32::NAN, |milli| milli / 1000.0);
    let busy = number(&device.join("gpu_busy_percent")).map(|p| p / 100.0).or_else(|| {
        let now = idle_millis(&device)?;
        let slept = idle.replace(now).map(|before| (now - before) / 1000.0 / seconds);
        slept.map(|s| (1.0 - s).clamp(0.0, 1.0))
    });
    Look { heat, busy: busy.unwrap_or(f32::NAN) }
}

/// Milliseconds the engines of an Intel card have slept since the start.
fn idle_millis(device: &Path) -> Option<f32> {
    subfolders(&device.join("drm")).find_map(|card| number(&card.join("gt/gt0/rc6_residency_ms")))
}

fn subfolders(path: &Path) -> impl Iterator<Item = std::path::PathBuf> {
    std::fs::read_dir(path).into_iter().flatten().flatten().map(|e| e.path())
}

/// Counters lose their last digits as f32, but only differences of a second or more are used.
fn number(path: &Path) -> Option<f32> {
    let text = read_to_string(path).ok()?;
    match text.trim().strip_prefix("0x") {
        Some(hex) => u32::from_str_radix(hex, 16).ok().map(|n| n as f32),
        None => text.trim().parse().ok(),
    }
}

/// NVIDIA's own library, which comes with the driver. It is opened when it is there and never needed.
#[cfg(target_os = "linux")]
mod nvidia {
    use super::Look;
    use std::ffi::{c_char, c_int, c_uint, c_void, CStr, CString};
    use std::sync::OnceLock;

    extern "C" {
        fn dlopen(name: *const c_char, flags: c_int) -> *mut c_void;
        fn dlsym(library: *mut c_void, name: *const c_char) -> *mut c_void;
    }
    const LAZY: c_int = 1;
    /// NVML_TEMPERATURE_GPU, and the result that means it worked.
    const CORE: c_uint = 0;
    const FINE: c_int = 0;

    type Card = *mut c_void;

    /// nvmlUtilization_t: percent of the last moment in which the card, and its memory, had work.
    #[repr(C)]
    #[derive(Default)]
    struct Use {
        card: c_uint,
        memory: c_uint,
    }

    struct Library {
        by_slot: unsafe extern "C" fn(*const c_char, *mut Card) -> c_int,
        heat: unsafe extern "C" fn(Card, c_uint, *mut c_uint) -> c_int,
        busy: unsafe extern "C" fn(Card, *mut Use) -> c_int,
    }

    fn open() -> Option<Library> {
        // SAFETY: the names and the shapes of the functions are those in nvml.h, which NVIDIA keeps compatible.
        unsafe {
            let library = dlopen(c"libnvidia-ml.so.1".as_ptr(), LAZY);
            if library.is_null() {
                return None;
            }
            let find = |name: &CStr| Some(dlsym(library, name.as_ptr())).filter(|f| !f.is_null());
            let start: unsafe extern "C" fn() -> c_int = std::mem::transmute(find(c"nvmlInit_v2")?);
            let found = Library {
                by_slot: std::mem::transmute::<*mut c_void, unsafe extern "C" fn(*const c_char, *mut Card) -> c_int>(find(
                    c"nvmlDeviceGetHandleByPciBusId_v2",
                )?),
                heat: std::mem::transmute::<*mut c_void, unsafe extern "C" fn(Card, c_uint, *mut c_uint) -> c_int>(find(
                    c"nvmlDeviceGetTemperature",
                )?),
                busy: std::mem::transmute::<*mut c_void, unsafe extern "C" fn(Card, *mut Use) -> c_int>(find(
                    c"nvmlDeviceGetUtilizationRates",
                )?),
            };
            (start() == FINE).then_some(found)
        }
    }

    pub(super) fn look(slot: &str) -> Option<Look> {
        static LIBRARY: OnceLock<Option<Library>> = OnceLock::new();
        let slot = CString::new(slot).ok()?;
        let library = LIBRARY.get_or_init(open).as_ref()?;
        let (mut card, mut degrees, mut used) = (std::ptr::null_mut(), 0, Use::default());
        // SAFETY: the library is started, and all pointers are to live variables of the right type.
        let (heat, busy) = unsafe {
            if (library.by_slot)(slot.as_ptr(), &mut card) != FINE {
                return None;
            }
            ((library.heat)(card, CORE, &mut degrees), (library.busy)(card, &mut used))
        };
        let known = |result: c_int, value: f32| if result == FINE { value } else { f32::NAN };
        Some(Look { heat: known(heat, degrees as f32), busy: known(busy, used.card as f32 / 100.0) })
    }
}

#[cfg(not(target_os = "linux"))]
mod nvidia {
    pub(super) fn look(_: &str) -> Option<super::Look> {
        None
    }
}
