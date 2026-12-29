//! The organs a body can have, and what each does when it is hurt.

use rhc_core::wound::ARTERY_LOSS;

#[derive(Clone, Copy, PartialEq)]
pub(crate) enum Organ {
    Other,
    Brain,
    Eye,
    Ear,
    NeckSpine,
    Spine,
    Heart,
    Lung,
    Filter, // liver, kidneys
    Gut,
    Artery,
    /// A vessel inside the skull; its damage is how hard it bleeds there.
    Inside,
}

impl Organ {
    /// The order matches Anatomy.ROLES.
    pub(crate) fn from(f: f32) -> Organ {
        use Organ::*;
        [Other, Brain, Eye, Ear, NeckSpine, Spine, Heart, Lung, Filter, Gut, Artery, Inside].get(f as usize).copied().unwrap_or(Other)
    }
    /// Blood lost inside, per second at full damage.
    pub(crate) fn loss(self) -> f32 {
        match self {
            Organ::Artery => ARTERY_LOSS,
            Organ::Heart => 0.004,
            Organ::Filter => 0.001,
            Organ::Lung | Organ::Gut => 0.0005,
            _ => 0.0,
        }
    }
    /// Damage that never heals once an organ was hurt this badly.
    pub(crate) fn lasting(self, damage: f32) -> f32 {
        match self {
            Organ::Artery | Organ::Inside => 0.0,
            _ if damage < 0.7 => 0.0,
            Organ::Eye | Organ::Ear | Organ::Spine | Organ::NeckSpine => damage,
            _ => damage - 0.4,
        }
    }
}
