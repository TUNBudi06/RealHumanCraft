//! Every number that decides how bodies move, apart from the solver's own.

/// Radians per second that muscles turn a joint by, for each radian it is away from where they want it, and the most.
pub const MUSCLE_RATE: f32 = 9.0;
pub const MUSCLE_FASTEST: f32 = 11.0;
/// Blocks per second a hand moves by towards a wound for each block away, and the most.
pub const HAND_RATE: f32 = 9.0;
pub const HAND_FASTEST: f32 = 5.0;
/// The same for a grip: a hand that drags, carries or catches.
pub const GRIP_RATE: f32 = 11.0;
pub const GRIP_FASTEST: f32 = 9.0;
/// Below this strength muscles are too weak to matter, and the body may sleep.
pub const LIMP: f32 = 0.03;

/// How fast water takes a body along (share of the difference in each tick).
pub const FLOW: f32 = 0.4;
/// Flows slower than this (blocks per second) don't wake anyone.
pub const FLOW_WAKES: f32 = 0.15;

/// How far a stiff corpse still gives way, in radians, and how far a broken bone bends beyond its joint.
pub const STIFF_PLAY: f32 = 0.04;
pub const BROKEN_PLAY: f32 = 1.1;

/// Bodies pushing each other: speed for each block they overlap, the most of it, and the speed that wakes a sleeper.
pub const APART_RATE: f32 = 8.0;
pub const APART_FASTEST: f32 = 2.5;
pub const WAKES: f32 = 1.6;
/// Ticks after which bodies in a heap begin to push less, how long that takes, and the share that remains; otherwise a
/// big heap never comes to rest.
pub const HEAP: [f32; 3] = [30.0, 40.0, 0.1];
/// Share of sideways speed that rubbing bodies lose in each tick.
pub const RUB: f32 = 0.25;

/// Someone walking into a body: speed for each block of overlap, and the share of their own speed it takes over.
pub const SHOVE_RATE: f32 = 7.0;
pub const SHOVE_SHARE: f32 = 0.55;
/// A body of this weight is shoved with full force, heavier ones less.
pub const SHOVED_MASS: f32 = 45.0;
