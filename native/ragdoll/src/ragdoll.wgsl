// GPU version of ragdoll.rs. One invocation simulates one ragdoll for one tick.

struct Head {
    body: u32, bodies: u32,
    box: u32, boxes: u32,
    link: u32, links: u32,
    substeps: u32, water: f32,
}
struct Body {
    half: vec3f, inv_mass: f32,
    on_parent: vec3f, parent: i32,
    on_self: vec3f, radius: f32,
    rest: vec4f,
    lo: vec3f, pad0: f32,
    hi: vec3f, pad1: f32,
}
struct State {
    pos: vec3f, pad0: f32,
    rot: vec4f,
    vel: vec3f, pad1: f32,
    spin: vec3f, pad2: f32,
}
// Where a body was at the start of a step, and what it hit since.
struct Before { pos: vec3f, pad0: f32, rot: vec4f, vel: vec3f, pad1: f32, contact: vec4f }
struct Aabb { lo: vec3f, rough: f32, hi: vec3f, pad1: f32 }
struct Link { a: u32, b: u32, rest: f32, compliance: f32 }

@group(0) @binding(0) var<storage, read> heads: array<Head>;
@group(0) @binding(1) var<storage, read> bodies: array<Body>;
@group(0) @binding(2) var<storage, read> all_boxes: array<Aabb>;
@group(0) @binding(3) var<storage, read> all_links: array<Link>;
@group(0) @binding(4) var<storage, read_write> s: array<State>;
// Private arrays would be reserved for every thread the card could run at once, which is hundreds of megabytes.
@group(0) @binding(5) var<storage, read_write> prev: array<Before>;

const MAX_BODIES = 48u;
const TICK = 0.05;
const GRAVITY = 18.0;
const EDGE = 4.0;
const BOUNCE = 0.15;
const MAX_SPEED = 60.0;
const MAX_SPIN = 25.0;

// Where the bodies of this ragdoll start; indices of bodies count from the start of all of them.
var<private> base: u32;

fn conj(q: vec4f) -> vec4f { return vec4f(-q.xyz, q.w); }
fn mul(a: vec4f, b: vec4f) -> vec4f {
    return vec4f(b.xyz * a.w + a.xyz * b.w + cross(a.xyz, b.xyz), a.w * b.w - dot(a.xyz, b.xyz));
}
fn turn(q: vec4f, p: vec3f) -> vec3f {
    let t = cross(q.xyz, p) * 2.0;
    return p + t * q.w + cross(q.xyz, t);
}
fn nudge(q: vec4f, r: vec3f) -> vec4f { return normalize(q + mul(vec4f(r * 0.5, 0.0), q)); }
fn rotation_vector(q0: vec4f) -> vec3f {
    let q = select(q0, -q0, q0.w < 0.0);
    let l = length(q.xyz);
    if (l < 1e-6) { return q.xyz * 2.0; }
    return q.xyz * (2.0 * atan2(l, q.w) / l);
}
fn shorten(a: vec3f, longest: f32) -> vec3f {
    let l = length(a);
    if (l > longest) { return a * (longest / l); }
    return a;
}

fn inv_inertia(i: u32, r: vec3f) -> vec3f {
    let half = max(bodies[i].half, vec3f(0.1));
    let sq = half * half;
    let k = 3.0 * bodies[i].inv_mass;
    let inv = k / vec3f(sq.y + sq.z, sq.x + sq.z, sq.x + sq.y);
    return turn(s[i].rot, turn(conj(s[i].rot), r) * inv);
}
fn shove(i: u32, r: vec3f, p: vec3f) {
    s[i].pos += p * bodies[i].inv_mass;
    s[i].rot = nudge(s[i].rot, inv_inertia(i, cross(r, p)));
}
fn give(i: u32, r: vec3f, n: vec3f) -> f32 {
    let arm = cross(r, n);
    return bodies[i].inv_mass + dot(arm, inv_inertia(i, arm));
}

fn joint(i: u32) {
    let p = base + u32(bodies[i].parent);
    let rp = turn(s[p].rot, bodies[i].on_parent);
    let ri = turn(s[i].rot, bodies[i].on_self);
    let gap = (s[p].pos + rp) - (s[i].pos + ri);
    let len = length(gap);
    if (len < 1e-6) { return; }
    let n = gap / len;
    let force = n * (len / (give(p, rp, n) + give(i, ri, n)));
    shove(i, ri, force);
    shove(p, rp, -force);
}

