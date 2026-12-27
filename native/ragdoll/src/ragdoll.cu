// CUDA version of ragdoll.wgsl, line by line: change both together. After a change, build ragdoll.ptx again with
//   nvcc -ptx -arch=compute_75 -std=c++17 -o ragdoll.ptx ragdoll.cu
// One thread simulates one ragdoll for one tick. Arrays of its own would be reserved for every thread the card could
// run at once, which is hundreds of megabytes; so it works in the buffers.

using uint = unsigned int;

constexpr uint MAX_BODIES = 48;
constexpr float TICK = 0.05f, GRAVITY = 18.0f, EDGE = 4.0f, BOUNCE = 0.15f, MAX_SPEED = 60.0f, MAX_SPIN = 25.0f;

struct Head {
    uint body, bodies, box, boxes, link, links, substeps;
    float water;
};
struct Body {
    float3 half; float inv_mass;
    float3 on_parent; int parent;
    float3 on_self; float radius;
    float4 rest;
    float3 lo; float pad0;
    float3 hi; float pad1;
};
struct State {
    float3 pos; float pad0;
    float4 rot;
    float3 vel; float pad1;
    float3 spin; float pad2;
};
struct Aabb { float3 lo; float rough; float3 hi; float pad1; };
struct Link { uint a, b; float rest, compliance; };
static_assert(sizeof(Head) == 32 && sizeof(Body) == 96 && sizeof(State) == 64 && sizeof(Aabb) == 32 && sizeof(Link) == 16);

#define FN __device__ __forceinline__
FN float3 v3(float x, float y, float z) { return make_float3(x, y, z); }
FN float3 v3(float4 q) { return v3(q.x, q.y, q.z); }
FN float4 v4(float3 a, float w) { return make_float4(a.x, a.y, a.z, w); }
FN float3 operator+(float3 a, float3 b) { return v3(a.x + b.x, a.y + b.y, a.z + b.z); }
FN float3 operator-(float3 a, float3 b) { return v3(a.x - b.x, a.y - b.y, a.z - b.z); }
FN float3 operator-(float3 a) { return v3(-a.x, -a.y, -a.z); }
FN float3 operator*(float3 a, float3 b) { return v3(a.x * b.x, a.y * b.y, a.z * b.z); }
FN float3 operator*(float3 a, float b) { return v3(a.x * b, a.y * b, a.z * b); }
FN float3 operator/(float3 a, float b) { return v3(a.x / b, a.y / b, a.z / b); }
FN void operator+=(float3 &a, float3 b) { a = a + b; }
FN void operator-=(float3 &a, float3 b) { a = a - b; }
FN void operator*=(float3 &a, float b) { a = a * b; }
FN float dot(float3 a, float3 b) { return a.x * b.x + a.y * b.y + a.z * b.z; }
FN float3 cross(float3 a, float3 b) { return v3(a.y * b.z - a.z * b.y, a.z * b.x - a.x * b.z, a.x * b.y - a.y * b.x); }
FN float length(float3 a) { return sqrtf(dot(a, a)); }
FN float3 least(float3 a, float3 b) { return v3(fminf(a.x, b.x), fminf(a.y, b.y), fminf(a.z, b.z)); }
FN float3 most(float3 a, float3 b) { return v3(fmaxf(a.x, b.x), fmaxf(a.y, b.y), fmaxf(a.z, b.z)); }

