//! Blood outside the body: what leaves each wound, how it falls, and the stains it leaves behind.
//!
//! Java knows the world: it tells where drops hit something and what the rain washes away. Everything else is here.

mod drops;
mod stains;
pub mod tuning;

use drops::{Drops, Splash, Wound, SPLASH, WOUND};
use stains::Stains;
use tuning::{AHEAD, SPATTERS};

/// Numbers at the start of the input: intensity, most stains, wounds, splashes, hits, washes.
const HEAD: usize = 6;
/// Which drop, where, on which face (Minecraft's order: down, up, north, south, west, east; negative leaves no stain).
const HIT: usize = 5;
/// Which stain, and the share that goes away.
const WASH: usize = 2;
/// Per drop: where, how fast, volume, colour.
pub const DROP_OUT: usize = 8;
/// Per stain: which, where, face, radius, length of the run, how dry, how faded, seed, colour.
pub const STAIN_OUT: usize = 11;

#[derive(Default)]
pub struct Blood {
    drops: Drops,
    stains: Stains,
}

impl Blood {
    pub const fn new() -> Blood {
        Blood { drops: Drops::new(), stains: Stains::new() }
    }

    pub fn clear(&mut self) {
        *self = Blood::new();
    }

    /// One tick. Writes the number of drops, the drops, the number of stains that changed, and those. Returns the floats written.
    pub fn tick(&mut self, input: &[f32], out: &mut [f32]) -> Option<usize> {
        if !input.iter().all(|f| f.is_finite()) {
            return None;
        }
        let (head, rest) = input.split_at_checked(HEAD)?;
        let (intensity, most) = (head[0].clamp(0.0, 2.0), head[1] as usize);
        let sizes = [WOUND, SPLASH, HIT, WASH];
        let mut parts = [&rest[..0]; 4];
        let mut rest = rest;
        for (i, part) in parts.iter_mut().enumerate() {
            (*part, rest) = rest.split_at_checked((head[2 + i] as usize).checked_mul(sizes[i])?)?;
        }
        let [wounds, splashes, hits, washes] = parts;

        let mut landed = vec![];
        for h in hits.chunks_exact(HIT) {
            if let Some(drop) = self.drops.get(h[0] as usize) {
                landed.push(h[0] as usize);
                if h[4] >= 0.0 {
                    let (at, face) = ([h[1], h[2], h[3]], h[4] as u8);
                    self.stains.add(at, face, drop.volume, drop.color, most);
                    // A drop that comes in fast throws smaller ones ahead: the floor shows where it came from.
                    let (x, z) = (drop.speed.x, drop.speed.z);
                    let fast = x.hypot(z);
                    if face == 1 && fast > SPATTERS {
                        for n in [1.0, 2.0] {
                            let far = n * AHEAD / fast;
                            self.stains.add([at[0] + x * far, at[1], at[2] + z * far], face, drop.volume * 0.1 / n, drop.color, most);
                        }
                    }
                }
            }
        }
        self.drops.remove(&landed);
        for w in washes.chunks_exact(WASH) {
            self.stains.wash(w[0] as u32, w[1]);
        }
        self.stains.age();
        self.drops.fall();
        self.drops.bleed(wounds.chunks_exact(WOUND).filter_map(Wound::read), intensity);
        for s in splashes.chunks_exact(SPLASH) {
            self.drops.splash(&Splash::read(s), intensity);
        }
        self.write(out)
    }

    fn write(&mut self, out: &mut [f32]) -> Option<usize> {
        let drops = self.drops.all();
        let mut at = 1 + drops.len() * DROP_OUT;
        *out.first_mut()? = drops.len() as f32;
        for (o, d) in out.get_mut(1..at)?.chunks_exact_mut(DROP_OUT).zip(drops) {
            o[..3].copy_from_slice(&d.at.array());
            o[3..6].copy_from_slice(&d.speed.array());
            (o[6], o[7]) = (d.volume, d.color);
        }
        let count = at;
        at += 1;
        // What doesn't fit is told next time.
        let room = out.len().checked_sub(at)? / STAIN_OUT;
        let changed = self.stains.changes(room);
        *out.get_mut(count)? = changed.len() as f32;
        for s in changed {
            out.get_mut(at..at + STAIN_OUT)?.copy_from_slice(&s);
            at += STAIN_OUT;
        }
        Some(at)
    }
}