fn limit(i: u32, h: f32) {
    let p = base + u32(bodies[i].parent);
    let angles = rotation_vector(mul(mul(conj(s[p].rot), s[i].rot), conj(bodies[i].rest)));
    let fix = shorten(min(max(angles, bodies[i].lo), bodies[i].hi) - angles, 60.0 * h);
    let len = length(fix);
    if (len < 1e-6) { return; }
    let n = turn(s[p].rot, fix / len);
    let ip = inv_inertia(p, n);
    let ii = inv_inertia(i, n);
    let k = len / (dot(n, ip) + dot(n, ii));
    s[i].rot = nudge(s[i].rot, ii * k);
    s[p].rot = nudge(s[p].rot, -ip * k);
}

fn corner(half: vec3f, k: u32) -> vec3f {
    let sign = select(vec3f(-1.0), vec3f(1.0), (vec3u(k) & vec3u(1u, 2u, 4u)) != vec3u(0u));
    if (k < 8u) { return half * sign; }
    if (half.x >= half.y && half.x >= half.z) { return vec3f(0.0, half.y * sign.x, half.z * sign.y); }
    if (half.y >= half.z) { return vec3f(half.x * sign.x, 0.0, half.z * sign.y); }
    return vec3f(half.x * sign.x, half.y * sign.y, 0.0);
}

// xyz: the way out, w: how deep.
fn way_out(low: vec3f, high: vec3f, low_before: vec3f, high_before: vec3f) -> vec4f {
    var best = vec4f(0.0, 1.0, 0.0, high.y);
    var best_score = select(high.y * 0.5, high.y - 1000.0, high_before.y <= 0.0);
    var score = select(low.y + 1000.0, low.y - 1000.0, low_before.y <= 0.0);
    if (score < best_score) { best_score = score; best = vec4f(0.0, -1.0, 0.0, low.y); }
    score = select(high.x, high.x - 1000.0, high_before.x <= 0.0);
    if (score < best_score) { best_score = score; best = vec4f(1.0, 0.0, 0.0, high.x); }
    score = select(low.x, low.x - 1000.0, low_before.x <= 0.0);
    if (score < best_score) { best_score = score; best = vec4f(-1.0, 0.0, 0.0, low.x); }
    score = select(high.z, high.z - 1000.0, high_before.z <= 0.0);
    if (score < best_score) { best_score = score; best = vec4f(0.0, 0.0, 1.0, high.z); }
    score = select(low.z, low.z - 1000.0, low_before.z <= 0.0);
    if (score < best_score) { best_score = score; best = vec4f(0.0, 0.0, -1.0, low.z); }
    return best;
}

// Pushes a point of a box out, and holds it back while it slides. Returns the speed it came in with.
fn leave(i: u32, at: vec3f, exit: vec4f, rough: f32) -> f32 {
    let n = exit.xyz;
    let r = turn(s[i].rot, at);
    let before = prev[i].pos + turn(prev[i].rot, at);
    shove(i, r, n * (min(exit.w, 0.05) / give(i, r, n)));
    var slid = s[i].pos + turn(s[i].rot, at) - before;
    slid -= n * dot(slid, n);
    let far = length(slid);
    if (far > 1e-6) {
        let t = slid / -far;
        let r2 = turn(s[i].rot, at);
        shove(i, r2, t * (min(far, rough * exit.w) / give(i, r2, t)));
    }
    return max(-dot(prev[i].vel, n), 0.0);
}

fn collide(i: u32, first: u32, count: u32) -> vec4f {
    var hardest = vec4f(0.0, 0.0, 0.0, -1.0);
    let half = bodies[i].half;
    for (var j = first; j < first + count; j++) {
        let lo = all_boxes[j].lo;
        let hi = all_boxes[j].hi;
        let near = min(max(s[i].pos, lo), hi) - s[i].pos;
        if (dot(near, near) > bodies[i].radius * bodies[i].radius) { continue; }
        for (var k = 0u; k < 12u; k++) {
            let at = corner(half, k);
            let r = turn(s[i].rot, at);
            let p = s[i].pos + r;
            let inside = min(p - lo, hi - p);
            if (min(inside.x, min(inside.y, inside.z)) <= 0.0) { continue; }
            let before = prev[i].pos + turn(prev[i].rot, at);
            let exit = way_out(p - lo, hi - p, before - lo, hi - before);
            let into = leave(i, at, exit, all_boxes[j].rough);
            if (into > hardest.w) { hardest = vec4f(exit.xyz, into); }
        }
        // A thin rail or an edge between those points.
        let way = min(max(s[i].pos, lo), hi) - s[i].pos;
        let local = turn(conj(s[i].rot), way);
        let left = half - abs(local);
        if (min(left.x, min(left.y, left.z)) <= 0.0 || dot(way, way) < 1e-6) { continue; }
        let sign = select(vec3f(1.0), vec3f(-1.0), local >= vec3f(0.0));
        var exit = vec4f(0.0, 0.0, sign.z, left.z);
        if (left.x <= left.y && left.x <= left.z) { exit = vec4f(sign.x, 0.0, 0.0, left.x); }
        else if (left.y <= left.z) { exit = vec4f(0.0, sign.y, 0.0, left.y); }
        exit = vec4f(turn(s[i].rot, exit.xyz), exit.w);
        let into = leave(i, local, exit, all_boxes[j].rough * EDGE);
        if (into > hardest.w) { hardest = vec4f(exit.xyz, into); }
    }
    return hardest;
}

