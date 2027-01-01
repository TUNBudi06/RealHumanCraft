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
/// Of stopping from a run: how hard the trunk is thrown forward for each block a tick of speed lost, how hard the
/// arms, and how far the knees give.
pub const STOP_PITCH: f32 = 9.0;
pub const STOP_ARMS: f32 = 14.0;
pub const STOP_DIP: f32 = 6.0;
/// Speed lost in a tick, as a share of a run, from which someone brakes rather than slows.
pub const BRAKES: f32 = 0.3;
/// Ticks of a skid on slippery ground, and its lean back, the leading leg thrown ahead and the other knee bent.
pub const SKID_TICKS: f32 = 12.0;
pub const SKID_LEAN: f32 = 0.2;
pub const SKID_LEG: f32 = 0.55;
pub const SKID_KNEE: f32 = 0.8;
/// Of the old: how far forward they stoop, and how much smaller their steps and the swing of their arms.
pub const STOOP: f32 = 0.2;
pub const OLD_SWING: f32 = 0.55;
/// Pushes of a sudden change of speed against head and arms.
pub const HEAD_LAG: f32 = 26.0;
pub const ARM_LAG: f32 = 34.0;
/// What a blow of strength 1 adds to the speed of trunk, head and arms (radians per second) and hips (pixels per
/// second), and the furthest a trunk is thrown.
pub const KNOCK_TRUNK: f32 = 4.0;
pub const KNOCK_HEAD: f32 = 7.0;
pub const KNOCK_ARM: f32 = 8.0;
pub const KNOCK_DIP: f32 = 30.0;
pub const KNOCK_MOST: f32 = 0.4;
/// Pixels per second the body sinks for every block per tick it landed with, and the deepest.
pub const LANDING: f32 = 95.0;
pub const DEEPEST: f32 = 6.5;

/// Creeping, the half crouch of a fight and the kneel: pixels the hips go down, the lean forward, and the hips back.
pub const CROUCHED: (f32, f32, f32) = (4.6, 0.45, 2.4);
pub const HALF_CROUCHED: (f32, f32, f32) = (2.6, 0.22, 1.4);
pub const LOWERING: (f32, f32, f32) = (5.5, 0.9, 2.5);
pub const CROUCH: (f32, f32) = (12.0, 0.8);
/// A creeping step: pixels the foot goes forward and back, and how high.
pub const CREEP_STEP: (f32, f32) = (4.0, 3.5);
/// Seconds a hard landing keeps the body down and slowly up again, at the least and from the greatest heights.
pub const TAKES: (f32, f32) = (1.0, 1.3);
/// On elbows and knees: how far an upper arm swings either way, how far a thigh is drawn out beside the hip, and
/// how far the chest is propped up, in radians.
pub const ELBOW_SWING: f32 = 0.55;
pub const KNEE_DRAWN: f32 = 1.35;
pub const PROPPED: f32 = 0.42;
/// Seconds a roll takes, and the blocks per tick downward and forward from which a landing ends in one.
pub const ROLLS: f32 = 0.7;
pub const ROLL_FROM: (f32, f32) = (0.62, 0.15);
/// A jump: the knees give as the body leaves the ground, and the arms are thrown back and then up.
pub const JUMP_DIP: f32 = 45.0;
pub const JUMP_ARMS: f32 = 7.0;

/// Seconds between two shifts of weight, and how far the hips tilt.
pub const SHIFT_EVERY: (f32, f32) = (3.0, 9.0);
pub const SHIFT_TILT: (f32, f32) = (0.02, 0.055);

