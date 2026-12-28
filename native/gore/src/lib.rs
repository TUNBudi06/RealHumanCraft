//! The ends of severed limbs and the wounds with depth. An end is a surface of small columns, each torn at its own height,
//! that shows skin, fat, bundles of muscle, vessels and bone. A pure function of its input, so everyone sees the same;
//! Java builds each once and keeps it.

mod closed;
mod digits;
mod field;
mod noise;
mod site;
mod torn;
mod tuning;
mod wound;

pub use field::QUAD;
pub use wound::{wound, WOUND_INPUT};

use field::Mesh;
use noise::Noise;
use tuning::{COARSE, FINE};

/// Site, width and depth in pixels, how rough the tear is, seed, stage (0 open, 1 grown over, 2 bandaged, 3 the same with
/// blood coming through), whether the body is all bone, how much gore
/// (0 none, 1 some, 2 all), whether it is seen from afar, and one bit for each finger or toe that is gone.
pub const INPUT: usize = 10;
/// Quads, and columns along x and z, in front of the edges and the quads.
pub const HEAD: usize = 3;

pub(crate) struct Order {
    pub(crate) site: &'static site::Site,
    /// Fingers or toes that are gone, and whether they are toes.
    pub(crate) digits: Option<(u32, bool)>,
    pub(crate) wide: f32,
    pub(crate) deep: f32,
    pub(crate) rough: f32,
    pub(crate) noise: Noise,
    pub(crate) bony: bool,
    pub(crate) gore: u32,
    pub(crate) cell: (f32, f32),
    pub(crate) nx: usize,
    pub(crate) nz: usize,
}

/// Where the skin or a sleeve ends in each column around the limb, and how far blood has run back from there: the sides
/// towards -z and +z along x, then those towards -x and +x along z.
#[derive(Default)]
pub(crate) struct Edge {
    pub(crate) high: Vec<f32>,
    pub(crate) wet: Vec<f32>,
}

impl Order {
    fn read(i: &[f32]) -> Option<(Order, u32)> {
        let &[site, wide, deep, rough, seed, stage, bony, gore, far, gone] = i.get(..INPUT)? else { return None };
        if !(0.5..=16.0).contains(&wide) || !(0.5..=16.0).contains(&deep) {
            return None;
        }
        let cell = if far > 0.0 { COARSE } else { FINE };
        let (nx, nz) = ((wide / cell).round().max(2.0) as usize, (deep / cell).round().max(2.0) as usize);
        let number = site as usize;
        if number > site::FOOT {
            return None;
        }
        let order = Order {
            // What a hand looks like inside does not differ from the forearm.
            site: site::SITES.get(number).unwrap_or(&site::SITES[1]),
            digits: (number >= site::HAND).then_some((gone as u32, number == site::FOOT)),
            wide,
            deep,
            rough: rough.clamp(0.0, 1.0),
            noise: Noise(seed as u32).fork(1),
            bony: bony > 0.0,
            gore: gore as u32,
            cell: (wide / nx as f32, deep / nz as f32),
            nx,
            nz,
        };
        Some((order, stage as u32))
    }

    /// The cells around the outside in the order of an Edge.
    pub(crate) fn around(&self) -> impl Iterator<Item = (usize, usize)> + '_ {
        let (x, z) = (self.nx, self.nz);
        (0..x).map(|i| (i, 0)).chain((0..x).map(move |i| (i, z - 1))).chain((0..z).map(|j| (0, j))).chain((0..z).map(move |j| (x - 1, j)))
    }
}

/// Writes HEAD, the edge of the skin and of what is worn over it (heights, then blood), and the quads. y points out of
/// the limb from where it was cut; x and z begin at the corner of its box. Returns the floats written.
pub fn end(input: &[f32], out: &mut [f32]) -> Option<usize> {
    let (order, stage) = Order::read(input)?;
    let mut mesh = Mesh { plain: order.gore == 0, ..Mesh::default() };
    let edges = match stage {
        stage if order.digits.is_some() => digits::build(&order, stage, &mut mesh),
        0 => torn::build(&order, &mut mesh),
        stage => closed::build(&order, stage, &mut mesh),
    };
    let mut all = vec![(mesh.out.len() / QUAD) as f32, order.nx as f32, order.nz as f32];
    for e in edges {
        all.extend(e.high);
        all.extend(e.wet);
    }
    all.extend(mesh.out);
    out.get_mut(..all.len())?.copy_from_slice(&all);
    Some(all.len())
}

#[cfg(test)]
mod tests {
    use super::*;

    const ROOM: usize = 40_000;

    fn made(input: [f32; INPUT]) -> Vec<f32> {
        let mut out = vec![0.0; ROOM];
        let n = end(&input, &mut out).expect("a mesh");
        out.truncate(n);
        out
    }

