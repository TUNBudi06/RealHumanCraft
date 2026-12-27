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

/// A good bandage holds back this share of blood and germs, and helps healing; blood and time wear it out per second.
pub(crate) const BANDAGE_HOLDS: f32 = 0.65;
pub(crate) const BANDAGE_HEALS: f32 = 0.3;
pub(crate) const BANDAGE_SOAKS: f32 = 0.006;
pub(crate) const BANDAGE_AGES: f32 = 0.0005;
/// Below this a bandage only keeps the dirt in.
pub(crate) const BANDAGE_OLD: f32 = 0.2;

/// Seconds a full dose works.
pub(crate) const NUMB_LASTS: f32 = 240.0;
pub(crate) const ADRENALINE_LASTS: f32 = 90.0;
pub(crate) const BOOST_LASTS: f32 = 300.0;
/// Share of the pain a full dose takes away.
pub(crate) const NUMBS: f32 = 0.85;
/// Shares of all blood that flow in per second, and what salt water alone can't make up for.
pub(crate) const DRIPS: f32 = 0.004;
pub(crate) const SALINE_LEAVES: f32 = 0.12;

/// Seconds the weakness after fainting lasts, by how little blood or air there is.
pub(crate) const WEAK_LASTS: (f32, f32) = (10.0, 60.0);
/// How fast running makes someone weak faint again.
pub(crate) const WEAK_RUNS: f32 = 0.07;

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
