//! What is inside a limb where it can come off. Places are shares of its width and depth, sizes are pixels.

/// Across from the inner to the outer side of a right limb, and from front to back.
type Spot = (f32, f32);

pub(crate) struct Site {
    /// Middle and radius of each bone.
    pub(crate) bones: &'static [(Spot, f32)],
    /// The middles of the bundles of muscle.
    pub(crate) muscles: &'static [Spot],
    pub(crate) artery: Spot,
    pub(crate) vein: Spot,
    /// The windpipe.
    pub(crate) pipe: Option<Spot>,
    /// Sticks out of the body instead of ending a box: its sides need skin of their own.
    pub(crate) stands: bool,
    pub(crate) bowels: bool,
}

const LIMB: Site = Site { bones: &[], muscles: &[], artery: (0.5, 0.5), vein: (0.5, 0.5), pipe: None, stands: false, bowels: false };

/// Upper arm, forearm, thigh, shin, neck and waist; Limbs.java has the same numbers.
pub(crate) const SITES: [Site; 6] = [
    // The humerus between biceps and brachialis in front and the three heads of the triceps behind.
    Site {
        bones: &[((0.5, 0.52), 0.62)],
        muscles: &[(0.3, 0.2), (0.7, 0.2), (0.15, 0.6), (0.85, 0.6), (0.5, 0.88)],
        artery: (0.2, 0.44),
        vein: (0.24, 0.72),
        ..LIMB
    },
    // Radius and ulna, flexors in front, extensors behind.
    Site {
        bones: &[((0.7, 0.46), 0.44), ((0.28, 0.56), 0.4)],
        muscles: &[(0.25, 0.18), (0.55, 0.15), (0.85, 0.22), (0.2, 0.85), (0.5, 0.8), (0.82, 0.8)],
        artery: (0.5, 0.36),
        vein: (0.48, 0.64),
        ..LIMB
    },
    // The femur deep in the quadriceps, hamstrings and adductors around it.
    Site {
        bones: &[((0.52, 0.46), 0.74)],
        muscles: &[(0.25, 0.15), (0.5, 0.1), (0.8, 0.18), (0.12, 0.55), (0.9, 0.55), (0.3, 0.88), (0.7, 0.88)],
        artery: (0.24, 0.42),
        vein: (0.2, 0.68),
        ..LIMB
    },
    // Tibia in front with little over it, fibula outside, the calf behind.
    Site {
        bones: &[((0.42, 0.34), 0.62), ((0.8, 0.52), 0.3)],
        muscles: &[(0.82, 0.2), (0.12, 0.5), (0.3, 0.82), (0.7, 0.84), (0.5, 0.62)],
        artery: (0.58, 0.56),
        vein: (0.34, 0.68),
        ..LIMB
    },
    // A vertebra behind, the windpipe in front of it, an artery and a vein at the side.
    Site {
        bones: &[((0.5, 0.66), 0.66)],
        muscles: &[(0.15, 0.3), (0.85, 0.3), (0.15, 0.85), (0.85, 0.85), (0.5, 0.95)],
        artery: (0.24, 0.5),
        vein: (0.76, 0.46),
        pipe: Some((0.5, 0.24)),
        stands: true,
        ..LIMB
    },
    // The spine with the big muscles of the back beside it; in front of them nothing but bowels.
    Site {
        bones: &[((0.5, 0.74), 0.8)],
        muscles: &[(0.3, 0.8), (0.7, 0.8), (0.06, 0.5), (0.94, 0.5), (0.3, 0.08), (0.7, 0.08)],
        artery: (0.44, 0.46),
        vein: (0.56, 0.46),
        bowels: true,
        ..LIMB
    },
];
/// Numbers after the last site: a hand and a foot that miss some of their fingers or toes.
pub(crate) const HAND: usize = SITES.len();
pub(crate) const FOOT: usize = HAND + 1;
