//! The box a region or an organ fills.

use rhc_core::math::{v, V3};

#[derive(Clone, Copy)]
pub(crate) struct Bounds {
    pub(crate) lo: V3,
    pub(crate) hi: V3,
}

impl Bounds {
    /// From fractions of the hitbox.
    pub(crate) fn read(f: &[f32], w: f32, h: f32) -> Bounds {
        let scale = v(w, h, w);
        Bounds { lo: V3::from(f).times(scale), hi: V3::from(&f[3..]).times(scale) }
    }
    pub(crate) fn center(self) -> V3 {
        (self.lo + self.hi) * 0.5
    }
    pub(crate) fn at(self, x: f32, y: f32, z: f32) -> V3 {
        self.lo + (self.hi - self.lo).times(v(x, y, z))
    }
    /// The opposite of `at`, kept inside the box.
    pub(crate) fn share(self, p: V3) -> V3 {
        let (p, size) = ((p - self.lo).array(), (self.hi - self.lo).array());
        let part = |i: usize| if size[i] > 0.0 { (p[i] / size[i]).clamp(0.0, 1.0) } else { 0.5 };
        v(part(0), part(1), part(2))
    }
    /// How far along the ray it enters this box when the box is `by` larger on every side.
    pub(crate) fn entry(self, from: V3, dir: V3, by: f32) -> Option<f32> {
        let (mut near, mut far) = (0.0f32, f32::MAX);
        let (lo, hi) = ((self.lo - from).array(), (self.hi - from).array());
        for (axis, d) in dir.array().into_iter().enumerate() {
            let (lo, hi) = (lo[axis] - by, hi[axis] + by);
            if d.abs() < 1e-6 {
                if lo > 0.0 || hi < 0.0 {
                    return None;
                }
                continue;
            }
            let (a, b) = (lo / d, hi / d);
            near = near.max(a.min(b));
            far = far.min(a.max(b));
        }
        (near <= far).then_some(near)
    }
}
