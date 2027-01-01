//! How a body stands when it is hit: where every region is, seen from the feet.
//!
//! A pose carries a region from its place in the anatomy, where everything hangs straight down, to where it is now.

use rhc_core::math::{v, Quat, V3};

use crate::bounds::Bounds;

/// Postures in the header of a blow; must match Hitboxes.java.
pub(crate) const PRONE: i32 = 1;
pub(crate) const SUPINE: i32 = 2;
const CROUCHED: i32 = 3;
const SEATED: i32 = 4;
/// Every region comes with a pose of its own, from the ragdoll.
pub(crate) const LIMP: i32 = 5;
/// Asleep in a bed: on the back, drawn from the pillow towards the foot of the bed.
pub(crate) const BED: i32 = 6;
/// On both knees: tied, given up, astride someone, or on the way down.
const KNEELING: i32 = 7;
/// Sitting on the ground or a ledge; SEATED rides, and the vehicle already holds that one low.
const SAT: i32 = 8;

/// What a region is part of; must match Anatomy.java. Everything above OTHER_LIMB swings while walking.
const HEAD: i32 = -1;
pub(crate) const LEFT_ARM: i32 = 2;
pub(crate) const RIGHT_ARM: i32 = 3;
pub const LEFT_LEG: i32 = 4;
pub const RIGHT_LEG: i32 = 5;
const LEFT_FRONT: i32 = 6;
const RIGHT_FRONT: i32 = 7;

/// As Minecraft swings the limbs of its models: speed along the way, and how far arms and legs go.
const STRIDE: f32 = 0.6662;
const ARM_SWING: f32 = 1.0;
const LEG_SWING: f32 = 1.4;
/// Lean of a crouched back, how far the shoulders and the head sink and the legs move back, as shares of the height.
const LEAN: f32 = 0.5;
const SINK: f32 = 0.1;
const HEAD_SINK: f32 = 0.13;
const LEGS_BACK: f32 = 0.125;
const CROUCHED_ARMS: f32 = 0.4;
/// How far legs and arms are raised on a seat, and how far the knees are apart.
const SEAT: f32 = 1.41;
const SEAT_ARMS: f32 = 0.63;
const KNEES: f32 = 0.314;
/// How high the hips stay above what someone sits on, as a share of the height.
const SAT_HIGH: f32 = 0.07;
/// Height of the shoulder joint below the top of the arm, as a share of the height.
const JOINT: f32 = 0.06;

#[derive(Clone, Copy, Default)]
pub(crate) struct Pose {
    pub(crate) turn: Quat,
    pub(crate) at: V3,
}

impl Pose {
    /// From a quaternion xyzw and a place.
    pub(crate) fn read(f: &[f32]) -> Pose {
        Pose { turn: Quat { v: V3::from(f), w: f[3] }.unit(), at: V3::from(&f[4..]) }
    }
    fn around(turn: Quat, pivot: V3) -> Pose {
        Pose { turn, at: pivot - turn.turn(pivot) }
    }
    fn moved(self, by: V3) -> Pose {
        Pose { at: self.at + by, ..self }
    }
    pub(crate) fn out(&self, p: V3) -> V3 {
        self.turn.turn(p) + self.at
    }
    pub(crate) fn back(&self, p: V3) -> V3 {
        self.turn.conj().turn(p - self.at)
    }
    pub(crate) fn back_way(&self, way: V3) -> V3 {
        self.turn.conj().turn(way)
    }
}

/// The part of a blow's header that tells how the body moves.
pub(crate) struct Stance {
    pub(crate) posture: i32,
    /// How far along its stride, and how wide the steps are.
    pub(crate) walked: f32,
    pub(crate) pace: f32,
    /// Of the head against the body, in degrees; down is positive.
    pub(crate) yaw: f32,
    pub(crate) pitch: f32,
    /// How far the arms are held out in front, 0 to 1.
    pub(crate) reach: f32,
}

fn about(axis: V3, angle: f32) -> Quat {
    let (sin, cos) = (angle / 2.0).sin_cos();
    Quat { v: axis * sin, w: cos }
}
/// Swings something that hangs down to the front.
fn raise(angle: f32) -> Quat {
    about(v(1.0, 0.0, 0.0), -angle)
}