/// Minecraft's own walk: angle of the legs per unit of its clock.
pub const GAIT: f32 = 0.6662;
pub const KNEE_SWING: f32 = 0.95;
pub const KNEE_AIR: f32 = 0.45;
/// Of a running jump: forward speed from which the legs split in the air, the leading thigh ahead, the trailing one
/// back, and the bend of the leading knee.
pub const SPLITS: f32 = 0.12;
pub const SPLIT_LEAD: f32 = 0.75;
pub const SPLIT_TRAIL: f32 = 0.45;
pub const SPLIT_KNEE: f32 = 1.1;
/// Falling faster than this (blocks a tick), the arms wheel and the legs kick for balance; how fast they do, and how
/// wide.
pub const FLAILS: f32 = 0.55;
pub const FLAIL_PACE: f32 = 0.45;
pub const FLAIL_ARMS: f32 = 0.9;
pub const FLAIL_LEGS: f32 = 0.5;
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

/// Seconds of the start before a fall, and from there until the ragdoll takes over, for fainting and for dying.
pub const STARTLE: (f32, f32) = (0.17, 0.25);
pub const FAINTING: (f32, f32) = (0.5, 0.85);
pub const DYING: (f32, f32) = (0.2, 0.38);
/// The same for the other ways to go down: on both knees, some steps back, and when the legs are simply gone.
pub const KNEELING: (f32, f32) = (1.8, 2.1);
pub const STAGGERING: (f32, f32) = (0.95, 1.15);
pub const LEGS_GO: (f32, f32) = (0.25, 0.32);
/// Hips above the ground of someone on both knees, seen from standing, in pixels; and radians per second of the steps.
pub const KNEEL: f32 = 6.0;
pub const STEPS_BACK: f32 = 11.0;
/// A reflex is stiff and swings past; what nothing holds any more swings slowly.
pub const REFLEX: (f32, f32) = (24.0, 0.5);
pub const LIMP: (f32, f32) = (8.0, 0.5);
/// How far the knees let the hips down before the ragdoll, in pixels, and how fast the body sways.
pub const COLLAPSE: f32 = 7.0;
pub const SWAY: f32 = 7.0;

/// Seconds between two steps to the side of someone weak, how hard they are, and how far a knee gives way.
pub const STAGGERS: (f32, f32) = (1.2, 3.5);
pub const STAGGER: f32 = 5.0;
pub const KNEE_GIVES: f32 = 42.0;
/// Seconds a hand holds on to a wall, and stays away from it.
pub const HOLDS_WALL: (f32, f32) = (2.0, 5.0);
pub const LETS_GO: (f32, f32) = (0.8, 2.5);

/// Under the hand that holds something before the eyes, which keeps the top of the arm on top.
pub const HOLD_ELBOWS: [f32; 3] = [-0.15, 1.0, 0.2];
/// Where the elbow of a right arm wants to be while it works: outward is -x, down is y, back is z.
pub const ELBOWS: [f32; 3] = [-0.55, 0.5, 0.7];
/// The same for someone on the belly: out to the side, only a little up.
pub const CRAWL_ELBOWS: [f32; 3] = [-1.0, 0.25, 0.3];
/// Seconds in which the hands start and end a piece of work.
pub const WORK_BLEND: f32 = 0.35;
/// Pixels from the fingers to the tip of a tool, from the middle of the hand up to those fingers, how deep a needle goes, and circles per second of the rub at the end.
pub const TOOL: f32 = 6.0;
pub const LIFT: f32 = 2.4;
pub const NEEDLE_IN: f32 = 0.7;
pub const RUBS: f32 = 1.6;
/// Getting to someone else: how far a hand may be from its shoulder, how near the site a hand counts as working
/// there, how far the trunk bends for someone who stands, or lies high up or low down, how far the drawn body glides
/// at most (about 0.65 block), the seconds that takes, and how far past one's own arm a roll of bandage is held. In
/// pixels and radians.
pub(crate) const ARM_REACH: f32 = 8.6;
pub(crate) const AT_SITE: f32 = 6.0;
pub(crate) const LEAN_STANDS: f32 = 0.3;
pub(crate) const LEAN_HIGH: f32 = 0.6;
pub(crate) const LEAN_LOW: f32 = 1.1;
pub(crate) const GLIDE_MOST: f32 = 11.0;
pub(crate) const APPROACH: f32 = 0.8;
/// The most that the trunk, the turn and the glide of getting nearer move in a sixtieth of a second.
pub(crate) const LEAN_STEP: f32 = 0.01;
pub(crate) const TURN_STEP: f32 = 0.045;
pub(crate) const GLIDE_STEP: f32 = 0.4;
/// How far down the head of someone at work looks at who lies and who stands (Works.java holds it there), the room
/// left in front of it, and how far from the site someone who lies reaches towards the helper.
pub(crate) const HEAD_PITCH: f32 = 0.6;
pub(crate) const HEAD_LEVEL: f32 = 0.3;
pub(crate) const HEAD_CLEAR: f32 = 2.0;
pub(crate) const LAIN_EDGE: f32 = 3.0;
/// The lean a piece of work has by itself: a glide leaves room for it.
pub(crate) const WORK_LEAN: f32 = 0.15;
pub(crate) const ROLL_PAST: f32 = 1.2;
/// Turns of a bandage, and of taking an old one off.
pub const WRAPS: f32 = 4.0;
pub const UNWRAPS: f32 = 2.5;
/// Pulling: where on the shaft the hand is, how much of it comes along at the end, tugs per pixel, and when a bad one snaps.
pub const GRIP: f32 = 3.0;
pub const SHAFT: f32 = 6.0;
pub const TUGS_PER_PIXEL: f32 = 1.1;
pub const BREAKS_AT: f32 = 0.55;
/// Strain from which nobody breathes any more.
pub const STRAINS: f32 = 0.3;

