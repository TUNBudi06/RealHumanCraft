//! Every number that decides what the end of a severed limb looks like, in pixels of the model.

/// Width of the columns a torn surface is made of, close by and from afar.
pub(crate) const FINE: f32 = 0.5;
pub(crate) const COARSE: f32 = 1.0;
/// Width of the columns of bones, and of the walls of arteries and veins.
pub(crate) const BONE_CELL: f32 = 0.25;
pub(crate) const VESSEL_CELL: f32 = 0.2;

/// How far each layer reaches past the cut at least and at most, from the cleanest cut to the worst tear.
pub(crate) const SKIN: [(f32, f32); 2] = [(-0.1, 0.12), (-1.1, 1.0)];
pub(crate) const CLOTH: [(f32, f32); 2] = [(-0.35, 0.2), (-1.7, 1.2)];
pub(crate) const FAT: [(f32, f32); 2] = [(-0.25, 0.0), (-0.9, 0.35)];
pub(crate) const MUSCLE: [(f32, f32); 2] = [(-0.55, -0.1), (-1.7, 0.8)];
pub(crate) const BONE: [(f32, f32); 2] = [(0.0, 0.1), (0.5, 1.5)];
pub(crate) const VESSEL: [(f32, f32); 2] = [(0.1, 0.3), (0.2, 1.1)];
/// How uneven one bundle of muscle is in itself, how deep the gaps between bundles are, and how wide.
pub(crate) const GRAIN: (f32, f32) = (0.12, 0.45);
pub(crate) const GAP: f32 = 0.55;
pub(crate) const GAP_WIDE: f32 = 0.42;
/// A broken bone ends at a slant and in splinters; the marrow in it lies lower.
pub(crate) const SLANT: f32 = 0.9;
pub(crate) const SPLINTER: f32 = 0.7;
pub(crate) const MARROW: f32 = 0.45;
pub(crate) const CORTEX: f32 = 0.34;

/// Share of the second ring that is fat instead of muscle, for limbs at least so many columns wide.
pub(crate) const FATTY: f32 = 0.6;
pub(crate) const ROOM_FOR_FAT: usize = 6;

/// How far blood has run back from the edge: a wet rim, and some longer runs.
pub(crate) const WET: (f32, f32) = (0.3, 1.1);
pub(crate) const RUNS: (f32, f32) = (1.2, 3.0);
pub(crate) const RUN_CHANCE: f32 = 0.22;

/// Threads of sinew and flaps of skin of the worst tear, how long, and how thick.
pub(crate) const STRANDS: f32 = 6.0;
pub(crate) const STRAND_LONG: (f32, f32) = (1.0, 3.2);
pub(crate) const STRAND_THICK: (f32, f32) = (0.12, 0.26);
pub(crate) const FLAPS: f32 = 4.0;
pub(crate) const FLAP_LONG: (f32, f32) = (0.8, 1.7);

/// A closed stump is a dome with a seam across it.
pub(crate) const DOME: f32 = 1.0;
pub(crate) const SEAM: f32 = 0.22;
/// A bandage: how far it stands off the limb and beyond its end, how far up it goes, and the height of one turn.
pub(crate) const WRAP: f32 = 0.42;
pub(crate) const WRAP_UP: f32 = 3.0;
pub(crate) const WRAP_TURN: f32 = 0.75;

/// How much darker something gets for each pixel it lies below what is around it, and the least light left.
pub(crate) const DEEP: f32 = 0.3;
pub(crate) const DARKEST: f32 = 0.38;
/// Texels of the gore picture for each pixel of the model.
pub(crate) const TEXELS: f32 = 4.0;

/// How long fingers and toes are, and how far a foot is made of toes.
pub(crate) const FINGER: f32 = 2.0;
pub(crate) const TOE: f32 = 1.0;
pub(crate) const TOES_DEEP: f32 = 1.25;
/// The windpipe: half its width and how far it stands out.
pub(crate) const PIPE: (f32, f32) = (0.42, 0.5);
/// How far down the sides of a neck go.
pub(crate) const NECK: f32 = -1.6;
/// Bowels that fall out: how many, how long and how thick.
pub(crate) const BOWELS: i32 = 7;
pub(crate) const BOWEL_LONG: (f32, f32) = (0.8, 3.4);
pub(crate) const BOWEL_THICK: f32 = 0.85;
/// Vertebrae that come out with a head that was torn off, from this roughness on.
pub(crate) const VERTEBRAE: i32 = 4;
pub(crate) const SPINE_FROM: f32 = 0.6;

/// Columns of a wound, how high its torn edge stands, and how little has to be left before it is only a scab.
pub(crate) const WOUND_CELL: f32 = 0.35;
pub(crate) const RIM: f32 = 0.34;
pub(crate) const CLOTTED: f32 = 0.45;
/// Size from which a bruise swells, from which it is dented, and how high the swelling gets.
pub(crate) const SWELLS: f32 = 0.35;
pub(crate) const DENTS: f32 = 0.7;
pub(crate) const SWELL: f32 = 0.7;
/// Sizes of a burn from which it blisters and chars; native/wounds/src/skin.rs has the same.
pub(crate) const BLISTERS: f32 = 0.22;
pub(crate) const CHARS: f32 = 0.55;
/// Between two scratches of a paw.
pub(crate) const CLAW_APART: f32 = 0.75;

/// Pixels between two stitches, how far each reaches beside the cut, and how thick its thread is.
pub(crate) const STITCH_APART: f32 = 1.0;
pub(crate) const STITCH_REACH: f32 = 0.8;
pub(crate) const STITCH_THICK: f32 = 0.28;
