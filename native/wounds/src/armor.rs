//! What armour over a region takes out of a blow.

use crate::kinds::*;

/// Floats per region: points, toughness, holes, and how well it stops sharp and dull blows.
pub(crate) const SHELL: usize = 5;

/// Share of its points that counts against each kind of blow: blunt, cut, pierce, projectile, blast, burn, fall, sever, bite.
const AGAINST: [f32; 9] = [0.55, 1.15, 0.95, 1.0, 0.8, 0.5, 0.0, 0.0, 1.3];
/// Share of a stopped sharp blow that goes on as a dull one.
const BLUNTED: f32 = 0.3;
/// How much of the protection a torn plate loses at most.
const TORN: f32 = 0.7;
/// Minecraft's own formula for armour, for one piece as if all of the armour were like it.
const MOST: f32 = 20.0;
const OUT_OF: f32 = 25.0;

#[derive(Clone, Copy)]
pub(crate) struct Shell {
    points: f32,
    tough: f32,
    holes: f32,
    sharp: f32,
    blunt: f32,
}

impl Shell {
    pub(crate) fn read(f: &[f32]) -> Shell {
        Shell { points: f[0].max(0.0), tough: f[1].max(0.0), holes: f[2].clamp(0.0, 1.0), sharp: f[3].max(0.0), blunt: f[4].max(0.0) }
    }
    /// What gets through of a blow, and what arrives as a dull one because the armour held.
    pub(crate) fn stop(&self, kind: usize, energy: f32) -> (f32, f32) {
        let sharp = matches!(kind, CUT | PIERCE | PROJECTILE | BITES);
        let points = self.points * (1.0 - TORN * self.holes) * AGAINST[kind.min(8)] * if sharp { self.sharp } else { self.blunt };
        if points <= 0.0 || energy <= 0.0 {
            return (energy, 0.0);
        }
        let left = (points - 4.0 * energy / (self.tough + 8.0)).max(points * 0.2).min(MOST) / OUT_OF;
        let stopped = energy * left;
        (energy - stopped, if sharp { stopped * BLUNTED } else { 0.0 })
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn sharp_things_are_stopped_better_than_dull_ones() {
        let iron = Shell::read(&[15.0, 0.0, 0.0, 1.0, 1.0]);
        let [blunt, cut, shot, fall] = [0, CUT, PROJECTILE, FALL].map(|k| iron.stop(k, 6.0));
        assert!(cut.0 < 3.5 && shot.0 < 4.0 && blunt.0 > cut.0 && fall == (6.0, 0.0), "{cut:?} {shot:?} {blunt:?}");
        assert!(cut.1 > 0.5 && blunt.1 == 0.0, "a stopped sword still bruises");
        let torn = Shell::read(&[15.0, 0.0, 1.0, 1.0, 1.0]);
        assert!(torn.stop(CUT, 6.0).0 > cut.0 + 1.0, "holes let more through");
        assert_eq!(Shell::read(&[0.0; 5]).stop(CUT, 6.0), (6.0, 0.0));
        assert!(iron.stop(CUT, 40.0).0 > 30.0, "nothing holds a blow like that");
    }
}
