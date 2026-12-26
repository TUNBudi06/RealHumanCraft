//! Mass and momentum of every living body, the input the ragdoll solver starts from.
//! JavaEngine.java holds the emergency copy of this formula: change both together.

/// width, height (m), velocity x, y, z (blocks per tick)
pub const INPUT: usize = 5;
/// mass (kg), speed (m/s), momentum (kg m/s)
pub const OUTPUT: usize = 3;

/// kg per m3 of hitbox. Chosen so the 0.6 x 0.6 x 1.8 player weighs 70 kg.
const BOX_DENSITY: f32 = 108.0;
const TICKS_PER_SECOND: f32 = 20.0;

pub fn mass(width: f32, height: f32) -> f32 {
    width * width * height * BOX_DENSITY
}

pub fn step(input: &[f32], output: &mut [f32]) {
    for (i, o) in input.chunks_exact(INPUT).zip(output.chunks_exact_mut(OUTPUT)) {
        let mass = mass(i[0], i[1]);
        let speed = (i[2] * i[2] + i[3] * i[3] + i[4] * i[4]).sqrt() * TICKS_PER_SECOND;
        o[0] = mass;
        o[1] = speed;
        o[2] = mass * speed;
    }
}

#[cfg(test)]
mod tests {
    #[test]
    fn player_weighs_70_kg_and_each_body_gets_its_own_result() {
        let mut out = [0.0; 6];
        super::step(&[0.6, 1.8, 0.03, 0.0, 0.04, 0.9, 1.4, 0.0, 0.0, 0.0], &mut out);
        let want = [69.98, 1.0, 69.98, 122.47, 0.0, 0.0];
        for (got, want) in out.iter().zip(want) {
            assert!((got - want).abs() < 0.01, "{out:?}");
        }
    }
}