FN float4 conj(float4 q) { return make_float4(-q.x, -q.y, -q.z, q.w); }
FN float4 mul(float4 a, float4 b) {
    return v4(v3(b) * a.w + v3(a) * b.w + cross(v3(a), v3(b)), a.w * b.w - dot(v3(a), v3(b)));
}
FN float3 turn(float4 q, float3 p) {
    float3 t = cross(v3(q), p) * 2.0f;
    return p + t * q.w + cross(v3(q), t);
}
FN float4 nudge(float4 q, float3 r) {
    float4 d = mul(v4(r * 0.5f, 0.0f), q);
    d = make_float4(q.x + d.x, q.y + d.y, q.z + d.z, q.w + d.w);
    float l = 1.0f / sqrtf(d.x * d.x + d.y * d.y + d.z * d.z + d.w * d.w);
    return make_float4(d.x * l, d.y * l, d.z * l, d.w * l);
}
FN float3 rotation_vector(float4 q) {
    if (q.w < 0.0f) q = make_float4(-q.x, -q.y, -q.z, -q.w);
    float l = length(v3(q));
    return l < 1e-6f ? v3(q) * 2.0f : v3(q) * (2.0f * atan2f(l, q.w) / l);
}
FN float3 shorten(float3 a, float longest) {
    float l = length(a);
    return l > longest ? a * (longest / l) : a;
}

// Where a body was at the start of a step, and what it hit since.
struct Before { float3 pos; float pad0; float4 rot; float3 vel; float pad1; float4 contact; };
static_assert(sizeof(Before) == 64);

struct Ragdoll {
    const Body *bodies;
    const Aabb *boxes;
    State *s;
    Before *prev;

