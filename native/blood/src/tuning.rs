//! Every number that decides how blood looks. Lengths in blocks (metres), volumes in millilitres, time in seconds.

pub const TICK: f32 = 0.05;
/// All blood of a person.
pub const BODY: f32 = 5000.0;

/// What one drawn drop holds at least, and how many one wound lets go in a tick at most; the rest makes drops bigger.
pub const DROP: f32 = 0.45;
pub const DROPS_AT_ONCE: f32 = 5.0;
/// Most drops in the air, and how long one may fall.
pub const DROPS: usize = 320;
pub const FALLS: f32 = 3.0;
pub const GRAVITY: f32 = 9.81;
/// Share of the speed that air takes away per second.
pub const AIR: f32 = 0.6;

/// Speed of blood that leaves an artery at normal pressure, at the peak of a beat; and out of any other wound.
pub const SPURT: f32 = 1.9;
pub const SEEPS: f32 = 0.18;
/// How far the flow of an artery varies: 1 stops it between two beats.
pub const PULSATES: f32 = 0.9;
/// A bleeding below this stays on the skin.
pub const LEAST_BLEED: f32 = 0.06;
/// Share that still runs out of a dead body, and seconds until that is over.
pub const DEAD_FLOW: f32 = 0.3;
pub const DEAD_FLOWS: f32 = 12.0;
/// A heart nobody told us about.
pub const HEART: f32 = 70.0;

/// Thickness of a small spot and of a pool, and the volume that is halfway between them.
pub const THIN: f32 = 0.0006;
pub const THICK: f32 = 0.003;
pub const POOL: f32 = 25.0;
/// Smallest and largest radius that is drawn.
pub const LEAST_RADIUS: f32 = 0.03;
pub const MOST_RADIUS: f32 = 1.4;
/// Share of the way to its size that a stain spreads per second.
pub const SPREADS: f32 = 0.7;
/// Two drops this far apart, beyond the size of the stain, become one.
pub const TOUCHES: f32 = 0.05;
/// Metres a stain on a wall runs down per millilitre, and at most.
pub const RUNS: f32 = 0.09;
pub const RUNS_MOST: f32 = 0.9;
/// Seconds until a spot, and until a pool, is dry.
pub const DRIES: f32 = 90.0;
pub const POOL_DRIES: f32 = 600.0;
/// Most stains in one chunk.
pub const PER_CHUNK: usize = 64;
/// Speed along the ground from which a landing drop spatters on, and metres between the small stains.
pub const SPATTERS: f32 = 1.2;
pub const AHEAD: f32 = 0.11;
