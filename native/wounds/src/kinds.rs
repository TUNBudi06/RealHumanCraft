//! The kinds of blows and how each goes through a body.

/// How one kind of blow treats the layers. `tears` is damage done per point of damage, `costs`
/// is how much of the blow each layer absorbs per point of its strength.
pub(crate) struct Kind {
    /// Share of the skin damage that shows as bruise, cut, hole, burn and bite.
    pub(crate) skin: [f32; 5],
    /// Skin, muscle, bone, organ.
    pub(crate) tears: [f32; 4],
    /// Skin, muscle, bone.
    pub(crate) costs: [f32; 3],
    /// Goes on into whatever is behind the first body part.
    pub(crate) through: bool,
    /// Half the width of the wound, for a creature one block wide.
    pub(crate) reach: f32,
    /// Germs it leaves in a fully open wound.
    pub(crate) dirt: f32,
}

// The order matches Injuries.Kind in Java. All numbers are estimates.
pub(crate) const KINDS: [Kind; 8] = [
    // Blunt: bruises, and what bone does not absorb shakes the organs.
    Kind { skin: [1.0, 0.0, 0.0, 0.0, 0.0], tears: [0.3, 0.5, 0.6, 0.3], costs: [0.0, 0.15, 0.35], through: false, reach: 0.25, dirt: 0.0 },
    // Cut: long and shallow.
    Kind { skin: [0.0, 1.0, 0.0, 0.0, 0.0], tears: [1.0, 0.7, 0.35, 0.5], costs: [0.3, 0.6, 0.9], through: false, reach: 0.2, dirt: 0.04 },
    // Pierce: narrow and deep.
    Kind { skin: [0.0, 0.0, 1.0, 0.0, 0.0], tears: [0.5, 0.35, 0.3, 0.7], costs: [0.2, 0.25, 0.2], through: true, reach: 0.06, dirt: 0.05 },
    // Projectile: deeper still.
    Kind {
        skin: [0.0, 0.0, 1.0, 0.0, 0.0],
        tears: [0.5, 0.35, 0.45, 0.9],
        costs: [0.1, 0.15, 0.2],
        through: true,
        reach: 0.06,
        dirt: 0.07,
    },
    // Blast: torn, burnt and shaken at once.
    Kind { skin: [0.6, 1.0, 0.0, 0.5, 0.0], tears: [0.6, 0.4, 0.4, 0.3], costs: [0.1, 0.25, 0.2], through: false, reach: 9.0, dirt: 0.1 },
    // Burn: skin first, muscle once the skin is gone.
    Kind { skin: [0.0, 0.0, 0.0, 1.0, 0.0], tears: [1.0, 0.25, 0.0, 0.0], costs: [0.7, 1.0, 1.0], through: false, reach: 0.0, dirt: 0.02 },
    // Fall: the load goes through the bones.
    Kind { skin: [1.0, 0.0, 0.0, 0.0, 0.0], tears: [0.2, 0.1, 1.0, 0.0], costs: [0.0, 0.05, 1.0], through: false, reach: 0.0, dirt: 0.05 },
    // Bite: teeth tear skin and flesh, and are filthy.
    Kind { skin: [0.0, 0.0, 0.0, 0.0, 1.0], tears: [0.7, 0.6, 0.15, 0.3], costs: [0.3, 0.6, 0.9], through: false, reach: 0.1, dirt: 0.15 },
];
pub(crate) const CUT: usize = 1;
pub(crate) const PIERCE: usize = 2;
pub(crate) const PROJECTILE: usize = 3;
pub(crate) const BLAST: usize = 4;
pub(crate) const BURN: usize = 5;
pub(crate) const FALL: usize = 6;
/// Not a blow: takes the aimed limb off.
pub(crate) const SEVER: usize = 7;
pub(crate) const BITES: usize = 8;
/// Blows from which a cut or a blast takes off a limb whose bone is broken.
pub(crate) const CUTS_OFF: f32 = 12.0;
pub(crate) const BLOWS_OFF: f32 = 14.0;
/// The same for heads and for the whole body, for a single finger, and for what already hangs by its skin.
pub(crate) const BEHEADS: f32 = 15.0;
pub(crate) const HALVES: f32 = 26.0;
pub(crate) const DIGITS_OFF: f32 = 3.5;
pub(crate) const TEARS_OFF: f32 = 1.5;
/// Torn muscle from which a limb hangs once its bone is through.
pub(crate) const HANGS_FROM: f32 = 0.6;
/// How ragged the end of a limb is, 0 to 1: hacked off by a blade, or knocked off once broken. A blast tears all it can.
pub(crate) const CLEAN: f32 = 0.2;
pub(crate) const BROKEN_OFF: f32 = 0.8;
/// Blows from which a broken part without flesh comes off.
pub(crate) const KNOCKS_OFF: f32 = 2.0;
