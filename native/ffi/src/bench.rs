//! How fast this computer runs each system, for the profile of the device.

use std::time::Instant;

use rhc_pace::wide::set_narrow;

/// People in the samples.
const CROWD: usize = 40;
/// Seconds for each measurement, and pieces it is cut into; the fastest piece counts, because others only disturb.
const SECONDS: f32 = 0.05;
const PIECES: usize = 5;

/// Microseconds per call with the widest instructions and without, in turns, so that neither gains from its place.
fn time(work: &mut dyn FnMut()) -> [f32; 2] {
    (0..20).for_each(|_| work());
    let start = Instant::now();
    work();
    let calls = (SECONDS / PIECES as f32 / start.elapsed().as_secs_f32().max(1e-7)).clamp(1.0, 1e5) as u32;
    let mut best = [f32::MAX; 2];
    for turn in 0..PIECES * 2 {
        set_narrow(turn % 2 == 1);
        let start = Instant::now();
        (0..calls).for_each(|_| work());
        best[turn % 2] = best[turn % 2].min(start.elapsed().as_secs_f32() * 1e6 / calls as f32);
    }
    set_narrow(false);
    best
}

/// Per system the microseconds for one tick of the sample, first with the widest instructions and then without:
/// one ragdoll, 40 ragdolls on all workers, 40 wounded bodies, 40 people who move, 24 who bleed, one painted skin.
pub fn all() -> Vec<f32> {
    let mut systems: Vec<Box<dyn FnMut()>> = vec![
        Box::new(rhc_ragdoll::world::rehearse(1)),
        Box::new(rhc_ragdoll::world::rehearse(CROWD)),
        Box::new(rhc_physiology::rehearse(CROWD)),
        Box::new(rhc_motion::rehearse(CROWD)),
        Box::new(rhc_blood::rehearse(24)),
        Box::new(rhc_wounds::studio::rehearse()),
    ];
    systems.iter_mut().flat_map(|work| time(work)).collect()
}

#[cfg(test)]
mod tests {
    use crate::memory::count;
    use std::sync::Mutex;

    /// Both tests measure, so they take turns.
    static ALONE: Mutex<()> = Mutex::new(());

    /// Asking for memory takes time and tears holes into it, so a tick that repeats itself must hardly do it.
    #[test]
    fn ticks_live_on_the_memory_they_have() {
        let _alone = ALONE.lock();
        type System = (&'static str, usize, Box<dyn FnMut()>);
        let systems: [System; 5] = [
            ("ragdoll", 1, Box::new(rhc_ragdoll::world::rehearse(1))),
            // Handing out work costs a few.
            ("ragdolls", 10, Box::new(rhc_ragdoll::world::rehearse(40))),
            ("bodies", 8, Box::new(rhc_physiology::rehearse(40))),
            ("motion", 0, Box::new(rhc_motion::rehearse(40))),
            ("blood", 40, Box::new(rhc_blood::rehearse(24))),
        ];
        for (name, most, mut tick) in systems {
            (0..300).for_each(|_| tick());
            // Other tests ask for memory at the same time, so the calmest tick counts.
            let asked = |_| {
                let before = count();
                tick();
                count() - before
            };
            let asked = (0..200).map(asked).min().unwrap();
            println!("{name}: {asked} times per tick");
            assert!(asked <= most, "{name}: {asked} times per tick");
        }
    }

    #[test]
    fn everything_is_measured() {
        let _alone = ALONE.lock();
        let all = super::all();
        println!("us with and without wide instructions: {:.1?}", all.chunks(2).collect::<Vec<_>>());
        assert!(all.len() == 12 && all.iter().all(|t| *t > 0.0 && *t < 1e5));
    }
}
