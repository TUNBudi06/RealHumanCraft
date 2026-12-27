//! Blood on the ground and on walls: it flows together, dries, and is washed away.

use crate::tuning::*;
use crate::STAIN_OUT;
use std::f32::consts::PI;

const UP: u8 = 1;

struct Stain {
    id: u32,
    at: [f32; 3],
    face: u8,
    volume: f32,
    color: f32,
    radius: f32,
    /// 0 is wet, 1 is dry.
    dry: f32,
    faded: f32,
    /// How it looked when Java last heard of it: radius, dryness, faded; negative when it never did.
    told: [f32; 3],
}

#[derive(Default)]
pub(crate) struct Stains {
    all: Vec<Stain>,
    gone: Vec<u32>,
    last: u32,
}

impl Stain {
    /// A small spot is thin, a pool is thicker.
    fn spread(&self) -> f32 {
        let thick = THIN + (THICK - THIN) * self.volume / (self.volume + POOL);
        (self.volume * 1e-6 / thick / PI).sqrt().clamp(LEAST_RADIUS, if self.face == UP { MOST_RADIUS } else { 0.12 })
    }

    /// How far it ran down a wall.
    fn run(&self) -> f32 {
        if self.face > UP {
            (self.volume * RUNS).min(RUNS_MOST)
        } else {
            0.0
        }
    }

    fn chunk(&self) -> [i32; 2] {
        [(self.at[0] / 16.0).floor() as i32, (self.at[2] / 16.0).floor() as i32]
    }

    fn row(&self) -> [f32; STAIN_OUT] {
        let [x, y, z] = self.at;
        [self.id as f32, x, y, z, f32::from(self.face), self.radius, self.run(), self.dry, self.faded, (self.id % 97) as f32, self.color]
    }
}

impl Stains {
    pub(crate) const fn new() -> Stains {
        Stains { all: vec![], gone: vec![], last: 0 }
    }

    /// A drop lands: it joins what is there, or starts a new stain. When there are too many, the oldest go.
    pub(crate) fn add(&mut self, at: [f32; 3], face: u8, volume: f32, color: f32, most: usize) {
        let far = |s: &Stain| (0..3).map(|i| (s.at[i] - at[i]).powi(2)).sum::<f32>().sqrt();
        let axis = [1, 1, 2, 2, 0, 0][usize::from(face.min(5))];
        let near = self.all.iter_mut().filter(|s| s.face == face && s.color == color && (s.at[axis] - at[axis]).abs() < 0.01);
        if let Some(s) = near.min_by(|a, b| far(a).total_cmp(&far(b))).filter(|s| far(s) < s.radius + TOUCHES) {
            // Fresh blood on a dry stain makes it wet again.
            s.dry *= s.volume / (s.volume + 3.0 * volume);
            s.faded *= s.volume / (s.volume + volume);
            // A pool that is fed from one side moves there a little.
            let share = volume / (s.volume + volume);
            for (i, to) in at.iter().enumerate().filter(|(i, _)| *i != axis) {
                s.at[i] += (to - s.at[i]) * share;
            }
            s.volume += volume;
            return;
        }
        self.last += 1;
        let new = Stain { id: self.last, at, face, volume, color, radius: LEAST_RADIUS, dry: 0.0, faded: 0.0, told: [-1.0; 3] };
        let chunk = new.chunk();
        if self.all.iter().filter(|s| s.chunk() == chunk).count() >= PER_CHUNK {
            self.drop_first(|s| s.chunk() == chunk);
        }
        while self.all.len() >= most.max(1) {
            self.drop_first(|_| true);
        }
        self.all.push(new);
    }

    /// The oldest small one goes before any pool does.
    fn drop_first(&mut self, which: impl Fn(&Stain) -> bool) {
        let small = self.all.iter().position(|s| which(s) && s.volume < POOL);
        if let Some(i) = small.or_else(|| self.all.iter().position(which)) {
            self.gone.push(self.all.remove(i).id);
        }
    }

    pub(crate) fn wash(&mut self, id: u32, share: f32) {
        // They are in the order of their numbers.
        let Ok(i) = self.all.binary_search_by_key(&id, |s| s.id) else { return };
        self.all[i].faded += share;
        if self.all[i].faded >= 1.0 {
            self.gone.push(self.all.remove(i).id);
        }
    }

    pub(crate) fn age(&mut self) {
        for s in &mut self.all {
            s.radius += (s.spread() - s.radius) * SPREADS * TICK;
            let takes = DRIES + (POOL_DRIES - DRIES) * s.volume / (s.volume + 4.0 * POOL);
            s.dry = (s.dry + TICK / takes).min(1.0);
        }
    }

    /// Up to `room` stains that look different than before.
    pub(crate) fn changes(&mut self, room: usize) -> Vec<[f32; STAIN_OUT]> {
        let gone = self.gone.len().min(room);
        let mut rows: Vec<_> = self
            .gone
            .drain(..gone)
            .map(|id| {
                let mut row = [0.0; STAIN_OUT];
                (row[0], row[8]) = (id as f32, 1.0);
                row
            })
            .collect();
        for s in &mut self.all {
            if rows.len() >= room {
                break;
            }
            let now = [s.radius, s.dry, s.faded];
            let done = s.dry >= 1.0 && s.told[1] < 1.0;
            if s.told[0] < 0.0
                || (now[0] - s.told[0]).abs() > 0.03 * now[0]
                || (now[1] - s.told[1]).abs() > 0.05
                || done
                || (now[2] - s.told[2]).abs() > 0.05
            {
                s.told = now;
                rows.push(s.row());
            }
        }
        rows
    }

    #[cfg(test)]
    pub(crate) fn len(&self) -> usize {
        self.all.len()
    }

    #[cfg(test)]
    pub(crate) fn volume(&self) -> f32 {
        self.all.iter().map(|s| s.volume).sum()
    }

    #[cfg(test)]
    pub(crate) fn widest(&self) -> f32 {
        self.all.iter().map(|s| s.radius).fold(0.0, f32::max)
    }

    #[cfg(test)]
    pub(crate) fn fullest_chunk(&self) -> usize {
        self.all.iter().map(|s| self.all.iter().filter(|o| o.chunk() == s.chunk()).count()).max().unwrap_or(0)
    }
}
