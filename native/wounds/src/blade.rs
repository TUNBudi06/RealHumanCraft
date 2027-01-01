//! What the edge that struck is, and the few places where one blow is enough: between the bones of a joint, the core of
//! a slime, the heart of a warden.

use crate::kinds::{CUT, PIERCE};

/// What held the edge; the numbers are those of `Hitboxes.blade` in Java. 0 is not known, and changes nothing.
#[derive(Clone, Copy, PartialEq, Eq, Debug, Default)]
pub(crate) enum Class {
    #[default]
    Unknown,
    Knife,
    Sword,
    Axe,
    Spear,
}

/// Wood, stone, iron, gold, diamond, netherite; 0 for something that is not made of one of them.
pub(crate) const NETHERITE: u32 = 6;
/// How keen an edge of each material is when new.
const KEEN: [f32; 7] = [0.5, 0.25, 0.4, 0.65, 0.55, 0.8, 0.9];
/// The most a blade that is worn out loses of its edge.
const DULLS: f32 = 0.3;
/// How much each kind of blade puts its weight behind the edge.
const CHOPS: [f32; 5] = [1.0, 0.8, 1.0, 1.25, 0.6];

#[derive(Clone, Copy, Default, Debug)]
pub(crate) struct Blade {
    pub(crate) class: Class,
    pub(crate) tier: u32,
    /// 0 new, 1 about to break.
    worn: f32,
}

impl Blade {
    pub(crate) fn read(class: f32, tier: f32, worn: f32) -> Blade {
        let class = [Class::Unknown, Class::Knife, Class::Sword, Class::Axe, Class::Spear]
            .get(class.max(0.0) as usize)
            .copied()
            .unwrap_or_default();
        Blade { class, tier: (tier.max(0.0) as u32).min(NETHERITE), worn: worn.clamp(0.0, 1.0) }
    }

    pub(crate) fn known(&self) -> bool {
        self.class != Class::Unknown
    }

    pub(crate) fn keen(&self) -> f32 {
        KEEN[self.tier as usize] * (1.0 - DULLS * self.worn)
    }

    /// How much of a blow goes into parting what it meets, at `deep` (how squarely it met, -1 to 1).
    pub(crate) fn bite(&self, deep: f32) -> f32 {
        let squarely = 0.75 + 0.25 * deep.clamp(-1.0, 1.0);
        (0.35 + 0.65 * self.keen()) * CHOPS[self.class as usize] * squarely
    }
}

/// Which place kills at once in this body: the numbers are those of `Hitboxes.weak` in Java.
#[derive(Clone, Copy, PartialEq, Eq, Debug, Default)]
pub(crate) enum Weak {
    #[default]
    None,
    /// A slime or a magma cube: whatever edge or point reaches the core.
    Core,
    /// A warden: a netherite sword driven into the heart.
    Heart,
}

impl Weak {
    pub(crate) fn read(x: f32) -> Weak {
        [Weak::None, Weak::Core, Weak::Heart].get(x.max(0.0) as usize).copied().unwrap_or_default()
    }

    /// Whether this blow ends the body. `crossed` is whether its way goes through the place, `reached` whether anything
    /// of the blow was left when it got there.
    pub(crate) fn kills(self, kind: usize, blade: &Blade, deep: f32, crossed: bool, reached: bool) -> bool {
        match self {
            Weak::None => false,
            // Jelly holds nothing back from a point; an edge has to get there with something left.
            Weak::Core => kind == PIERCE && crossed || kind == CUT && reached,
            // Only a thrust, squarely, with a netherite sword, goes through that hide and into the heart.
            Weak::Heart => kind == PIERCE && crossed && blade.class == Class::Sword && blade.tier == NETHERITE && deep > -0.3,
        }
    }
}

/// How close to a joint a blade met a limb, 1 right on it: from the top of a region, the joints there are.
pub(crate) fn joint(from_top: f32, joints: &[f32]) -> f32 {
    joints.iter().map(|j| 1.0 - (from_top - j).abs() / JOINT_WIDE).fold(0.0, f32::max).clamp(0.0, 1.0)
}

/// Share of a region's length around a joint where a blade finds the gap between the bones.
const JOINT_WIDE: f32 = 0.12;

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn a_keen_heavy_edge_bites_more_and_a_graze_less() {
        let iron_knife = Blade::read(1.0, 3.0, 0.0);
        let netherite_axe = Blade::read(3.0, 6.0, 0.0);
        let wooden = Blade::read(2.0, 1.0, 0.0);
        assert!(netherite_axe.bite(1.0) > iron_knife.bite(1.0) && iron_knife.bite(1.0) > wooden.bite(1.0));
        assert!(iron_knife.bite(-1.0) < 0.7 * iron_knife.bite(1.0));
        assert!(Blade::read(1.0, 3.0, 1.0).bite(1.0) < iron_knife.bite(1.0), "a worn edge");
        assert!(!Blade::read(0.0, 0.0, 0.0).known() && Blade::read(9.0, 99.0, 5.0).tier == NETHERITE);
    }

    #[test]
    fn only_the_right_blow_kills_at_once() {
        let netherite = Blade::read(2.0, 6.0, 0.0);
        let diamond = Blade::read(2.0, 5.0, 0.0);
        assert!(Weak::Heart.kills(PIERCE, &netherite, 0.5, true, false));
        assert!(!Weak::Heart.kills(PIERCE, &diamond, 0.5, true, true));
        assert!(!Weak::Heart.kills(CUT, &netherite, 0.5, true, true));
        assert!(!Weak::Heart.kills(PIERCE, &netherite, 0.5, false, false));
        assert!(Weak::Core.kills(PIERCE, &diamond, 0.0, true, false) && Weak::Core.kills(CUT, &Blade::default(), 0.0, true, true));
        assert!(!Weak::Core.kills(CUT, &diamond, 0.0, true, false) && !Weak::Core.kills(0, &diamond, 1.0, true, true));
        assert!(!Weak::None.kills(PIERCE, &netherite, 1.0, true, true));
    }

    #[test]
    fn joints_are_narrow() {
        assert_eq!(joint(0.0, &[0.0]), 1.0);
        assert!(joint(0.05, &[0.0, 0.8]) > 0.5 && joint(0.4, &[0.0, 0.8]) == 0.0 && joint(0.78, &[0.0, 0.8]) > 0.8);
    }
}
