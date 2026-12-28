//! Surfaces made of square columns, each with its own height, and threads; and the quads that show them.

use crate::tuning::{DARKEST, DEEP, TEXELS};

/// Tiles of textures/entity/gore.png, row by row, four in each; see art-source/gore.py.
#[derive(Clone, Copy, PartialEq, Debug)]
pub(crate) enum Look {
    Rim,
    Fat,
    Muscle,
    Fibre,
    Bone,
    Marrow,
    Clot,
    Artery,
    Vein,
    Sinew,
    /// These three take the colour of the skin.
    Scar,
    Seam,
    Plain,
    Bandage,
    Soaked,
}

impl Look {
    fn tinted(self) -> bool {
        matches!(self, Look::Scar | Look::Seam | Look::Plain)
    }
}

/// Four corners of x y z u v, the normal, how bright, and whether it takes the colour of the skin.
pub const QUAD: usize = 25;
const TILE: f32 = 0.25;

#[derive(Default)]
pub(crate) struct Mesh {
    pub(crate) out: Vec<f32>,
    /// Everything looks like plain skin: no red and no bone.
    pub(crate) plain: bool,
}

type P = [f32; 3];

fn sub(a: P, b: P) -> P {
    [a[0] - b[0], a[1] - b[1], a[2] - b[2]]
}

fn cross(a: P, b: P) -> P {
    [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]]
}

impl Mesh {
    /// `texels` are where each corner is in its tile. The normal points away from `inside`.
    pub(crate) fn quad(&mut self, corners: [P; 4], texels: [[f32; 2]; 4], look: Look, light: f32, inside: P) {
        let look = if self.plain { Look::Plain } else { look };
        let (column, row) = (look as usize % 4, look as usize / 4);
        for (p, t) in corners.iter().zip(texels) {
            // Half a texel inside, so that no neighbour shines through.
            let of = |t: f32, n: usize| (n as f32 + (t / 32.0).clamp(1.0 / 64.0, 63.0 / 64.0)) * TILE;
            self.out.extend([p[0], p[1], p[2], of(t[0], column), of(t[1], row)]);
        }
        let n = cross(sub(corners[1], corners[0]), sub(corners[2], corners[1]));
        let long = (n[0] * n[0] + n[1] * n[1] + n[2] * n[2]).sqrt().max(1e-6);
        let away = sub(corners[0], inside);
        let sign = if n[0] * away[0] + n[1] * away[1] + n[2] * away[2] < 0.0 { -1.0 } else { 1.0 };
        self.out.extend(n.map(|c| c / long * sign));
        self.out.extend([light, f32::from(u8::from(look.tinted()))]);
    }

    /// A box around `middle`.
    pub(crate) fn block(&mut self, middle: P, size: P, look: Look) {
        for axis in 0..3 {
            let (a, b) = ((axis + 1) % 3, (axis + 2) % 3);
            for side in [-0.5, 0.5] {
                let corner = |s: f32, t: f32| {
                    let mut p = middle;
                    p[axis] += side * size[axis];
                    p[a] += s * size[a];
                    p[b] += t * size[b];
                    p
                };
                let (u, v) = (size[a] * TEXELS, size[b] * TEXELS);
                let corners = [corner(-0.5, -0.5), corner(0.5, -0.5), corner(0.5, 0.5), corner(-0.5, 0.5)];
                // Lit from above, as the columns are.
                let light = if axis == 1 { 1.0 } else { 0.85 };
                self.quad(corners, [[0.0, 0.0], [u, 0.0], [u, v], [0.0, v]], look, light, middle);
            }
        }
    }

    /// Something thick and soft that bends through `points`: a chain of short boxes.
    pub(crate) fn tube(&mut self, points: &[P], thick: f32, look: Look) {
        for (n, pair) in points.windows(2).enumerate() {
            let middle = [0, 1, 2].map(|k| (pair[0][k] + pair[1][k]) / 2.0);
            let bulge = if n % 2 == 0 { 1.0 } else { 0.86 };
            let size = [0, 1, 2].map(|k| (pair[1][k] - pair[0][k]).abs() * 0.7 + thick * bulge);
            self.block(middle, size, look);
        }
    }