/// Where the limb or head made of every region with this role is held.
fn joint(roles: &[i32], bounds: &[Bounds], role: i32, height: f32) -> V3 {
    let own = || roles.iter().zip(bounds).filter(|(r, _)| **r == role).map(|(_, b)| *b);
    let lo = own().map(|b| b.lo).reduce(V3::min).unwrap_or_default();
    let hi = own().map(|b| b.hi).reduce(V3::max).unwrap_or_default();
    let y = match role {
        HEAD => lo.y,
        LEFT_ARM | RIGHT_ARM => hi.y - JOINT * height,
        _ => hi.y,
    };
    v((lo.x + hi.x) / 2.0, y, (lo.z + hi.z) / 2.0)
}

/// One pose for every region.
pub(crate) fn poses(roles: &[i32], bounds: &[Bounds], stance: &Stance, height: f32) -> Vec<Pose> {
    let biped = roles.contains(&LEFT_ARM) || roles.contains(&RIGHT_ARM);
    let crouched = biped && stance.posture == CROUCHED;
    let kneels = biped && stance.posture == KNEELING;
    let sat = biped && stance.posture == SAT;
    let seated = biped && stance.posture == SEATED || sat;
    let hip = joint(roles, bounds, LEFT_LEG, height).y;
    let down = if kneels { hip / 2.0 } else if sat { hip - SAT_HIGH * height } else { 0.0 };
    let step = (stance.walked * STRIDE).cos() * stance.pace.clamp(0.0, 1.0);
    let sink = v(0.0, -SINK * height, 0.0);
    let one = |role: i32, own: &Bounds| {
        let pivot = joint(roles, bounds, role, height);
        // Left arm and right leg go forward together, and so do a front leg and the hind leg across from it.
        let side = if matches!(role, LEFT_ARM | LEFT_LEG | RIGHT_FRONT) { 1.0 } else { -1.0 };
        match role {
            HEAD => {
                let turn = about(v(0.0, 1.0, 0.0), -stance.yaw.to_radians()) * about(v(1.0, 0.0, 0.0), stance.pitch.to_radians());
                Pose::around(turn, pivot).moved(if crouched { v(0.0, -HEAD_SINK * height, 0.0) } else { V3::default() })
            }
            LEFT_ARM | RIGHT_ARM => {
                let swing = -side * step * ARM_SWING * (1.0 - stance.reach);
                let held = stance.reach * std::f32::consts::FRAC_PI_2 + if seated { SEAT_ARMS } else { 0.0 };
                let crouch = if crouched { CROUCHED_ARMS } else { 0.0 };
                Pose::around(raise(swing + held - crouch), pivot).moved(if crouched { sink } else { V3::default() })
            }
            // The thighs stay upright and the shins fold back along the floor.
            LEFT_LEG | RIGHT_LEG if kneels => {
                if own.hi.y > hip * 0.75 {
                    return Pose::default();
                }
                let knee = v(pivot.x, hip / 2.0, pivot.z);
                Pose::around(raise(-std::f32::consts::FRAC_PI_2), knee).moved(v(0.0, own.hi.z, 0.0))
            }
            LEFT_LEG | RIGHT_LEG if seated => {
                let out = about(v(0.0, 1.0, 0.0), if role == LEFT_LEG { KNEES } else { -KNEES });
                Pose::around(out * raise(SEAT), pivot)
            }
            LEFT_LEG | RIGHT_LEG | LEFT_FRONT | RIGHT_FRONT => {
                let back = if crouched { v(0.0, 0.0, -LEGS_BACK * height) } else { V3::default() };
                Pose::around(raise(side * step * LEG_SWING), pivot).moved(back)
            }
            // The torso leans with the shoulders in front.
            _ if crouched => {
                let top = roles.iter().zip(bounds).filter(|(r, _)| **r == role).map(|(_, b)| b.hi.y).fold(0.0, f32::max);
                Pose::around(about(v(1.0, 0.0, 0.0), LEAN), v(0.0, top, 0.0)).moved(sink)
            }
            _ => Pose::default(),
        }
    };
    if matches!(stance.posture, PRONE | SUPINE | BED) {
        return vec![Pose::default(); roles.len()];
    }
    roles.iter().zip(bounds).map(|(&role, own)| one(role, own).moved(v(0.0, -down, 0.0))).collect()
}