/// Broken from here; how useless torn muscles and pain alone make a leg, and from where it carries nobody.
pub const BROKEN: f32 = 0.5;
pub const TORN: f32 = 0.8;
pub const SORE: f32 = 0.55;
pub const USELESS: f32 = 0.85;
/// Shares of the usual speed: what the worse and the better leg cost, and what is left on one leg, on a crutch, on the belly.
pub const LIMPS: f32 = 0.65;
pub const LIMPS_TOO: f32 = 0.2;
pub const HOPS: f32 = 0.42;
/// Prosthetics, wood then iron: share of the walking speed once used to them, how high they jump, how much the walk
/// shows a limp and what a hand of each can do. `PEG_NEW` of that is there on the first day.
pub const PEG_SPEED: [f32; 2] = [0.65, 0.85];
pub const PEG_JUMP: [f32; 2] = [0.88, 0.94];
pub const PEG_LIMP: [f32; 2] = [0.42, 0.18];
pub const PEG_ARM: [f32; 2] = [0.5, 0.75];
pub const PEG_NEW: f32 = 0.6;
/// What is left of that speed when both legs are prosthetics.
pub const PEG_BOTH: f32 = 0.92;
pub const CRUTCHES: f32 = 0.62;
/// Minecraft itself crawls at a third of its usual speed, on top of these.
pub const CRAWLS: f32 = 0.55;
pub const ONE_ARMED: f32 = 0.55;
pub const PUSHES: f32 = 0.16;
/// Shares of the usual jump. One leg just gets onto a block.
pub const LIMP_JUMPS: f32 = 0.08;
pub const HOP_JUMPS: f32 = 0.92;
/// Share of its skill that a hand has which never did the work.
pub const OTHER_HAND: f32 = 0.55;

/// Hops per second, how high they are in pixels, and the share of one spent in the air.
pub const HOP: f32 = 2.1;
pub const HOP_HIGH: f32 = 3.4;
pub const HOP_AIR: f32 = 0.55;
/// Someone on the belly: shoulder above the ground, how far ahead and behind it a hand is on the ground, and how high it is lifted, in pixels.
pub const BELLY: f32 = 5.1;
pub const STROKE: (f32, f32) = (6.8, -1.6);
pub const HAND_LIFT: f32 = 3.0;
/// Share of a stroke for which a hand stays on the ground, with two arms and with one.
pub const PLANTED: (f32, f32) = (0.55, 0.72);
/// Pixels from the skin to the fingers that hold a stethoscope, and the share of the time at one place in which it moves on.
pub const LISTEN_GRIP: f32 = 2.4;
pub const LISTEN_MOVES: f32 = 0.22;