/// People who bleed onto a floor, to find out how fast this computer is: each call is one tick for all of them.
pub fn rehearse(count: usize) -> impl FnMut() {
    let (mut blood, mut hits) = (Blood::new(), Vec::<f32>::new());
    let mut output = vec![0.0; 1 + 1 + 2000 * (DROP_OUT + STAIN_OUT)];
    move || {
        let mut input = vec![1.0, 600.0, count as f32, 0.0, (hits.len() / HIT) as f32, 0.0];
        for i in 0..count {
            let at = [(i % 6) as f32 * 2.0, 1.0, (i / 6) as f32 * 2.0, 0.0, 0.0, -1.0, 0.0, 0.0, 0.0];
            input.push(i as f32);
            input.extend(at);
            input.extend([0.6, 0.3, 0.0, 0.0, 0.0, 0.0, 0.1, 72.0, 1.0, 0.0]);
        }
        input.append(&mut hits);
        std::hint::black_box(blood.tick(&input, &mut output));
        for (i, d) in blood.drops.all().iter().enumerate().filter(|(_, d)| d.at.y <= 0.0) {
            hits.extend([i as f32, d.at.x, 0.0, d.at.z, 1.0]);
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::tuning::*;

    /// Lets one wound bleed onto a floor at height 0, as Java would, and returns the world and the spurts of each tick.
    fn bleed(wound: [f32; WOUND], ticks: usize) -> (Blood, Vec<f32>) {
        let (mut blood, mut out, mut hits, mut fresh) = (Blood::new(), vec![0.0; 20000], Vec::<f32>::new(), vec![]);
        for _ in 0..ticks {
            let before = blood.drops.all().len() - hits.len() / HIT;
            let mut input = vec![1.0, 600.0, 1.0, 0.0, (hits.len() / HIT) as f32, 0.0];
            input.extend(wound);
            input.append(&mut hits);
            blood.tick(&input, &mut out).unwrap();
            fresh.push(blood.drops.all()[before..].iter().map(|d| d.volume).sum());
            for (i, d) in blood.drops.all().iter().enumerate() {
                if d.at.y <= 0.0 {
                    hits.extend([i as f32, d.at.x, 0.0, d.at.z, 1.0]);
                }
            }
        }
        (blood, fresh)
    }

    fn wound(bleed: f32, artery: f32, pressing: f32, lost: f32, alive: f32) -> [f32; WOUND] {
        [1.0, 0.0, 1.0, 0.0, 0.0, 0.0, -1.0, 0.0, 0.0, 0.0, bleed, artery, 0.0, 0.0, 0.0, pressing, lost, 72.0, alive, 0.0]
    }

    #[test]
    fn what_leaves_the_body_is_what_the_body_loses() {
        let (blood, fresh) = bleed(wound(1.0, 0.0, 0.0, 0.0, 1.0), 200);
        let ran: f32 = fresh.iter().sum();
        let lost = rhc_core::wound::WOUND_LOSS * BODY * 10.0;
        assert!((ran / lost - 1.0).abs() < 0.05, "{ran} of {lost}");
        let there: f32 = blood.stains.volume() + blood.drops.all().iter().map(|d| d.volume).sum::<f32>();
        assert!((there / ran - 1.0).abs() < 0.02, "{there} of {ran} is still there");
    }

    #[test]
    fn an_artery_spurts_with_the_heart_and_a_vein_does_not() {
        let peaks = |f: &[f32]| (1..f.len() - 1).filter(|&i| f[i] > f[i - 1] && f[i] >= f[i + 1] && f[i] > 1.0).count();
        let (_, artery) = bleed(wound(0.0, 1.0, 0.0, 0.0, 1.0), 200);
        assert!((11..=13).contains(&peaks(&artery)), "12 beats in ten seconds: {}", peaks(&artery));
        let (_, vein) = bleed(wound(1.0, 0.0, 0.0, 0.0, 1.0), 200);
        assert!(vein.iter().all(|v| *v < 1.0), "steady");
    }

    #[test]
    fn a_hand_on_it_a_bandage_and_blood_loss_make_it_weaker_and_death_ends_it() {
        let total = |w| bleed(w, 100).1.iter().sum::<f32>();
        let open = total(wound(1.0, 1.0, 0.0, 0.0, 1.0));
        assert!(total(wound(1.0, 1.0, 1.0, 0.0, 1.0)) < 0.6 * open);
        assert!(total(wound(1.0, 1.0, 0.0, 0.5, 1.0)) < 0.7 * open);
        let mut wrapped = wound(1.0, 1.0, 0.0, 0.0, 1.0);
        wrapped[14] = 1.0;
        assert!(total(wrapped) < 0.4 * open);
        let (_, dead) = bleed(wound(1.0, 1.0, 0.0, 0.0, 0.0), 1200);
        assert!(dead[..100].iter().sum::<f32>() > 1.0 && dead[1000..].iter().sum::<f32>() < 0.5, "runs out");
    }

    #[test]
    fn a_pool_grows_with_its_volume_and_everything_stays_bounded() {
        let (mut blood, _) = bleed(wound(1.0, 0.0, 0.0, 0.0, 1.0), 1200);
        let widest = blood.stains.widest();
        // 360 ml, three millimetres thick.
        assert!((0.12..0.35).contains(&widest), "{widest}");
        for i in 0..5000 {
            blood.stains.add([i as f32 * 0.7, 0.0, 0.0], 1, 0.5, 0.0, 300);
        }
        assert!(blood.stains.len() <= 300);
        for i in 0..5000 {
            blood.stains.add([(i % 70) as f32 * 0.2, 0.0, (i / 70) as f32 * 0.2], 1, 0.5, 0.0, 3000);
        }
        assert!(blood.stains.fullest_chunk() <= PER_CHUNK, "{}", blood.stains.fullest_chunk());
    }

    #[test]
    fn stains_dry_and_rain_takes_them_away() {
        let mut stains = Stains::new();
        stains.add([0.0; 3], 1, 0.5, 0.0, 10);
        let first = stains.changes(9)[0];
        assert!(first[7] == 0.0);
        for _ in 0..20 * 120 {
            stains.age();
        }
        assert!(stains.changes(9)[0][7] == 1.0, "dry");
        for _ in 0..60 {
            stains.wash(first[0] as u32, 0.05);
        }
        assert!(stains.len() == 0 && stains.changes(9)[0][8] == 1.0, "gone, and Java knows");
    }

    #[test]
    fn bad_input_is_refused() {
        let mut out = [0.0; 100];
        assert!(Blood::new().tick(&[1.0, 10.0, 5.0, 0.0, 0.0, 0.0], &mut out).is_none());
        assert!(Blood::new().tick(&[f32::NAN; 6], &mut out).is_none());
        assert_eq!(Blood::new().tick(&[1.0, 10.0, 0.0, 0.0, 0.0, 0.0], &mut out), Some(2));
    }
}
