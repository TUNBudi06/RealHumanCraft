//! Chance that is the same for everyone: a pure function of a seed and a place.

#[derive(Clone, Copy)]
pub(crate) struct Noise(pub(crate) u32);

impl Noise {
    /// Another, unrelated one.
    pub(crate) fn fork(self, what: u32) -> Noise {
        Noise(mix(self.0 ^ mix(what.wrapping_add(0x9e37_79b9))))
    }

    /// From 0 to 1.
    pub(crate) fn at(self, x: i32, z: i32) -> f32 {
        mix(self.0 ^ mix(x as u32 ^ mix(z as u32 ^ 0x5bd1_e995))) as f32 / u32::MAX as f32
    }

    /// From 0 to 1, without jumps between neighbours.
    pub(crate) fn smooth(self, x: f32, z: f32) -> f32 {
        let (i, j) = (x.floor(), z.floor());
        let ease = |t: f32| t * t * (3.0 - 2.0 * t);
        let (s, t) = (ease(x - i), ease(z - j));
        let of = |a: i32, b: i32| self.at(i as i32 + a, j as i32 + b);
        let mix = |a: f32, b: f32, t: f32| a + (b - a) * t;
        mix(mix(of(0, 0), of(1, 0), s), mix(of(0, 1), of(1, 1), s), t)
    }

    pub(crate) fn between(self, n: i32, range: (f32, f32)) -> f32 {
        range.0 + (range.1 - range.0) * self.at(n, -7)
    }
}

fn mix(mut h: u32) -> u32 {
    h ^= h >> 16;
    h = h.wrapping_mul(0x7feb_352d);
    h ^= h >> 15;
    h = h.wrapping_mul(0x846c_a68b);
    h ^ (h >> 16)
}

/// Between what a clean cut and what a tear does.
pub(crate) fn range(of: [(f32, f32); 2], rough: f32) -> (f32, f32) {
    let [a, b] = of;
    (a.0 + (b.0 - a.0) * rough, a.1 + (b.1 - a.1) * rough)
}