    FN float3 inv_inertia(uint i, float3 r) {
        float3 half = most(bodies[i].half, v3(0.1f, 0.1f, 0.1f)), sq = half * half;
        float k = 3.0f * bodies[i].inv_mass;
        float3 inv = v3(k / (sq.y + sq.z), k / (sq.x + sq.z), k / (sq.x + sq.y));
        return turn(s[i].rot, turn(conj(s[i].rot), r) * inv);
    }
    FN void shove(uint i, float3 r, float3 p) {
        s[i].pos += p * bodies[i].inv_mass;
        s[i].rot = nudge(s[i].rot, inv_inertia(i, cross(r, p)));
    }
    FN float give(uint i, float3 r, float3 n) {
        float3 arm = cross(r, n);
        return bodies[i].inv_mass + dot(arm, inv_inertia(i, arm));
    }
    FN void joint(uint i) {
        uint p = bodies[i].parent;
        float3 rp = turn(s[p].rot, bodies[i].on_parent), ri = turn(s[i].rot, bodies[i].on_self);
        float3 gap = (s[p].pos + rp) - (s[i].pos + ri);
        float len = length(gap);
        if (len < 1e-6f) return;
        float3 n = gap / len, force = n * (len / (give(p, rp, n) + give(i, ri, n)));
        shove(i, ri, force);
        shove(p, rp, -force);
    }
    FN void limit(uint i, float h) {
        uint p = bodies[i].parent;
        float3 angles = rotation_vector(mul(mul(conj(s[p].rot), s[i].rot), conj(bodies[i].rest)));
        float3 fix = shorten(least(most(angles, bodies[i].lo), bodies[i].hi) - angles, 60.0f * h);
        float len = length(fix);
        if (len < 1e-6f) return;
        float3 n = turn(s[p].rot, fix / len), ip = inv_inertia(p, n), ii = inv_inertia(i, n);
        float k = len / (dot(n, ip) + dot(n, ii));
        s[i].rot = nudge(s[i].rot, ii * k);
        s[p].rot = nudge(s[p].rot, -ip * k);
    }
    FN static float3 corner(float3 half, uint k) {
        float3 sign = v3(k & 1 ? 1.0f : -1.0f, k & 2 ? 1.0f : -1.0f, k & 4 ? 1.0f : -1.0f);
        if (k < 8) return half * sign;
        if (half.x >= half.y && half.x >= half.z) return v3(0.0f, half.y * sign.x, half.z * sign.y);
        if (half.y >= half.z) return v3(half.x * sign.x, 0.0f, half.z * sign.y);
        return v3(half.x * sign.x, half.y * sign.y, 0.0f);
    }
    // xyz: the way out, w: how deep.
    FN static float4 way_out(float3 low, float3 high, float3 low_before, float3 high_before) {
        float4 best = make_float4(0.0f, 1.0f, 0.0f, high.y);
        float best_score = high_before.y <= 0.0f ? high.y - 1000.0f : high.y * 0.5f;
        auto consider = [&](float depth, float score, float x, float y, float z) {
            if (score < best_score) { best_score = score; best = make_float4(x, y, z, depth); }
        };
        consider(low.y, low_before.y <= 0.0f ? low.y - 1000.0f : low.y + 1000.0f, 0.0f, -1.0f, 0.0f);
        consider(high.x, high_before.x <= 0.0f ? high.x - 1000.0f : high.x, 1.0f, 0.0f, 0.0f);
        consider(low.x, low_before.x <= 0.0f ? low.x - 1000.0f : low.x, -1.0f, 0.0f, 0.0f);
        consider(high.z, high_before.z <= 0.0f ? high.z - 1000.0f : high.z, 0.0f, 0.0f, 1.0f);
        consider(low.z, low_before.z <= 0.0f ? low.z - 1000.0f : low.z, 0.0f, 0.0f, -1.0f);
        return best;
    }
    // Pushes a point of a box out, and holds it back while it slides. Returns the speed it came in with.
    FN float leave(uint i, float3 at, float4 exit, float rough) {
        float3 n = v3(exit), r = turn(s[i].rot, at), before = prev[i].pos + turn(prev[i].rot, at);
        shove(i, r, n * (fminf(exit.w, 0.05f) / give(i, r, n)));
        float3 slid = s[i].pos + turn(s[i].rot, at) - before;
        slid -= n * dot(slid, n);
        float far = length(slid);
        if (far > 1e-6f) {
            float3 t = slid / -far, r2 = turn(s[i].rot, at);
            shove(i, r2, t * (fminf(far, rough * exit.w) / give(i, r2, t)));
        }
        return fmaxf(-dot(prev[i].vel, n), 0.0f);
    }
    FN float4 collide(uint i, uint first, uint count) {
        float4 hardest = make_float4(0.0f, 0.0f, 0.0f, -1.0f);
        const Body &b = bodies[i];
        for (uint j = first; j < first + count; j++) {
            float3 lo = boxes[j].lo, hi = boxes[j].hi, near = least(most(s[i].pos, lo), hi) - s[i].pos;
            if (dot(near, near) > b.radius * b.radius) continue;
            for (uint k = 0; k < 12; k++) {
                float3 at = corner(b.half, k), r = turn(s[i].rot, at), p = s[i].pos + r;
                float3 inside = least(p - lo, hi - p);
                if (fminf(inside.x, fminf(inside.y, inside.z)) <= 0.0f) continue;
                float3 before = prev[i].pos + turn(prev[i].rot, at);
                float4 exit = way_out(p - lo, hi - p, before - lo, hi - before);
                float into = leave(i, at, exit, boxes[j].rough);
                if (into > hardest.w) hardest = v4(v3(exit), into);
            }
            // A thin rail or an edge between those points.
            float3 way = least(most(s[i].pos, lo), hi) - s[i].pos, local = turn(conj(s[i].rot), way);
            float3 left = v3(b.half.x - fabsf(local.x), b.half.y - fabsf(local.y), b.half.z - fabsf(local.z));
            if (fminf(left.x, fminf(left.y, left.z)) <= 0.0f || dot(way, way) < 1e-6f) continue;
            float4 exit = make_float4(0.0f, 0.0f, local.z >= 0.0f ? -1.0f : 1.0f, left.z);
            if (left.x <= left.y && left.x <= left.z) exit = make_float4(local.x >= 0.0f ? -1.0f : 1.0f, 0.0f, 0.0f, left.x);
            else if (left.y <= left.z) exit = make_float4(0.0f, local.y >= 0.0f ? -1.0f : 1.0f, 0.0f, left.y);
            exit = v4(turn(s[i].rot, v3(exit)), exit.w);
            float into = leave(i, local, exit, boxes[j].rough * EDGE);
            if (into > hardest.w) hardest = v4(v3(exit), into);
        }
        return hardest;
    }
};

