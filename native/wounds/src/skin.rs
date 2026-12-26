//! Paints wounds onto a picture that lies over a player's skin, laid out as Minecraft skins are.

use rhc_core::math::{v, V3};

/// Pixels along each side; skins have half as many, so a wound can be finer than the skin.
pub const SIZE: usize = 128;
const FINE: i32 = 2;
const HEADER: usize = 2;
const PART: usize = 4;
const AREA: usize = 6;
const MARK: usize = 10;

/// Where each part starts on the skin, its width, height and depth, and the way to its outer layer.
/// Head, body, left arm, right arm, left leg, right leg.
const PARTS: [([i32; 2], [i32; 3], [i32; 2]); 6] = [
    ([0, 0], [8, 8, 8], [32, 0]),
    ([16, 16], [8, 12, 4], [0, 16]),
    ([32, 48], [4, 12, 4], [16, 0]),
    ([40, 16], [4, 12, 4], [0, 16]),
    ([16, 48], [4, 12, 4], [-16, 0]),
    ([0, 16], [4, 12, 4], [0, 16]),
];

type Color = [f32; 3];
const FRESH: Color = [150.0, 8.0, 8.0];
const DEEP: Color = [45.0, 0.0, 2.0];
const SHUT: Color = [105.0, 22.0, 20.0];
const SCAB: Color = [70.0, 34.0, 22.0];
const SCAR: Color = [232.0, 190.0, 180.0];
const BURN_SCAR: Color = [196.0, 128.0, 116.0];
const SWOLLEN: Color = [205.0, 62.0, 52.0];
const PUS: Color = [212.0, 200.0, 96.0];
const ROTTEN: Color = [52.0, 62.0, 38.0];
const VEIN: Color = [46.0, 20.0, 52.0];
const DEAD: Color = [26.0, 24.0, 28.0];

/// The four sides of one part as a strip that closes on itself: x runs from the back of the right
/// side over the front and the left side to the back, y down from the top. In fine pixels.
struct Strip<'a> {
    pixels: &'a mut [u32],
    at: [i32; 2],
    outer: [i32; 2],
    width: i32,
    height: i32,
    depth: i32,
}

impl Strip<'_> {
    fn around(&self) -> i32 {
        2 * (self.width + self.depth)
    }

    fn blend(&mut self, x: i32, y: i32, color: Color, alpha: f32) {
        if y < 0 || y >= self.height || alpha <= 0.0 {
            return;
        }
        let x = x.rem_euclid(self.around());
        for layer in [[0, 0], self.outer] {
            let px = (self.at[0] + layer[0]) * FINE + x;
            let py = (self.at[1] + layer[1]) * FINE + self.depth + y;
            let Some(pixel) = self.pixels.get_mut((py * SIZE as i32 + px) as usize) else { continue };
            // Minecraft's order in memory: red, green, blue, alpha.
            let old = pixel.to_le_bytes().map(f32::from);
            let under = old[3] / 255.0;
            let a = alpha.min(1.0);
            let all = a + under * (1.0 - a);
            let mix = |i: usize| ((color[i] * a + old[i] * under * (1.0 - a)) / all).round() as u8;
            *pixel = u32::from_le_bytes([mix(0), mix(1), mix(2), (all * 255.0).round() as u8]);
        }
    }

    /// A patch with ragged edges.
    fn blob(&mut self, c: [f32; 2], radius: f32, color: Color, alpha: f32, seed: u32) {
        let r = radius.ceil() as i32 + 1;
        for dy in -r..=r {
            for dx in -r..=r {
                let (x, y) = (c[0].floor() as i32 + dx, c[1].floor() as i32 + dy);
                let far = ((x as f32 + 0.5 - c[0]).powi(2) + (y as f32 + 0.5 - c[1]).powi(2)).sqrt();
                let edge = radius * (0.7 + 0.6 * noise(x, y, seed));
                if far <= edge {
                    self.blend(x, y, color, alpha * (0.75 + 0.25 * noise(x, y, seed ^ 77)));
                }
            }
        }
    }

    /// Where a point on the surface is on the strip.
    fn place(&self, p: V3) -> [f32; 2] {
        let (w, d) = (self.width as f32, self.depth as f32);
        let sides = [(p.x, 0), ((1.0 - p.z) * d / w, 1), (1.0 - p.x, 2), (p.z * d / w, 3)];
        let side = sides.into_iter().min_by(|a, b| a.0.total_cmp(&b.0)).map_or(1, |s| s.1);
        let x = match side {
            0 => p.z * d,
            1 => d + p.x * w,
            2 => d + w + (1.0 - p.z) * d,
            _ => 2.0 * d + w + (1.0 - p.x) * w,
        };
        [x, (1.0 - p.y) * self.height as f32]
    }

    /// Which way blood runs on the strip at x, for a pull given in the part's own space.
    fn downhill(&self, x: f32, pull: V3) -> [f32; 2] {
        let x = x.rem_euclid(self.around() as f32);
        let (w, d) = (self.width as f32, self.depth as f32);
        let side = if x < d {
            pull.z
        } else if x < d + w {
            pull.x
        } else if x < 2.0 * d + w {
            -pull.z
        } else {
            -pull.x
        };
        [side, -pull.y]
    }
}

