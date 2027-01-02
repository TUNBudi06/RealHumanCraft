// GPU version of the painting in skin.rs: change both together. One invocation paints one pixel of one picture.

struct Picture {
    // Where its table of places starts, and its strokes for each part.
    places: u32,
    strokes: array<u32, 7>,
}
struct Stroke {
    kind: u32, seed: u32,
    x: f32, y: f32,
    size: f32, alpha: f32,
    color: u32, pad: u32,
}

@group(0) @binding(0) var<storage, read> pictures: array<Picture>;
@group(0) @binding(1) var<storage, read> strokes: array<Stroke>;
@group(0) @binding(2) var<storage, read> places: array<u32>;
@group(0) @binding(3) var<storage, read_write> pixels: array<u32>;

const PIXELS = 16384u;
const NOWHERE = 0xffffffffu;
const POINT = 0u;
const BLOB = 1u;
const AREA = 2u;
const WRAP = 4u;
const STAIN = 5u;
const BONES = 6u;
const VEINS = 7u;
const BONE = vec3f(216.0, 208.0, 184.0);
const HOLLOW = vec3f(26.0, 21.0, 19.0);
const CLOTH = vec3f(226.0, 219.0, 203.0);
const FOLD = vec3f(178.0, 168.0, 148.0);
const SOAKED = vec3f(116.0, 16.0, 14.0);
const DRIED = vec3f(88.0, 14.0, 10.0);
const FRESH = vec3f(150.0, 8.0, 8.0);
const ROTTEN = vec3f(52.0, 62.0, 38.0);
const VEIN = vec3f(46.0, 20.0, 52.0);
const DEAD = vec3f(26.0, 24.0, 28.0);

// Red, green, blue and alpha from 0 to 255, in whole numbers as on the CPU.
var<private> own: vec4f;

fn noise(x: i32, y: i32, seed: u32) -> f32 {
    var h = seed ^ (bitcast<u32>(x) * 0x9e3779b1u) ^ (bitcast<u32>(y) * 0x85ebca77u);
    h = (h ^ (h >> 15u)) * 0x2c1b3c6du;
    h = (h ^ (h >> 12u)) * 0x297a2d39u;
    return f32((h ^ (h >> 15u)) >> 8u) / 16777216.0;
}

fn blend(color: vec3f, alpha: f32) {
    if (alpha <= 0.0) { return; }
    let under = own.w / 255.0;
    let a = min(alpha, 1.0);
    let all = a + under * (1.0 - a);
    own = floor(vec4f((color * a + own.xyz * under * (1.0 - a)) / all, all * 255.0) + 0.5);
}