/// Turns of a tourniquet strap round the limb, turns of its rod, and how wide the hand circles.
pub const CINCH_WRAP: f32 = 1.25;
pub const CINCH_TURNS: f32 = 2.5;
pub const CINCH_REACH: f32 = 1.5;
/// Dabs of antiseptic and stitches in one treatment.
pub(crate) const DABS: u32 = 5;
pub(crate) const STITCHES: u32 = 5;
/// Pixels from the tip of a bottle or needle to the hand that holds it.
pub const DAB_GRIP: f32 = 4.0;
pub const STITCH_GRIP: f32 = 3.0;

/// A bone saw: how far a stroke goes to either side and the pixels from the blade to the hand, in pixels, the seconds
/// of half a stroke on another and on oneself, and how much slower they get with tiredness.
pub(crate) const SAW_REACH: f32 = 3.0;
pub(crate) const SAW_GRIP: f32 = 4.5;
pub(crate) const SAW_HALF: f32 = 0.4;
pub(crate) const SAW_HALF_OWN: f32 = 0.6;
pub(crate) const SAW_TIRES: f32 = 0.35;
/// The upper body over it: how far it leans, rocks and turns with a stroke, in radians, and how late it follows.
pub(crate) const SAW_LEAN: f32 = 0.16;
/// Pixels ahead that a saw is reached without bending, how much further the trunk leans for each one beyond, and at most.
pub(crate) const SAW_NEAR: f32 = 8.0;
pub(crate) const SAW_BENDS: f32 = 0.05;
pub(crate) const SAW_BENDS_MOST: f32 = 0.4;
pub(crate) const SAW_ROCK: f32 = 0.11;
pub(crate) const SAW_TWIST: f32 = 0.09;
pub(crate) const SAW_LAG: f32 = 0.11;
/// Shares of the work: the saw is in the hand, on the line, through, the limb laid down, and the blend at both ends.
/// Actions.java takes the limb off at the third and puts it down at the last.
pub(crate) const SAW_TAKEN: f32 = 0.09;
pub(crate) const SAW_SET: f32 = 0.20;
pub(crate) const SAW_FREE: f32 = 0.70;
pub(crate) const SAW_LAID: f32 = 0.82;
pub(crate) const SAW_BLEND: f32 = 0.04;
/// Pixels from the hips to the top of a model, and how far a hand bows off the skin on its way to the work.
pub(crate) const HIPS: f32 = 12.0;
pub(crate) const BOW: f32 = 1.2;

/// Pixels from the face to the mouth of an anaesthetic mask and from there to the hand, and seconds of a breath.
pub(crate) const MASK_GAP: f32 = 0.3;
pub(crate) const MASK_GRIP: f32 = 2.6;
pub(crate) const MASK_BREATH: f32 = 2.4;
/// Shares of an operation at which the cut is done and the closing starts, turns of the probing hand per second,
/// and ties that close it.
pub(crate) const CUT_ENDS: f32 = 0.34;
pub(crate) const CLOSING: f32 = 0.74;
pub(crate) const PROBES: f32 = 0.5;
pub(crate) const SURGERY_TIES: u32 = 4;
/// Share of an operation for putting a tool aside, and again for taking the next.
pub(crate) const SWAP: f32 = 0.075;
/// Seconds to bring a tool up and to put it away, seconds by which the trunk follows the hands (the head twice that),
/// and how far in pixels a hand never quite holds still.
pub(crate) const TAKE_UP: f32 = 0.5;
pub(crate) const LAG: f32 = 0.12;
pub(crate) const DRIFT: f32 = 0.12;
