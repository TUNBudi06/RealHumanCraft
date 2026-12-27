//! Every number that decides how alive a body looks. Angles in radians, model lengths in pixels.

/// Ticks per second, and spring steps per tick.
pub const TICKS: f32 = 20.0;
pub const STEPS: usize = 4;
/// Model pixels per block; Minecraft draws people a little smaller than their pixels.
pub const PIXELS: f32 = 16.0 / 0.9375;

/// Stiffness (rad/s) and damping (1: no overshoot) of what swings.
pub const TORSO: (f32, f32) = (9.0, 0.45);
pub const HEAD: (f32, f32) = (11.0, 0.35);
pub const ARM: (f32, f32) = (10.0, 0.45);
pub const LIMP_ARM: (f32, f32) = (5.5, 0.1);
pub const DIP: (f32, f32) = (13.0, 0.55);
/// Slow and without overshoot: standing on the other leg, feet finding the ground, blending in and out.
pub const SHIFT: (f32, f32) = (2.5, 1.0);
pub const FOOT: (f32, f32) = (14.0, 1.0);
pub const BLEND: (f32, f32) = (9.0, 1.0);

/// Breaths per second at rest and out of breath, and how much the chest grows.
pub const BREATHS: (f32, f32) = (0.24, 0.75);
pub const CHEST: (f32, f32) = (0.025, 0.09);
/// Seconds until a sprint leaves you out of breath, and until that is over.
pub const TIRING: f32 = 8.0;
pub const RESTING: f32 = 14.0;
/// Blocks per tick between walking and sprinting.
pub const RUNNING: (f32, f32) = (0.22, 0.28);

/// Leaning: per block per tick of speed, and per block per tick of change.
pub const LEAN_SPEED: f32 = 0.28;
pub const LEAN_CHANGE: f32 = 1.3;
pub const LEAN_TURN: f32 = 2.2;
pub const LEAN_MOST: f32 = 0.17;
/// Pushes of a sudden change of speed against head and arms.
pub const HEAD_LAG: f32 = 26.0;
pub const ARM_LAG: f32 = 34.0;
/// Pixels per second the body sinks for every block per tick it landed with, and the deepest.
pub const LANDING: f32 = 95.0;
pub const DEEPEST: f32 = 5.0;

/// Seconds between two shifts of weight, and how far the hips tilt.
pub const SHIFT_EVERY: (f32, f32) = (3.0, 9.0);
pub const SHIFT_TILT: (f32, f32) = (0.02, 0.055);

/// Minecraft's own walk: angle of the legs per unit of its clock.
pub const GAIT: f32 = 0.6662;
pub const KNEE_SWING: f32 = 0.95;
pub const KNEE_AIR: f32 = 0.45;
pub const ELBOW_REST: f32 = 0.12;
pub const ELBOW_RUN: f32 = 0.6;
/// How far Minecraft swings the legs of someone who walks.
pub const SWING: f32 = 1.4;
/// Share of that swing that is left: Minecraft's own steps are close to the splits.
pub const CALM: f32 = 0.72;
/// How far the hips sink at a full step, in pixels.
pub const STRIDE: f32 = 3.6;

/// The highest step a standing leg bends for, in blocks.
pub const STEP: f32 = 0.5;
/// Thigh plus shin.
pub const LEG: f32 = 12.0;
/// Shoulder to elbow, and elbow to the middle of the hand.
pub const UPPER_ARM: f32 = 4.0;
pub const FOREARM: f32 = 5.0;

/// A change of pose takes this many seconds, plus some for every radian.
pub const CHANGE: (f32, f32) = (0.15, 0.4);
pub const CHANGE_FAR: f32 = 0.14;
/// More than this in one picture (radians, and radians per second) is no movement but another pose.
pub const JUMP: f32 = 0.35;
pub const JUMP_SPEED: f32 = 30.0;
/// The most speed that goes along into the next pose, per second.
pub const CARRY: f32 = 8.0;
/// Someone who was out of sight for so many seconds starts anew.
pub const FORGET: f32 = 0.3;
/// Swings per second and damping of what follows the animation, and the longest step in seconds.
pub const FOLLOW_HEAD: (f32, f32) = (6.5, 0.6);
pub const FOLLOW_TORSO: (f32, f32) = (8.0, 0.7);
pub const FOLLOW_ARM: (f32, f32) = (5.5, 0.55);
pub const FOLLOW_STEP: f32 = 0.005;
