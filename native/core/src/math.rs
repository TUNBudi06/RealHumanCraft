//! The little vector maths the solver needs. Quaternions are x, y, z, w.

use std::ops::{Add, Mul, Neg, Sub};

#[repr(C)]
#[derive(Clone, Copy, Debug, Default, PartialEq)]
pub struct V3 {
    pub x: f32,
    pub y: f32,
    pub z: f32,
}

pub const fn v(x: f32, y: f32, z: f32) -> V3 {
    V3 { x, y, z }
}

impl Add for V3 {
    type Output = V3;
    fn add(self, o: V3) -> V3 {
        v(self.x + o.x, self.y + o.y, self.z + o.z)
    }
}
impl Sub for V3 {
    type Output = V3;
    fn sub(self, o: V3) -> V3 {
        v(self.x - o.x, self.y - o.y, self.z - o.z)
    }
}
impl Mul<f32> for V3 {
    type Output = V3;
    fn mul(self, s: f32) -> V3 {
        v(self.x * s, self.y * s, self.z * s)
    }
}
impl Neg for V3 {
    type Output = V3;
    fn neg(self) -> V3 {
        self * -1.0
    }
}

impl V3 {
    pub fn array(self) -> [f32; 3] {
        [self.x, self.y, self.z]
    }
    pub fn from(a: &[f32]) -> V3 {
        v(a[0], a[1], a[2])
    }
    pub fn dot(self, o: V3) -> f32 {
        self.x * o.x + self.y * o.y + self.z * o.z
    }
    pub fn cross(self, o: V3) -> V3 {
        v(self.y * o.z - self.z * o.y, self.z * o.x - self.x * o.z, self.x * o.y - self.y * o.x)
    }
    /// Component by component.
    pub fn times(self, o: V3) -> V3 {
        v(self.x * o.x, self.y * o.y, self.z * o.z)
    }
    pub fn len(self) -> f32 {
        self.dot(self).sqrt()
    }
    pub fn unit_or(self, fallback: V3) -> V3 {
        let l = self.len();
        if l > 1e-6 {
            self * (1.0 / l)
        } else {
            fallback
        }
    }
    pub fn min(self, o: V3) -> V3 {
        v(self.x.min(o.x), self.y.min(o.y), self.z.min(o.z))
    }
    pub fn max(self, o: V3) -> V3 {
        v(self.x.max(o.x), self.y.max(o.y), self.z.max(o.z))
    }
    pub fn shorten(self, longest: f32) -> V3 {
        let l = self.len();
        if l > longest {
            self * (longest / l)
        } else {
            self
        }
    }
}

#[repr(C)]
#[derive(Clone, Copy, Debug, PartialEq)]
pub struct Quat {
    pub v: V3,
    pub w: f32,
}

impl Default for Quat {
    fn default() -> Self {
        Quat { v: V3::default(), w: 1.0 }
    }
}

impl Mul for Quat {
    type Output = Quat;
    fn mul(self, o: Quat) -> Quat {
        Quat { v: o.v * self.w + self.v * o.w + self.v.cross(o.v), w: self.w * o.w - self.v.dot(o.v) }
    }
}

impl Quat {
    pub fn conj(self) -> Quat {
        Quat { v: -self.v, w: self.w }
    }
    pub fn turn(self, p: V3) -> V3 {
        let t = self.v.cross(p) * 2.0;
        p + t * self.w + self.v.cross(t)
    }
    pub fn unit(self) -> Quat {
        let l = (self.v.dot(self.v) + self.w * self.w).sqrt();
        Quat { v: self.v * (1.0 / l), w: self.w / l }
    }
    /// Rotates by a small world-space rotation vector.
    pub fn nudge(self, r: V3) -> Quat {
        let d = Quat { v: r * 0.5, w: 0.0 } * self;
        Quat { v: self.v + d.v, w: self.w + d.w }.unit()
    }
    /// The rotation as axis times angle, the short way round.
    pub fn log(self) -> V3 {
        let q = if self.w < 0.0 { Quat { v: -self.v, w: -self.w } } else { self };
        let s = q.v.len();
        if s < 1e-6 {
            q.v * 2.0
        } else {
            q.v * (2.0 * s.atan2(q.w) / s)
        }
    }
    /// From three perpendicular unit columns.
    pub fn from_axes(x: V3, y: V3, z: V3) -> Quat {
        let t = x.x + y.y + z.z;
        let q = if t > 0.0 {
            let s = (t + 1.0).sqrt() * 2.0;
            Quat { v: v(y.z - z.y, z.x - x.z, x.y - y.x) * (1.0 / s), w: s / 4.0 }
        } else if x.x > y.y && x.x > z.z {
            let s = (1.0 + x.x - y.y - z.z).sqrt() * 2.0;
            Quat { v: v(s / 4.0, (y.x + x.y) / s, (z.x + x.z) / s), w: (y.z - z.y) / s }
        } else if y.y > z.z {
            let s = (1.0 + y.y - x.x - z.z).sqrt() * 2.0;
            Quat { v: v((y.x + x.y) / s, s / 4.0, (z.y + y.z) / s), w: (z.x - x.z) / s }
        } else {
            let s = (1.0 + z.z - x.x - y.y).sqrt() * 2.0;
            Quat { v: v((z.x + x.z) / s, (z.y + y.z) / s, s / 4.0), w: (x.y - y.x) / s }
        };
        q.unit()
    }
}
