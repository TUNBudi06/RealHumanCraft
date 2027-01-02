//! Paints wounds onto a picture that lies over a player's skin, laid out as Minecraft skins are.

use rhc_core::math::{v, V3};

/// Pixels along each side; skins have half as many, so a wound can be finer than the skin.
pub const SIZE: usize = 128;
const FINE: i32 = 2;
const HEADER: usize = 10;
const PART: usize = 4;
const AREA: usize = 11;
const MARK: usize = 11;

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
const CLOTH: Color = [226.0, 219.0, 203.0];
const FOLD: Color = [178.0, 168.0, 148.0];
const SOAKED: Color = [116.0, 16.0, 14.0];
const DRIED: Color = [88.0, 14.0, 10.0];
const THREAD: Color = [30.0, 26.0, 26.0];
const STRAP: Color = [28.0, 28.0, 32.0];
const WOOD: Color = [176.0, 132.0, 78.0];
const IODINE: Color = [168.0, 90.0, 14.0];
const PALE: Color = [222.0, 214.0, 208.0];
const BLUE: Color = [86.0, 92.0, 168.0];
const TEETH: Color = [232.0, 226.0, 212.0];
const WATER: Color = [190.0, 222.0, 244.0];
const BONE: Color = [216.0, 208.0, 184.0];
const HOLLOW: Color = [26.0, 21.0, 19.0];

/// Colours of a bruise from fresh to nearly gone, and what is left of it when each begins.
const BRUISE: [(f32, Color); 5] = [
    (0.9, [150.0, 48.0, 60.0]),
    (0.62, [66.0, 36.0, 96.0]),
    (0.4, [46.0, 60.0, 82.0]),
    (0.2, [86.0, 104.0, 58.0]),
    (0.0, [176.0, 154.0, 74.0]),
];
/// Burns of this size blister, and char.
const BLISTERS: f32 = 0.22;
const CHARS: f32 = 0.55;

pub(crate) const POINT: u32 = 0;
pub(crate) const BLOB: u32 = 1;
pub(crate) const AREA_KIND: u32 = 2;
pub(crate) const HANDS: u32 = 3;
pub(crate) const WRAP: u32 = 4;
pub(crate) const STAIN: u32 = 5;
/// The whole part down to the bone; `size` how far, `seed` the part.
pub(crate) const BONES: u32 = 6;
/// Dark veins of the zombie infection spreading under the skin; `size` how far it has got.
pub(crate) const VEINS: u32 = 7;
/// In the seed of a mark: the way out of a shot, which is torn.
const TORN: u32 = 1 << 20;
/// In the seed of a mark: the clothes over it are torn.
const BARES: u32 = 1 << 21;
/// In the seed of a mark: the cut was stitched.
const SEWN: u32 = 1 << 23;

/// One stroke of the brush; the shader reads the same.
#[repr(C)]
#[derive(Clone, Copy, Default, Debug)]
pub(crate) struct Stroke {
    pub(crate) kind: u32,
    pub(crate) seed: u32,
    /// Place of points and blobs; first and last row of an area.
    pub(crate) x: f32,
    pub(crate) y: f32,
    /// Radius of a blob, how rotten an area is, how bloody the hands are, how soaked a bandage is, how
    /// stained the clothes are.
    pub(crate) size: f32,
    /// How dead an area is, how good a bandage still is, otherwise how strongly it covers.
    pub(crate) alpha: f32,
    /// Red, green and blue, from the lowest byte up.
    pub(crate) color: u32,
    pub(crate) pad: u32,
}

/// Everything to paint on one player, part by part in the order of the strokes.
#[derive(Clone, Default)]
pub struct Plan {
    pub(crate) slim: bool,
    pub(crate) parts: [Vec<Stroke>; 6],
}

/// The four sides of one part as a strip that closes on itself: x runs from the back of the right
/// side over the front and the left side to the back, y down from the top. In fine pixels.
struct Strip<'a> {
    strokes: &'a mut Vec<Stroke>,
    width: i32,
    height: i32,
    depth: i32,
}

/// Width, height and depth of a part in fine pixels.
pub(crate) fn measures(part: usize, slim: bool) -> [i32; 3] {
    let [w, h, d] = PARTS[part].1;
    [if slim && (part == 2 || part == 3) { 3 } else { w } * FINE, h * FINE, d * FINE]
}

fn packed(color: Color) -> u32 {
    color[0] as u32 | (color[1] as u32) << 8 | (color[2] as u32) << 16
}