    fn quads(all: &[f32]) -> Vec<&[f32]> {
        let around = 2 * (all[1] + all[2]) as usize;
        all[HEAD + 4 * around..].chunks_exact(QUAD).collect()
    }

    #[test]
    fn every_end_is_whole_and_the_same_each_time() {
        for site in 0..8 {
            for (wide, deep) in [(4.0, 4.0), (3.0, 4.0), (2.0, 2.0)] {
                for stage in 0..4 {
                    for (bony, gore, far) in [(0.0, 2.0, 0.0), (1.0, 2.0, 0.0), (0.0, 0.0, 0.0), (0.0, 1.0, 1.0)] {
                        for seed in 0..4 {
                            let order = [
                                site as f32,
                                wide,
                                deep,
                                0.3 * seed as f32,
                                seed as f32,
                                stage as f32,
                                bony,
                                gore,
                                far,
                                1.0 + 6.0 * seed as f32,
                            ];
                            let all = made(order);
                            assert_eq!(all, made(order));
                            assert!(all.iter().all(|f| f.is_finite()));
                            let quads = quads(&all);
                            assert_eq!(quads.len(), all[0] as usize);
                            assert!(quads.len() > 3 && quads.len() < 1500, "{order:?} has {} quads", quads.len());
                            for q in quads {
                                for c in q[..20].chunks_exact(5) {
                                    assert!(c[1].abs() < 7.5 && (-2.5..=wide + 2.5).contains(&c[0]), "{order:?}: {c:?}");
                                    assert!((0.0..=1.0).contains(&c[3]) && (0.0..=1.0).contains(&c[4]));
                                }
                                assert!((q[20] * q[20] + q[21] * q[21] + q[22] * q[22] - 1.0).abs() < 0.01);
                            }
                        }
                    }
                }
            }
        }
    }

    /// Standing over the end and looking in, there must be no hole in it.
    #[test]
    fn nobody_can_look_into_the_limb() {
        for seed in 0..6 {
            let all = made([seed as f32 % 4.0, 4.0, 4.0, 1.0, seed as f32, 0.0, 0.0, 2.0, 0.0, 0.0]);
            for i in 0..40 {
                let (x, z) = (0.05 + 0.1 * i as f32, 0.05 + 0.1 * ((i * 7) % 40) as f32);
                let over = quads(&all).iter().any(|q| {
                    let of = |k: usize| q[..20].chunks_exact(5).map(move |c| c[k]);
                    let (least, most) = (|k| of(k).fold(f32::MAX, f32::min), |k| of(k).fold(f32::MIN, f32::max));
                    q[21].abs() > 0.99 && least(0) <= x && most(0) >= x && least(2) <= z && most(2) >= z
                });
                assert!(over, "a hole at {x} {z} for seed {seed}");
            }
        }
    }

    #[test]
    fn a_tear_is_rougher_than_a_cut_and_no_two_are_alike() {
        let edge = |rough: f32, seed: f32| made([2.0, 4.0, 4.0, rough, seed, 0.0, 0.0, 2.0, 0.0, 0.0])[HEAD..HEAD + 32].to_vec();
        let spread = |e: &[f32]| e.iter().fold(f32::MIN, |m, h| m.max(*h)) - e.iter().fold(f32::MAX, |m, h| m.min(*h));
        assert!(spread(&edge(0.0, 3.0)) < 0.3 && spread(&edge(1.0, 3.0)) > 0.9);
        assert_ne!(edge(1.0, 3.0), edge(1.0, 4.0));
        assert!(end(&[9.0; INPUT], &mut [0.0; 10]).is_none());
        assert!(end(&[0.0, 4.0, 4.0, 1.0, 1.0, 0.0, 0.0, 2.0, 0.0, 0.0], &mut [0.0; 10]).is_none(), "too little room");
    }

    #[test]
    fn without_gore_there_is_nothing_red() {
        let all = made([1.0, 4.0, 4.0, 1.0, 5.0, 0.0, 0.0, 0.0, 0.0, 0.0]);
        assert!(quads(&all).iter().all(|q| q[24] == 1.0), "everything has the colour of the skin");
        assert!(all[HEAD + 32..HEAD + 64].iter().all(|wet| *wet == 0.0));
    }

    #[test]
    fn every_missing_finger_leaves_a_gap_of_its_own() {
        let short = |gone: f32| {
            let all = made([6.0, 4.0, 4.0, 0.0, 1.0, 0.0, 0.0, 2.0, 0.0, gone]);
            all[HEAD + 16..HEAD + 24].iter().filter(|high| **high < -1.0).count()
        };
        assert_eq!((short(0.0), short(31.0)), (0, 8));
        assert!((1..=2).contains(&short(4.0)) && short(4.0) + short(2.0) == short(6.0));
    }
}