    /// A thread or strip through `points`, `size` wide and thick, closed at its end.
    pub(crate) fn thread(&mut self, points: &[P], size: (f32, f32), look: Look) {
        let ring = |p: P, thin: f32| {
            let (w, d) = (size.0 * thin / 2.0, size.1 * thin / 2.0);
            [[p[0] - w, p[1], p[2] - d], [p[0] + w, p[1], p[2] - d], [p[0] + w, p[1], p[2] + d], [p[0] - w, p[1], p[2] + d]]
        };
        let last = points.len() - 1;
        for i in 0..last {
            let (a, b) =
                (ring(points[i], 1.0 - 0.5 * i as f32 / last as f32), ring(points[i + 1], 1.0 - 0.5 * (i + 1) as f32 / last as f32));
            let v = [i as f32 * 8.0, (i + 1) as f32 * 8.0];
            for k in 0..4 {
                let n = (k + 1) % 4;
                self.quad([a[k], a[n], b[n], b[k]], [[0.0, v[0]], [4.0, v[0]], [4.0, v[1]], [0.0, v[1]]], look, 0.95, points[i]);
            }
        }
        let end = ring(points[last], 0.5);
        self.quad(end, [[0.0, 0.0], [4.0, 0.0], [4.0, 4.0], [0.0, 4.0]], look, 0.9, points[last - 1]);
    }
}

#[derive(Clone, Copy)]
pub(crate) struct Cell {
    pub(crate) high: f32,
    pub(crate) top: Look,
    pub(crate) side: Look,
}

pub(crate) struct Field {
    /// The corner with the least x and z, and the size of one column.
    pub(crate) at: (f32, f32),
    pub(crate) cell: (f32, f32),
    pub(crate) nx: usize,
    pub(crate) nz: usize,
    pub(crate) cells: Vec<Option<Cell>>,
}

impl Field {
    pub(crate) fn new(at: (f32, f32), cell: (f32, f32), nx: usize, nz: usize, of: impl Fn(usize, usize) -> Option<Cell>) -> Field {
        Field { at, cell, nx, nz, cells: (0..nx * nz).map(|i| of(i % nx, i / nx)).collect() }
    }

    pub(crate) fn get(&self, i: i32, j: i32) -> Option<Cell> {
        if i < 0 || j < 0 || i >= self.nx as i32 || j >= self.nz as i32 {
            return None;
        }
        self.cells[j as usize * self.nx + i as usize]
    }

    /// `floor` is where the outer sides begin; without one they are not drawn, because the skin is there.
    pub(crate) fn show(&self, mesh: &mut Mesh, floor: Option<f32>) {
        for j in 0..self.nz as i32 {
            for i in 0..self.nx as i32 {
                if let Some(c) = self.get(i, j) {
                    self.column(mesh, (i, j), c, floor);
                }
            }
        }
    }

    fn column(&self, mesh: &mut Mesh, (i, j): (i32, i32), c: Cell, floor: Option<f32>) {
        const AROUND: [(i32, i32); 4] = [(0, -1), (0, 1), (-1, 0), (1, 0)];
        let (x0, z0) = (self.at.0 + i as f32 * self.cell.0, self.at.1 + j as f32 * self.cell.1);
        let (x1, z1) = (x0 + self.cell.0, z0 + self.cell.1);
        let middle = [(x0 + x1) / 2.0, c.high - 0.5, (z0 + z1) / 2.0];
        let around = AROUND.map(|(a, b)| self.get(i + a, j + b));
        let rim = around.iter().flatten().fold(c.high, |m, n| m.max(n.high));
        let light = (1.0 - DEEP * (rim - c.high) + 0.06 * c.high.min(0.0)).clamp(DARKEST, 1.0);
        let t = |a: f32| a * TEXELS;
        let (u0, u1, v0, v1) = (t(x0 - self.at.0), t(x1 - self.at.0), t(z0 - self.at.1), t(z1 - self.at.1));
        mesh.quad(
            [[x0, c.high, z0], [x1, c.high, z0], [x1, c.high, z1], [x0, c.high, z1]],
            [[u0, v0], [u1, v0], [u1, v1], [u0, v1]],
            c.top,
            light,
            middle,
        );
        for (k, near) in around.iter().enumerate() {
            let Some(low) = near.map(|n| n.high).or(floor).filter(|low| *low < c.high - 0.01) else { continue };
            let (a, b, s0, s1) = match k {
                0 => ([x0, z0], [x1, z0], u0, u1),
                1 => ([x0, z1], [x1, z1], u0, u1),
                2 => ([x0, z0], [x0, z1], v0, v1),
                _ => ([x1, z0], [x1, z1], v0, v1),
            };
            // Seen in the light at its top and in the dark at its foot; one step in between is enough.
            let (top, foot) = (16.0 - t(c.high), 16.0 - t(low));
            mesh.quad(
                [[a[0], c.high, a[1]], [b[0], c.high, b[1]], [b[0], low, b[1]], [a[0], low, a[1]]],
                [[s0, top], [s1, top], [s1, foot], [s0, foot]],
                c.side,
                (0.95 - 0.12 * (c.high - low)).clamp(DARKEST, 1.0),
                middle,
            );
        }
    }
}