extern "C" __global__ void run(const Head *heads, const Body *all_bodies, const Aabb *all_boxes, const Link *all_links, State *states, Before *scratch) {
    const Head head = heads[blockIdx.x * blockDim.x + threadIdx.x];
    const uint n = head.bodies < MAX_BODIES ? head.bodies : MAX_BODIES;
    if (n == 0) return;
    Ragdoll r;
    r.bodies = all_bodies + head.body;
    r.boxes = all_boxes;
    State *s = r.s = states + head.body;
    Before *prev = r.prev = scratch + head.body;
    const Body *bodies = r.bodies;
    const Link *links = all_links + head.link;
    const float h = TICK / float(head.substeps);

    for (uint step = 0; step < head.substeps; step++) {
        for (uint i = 0; i < n; i++) {
            prev[i].pos = s[i].pos;
            prev[i].rot = s[i].rot;
            prev[i].vel = s[i].vel;
            float half = fmaxf(bodies[i].half.y, 0.05f);
            float wet = fminf(fmaxf((head.water - s[i].pos.y + half) / (2.0f * half), 0.0f), 1.0f);
            s[i].vel.y -= GRAVITY * h * (1.0f - 1.05f * wet);
            s[i].vel *= 1.0f - 3.0f * wet * h;
            s[i].spin *= 1.0f - 3.0f * wet * h;
            s[i].pos += s[i].vel * h;
            s[i].rot = nudge(s[i].rot, s[i].spin * h);
        }
        for (uint j = 0; j < head.links; j++) {
            const Link l = links[j];
            float3 d = s[l.b].pos - s[l.a].pos;
            float len = fmaxf(length(d), 1e-6f), wa = bodies[l.a].inv_mass, wb = bodies[l.b].inv_mass;
            float3 pull = d * ((len - l.rest) / (len * (wa + wb + l.compliance / (h * h))));
            s[l.a].pos += pull * wa;
            s[l.b].pos -= pull * wb;
        }
        for (uint i = 0; i < n; i++) {
            if (bodies[i].parent < 0) continue;
            r.limit(i, h);
            r.joint(i);
        }
        for (uint i = 0; i < n; i++) prev[i].contact = r.collide(i, head.box, head.boxes);
        for (uint i = 0; i < n; i++) {
            float3 vel = (s[i].pos - prev[i].pos) / h;
            float4 turned = mul(s[i].rot, conj(prev[i].rot)), hit = prev[i].contact;
            float3 spin = v3(turned) * ((turned.w < 0.0f ? -2.0f : 2.0f) / h);
            if (hit.w >= 0.0f) vel -= v3(hit) * fmaxf(dot(vel, v3(hit)) - fmaxf(hit.w * BOUNCE, 0.25f), 0.0f);
            s[i].vel = shorten(vel * (1.0f - 0.2f * h), MAX_SPEED);
            s[i].spin = shorten(spin * (1.0f - 1.5f * h), MAX_SPIN);
        }
        for (uint i = 0; i < n; i++) {
            if (bodies[i].parent < 0) continue;
            uint p = bodies[i].parent;
            float wp = bodies[p].inv_mass, wi = bodies[i].inv_mass;
            float3 rel = (s[i].spin - s[p].spin) * (6.0f * h / (wp + wi));
            s[i].spin -= rel * wi;
            s[p].spin += rel * wp;
        }
        for (uint j = 0; j < head.links; j++) {
            const Link l = links[j];
            float3 d = s[l.b].pos - s[l.a].pos;
            float len = length(d);
            float3 axis = len > 1e-6f ? d / fmaxf(len, 1e-6f) : v3(0.0f, 1.0f, 0.0f);
            float3 pull = axis * (dot(s[l.b].vel - s[l.a].vel, axis) * h);
            s[l.a].vel += pull;
            s[l.b].vel -= pull;
        }
    }
}