@compute @workgroup_size(16)
fn main(@builtin(global_invocation_id) id: vec3u) {
    let head = heads[id.x];
    let n = min(head.bodies, MAX_BODIES);
    if (n == 0u) { return; }
    base = head.body;
    let end = base + n;
    let h = TICK / f32(head.substeps);

    for (var step = 0u; step < head.substeps; step++) {
        for (var i = base; i < end; i++) {
            prev[i].pos = s[i].pos;
            prev[i].rot = s[i].rot;
            prev[i].vel = s[i].vel;
            let half = max(bodies[i].half.y, 0.05);
            let wet = clamp((head.water - s[i].pos.y + half) / (2.0 * half), 0.0, 1.0);
            s[i].vel.y -= GRAVITY * h * (1.0 - 1.05 * wet);
            s[i].vel *= 1.0 - 3.0 * wet * h;
            s[i].spin *= 1.0 - 3.0 * wet * h;
            s[i].pos += s[i].vel * h;
            s[i].rot = nudge(s[i].rot, s[i].spin * h);
        }
        for (var j = head.link; j < head.link + head.links; j++) {
            var l = all_links[j];
            l.a += base;
            l.b += base;
            let d = s[l.b].pos - s[l.a].pos;
            let len = max(length(d), 1e-6);
            let wa = bodies[l.a].inv_mass;
            let wb = bodies[l.b].inv_mass;
            let pull = d * ((len - l.rest) / (len * (wa + wb + l.compliance / (h * h))));
            s[l.a].pos += pull * wa;
            s[l.b].pos -= pull * wb;
        }
        for (var i = base; i < end; i++) {
            if (bodies[i].parent >= 0) {
                limit(i, h);
                joint(i);
            }
        }
        for (var i = base; i < end; i++) { prev[i].contact = collide(i, head.box, head.boxes); }
        for (var i = base; i < end; i++) {
            var vel = (s[i].pos - prev[i].pos) / h;
            let turned = mul(s[i].rot, conj(prev[i].rot));
            let spin = turned.xyz * (select(2.0, -2.0, turned.w < 0.0) / h);
            let hit = prev[i].contact;
            if (hit.w >= 0.0) {
                let away = dot(vel, hit.xyz);
                vel -= hit.xyz * max(away - max(hit.w * BOUNCE, 0.25), 0.0);
            }
            s[i].vel = shorten(vel * (1.0 - 0.2 * h), MAX_SPEED);
            s[i].spin = shorten(spin * (1.0 - 1.5 * h), MAX_SPIN);
        }
        for (var i = base; i < end; i++) {
            if (bodies[i].parent >= 0) {
                let p = base + u32(bodies[i].parent);
                let wp = bodies[p].inv_mass;
                let wi = bodies[i].inv_mass;
                let rel = (s[i].spin - s[p].spin) * (6.0 * h / (wp + wi));
                s[i].spin -= rel * wi;
                s[p].spin += rel * wp;
            }
        }
        for (var j = head.link; j < head.link + head.links; j++) {
            var l = all_links[j];
            l.a += base;
            l.b += base;
            let d = s[l.b].pos - s[l.a].pos;
            let len = length(d);
            let axis = select(vec3f(0.0, 1.0, 0.0), d / max(len, 1e-6), len > 1e-6);
            let pull = axis * (dot(s[l.b].vel - s[l.a].vel, axis) * h);
            s[l.a].vel += pull;
            s[l.b].vel -= pull;
        }
    }
}