fn stroke(s: Stroke, x: i32, y: i32, around: i32, height: i32) {
    let color = vec3f(vec3u(s.color & 255u, (s.color >> 8u) & 255u, (s.color >> 16u) & 255u));
    if (s.kind == POINT) {
        if (x == i32(s.x) && y == i32(s.y)) { blend(color, s.alpha); }
    } else if (s.kind == BLOB) {
        let r = i32(ceil(s.size)) + 1;
        let first = i32(floor(s.x)) - r;
        // The turn of the strip on which this column is closest behind the first one.
        let ahead = ((x - first) % around + around) % around;
        if (ahead > 2 * r || abs(y - i32(floor(s.y))) > r) { return; }
        let u = first + ahead;
        let away = vec2f(f32(u) + 0.5 - s.x, f32(y) + 0.5 - s.y);
        if (sqrt(dot(away, away)) <= s.size * (0.7 + 0.6 * noise(u, y, s.seed))) {
            blend(color, s.alpha * (0.75 + 0.25 * noise(u, y, s.seed ^ 77u)));
        }
    } else if (s.kind == AREA) {
        if (y < i32(s.x) || y >= i32(s.y)) { return; }
        let patch_ = 0.6 * noise(x / 4, y / 4, 11u) + 0.25 * noise(x / 2, y / 2, 12u) + 0.15 * noise(x, y, 13u);
        if (s.size > 0.05 && patch_ < s.size * 1.1) { blend(ROTTEN, 0.35 + 0.5 * s.size); }
        if (s.size > 0.05 && s.size < 0.95 && abs(patch_ - s.size * 1.1) < 0.04) { blend(VEIN, 0.7); }
        if (s.alpha > 0.02 && patch_ < s.alpha * 1.1) { blend(DEAD, 0.55 + 0.4 * s.alpha); }
    } else if (s.kind == WRAP) {
        if (y < i32(s.x) || y >= i32(s.y)) { return; }
        let fold = (y * around + x * 5) / around % 5;
        let grain = 0.88 + 0.12 * noise(x, y, 31u) - 0.25 * (1.0 - s.alpha) * noise(x / 3, y / 3, 32u);
        blend(floor(select(CLOTH, FOLD, fold == 0) * grain), 1.0);
        let patch_ = 0.6 * noise(x / 4, y / 4, 33u) + 0.25 * noise(x / 2, y / 2, 34u) + 0.15 * noise(x, y, 35u);
        if (patch_ < s.size) { blend(SOAKED, 0.75); }
    } else if (s.kind == STAIN) {
        if (y < i32(s.x) || y >= i32(s.y)) { return; }
        let patch_ = 0.55 * noise(x / 5, y / 6, 41u) + 0.3 * noise(x / 2, y / 3, 42u) + 0.15 * noise(x, y, 43u);
        if (patch_ < s.size * 0.8) { blend(DRIED, 0.4 + 0.35 * noise(x, y, 44u)); }
    } else if (s.kind == VEINS) {
        // As vein() in skin.rs.
        let a = 0.6 * noise(x / 4, y / 5, 71u) + 0.4 * noise(x / 2, y / 2, 72u);
        let b = 0.6 * noise(x / 5, y / 3, 73u) + 0.4 * noise(x / 2, y / 2, 74u);
        let line = min(abs(a - 0.5), abs(b - 0.5));
        let wide = select(0.035, 0.05, s.seed <= 1u);
        let reach = 0.6 * noise(x / 6, y / 6, 75u) + 0.4 * noise(x / 3, y / 3, 76u);
        if (line < wide && reach < s.size * 1.2) { blend(VEIN, 0.35 + 0.5 * s.size); }
    } else if (s.kind == BONES) {
        // As skeleton() in skin.rs.
        let depth = select(8, 16, s.seed == 0u);
        let width = around / 2 - depth;
        let patch_ = 0.6 * noise(x / 3, y / 3, 61u) + 0.25 * noise(x / 2, y / 2, 62u) + 0.15 * noise(x, y, 63u);
        if (patch_ > s.size * 1.15) {
            if (patch_ < s.size * 1.15 + 0.06) { blend(HOLLOW, 0.6); }
            return;
        }
        let front = x - depth;
        let on_front = front >= 0 && front < width;
        let back = x - 2 * depth - width;
        let on_back = back >= 0 && back < width;
        var gap = false;
        if (s.seed == 0u) {
            gap = on_front && ((front >= 2 && front < 6 && y >= 6 && y < 10) || (front >= 10 && front < 14 && y >= 6 && y < 10) || (front >= 7 && front < 9 && y >= 10 && y < 12) || y == 14 || (y == 13 && front % 2 == 0));
        } else if (s.seed == 1u) {
            let ribs = y >= 4 && y < 17 && y % 3 == 0 && !(on_front && front >= 7 && front < 9);
            let belly = y >= 17 && y < 20 && (on_front || on_back) && !(on_back && back >= 7 && back < 9);
            let spine = on_back && y >= 4 && y < 20 && (back == 6 || back == 9);
            gap = ribs || belly || spine;
        } else {
            let side = ((x % (width + depth)) + (width + depth)) % (width + depth);
            let middle = max(width, depth) / 2;
            gap = y == 12 || (y > 12 && (side == middle || side == middle - 1));
        }
        let grain = 0.9 + 0.1 * noise(x, y, 64u) - 0.12 * noise(x / 4, y / 4, 65u);
        if (gap) { blend(HOLLOW, 0.95); } else { blend(floor(BONE * grain), 1.0); }
    } else {
        let from_ = height * 7 / 12;
        if (y < from_) { return; }
        let down = f32(y - from_) / f32(height * 5 / 12);
        if (noise(x / 2, y / 2, 21u) * 0.7 + noise(x, y, 22u) * 0.3 < s.size * (0.25 + 0.6 * down)) { blend(FRESH, 0.75); }
    }
}

@compute @workgroup_size(64)
fn main(@builtin(global_invocation_id) id: vec3u) {
    let picture = id.x / PIXELS;
    let table = pictures[picture].places;
    let place = places[table + id.x % PIXELS];
    own = vec4f(0.0);
    if (place != NOWHERE) {
        let part = place & 255u;
        let x = i32((place >> 8u) & 255u);
        let y = i32((place >> 16u) & 255u);
        // Head, body, arms and legs as in PARTS, in fine pixels.
        var around = 64;
        if (part == 1u) { around = 48; } else if (part > 1u) { around = 32; }
        if (table != 0u && (part == 2u || part == 3u)) { around = 28; }
        let height = select(24, 16, part == 0u);
        for (var i = pictures[picture].strokes[part]; i < pictures[picture].strokes[part + 1u]; i++) {
            stroke(strokes[i], x, y, around, height);
        }
    }
    let c = vec4u(own);
    pixels[id.x] = c.x | (c.y << 8u) | (c.z << 16u) | (c.w << 24u);
}
