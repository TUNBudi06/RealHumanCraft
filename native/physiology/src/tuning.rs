//! The numbers that decide how fast a body fails and mends. All are estimates; docs/tahap-4.md lists the ones that matter.

/// Seconds per step; longer times are cut up.
pub(crate) const STEP: f32 = 0.5;

/// How fast slime grows back, as a share of the whole per second.
pub(crate) const SLIME_GROWS: f32 = 0.004;

/// Germs multiply in an open wound, and a fed and rested body fights them.
pub(crate) const GERMS_GROW: f32 = 0.012;
pub(crate) const GERMS_FOUGHT: f32 = 0.004;
/// Dead flesh above this keeps spreading.
pub(crate) const WITHER_SPREADS: f32 = 0.15;
/// The zombie infection shows on the skin from here, and stops here until it reaches the torso.
pub(crate) const ROT_SHOWS: f32 = 0.2;
pub(crate) const ROT_WAITS: f32 = 0.6;

/// Blood lost: fainting and death.
pub(crate) const FAINT_BLOOD: f32 = 0.38;
pub(crate) const DEAD_BLOOD: f32 = 0.5;
pub(crate) const FAINT_OXYGEN: f32 = 0.6;
pub(crate) const DEAD_OXYGEN: f32 = 0.9;
pub(crate) const DEAD_BRAIN: f32 = 0.95;
pub(crate) const FAINT_PAIN: f32 = 0.8;

/// Share of all blood lost per second through a fully open wound, stump and artery.
pub(crate) const WOUND_LOSS: f32 = 0.0012;
pub(crate) const STUMP_LOSS: f32 = 0.006;
pub(crate) const ARTERY_LOSS: f32 = 0.008;
/// Wounds up to this size close by themselves; when pressed, all do.
pub(crate) const CLOSES: f32 = 0.75;
pub(crate) const CLOSES_PRESSED: f32 = 1.1;
pub(crate) const CLOT: f32 = 0.02;