#[cfg(test)]
mod tests {
    use super::*;

    fn boxes() -> (Vec<i32>, Vec<Bounds>) {
        let of = |f: [f32; 6]| Bounds { lo: V3::from(&f), hi: V3::from(&f[3..]) };
        (
            vec![0, HEAD, LEFT_ARM, RIGHT_ARM, LEFT_LEG, RIGHT_LEG],
            vec![
                of([-0.23, 0.7, -0.12, 0.23, 1.35, 0.12]),
                of([-0.23, 1.35, -0.23, 0.23, 1.8, 0.23]),
                of([0.23, 0.7, -0.12, 0.47, 1.4, 0.12]),
                of([-0.47, 0.7, -0.12, -0.23, 1.4, 0.12]),
                of([0.0, 0.0, -0.12, 0.23, 0.7, 0.12]),
                of([-0.23, 0.0, -0.12, 0.0, 0.7, 0.12]),
            ],
        )
    }
    fn ends(stance: Stance) -> Vec<V3> {
        let (roles, bounds) = boxes();
        let bottom = |b: &Bounds| v((b.lo.x + b.hi.x) / 2.0, b.lo.y, 0.0);
        poses(&roles, &bounds, &stance, 1.8).iter().zip(&bounds).map(|(p, b)| p.out(bottom(b))).collect()
    }
    fn still(posture: i32) -> Stance {
        Stance { posture, walked: 0.0, pace: 0.0, yaw: 0.0, pitch: 0.0, reach: 0.0 }
    }

    #[test]
    fn kneeling_and_sitting_are_low() {
        let head = |posture| ends(still(posture))[1].y;
        assert!(head(KNEELING) < head(UPRIGHT_TEST) - 0.3 && head(SAT) < head(KNEELING) - 0.15);
        let (mut roles, mut bounds) = boxes();
        // A shin of its own folds back under the thigh.
        bounds[4].lo.y = 0.35;
        roles.push(LEFT_LEG);
        bounds.push(Bounds { lo: v(0.0, 0.0, -0.12), hi: v(0.23, 0.35, 0.12) });
        let toe = poses(&roles, &bounds, &still(KNEELING), 1.8)[6].out(v(0.1, 0.0, 0.0));
        assert!(toe.z < -0.25 && toe.y < 0.2, "a shin along the floor: {toe:?}");
    }

    const UPRIGHT_TEST: i32 = 0;

    #[test]
    fn limbs_are_where_the_model_shows_them() {
        let e = ends(still(0));
        assert!((e[2] - v(0.35, 0.7, 0.0)).len() < 0.01 && (e[4] - v(0.115, 0.0, 0.0)).len() < 0.01);
        let e = ends(Stance { pace: 1.0, ..still(0) });
        assert!(e[4].z > 0.4 && e[5].z < -0.4 && e[2].z < -0.3 && e[3].z > 0.3, "left leg and right arm in front: {e:?}");
        let e = ends(Stance { reach: 1.0, ..still(0) });
        assert!(e[2].z > 0.5 && e[2].y > 1.2, "a zombie's arms: {e:?}");
        let e = ends(still(SEATED));
        assert!(e[4].z > 0.5 && e[4].y > 0.5 && e[4].x > 0.2 && e[5].x < -0.2, "legs on a seat: {e:?}");
        let e = ends(still(CROUCHED));
        assert!(e[0].z < -0.2 && e[1].y < 1.2 && e[4].z < -0.2, "a crouched back leans: {e:?}");
        for p in poses(&boxes().0, &boxes().1, &Stance { yaw: 90.0, pitch: 0.0, ..still(0) }, 1.8) {
            assert!((p.back(p.out(v(0.1, 1.5, 0.2))) - v(0.1, 1.5, 0.2)).len() < 1e-5);
        }
        let look = &poses(&boxes().0, &boxes().1, &Stance { yaw: 90.0, ..still(0) }, 1.8)[1];
        assert!(look.out(v(0.0, 1.6, 0.23)).x < -0.2, "yaw turns to the right");
    }
}