/// From 0 to 1, the same for the same pixel and seed.
fn noise(x: i32, y: i32, seed: u32) -> f32 {
    let mut h = seed ^ (x as u32).wrapping_mul(0x9e37_79b1) ^ (y as u32).wrapping_mul(0x85eb_ca77);
    h = (h ^ (h >> 15)).wrapping_mul(0x2c1b_3c6d);
    h = (h ^ (h >> 12)).wrapping_mul(0x297a_2d39);
    ((h ^ (h >> 15)) >> 8) as f32 / (1 << 24) as f32
}

/// One part's strip, and the pull of the earth on it.
fn strip<'a>(pixels: &'a mut [u32], head: &[f32], parts: &[f32], part: f32) -> (Strip<'a>, V3) {
    let i = (part as usize).min(PARTS.len() - 1);
    let (at, [w, h, d], outer) = PARTS[i];
    let w = if head[0] > 0.0 && (i == 2 || i == 3) { 3 } else { w };
    (Strip { pixels, at, outer, width: w * FINE, height: h * FINE, depth: d * FINE }, V3::from(&parts[i * PART..]))
}

/// Input: 1 for thin arms, blood on the hands; per part the pull of the earth in the part's own
/// space (x left, y up, z front) and 1 if it is there; the number of areas; per area: part, top and
/// bottom as shares of its height from below, infection, rot, withered flesh; then per mark: part,
/// place on it (xyz from 0 to 1), kind (0 bruise, 1 cut, 2 hole, 3 burn, 4 bite), size, what is
/// left of the wound (0 is a scar), bleeding, infection, seed.
/// Output: SIZE x SIZE pixels.
pub fn paint(input: &[f32], pixels: &mut [u32]) -> Option<usize> {
    let (head, rest) = input.split_at_checked(HEADER)?;
    let (parts, rest) = rest.split_at_checked(PARTS.len() * PART)?;
    let (count, rest) = rest.split_first()?;
    let (areas, marks) = rest.split_at_checked((*count as usize).checked_mul(AREA)?)?;
    if marks.len() % MARK != 0 || !input.iter().all(|f| f.is_finite()) {
        return None;
    }
    let pixels = pixels.get_mut(..SIZE * SIZE)?;
    pixels.fill(0);

    for a in areas.chunks_exact(AREA) {
        let (mut s, _) = strip(pixels, head, parts, a[0]);
        let h = s.height as f32;
        let (top, bottom) = (((1.0 - a[1]) * h).round() as i32, ((1.0 - a[2]) * h).round() as i32);
        for y in top..bottom {
            for x in 0..s.around() {
                // Coarse patches with fine grain, growing together as it gets worse.
                let patch = 0.6 * noise(x / 4, y / 4, 11) + 0.25 * noise(x / 2, y / 2, 12) + 0.15 * noise(x, y, 13);
                if a[4] > 0.05 && patch < a[4] * 1.1 {
                    s.blend(x, y, ROTTEN, 0.35 + 0.5 * a[4]);
                }
                if a[4] > 0.05 && a[4] < 0.95 && (patch - a[4] * 1.1).abs() < 0.04 {
                    s.blend(x, y, VEIN, 0.7);
                }
                if a[5] > 0.02 && patch < a[5] * 1.1 {
                    s.blend(x, y, DEAD, 0.55 + 0.4 * a[5]);
                }
            }
        }
    }

    for m in marks.chunks_exact(MARK) {
        let (mut s, pull) = strip(pixels, head, parts, m[0]);
        let at = s.place(v(m[1], m[2], m[3]));
        let (size, left, bleeds, germs, seed) = (m[5].clamp(0.0, 1.0), m[6].clamp(0.0, 1.0), m[7], m[8], m[9] as u32);
        let open = left > 0.0 && m[4] >= 1.0;
        if open && germs > 0.15 {
            s.blob(at, 2.5 + 4.0 * size * germs, SWOLLEN, 0.25 + 0.4 * germs, seed ^ 5);
        }
        let color = if left <= 0.0 {
            SCAR
        } else if bleeds > 0.05 {
            FRESH
        } else if left > 0.5 {
            SHUT
        } else {
            SCAB
        };
        let alpha = if left <= 0.0 { 0.25 + 0.4 * size } else { 0.9 };
        let turn = noise(1, 2, seed) * std::f32::consts::PI;
        match m[4] as i32 {
            0 => {
                // Blue at first, then green and yellow.
                let color = if left > 0.6 {
                    [70.0, 38.0, 92.0]
                } else if left > 0.3 {
                    [84.0, 88.0, 60.0]
                } else {
                    [168.0, 150.0, 70.0]
                };
                s.blob(at, 2.0 + 4.0 * size, color, 0.2 + 0.35 * left, seed);
            }
            1 => {
                let half = 2.0 + 6.0 * size;
                let steps = (half * 4.0) as i32;
                for i in -steps..=steps {
                    let t = i as f32 / steps as f32;
                    let bend = (t * 3.0).sin() * 0.8;
                    let (x, y) = (at[0] + turn.cos() * t * half - turn.sin() * bend, at[1] + turn.sin() * t * half + turn.cos() * bend);
                    s.blend(x.floor() as i32, y.floor() as i32, color, alpha);
                    // Wide in the middle, and dark inside while it is open.
                    if open && t.abs() < 0.6 {
                        s.blend((x - turn.sin()).floor() as i32, (y + turn.cos()).floor() as i32, color, alpha * 0.8);
                        if left > 0.5 && t.abs() < 0.4 {
                            s.blend(x.floor() as i32, y.floor() as i32, DEEP, 0.7);
                        }
                    }
                }
            }
            2 => {
                s.blob(at, 1.2 + 1.6 * size, color, alpha, seed);
                if left > 0.5 {
                    s.blob(at, 0.7 + 0.9 * size, DEEP, 1.0, seed);
                }
            }
            3 => {
                let r = 2.5 + 5.0 * size;
                if open {
                    s.blob(at, r, [168.0, 52.0, 40.0], 0.35 + 0.4 * left, seed);
                    s.blob(at, r * 0.6, if left > 0.5 { [58.0, 26.0, 22.0] } else { SCAB }, 0.75 * left + 0.1, seed ^ 3);
                } else {
                    s.blob(at, r, BURN_SCAR, 0.3 + 0.35 * size, seed);
                }
            }
            _ => {
                // Two rows of teeth.
                let r = 2.6 + 1.2 * size;
                for i in 0..12 {
                    let angle = i as f32 / 12.0 * std::f32::consts::TAU + turn;
                    if i % 6 == 5 {
                        continue;
                    }
                    let (x, y) = ((at[0] + angle.cos() * r).floor() as i32, (at[1] + angle.sin() * r * 0.8).floor() as i32);
                    s.blend(x, y, color, alpha);
                    if open && left > 0.5 && i % 2 == 0 {
                        s.blend(x, y, DEEP, 0.6);
                    }
                }
                if open {
                    s.blob(at, r * 0.8, color, 0.35, seed);
                }
            }
        }
        if open && germs > 0.4 {
            s.blob(at, 1.0 + size, PUS, 0.8 * germs, seed ^ 9);
        }
        if open && bleeds > 0.05 {
            for run in 0..1 + (bleeds * 3.0) as u32 {
                let mut p = [at[0] + 3.0 * (noise(run as i32, 3, seed) - 0.5) * size, at[1]];
                let long = (4.0 + 22.0 * bleeds) * (0.5 + noise(run as i32, 4, seed));
                for step in 0..long as i32 {
                    let down = s.downhill(p[0], pull);
                    let wobble = noise(step / 3, run as i32, seed) - 0.5;
                    p = [p[0] + down[0] + 0.5 * wobble * down[1].abs(), p[1] + down[1] + 0.5 * wobble * down[0].abs()];
                    s.blend(p[0].floor() as i32, p[1].floor() as i32, FRESH, 0.85 - 0.4 * step as f32 / long);
                }
            }
        }
    }

    if head[1] > 0.0 {
        for part in [2.0, 3.0] {
            let (mut s, _) = strip(pixels, head, parts, part);
            for y in s.height * 7 / 12..s.height {
                for x in 0..s.around() {
                    let down = (y - s.height * 7 / 12) as f32 / (s.height * 5 / 12) as f32;
                    if noise(x / 2, y / 2, 21) * 0.7 + noise(x, y, 22) * 0.3 < head[1] * (0.25 + 0.6 * down) {
                        s.blend(x, y, FRESH, 0.75);
                    }
                }
            }
        }
    }
    Some(SIZE * SIZE)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn picture(hands: f32, pull: [f32; 3], areas: &[[f32; AREA]], marks: &[[f32; MARK]]) -> Vec<u32> {
        let mut input = vec![0.0, hands];
        for _ in 0..PARTS.len() {
            input.extend(pull);
            input.push(1.0);
        }
        input.push(areas.len() as f32);
        input.extend(areas.iter().flatten());
        input.extend(marks.iter().flatten());
        let mut out = vec![7; SIZE * SIZE];
        assert_eq!(paint(&input, &mut out), Some(SIZE * SIZE));
        out
    }
    /// Painted pixels in a rectangle of the skin, in skin pixels.
    fn painted(p: &[u32], x: usize, y: usize, w: usize, h: usize) -> usize {
        (y * 2..(y + h) * 2).flat_map(|py| (x * 2..(x + w) * 2).map(move |px| py * SIZE + px)).filter(|&i| p[i] >> 24 > 0).count()
    }
    const DOWN: [f32; 3] = [0.0, -1.0, 0.0];

    #[test]
    fn a_wound_lands_on_the_right_side_of_the_right_part() {
        // A hole in the front of the chest, and nothing else.
        let p = picture(0.0, DOWN, &[], &[[1.0, 0.5, 0.7, 1.0, 2.0, 0.5, 1.0, 0.0, 0.0, 3.0]]);
        let (front, all) = (painted(&p, 20, 20, 8, 12), painted(&p, 0, 0, 64, 64));
        assert!(front > 4 && front + painted(&p, 20, 36, 8, 12) == all, "{front} of {all}");
        // The outer side of the left arm.
        let p = picture(0.0, DOWN, &[], &[[2.0, 1.0, 0.5, 0.5, 1.0, 0.1, 1.0, 0.0, 0.0, 3.0]]);
        assert!(painted(&p, 40, 52, 4, 12) > 0 && painted(&p, 36, 52, 4, 12) == 0);
    }

    #[test]
    fn blood_runs_down_and_scars_stay() {
        let mark = |left, bleeds| [1.0, 0.5, 0.7, 1.0, 2.0, 0.5, left, bleeds, 0.0, 3.0];
        let (dry, wet) = (picture(0.0, DOWN, &[], &[mark(1.0, 0.0)]), picture(0.0, DOWN, &[], &[mark(1.0, 1.0)]));
        assert!(painted(&wet, 20, 25, 8, 7) > painted(&dry, 20, 25, 8, 7) + 10);
        // On the back, blood runs around the side instead.
        let flat = picture(
            0.0,
            [0.0, 0.0, -1.0],
            &[],
            &[[1.0, 0.95, 0.7, 1.0, 2.0, 0.5, 1.0, 1.0, 0.0, 3.0], [1.0, 1.0, 0.7, 0.5, 2.0, 0.5, 1.0, 1.0, 0.0, 3.0]],
        );
        assert!(painted(&flat, 28, 20, 4, 5) > 10 && painted(&flat, 20, 27, 8, 5) == 0);
        let scar = picture(0.0, DOWN, &[], &[mark(0.0, 0.0)]);
        assert!(painted(&scar, 20, 20, 8, 12) > 0);
    }

    #[test]
    fn rot_grows_in_its_own_area_and_bad_input_is_refused() {
        let rot = |r| painted(&picture(0.0, DOWN, &[[4.0, 1.0, 0.5, 0.0, r, 0.0]], &[]), 16, 52, 16, 6);
        assert!(rot(0.2) > 0 && rot(0.9) > 2 * rot(0.2));
        let p = picture(1.0, DOWN, &[[4.0, 1.0, 0.5, 0.0, 1.0, 0.0]], &[]);
        assert!(painted(&p, 16, 59, 16, 5) == 0 && painted(&p, 32, 60, 16, 4) > 20, "blood on the hands, no rot below the knee");
        assert_eq!(paint(&[0.0; 5], &mut [0; SIZE * SIZE]), None);
        assert_eq!(paint(&[0.0; 27], &mut [0; 9]), None);
    }

    #[test]
    #[ignore = "writes a picture to look at"]
    fn print_picture() {
        let marks: Vec<[f32; MARK]> = (0..5)
            .flat_map(|k| {
                (0..4).map(move |s| {
                    [
                        [1.0, 2.0, 3.0, 4.0, 5.0][k],
                        0.5,
                        0.85 - 0.22 * s as f32,
                        1.0,
                        k as f32,
                        0.6,
                        [1.0, 0.8, 0.3, 0.0][s],
                        [0.6, 0.0, 0.0, 0.0][s],
                        0.0,
                        (k * 7 + s) as f32,
                    ]
                })
            })
            .collect();
        let p = picture(0.0, DOWN, &[[0.0, 1.0, 0.0, 0.0, 0.5, 0.0]], &marks);
        let bytes: Vec<u8> = p.iter().flat_map(|c| c.to_le_bytes()).collect();
        std::fs::write(std::env::temp_dir().join("rhc-skin.rgba"), bytes).unwrap();
    }
}