impl Strip<'_> {
    fn around(&self) -> i32 {
        2 * (self.width + self.depth)
    }

    fn blend(&mut self, x: i32, y: i32, color: Color, alpha: f32) {
        if y < 0 || y >= self.height || alpha <= 0.0 {
            return;
        }
        let x = x.rem_euclid(self.around()) as f32;
        self.strokes.push(Stroke { kind: POINT, x, y: y as f32, alpha: alpha.min(1.0), color: packed(color), ..Stroke::default() });
    }

    /// A patch with ragged edges.
    fn blob(&mut self, c: [f32; 2], radius: f32, color: Color, alpha: f32, seed: u32) {
        self.strokes.push(Stroke { kind: BLOB, seed, x: c[0], y: c[1], size: radius, alpha, color: packed(color), pad: 0 });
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

/// Input: 1 for thin arms, blood on the hands, the colour of the skin (red, green, blue), pale, blue, face, how far a dead body has rotted, how far the zombie infection has got; per part the pull of the earth in the part's own
/// space (x left, y up, z front) and 1 if it is there; the number of areas; per area: part, top and
/// bottom as shares of its height from below, infection, rot, withered flesh, bandage, bleeding, stains on the clothes, tourniquet, splint (2 a plaster cast, 3 a cracked one);
/// then per mark: part,
/// place on it (xyz from 0 to 1), kind (0 bruise, 1 cut, 2 hole, 3 burn, 4 bite), size, what is
/// left of the wound (0 is a scar), bleeding, infection, seed, antiseptic on it (below 0: burn salve).
pub fn plan(input: &[f32]) -> Option<Plan> {
    let (head, rest) = input.split_at_checked(HEADER)?;
    let (parts, rest) = rest.split_at_checked(PARTS.len() * PART)?;
    let (count, rest) = rest.split_first()?;
    let (areas, marks) = rest.split_at_checked((*count as usize).checked_mul(AREA)?)?;
    if marks.len() % MARK != 0 || !input.iter().all(|f| f.is_finite()) {
        return None;
    }
    let mut plan = Plan { slim: head[0] > 0.0, ..Plan::default() };

    for a in areas.chunks_exact(AREA) {
        let part = (a[0] as usize).min(PARTS.len() - 1);
        let h = measures(part, plan.slim)[1] as f32;
        let (top, bottom) = (((1.0 - a[1]) * h).round(), ((1.0 - a[2]) * h).round());
        plan.parts[part].push(Stroke { kind: AREA_KIND, x: top, y: bottom, size: a[4], alpha: a[5], ..Stroke::default() });
        if a[8] > 0.02 {
            plan.parts[part].push(Stroke { kind: STAIN, x: top, y: bottom, size: a[8].min(1.0), ..Stroke::default() });
        }
    }

    for m in marks.chunks_exact(MARK) {
        let part = (m[0] as usize).min(PARTS.len() - 1);
        let ([width, height, depth], pull) = (measures(part, plan.slim), V3::from(&parts[part * PART..]));
        let mut s = Strip { strokes: &mut plan.parts[part], width, height, depth };
        let at = s.place(v(m[1], m[2], m[3]));
        let (size, left, bleeds, germs, seed) = (m[5].clamp(0.0, 1.0), m[6].clamp(0.0, 1.0), m[7], m[8], m[9] as u32);
        let open = left > 0.0 && m[4] >= 1.0;
        let iodine = m[10].clamp(0.0, 1.0);
        if seed & BARES != 0 {
            // A hole in the clothes with dark, frayed edges, and skin in it.
            let wide = 2.5 + 4.0 * size;
            s.blob(at, wide + 1.2, THREAD, 0.8, seed ^ 12);
            s.blob(at, wide, [head[2], head[3], head[4]], 1.0, seed ^ 12);
        }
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
        if open && iodine > 0.02 {
            s.blob(at, 3.0 + 4.0 * size, IODINE, 0.25 + 0.35 * iodine, seed ^ 21);
        }
        let salve = (-m[10]).clamp(0.0, 1.0);
        match m[4] as i32 {
            0 => {
                // It fades from the edge, so the middle is one colour behind.
                let color = |left: f32| BRUISE.iter().find(|b| left >= b.0).map_or(BRUISE[4].1, |b| b.1);
                s.blob(at, 2.0 + 4.0 * size, color(left), 0.22 + 0.33 * left, seed);
                s.blob(at, 1.0 + 2.2 * size, color((left + 0.15).min(1.0)), 0.15 + 0.3 * left, seed ^ 6);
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
                    if open && seed & SEWN == 0 && t.abs() < 0.6 {
                        s.blend((x - turn.sin()).floor() as i32, (y + turn.cos()).floor() as i32, color, alpha * 0.8);
                        if left > 0.5 && t.abs() < 0.4 {
                            s.blend(x.floor() as i32, y.floor() as i32, DEEP, 0.7);
                        }
                    }
                }
                // Threads across a stitched one.
                if open && seed & SEWN != 0 {
                    for n in 0..1 + half as i32 {
                        let along = -half + 2.0 * half * (n as f32 + 0.5) / (1 + half as i32) as f32;
                        for over in -2..=2 {
                            let (x, y) = (
                                at[0] + turn.cos() * along - turn.sin() * over as f32,
                                at[1] + turn.sin() * along + turn.cos() * over as f32,
                            );
                            s.blend(x.floor() as i32, y.floor() as i32, THREAD, 0.95);
                        }
                    }
                }
            }
            2 => {
                s.blob(at, 1.2 + 1.6 * size, color, alpha, seed);
                if open && seed & TORN != 0 {
                    // Skin torn open like a star, with flesh between the flaps.
                    for flap in 0..5 {
                        let angle = turn + (flap as f32 + 0.6 * noise(flap, 8, seed)) / 5.0 * std::f32::consts::TAU;
                        for step in 1..3 + (3.0 * size) as i32 {
                            let far = 1.0 + 1.2 * size + step as f32;
                            let (x, y) = ((at[0] + angle.cos() * far).floor() as i32, (at[1] + angle.sin() * far).floor() as i32);
                            s.blend(x, y, if left > 0.5 && step < 3 { DEEP } else { color }, alpha * (1.0 - 0.15 * step as f32));
                        }
                    }
                }
                if left > 0.5 {
                    s.blob(at, 0.7 + 0.9 * size, DEEP, 1.0, seed);
                }
            }
            3 => {
                let r = 2.5 + 5.0 * size;
                if open {
                    // First degree is only red.
                    s.blob(at, r, [184.0, 58.0, 46.0], (0.2 + 0.5 * size.min(0.6)) * (0.4 + 0.6 * left), seed);
                    if size >= BLISTERS && left > 0.4 {
                        for i in 0..3 + (6.0 * size) as i32 {
                            let (a, far) = (std::f32::consts::TAU * noise(i, 1, seed), r * 0.85 * noise(i, 2, seed).sqrt());
                            let c = [at[0] + a.cos() * far, at[1] + a.sin() * far];
                            s.blob(c, 1.1, [150.0, 40.0, 34.0], 0.7, seed ^ i as u32);
                            s.blend(c[0].floor() as i32, c[1].floor() as i32, [234.0, 188.0, 150.0], 0.85);
                        }
                    }
                    if size >= CHARS {
                        s.blob(at, r * 0.75, [216.0, 190.0, 160.0], 0.55 * left, seed ^ 4);
                        s.blob(at, r * 0.62, if left > 0.5 { [38.0, 24.0, 22.0] } else { SCAB }, 0.8 * left + 0.1, seed ^ 3);
                    } else if left <= 0.5 {
                        s.blob(at, r * 0.5, SCAB, 0.5 * left + 0.1, seed ^ 3);
                    }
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
        // A faint pale gloss of salve.
        if open && salve > 0.02 {
            s.blob(at, 3.0 + 5.0 * size, PALE, 0.15 + 0.25 * salve, seed ^ 22);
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

    // Over the wounds and the blood on them.
    for a in areas.chunks_exact(AREA).filter(|a| a[6] > 0.02) {
        let part = (a[0] as usize).min(PARTS.len() - 1);
        let h = measures(part, plan.slim)[1] as f32;
        let (mut top, mut bottom) = (((1.0 - a[1]) * h).round(), ((1.0 - a[2]) * h).round());
        if part == 0 && bottom - top > 10.0 {
            // Around the forehead, not over the eyes.
            (top, bottom) = (top + 1.0, top + 7.0);
        }
        // A worn one slips, and so does one that is not finished.
        let covers = (1.5 * a[6]).min(1.0);
        let middle = (top + bottom) / 2.0;
        let half = ((bottom - top) / 2.0 - 1.0).max(1.0) * covers;
        plan.parts[part].push(Stroke {
            kind: WRAP,
            x: (middle - half).round(),
            y: (middle + half).round(),
            size: (a[7] * 0.45 + 0.25 * (1.0 - a[6])).clamp(0.0, 0.85) * f32::from(a[7] > 0.02),
            alpha: a[6].min(1.0),
            ..Stroke::default()
        });
    }
    for a in areas.chunks_exact(AREA).filter(|a| a[9] > 0.0 || a[10] > 0.0) {
        let part = (a[0] as usize).min(PARTS.len() - 1);
        let [width, height, depth] = measures(part, plan.slim);
        let (top, bottom) = (((1.0 - a[1]) * height as f32).round() as i32, ((1.0 - a[2]) * height as f32).round() as i32);
        let mut s = Strip { strokes: &mut plan.parts[part], width, height, depth };
        let around = s.around();
        if a[10] >= 2.0 {
            // A white shell over all of it, with a jagged dark line once it is cracked.
            for y in top..bottom {
                for x in 0..around {
                    s.blend(x, y, PALE, 1.0);
                }
            }
            if a[10] >= 3.0 {
                for x in 0..around {
                    s.blend(x, (top + bottom) / 2 + [0, 1, 2, 1][(x % 4) as usize] - 1, THREAD, 0.9);
                }
            }
        } else if a[10] > 0.0 {
            // A slat down each side and three turns of cloth over them.
            for y in top..bottom {
                for x in 0..around {
                    let side = x < depth - 1 && x > 0 || x > depth + width && x < 2 * depth + width - 1;
                    if side {
                        s.blend(x, y, WOOD, 1.0);
                    }
                    if [1, (bottom - top) / 2, bottom - top - 3].iter().any(|r| y - top >= *r && y - top < r + 2) {
                        s.blend(x, y, CLOTH, 1.0);
                    }
                }
            }
        }
        if a[9] > 0.0 {
            // As high on the part as the one with depth: a little under its top.
            let from = top + (bottom - top) / 5;
            for x in 0..around {
                for y in from..from + 3 {
                    s.blend(x, y, STRAP, 1.0);
                }
            }
            // The rod across the front.
            for x in depth..depth + width {
                s.blend(x, from + 1, PALE, 1.0);
            }
        }
    }
    if head[1] > 0.0 {
        for part in [2, 3] {
            plan.parts[part].push(Stroke { kind: HANDS, size: head[1], ..Stroke::default() });
        }
    }
    looks(&mut plan, head[5].clamp(0.0, 1.0), head[6].clamp(0.0, 1.0), head[7] as u32, [head[2], head[3], head[4]]);
    decay(&mut plan, head[8].clamp(0.0, 1.0));
    let zombie = head[9].clamp(0.0, 1.0);
    if zombie > 0.0 {
        for part in 0..PARTS.len() {
            plan.parts[part].push(Stroke { kind: VEINS, seed: part as u32, size: zombie, ..Stroke::default() });
        }
    }
    Some(plan)
}

/// A dead body that rots: patches of rot spread over all of it from a third of the way, and from
/// three fifths the flesh falls away until only the skeleton is left.
fn decay(plan: &mut Plan, rot: f32) {
    let rotten = ((rot - 0.3) / 0.4).clamp(0.0, 1.0);
    let bare = ((rot - 0.6) / 0.35).clamp(0.0, 1.0);
    for part in 0..PARTS.len() {
        let height = measures(part, plan.slim)[1] as f32;
        if rotten > 0.05 {
            plan.parts[part].push(Stroke { kind: AREA_KIND, x: 0.0, y: height, size: rotten, ..Stroke::default() });
        }
        if bare > 0.0 {
            plan.parts[part].push(Stroke { kind: BONES, seed: part as u32, size: bare, ..Stroke::default() });
        }
    }
}

/// How a bare part looks at a pixel of its strip: bone, a hollow between bones, or nothing there
/// yet. `part` as in PARTS, `width` and `depth` of the part.
pub(crate) fn skeleton(part: u32, x: i32, y: i32, width: i32, depth: i32, bare: f32) -> Option<(Color, f32)> {
    let patch = 0.6 * noise(x / 3, y / 3, 61) + 0.25 * noise(x / 2, y / 2, 62) + 0.15 * noise(x, y, 63);
    // The flesh goes in patches, the edges of what is left are dark.
    if patch > bare * 1.15 {
        return if patch < bare * 1.15 + 0.06 { Some((HOLLOW, 0.6)) } else { None };
    }
    let front = x - depth;
    let on_front = (0..width).contains(&front);
    let back = x - 2 * depth - width;
    let gap = match part {
        // Sockets for the eyes, the hole of the nose, teeth and the gap under the jaw.
        0 => on_front && ((2..6).contains(&front) && (6..10).contains(&y) || (10..14).contains(&front) && (6..10).contains(&y) || (7..9).contains(&front) && (10..12).contains(&y) || y == 14 || y == 13 && front % 2 == 0),
        // Ribs with the breastbone between them, the open belly, the spine behind.
        1 => {
            let ribs = (4..17).contains(&y) && y % 3 == 0 && !(on_front && (7..9).contains(&front));
            let belly = (17..20).contains(&y) && (on_front || (0..width).contains(&back)) && !((0..width).contains(&back) && (7..9).contains(&back));
            let spine = (0..width).contains(&back) && (4..20).contains(&y) && (back == 6 || back == 9);
            ribs || belly || spine
        }
        // Two bones below the elbow and the knee, one above, and the joint between.
        _ => {
            let side = x.rem_euclid(width + depth);
            let middle = width.max(depth) / 2;
            y == 12 || y > 12 && (side == middle || side == middle - 1)
        }
    };
    let grain = 0.9 + 0.1 * noise(x, y, 64) - 0.12 * noise(x / 4, y / 4, 65);
    Some(if gap { (HOLLOW, 0.95) } else { (BONE.map(|c| c * grain), 1.0) })
}

/// Whether a pixel of a strip lies on a vein of the infection, and how dark: thin lines that wind and branch, more of
/// them the further it has got, thicker on the trunk and the neck.
pub(crate) fn vein(part: u32, x: i32, y: i32, got: f32) -> f32 {
    // Two winding fields; a vein runs where one of them crosses its middle.
    let a = 0.6 * noise(x / 4, y / 5, 71) + 0.4 * noise(x / 2, y / 2, 72);
    let b = 0.6 * noise(x / 5, y / 3, 73) + 0.4 * noise(x / 2, y / 2, 74);
    let line = (a - 0.5).abs().min((b - 0.5).abs());
    let wide = if part <= 1 { 0.05 } else { 0.035 };
    // Where it has reached: spreading out in patches as it goes on.
    let reach = 0.6 * noise(x / 6, y / 6, 75) + 0.4 * noise(x / 3, y / 3, 76);
    if line < wide && reach < got * 1.2 {
        0.35 + 0.5 * got
    } else {
        0.0
    }
}

/// What the whole body shows: pale from lost blood, blue from lack of air, and the face. `face`: 1 pain, 2 eyes
/// shut, 3 pain with tears and cold sweat.
fn looks(plan: &mut Plan, pale: f32, blue: f32, face: u32, skin: Color) {
    let slim = plan.slim;
    let strip = |part: usize, strokes| {
        let [width, height, depth] = measures(part, slim);
        Strip { strokes, width, height, depth }
    };
    let [head, _, left, right, ..] = &mut plan.parts;
    // Fingers and the backs of the hands lose their colour first.
    for (part, strokes) in [(2, left), (3, right)] {
        let mut s = strip(part, strokes);
        for y in s.height - 4..s.height {
            for x in 0..s.around() {
                s.blend(x, y, PALE, 0.5 * pale);
                s.blend(x, y, BLUE, blue * if y >= s.height - 2 { 0.75 } else { 0.35 });
            }
        }
    }
    let mut s = strip(0, head);
    // The face is the second side of the strip.
    let front = s.depth;
    for y in 0..s.height {
        for x in front..front + s.width {
            s.blend(x, y, PALE, 0.55 * pale);
        }
    }
    for x in front + 5..front + 11 {
        for y in 12..14 {
            s.blend(x, y, PALE, 0.8 * pale);
            s.blend(x, y, BLUE, 0.85 * blue);
        }
    }
    if face == 2 {
        // Lids over both eyes, with the line where they meet.
        for x in [2, 3, 4, 5, 10, 11, 12, 13] {
            s.blend(front + x, 8, skin, 1.0);
            s.blend(front + x, 9, [skin[0] * 0.55, skin[1] * 0.55, skin[2] * 0.55], 1.0);
        }
    }
    if face == 1 || face == 3 {
        // Teeth clenched, brows drawn together.
        for x in front + 5..front + 11 {
            s.blend(x, 12, TEETH, 0.95);
            s.blend(x, 13, THREAD, 0.8);
        }
        for (x, y) in [(2, 5), (3, 5), (4, 6), (5, 7), (10, 7), (11, 6), (12, 5), (13, 5)] {
            s.blend(front + x, y, THREAD, 0.55);
        }
    }
    if face == 3 {
        for (x, long) in [(3, 6), (12, 4)] {
            for y in 10..10 + long {
                s.blend(front + x, y, WATER, 0.8);
            }
        }
        for (x, y) in [(1, 2), (6, 1), (9, 3), (14, 2), (12, 4), (2, 11)] {
            s.blend(front + x, y, WATER, 0.9);
        }
    }
}

/// The picture while it is painted here instead of on a graphics card; skin.wgsl does the same.
struct Canvas<'a> {
    pixels: &'a mut [u32],
    at: [i32; 2],
    outer: [i32; 2],
    around: i32,
    height: i32,
    depth: i32,
}

impl Canvas<'_> {
    fn blend(&mut self, x: i32, y: i32, color: u32, alpha: f32) {
        if y < 0 || y >= self.height || alpha <= 0.0 {
            return;
        }
        let x = x.rem_euclid(self.around);
        for layer in [[0, 0], self.outer] {
            let px = (self.at[0] + layer[0]) * FINE + x;
            let py = (self.at[1] + layer[1]) * FINE + self.depth + y;
            let Some(pixel) = self.pixels.get_mut((py * SIZE as i32 + px) as usize) else { continue };
            // Minecraft's order in memory: red, green, blue, alpha.
            let (old, color) = (pixel.to_le_bytes().map(f32::from), color.to_le_bytes().map(f32::from));
            let under = old[3] / 255.0;
            let a = alpha.min(1.0);
            let all = a + under * (1.0 - a);
            let mix = |i: usize| ((color[i] * a + old[i] * under * (1.0 - a)) / all).round() as u8;
            *pixel = u32::from_le_bytes([mix(0), mix(1), mix(2), (all * 255.0).round() as u8]);
        }
    }

    fn stroke(&mut self, s: &Stroke) {
        match s.kind {
            POINT => self.blend(s.x as i32, s.y as i32, s.color, s.alpha),
            BLOB => {
                let r = s.size.ceil() as i32 + 1;
                for dy in -r..=r {
                    for dx in -r..=r {
                        let (x, y) = (s.x.floor() as i32 + dx, s.y.floor() as i32 + dy);
                        let far = ((x as f32 + 0.5 - s.x).powi(2) + (y as f32 + 0.5 - s.y).powi(2)).sqrt();
                        let edge = s.size * (0.7 + 0.6 * noise(x, y, s.seed));
                        if far <= edge {
                            self.blend(x, y, s.color, s.alpha * (0.75 + 0.25 * noise(x, y, s.seed ^ 77)));
                        }
                    }
                }
            }
            AREA_KIND => {
                let (rot, dead) = (s.size, s.alpha);
                for y in s.x as i32..s.y as i32 {
                    for x in 0..self.around {
                        // Coarse patches with fine grain, growing together as it gets worse.
                        let patch = 0.6 * noise(x / 4, y / 4, 11) + 0.25 * noise(x / 2, y / 2, 12) + 0.15 * noise(x, y, 13);
                        if rot > 0.05 && patch < rot * 1.1 {
                            self.blend(x, y, packed(ROTTEN), 0.35 + 0.5 * rot);
                        }
                        if rot > 0.05 && rot < 0.95 && (patch - rot * 1.1).abs() < 0.04 {
                            self.blend(x, y, packed(VEIN), 0.7);
                        }
                        if dead > 0.02 && patch < dead * 1.1 {
                            self.blend(x, y, packed(DEAD), 0.55 + 0.4 * dead);
                        }
                    }
                }
            }
            WRAP => {
                for y in s.x as i32..s.y as i32 {
                    for x in 0..self.around {
                        // Turns that lie over each other at a slant, getting grey with time.
                        let fold = (y * self.around + x * 5) / self.around % 5;
                        let grain = 0.88 + 0.12 * noise(x, y, 31) - 0.25 * (1.0 - s.alpha) * noise(x / 3, y / 3, 32);
                        let color = if fold == 0 { FOLD } else { CLOTH };
                        self.blend(x, y, packed(color.map(|c| c * grain)), 1.0);
                        let patch = 0.6 * noise(x / 4, y / 4, 33) + 0.25 * noise(x / 2, y / 2, 34) + 0.15 * noise(x, y, 35);
                        if patch < s.size {
                            self.blend(x, y, packed(SOAKED), 0.75);
                        }
                    }
                }
            }
            STAIN => {
                for y in s.x as i32..s.y as i32 {
                    for x in 0..self.around {
                        let patch = 0.55 * noise(x / 5, y / 6, 41) + 0.3 * noise(x / 2, y / 3, 42) + 0.15 * noise(x, y, 43);
                        if patch < s.size * 0.8 {
                            self.blend(x, y, packed(DRIED), 0.4 + 0.35 * noise(x, y, 44));
                        }
                    }
                }
            }
            VEINS => {
                for y in 0..self.height {
                    for x in 0..self.around {
                        let a = vein(s.seed, x, y, s.size);
                        if a > 0.0 {
                            self.blend(x, y, packed(VEIN), a);
                        }
                    }
                }
            }
            BONES => {
                let width = self.around / 2 - self.depth;
                for y in 0..self.height {
                    for x in 0..self.around {
                        if let Some((color, alpha)) = skeleton(s.seed, x, y, width, self.depth, s.size) {
                            self.blend(x, y, packed(color.map(f32::floor)), alpha);
                        }
                    }
                }
            }
            _ => {
                for y in self.height * 7 / 12..self.height {
                    for x in 0..self.around {
                        let down = (y - self.height * 7 / 12) as f32 / (self.height * 5 / 12) as f32;
                        if noise(x / 2, y / 2, 21) * 0.7 + noise(x, y, 22) * 0.3 < s.size * (0.25 + 0.6 * down) {
                            self.blend(x, y, packed(FRESH), 0.75);
                        }
                    }
                }
            }
        }
    }
}

/// Where each part starts in the picture, and the way to its outer layer.
fn canvas<'a>(pixels: &'a mut [u32], part: usize, slim: bool) -> Canvas<'a> {
    let (at, _, outer) = PARTS[part];
    let [width, height, depth] = measures(part, slim);
    Canvas { pixels, at, outer, around: 2 * (width + depth), height, depth }
}

/// Paints everything on the CPU: SIZE x SIZE pixels.
pub fn paint(plan: &Plan) -> Vec<u32> {
    let mut pixels = vec![0; SIZE * SIZE];
    for (part, strokes) in plan.parts.iter().enumerate() {
        let mut canvas = canvas(&mut pixels, part, plan.slim);
        strokes.iter().for_each(|s| canvas.stroke(s));
    }
    pixels
}

/// For each pixel of the picture its part, column and row on that part's strip, a byte each; `NOWHERE` for the rest.
pub(crate) fn places(slim: bool) -> Vec<u32> {
    let mut places = vec![NOWHERE; SIZE * SIZE];
    for part in 0..PARTS.len() {
        let c = canvas(&mut places, part, slim);
        for layer in [[0, 0], c.outer] {
            for y in 0..c.height {
                for x in 0..c.around {
                    let (px, py) = ((c.at[0] + layer[0]) * FINE + x, (c.at[1] + layer[1]) * FINE + c.depth + y);
                    c.pixels[(py * SIZE as i32 + px) as usize] = part as u32 | (x as u32) << 8 | (y as u32) << 16;
                }
            }
        }
    }
    places
}

pub(crate) const NOWHERE: u32 = u32::MAX;

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn a_pale_or_blue_or_pained_face_shows() {
        let of = |pale, blue, face| {
            let mut input = vec![0.0, 0.0, 200.0, 150.0, 120.0, pale, blue, face, 0.0, 0.0];
            (0..6).for_each(|_| input.extend([0.0, -1.0, 0.0, 1.0]));
            input.push(0.0);
            paint(&plan(&input).unwrap())
        };
        let well = of(0.0, 0.0, 0.0);
        assert!(well.iter().all(|p| *p == 0));
        for other in [of(1.0, 0.0, 0.0), of(0.0, 1.0, 0.0), of(0.0, 0.0, 1.0), of(0.0, 0.0, 2.0), of(0.0, 0.0, 3.0)] {
            assert_ne!(other, well);
        }
    }

    #[test]
    fn a_dead_body_rots_down_to_a_skeleton() {
        let of = |rot| {
            let mut input = vec![0.0, 0.0, 200.0, 150.0, 120.0, 0.0, 0.0, 0.0, rot, 0.0];
            (0..6).for_each(|_| input.extend([0.0, -1.0, 0.0, 1.0]));
            input.push(0.0);
            paint(&plan(&input).unwrap())
        };
        let bone = |p: &[u32]| p.iter().filter(|c| c.to_le_bytes()[0] > 180 && c.to_le_bytes()[2] > 150).count();
        let (fresh, green, half, bare) = (of(0.0), of(0.5), of(0.78), of(1.0));
        assert!(fresh.iter().all(|p| *p == 0));
        assert!(green.iter().filter(|p| **p != 0).count() > 1000 && bone(&green) == 0, "no rot before the bones");
        assert!(bone(&half) > 200 && bone(&half) < bone(&bare), "the flesh falls away little by little");
        // The face of a skull: dark sockets where the eyes were, bone around them.
        let at = |p: &[u32], x: i32, y: i32| p[((PARTS[0].0[1] * FINE + 16 + y) * SIZE as i32 + PARTS[0].0[0] * FINE + x) as usize].to_le_bytes();
        let (socket, cheek) = (at(&bare, 16 + 3, 7), at(&bare, 16 + 1, 11));
        assert!(socket[0] < 60 && cheek[0] > 170, "socket {socket:?} cheek {cheek:?}");
    }

    #[test]
    fn the_infection_shows_as_veins_that_spread() {
        let of = |got| {
            let mut input = vec![0.0, 0.0, 200.0, 150.0, 120.0, 0.0, 0.0, 0.0, 0.0, got];
            (0..6).for_each(|_| input.extend([0.0, -1.0, 0.0, 1.0]));
            input.push(0.0);
            paint(&plan(&input).unwrap()).iter().filter(|p| **p != 0).count()
        };
        let (none, early, late) = (of(0.0), of(0.2), of(0.9));
        assert!(none == 0 && early > 0 && late > early * 2, "{none} {early} {late}");
        // Veins, not a stain: most of the skin stays as it was.
        assert!(late < SIZE * SIZE / 6, "{late}");
    }

    fn picture(hands: f32, pull: [f32; 3], areas: &[[f32; AREA]], marks: &[[f32; MARK]]) -> Vec<u32> {
        let mut input = vec![0.0, hands, 200.0, 150.0, 120.0, 0.0, 0.0, 0.0, 0.0, 0.0];
        for _ in 0..PARTS.len() {
            input.extend(pull);
            input.push(1.0);
        }
        input.push(areas.len() as f32);
        input.extend(areas.iter().flatten());
        input.extend(marks.iter().flatten());
        paint(&plan(&input).unwrap())
    }
    /// Painted pixels in a rectangle of the skin, in skin pixels.
    fn painted(p: &[u32], x: usize, y: usize, w: usize, h: usize) -> usize {
        (y * 2..(y + h) * 2).flat_map(|py| (x * 2..(x + w) * 2).map(move |px| py * SIZE + px)).filter(|&i| p[i] >> 24 > 0).count()
    }
    const DOWN: [f32; 3] = [0.0, -1.0, 0.0];

    #[test]
    fn a_wound_lands_on_the_right_side_of_the_right_part() {
        // A hole in the front of the chest, and nothing else.
        let p = picture(0.0, DOWN, &[], &[[1.0, 0.5, 0.7, 1.0, 2.0, 0.5, 1.0, 0.0, 0.0, 3.0, 0.0]]);
        let (front, all) = (painted(&p, 20, 20, 8, 12), painted(&p, 0, 0, 64, 64));
        assert!(front > 4 && front + painted(&p, 20, 36, 8, 12) == all, "{front} of {all}");
        // The outer side of the left arm.
        let p = picture(0.0, DOWN, &[], &[[2.0, 1.0, 0.5, 0.5, 1.0, 0.1, 1.0, 0.0, 0.0, 3.0, 0.0]]);
        assert!(painted(&p, 40, 52, 4, 12) > 0 && painted(&p, 36, 52, 4, 12) == 0);
    }

    #[test]
    fn blood_runs_down_and_scars_stay() {
        let mark = |left, bleeds| [1.0, 0.5, 0.7, 1.0, 2.0, 0.5, left, bleeds, 0.0, 3.0, 0.0];
        let (dry, wet) = (picture(0.0, DOWN, &[], &[mark(1.0, 0.0)]), picture(0.0, DOWN, &[], &[mark(1.0, 1.0)]));
        assert!(painted(&wet, 20, 25, 8, 7) > painted(&dry, 20, 25, 8, 7) + 10);
        // On the back, blood runs around the side instead.
        let flat = picture(
            0.0,
            [0.0, 0.0, -1.0],
            &[],
            &[[1.0, 0.95, 0.7, 1.0, 2.0, 0.5, 1.0, 1.0, 0.0, 3.0, 0.0], [1.0, 1.0, 0.7, 0.5, 2.0, 0.5, 1.0, 1.0, 0.0, 3.0, 0.0]],
        );
        assert!(painted(&flat, 28, 20, 4, 5) > 10 && painted(&flat, 20, 27, 8, 5) == 0);
        let scar = picture(0.0, DOWN, &[], &[mark(0.0, 0.0)]);
        assert!(painted(&scar, 20, 20, 8, 12) > 0);
    }

    #[test]
    fn rot_grows_in_its_own_area_and_bad_input_is_refused() {
        let rot = |r| painted(&picture(0.0, DOWN, &[[4.0, 1.0, 0.5, 0.0, r, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0]], &[]), 16, 52, 16, 6);
        assert!(rot(0.2) > 0 && rot(0.9) > 2 * rot(0.2));
        let p = picture(1.0, DOWN, &[[4.0, 1.0, 0.5, 0.0, 1.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0]], &[]);
        assert!(painted(&p, 16, 59, 16, 5) == 0 && painted(&p, 32, 60, 16, 4) > 20, "blood on the hands, no rot below the knee");
        assert!(plan(&[0.0; 8]).is_none());
        assert!(plan(&[f32::NAN; 30]).is_none());
    }

    #[test]
    fn a_bandage_covers_the_wound_and_blood_comes_through() {
        let cut = [2.0, 0.5, 0.25, 1.0, 1.0, 0.6, 1.0, 0.0, 0.0, 3.0, 0.0];
        let red = |p: &[u32]| p.iter().filter(|c| **c >> 24 > 0 && (**c & 255) > 2 * (**c >> 8 & 255)).count();
        let arm = |bandage, bleeds| picture(0.0, DOWN, &[[2.0, 0.5, 0.0, 0.0, 0.0, 0.0, bandage, bleeds, 0.0, 0.0, 0.0]], &[cut]);
        assert!(red(&arm(0.0, 0.0)) > 8 && red(&arm(1.0, 0.0)) == 0, "covered");
        assert!(red(&arm(1.0, 0.5)) > 30, "soaked");
        assert!(painted(&arm(0.3, 0.0), 32, 48, 16, 16) < painted(&arm(1.0, 0.0), 32, 48, 16, 16), "a worn one slips");
    }

    #[test]
    fn a_tourniquet_a_splint_stitches_and_antiseptic_are_painted() {
        let band = |tourniquet, splint| {
            painted(&picture(0.0, DOWN, &[[4.0, 1.0, 0.5, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, tourniquet, splint]], &[]), 16, 48, 16, 16)
        };
        assert!(band(0.0, 0.0) == 0 && band(1.0, 0.0) > 20 && band(0.0, 1.0) > band(1.0, 0.0));
        assert!(band(0.0, 2.0) > band(0.0, 1.0), "a cast covers more than slats");
        let cut = |seed: u32, iodine| picture(0.0, DOWN, &[], &[[1.0, 0.5, 0.7, 1.0, 1.0, 0.5, 0.2, 0.0, 0.0, seed as f32, iodine]]);
        let dark = |p: &[u32]| p.iter().filter(|c| **c >> 24 > 200 && (**c & 255) < 45).count();
        assert!(dark(&cut(3 | SEWN, 0.0)) > dark(&cut(3, 0.0)) + 8, "threads");
        assert!(painted(&cut(3, 1.0), 20, 20, 8, 12) > painted(&cut(3, 0.0), 20, 20, 8, 12) + 8, "stain");
    }

    #[test]
    fn clothes_are_stained_and_torn_over_the_wound() {
        let stain = |much| painted(&picture(0.0, DOWN, &[[1.0, 1.0, 0.5, 0.0, 0.0, 0.0, 0.0, 0.0, much, 0.0, 0.0]], &[]), 16, 20, 24, 6);
        assert!(stain(0.0) == 0 && stain(0.3) > 20 && stain(1.0) > 2 * stain(0.3), "{} {}", stain(0.3), stain(1.0));
        let skin = |seed: u32| {
            let p = picture(0.0, DOWN, &[], &[[1.0, 0.5, 0.7, 1.0, 1.0, 0.5, 0.0, 0.0, 0.0, seed as f32, 0.0]]);
            p.iter().filter(|c| **c >> 24 > 100 && **c & 255 > 185).count()
        };
        assert!(skin(3 | BARES) > skin(3) + 20, "{} {}", skin(3 | BARES), skin(3));
    }

    #[test]
    fn a_torn_way_out_and_a_deep_burn_are_larger() {
        let one = |kind, size, seed: u32| {
            painted(&picture(0.0, DOWN, &[], &[[1.0, 0.5, 0.7, 1.0, kind, size, 1.0, 0.0, 0.0, seed as f32, 0.0]]), 16, 16, 24, 16)
        };
        assert!(one(2.0, 0.8, 3 | TORN) > one(2.0, 0.8, 3) + 8);
        assert!(one(3.0, 0.8, 3) > one(3.0, 0.15, 3));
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
                        0.0,
                    ]
                })
            })
            .collect();
        let p = picture(
            0.0,
            DOWN,
            &[
                [0.0, 1.0, 0.0, 0.0, 0.5, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0],
                [2.0, 0.5, 0.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 0.0],
                [3.0, 0.5, 0.0, 0.0, 0.0, 0.0, 0.5, 0.4, 0.0, 0.0, 0.0],
                [4.0, 1.0, 0.5, 0.0, 0.0, 0.0, 0.2, 0.0, 0.0, 0.0, 0.0],
            ],
            &marks,
        );
        let bytes: Vec<u8> = p.iter().flat_map(|c| c.to_le_bytes()).collect();
        std::fs::write(std::env::temp_dir().join("rhc-skin.rgba"), bytes).unwrap();
    }
}
