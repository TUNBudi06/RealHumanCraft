//! The numbers that decide how fast a body fails and mends. All are estimates; docs/tahap-4.md lists the ones that matter.

/// Seconds per step; longer times are cut up.
pub(crate) const STEP: f32 = 0.5;
/// Sepsis (2503): a wound infected past this lets germs into the blood, and at the worst they take this many seconds
/// to overrun it; antibiotics and a wound gone clean push it back at these rates per second.
pub(crate) const SEPSIS_FROM: f32 = 0.5;
pub(crate) const SEPSIS_TAKES: f32 = 1200.0;
pub(crate) const SEPSIS_CURED: f32 = 0.003;
pub(crate) const SEPSIS_FADES: f32 = 0.0008;
/// The organs fail one after the other as it gets worse: what filters the blood, the lungs, the heart, the brain.
pub(crate) const SEPSIS_ORGANS: [f32; 4] = [0.35, 0.55, 0.75, 0.9];
/// Damage per second to an organ that sepsis has reached.
pub(crate) const SEPSIS_HARMS: f32 = 0.004;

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

/// How much a good bandage helps healing; blood and time wear it out per second.
pub(crate) const BANDAGE_HEALS: f32 = 0.3;
pub(crate) const BANDAGE_SOAKS: f32 = 0.006;
pub(crate) const BANDAGE_AGES: f32 = 0.0005;
/// Below this a bandage only keeps the dirt in.
pub(crate) const BANDAGE_OLD: f32 = 0.2;

/// Seconds until a tourniquet has been on for as long as it may, the share of that from which the limb starves,
/// and the muscle it then loses each second.
pub(crate) const TOURNIQUET_HOLDS: f32 = 600.0;
pub(crate) const TOURNIQUET_HARMS: f32 = 0.5;
pub(crate) const STARVES: f32 = 0.002;
/// Muscle lost each second below a bandage pulled far too tight, and where that stops.
pub(crate) const STRANGLES: f32 = 0.004;
pub(crate) const STRANGLED_MOST: f32 = 0.6;
/// How fast running and hard work pull weak stitches open, and the cut and bleeding they then leave.
pub(crate) const SEAM_STRAINS: f32 = 0.03;
pub(crate) const REOPENED_CUT: f32 = 0.5;
pub(crate) const REOPENED_BLEED: f32 = 0.4;

/// How much a splint adds to the mending of a bone, and the break that no longer needs one.
pub(crate) const SPLINT_MENDS: f32 = 2.0;
pub(crate) const SPLINT_OFF: f32 = 0.3;
/// A plaster cast above this is whole, and below it counts as a splint. Whole it mends faster, hurts less, and
/// its limb is stiff.
pub(crate) const CAST_WHOLE: f32 = 0.6;
pub(crate) const CAST_MENDS: f32 = 3.0;
pub(crate) const CAST_SOOTHES: f32 = 0.5;
pub(crate) const CAST_STIFF: f32 = 0.15;
/// Seconds until burn salve is gone, and the share of a burn's pain it takes while fresh.
pub(crate) const SALVE_LASTS: f32 = 600.0;
pub(crate) const SALVE_SOOTHES: f32 = 0.6;
/// Bone mended per second of good care.
pub(crate) const BONE_MENDS: f32 = 0.0006;

/// Seconds a full dose works.
pub(crate) const NUMB_LASTS: f32 = 240.0;
pub(crate) const ADRENALINE_LASTS: f32 = 90.0;
pub(crate) const BOOST_LASTS: f32 = 300.0;
/// Seconds a dose of anaesthetic reversal and one of antibiotic stay in the blood.
pub(crate) const REVERSAL_LASTS: f32 = 90.0;
pub(crate) const ANTIBIOTIC_LASTS: f32 = 1200.0;
/// General anaesthetic a full dose of reversal takes out of the blood each second, and how many times as fast it
/// makes a local one wear off.
pub(crate) const REVERSES: f32 = 0.05;
pub(crate) const REVERSES_LOCAL: f32 = 12.0;
/// Above this much reversal at once, whoever is put under comes to with a jolt, heart racing.
pub(crate) const REVERSAL_JOLTS: f32 = 1.0;
/// Germs a full dose of antibiotic kills each second in every wound, whatever the body can do itself.
pub(crate) const ANTIBIOTIC_KILLS: f32 = 0.004;
/// Share of the pain a full dose takes away.
pub(crate) const NUMBS: f32 = 0.85;
/// Share of the pain that waits while the body's own adrenaline is at its highest.
pub(crate) const RUSH_HIDES: f32 = 0.75;
/// Seconds until it is all used up, until it fades after the danger, and until there is as much again.
pub(crate) const RUSH_HOLDS: f32 = 60.0;
pub(crate) const RUSH_FADES: f32 = 15.0;
pub(crate) const RUSH_RETURNS: f32 = 600.0;

/// Seconds of running or hard work until most of it is learnt, and of idling until it is lost again.
pub(crate) const TRAINS: f32 = 1800.0;
pub(crate) const UNTRAINS: f32 = 14400.0;
/// Food and water a runner saves who is fully trained.
pub(crate) const TRAINED_SAVES: f32 = 0.25;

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

/// A heart torn this far pumps nothing any more.
pub(crate) const HEART_STOPS: f32 = 0.45;
pub(crate) const LUNGS_FAIL: f32 = 0.75;
pub(crate) const CHEST_GONE: f32 = 0.9;
/// Harm to the brain each second from a vessel that bleeds inside the skull: about ten minutes to death.
pub(crate) const PRESSES: f32 = 0.0015;
/// The core of a golem, a fire creature or a slime is gone, and so is what is left of a slime.
pub(crate) const DEAD_CORE: f32 = 0.95;
pub(crate) const DEAD_SLIME: f32 = 0.9;
/// A skeleton falls apart with this share of its bones broken or gone, or with its neck cut.
pub(crate) const DEAD_BONES: f32 = 0.6;
pub(crate) const CUT_SPINE: f32 = 0.7;

/// Wounds up to this size close by themselves; when pressed, all do.
pub(crate) const CLOSES: f32 = 0.75;
pub(crate) const CLOSES_PRESSED: f32 = 1.1;
pub(crate) const CLOT: f32 = 0.02;

/// A blunt blow or fall that reaches a shoulder, elbow or knee with more than this (of 20 health points) may put it
/// out; the chance for each point more, and the most. Half of what happens to a forearm happens to a finger.
pub const SLIPS_FROM: f32 = 4.0;
pub const SLIPS_PER: f32 = 0.06;
pub const SLIPS_MOST: f32 = 0.35;
pub const FINGER: f32 = 0.5;
/// What a joint costs while it is out, and after it was put back.
pub(crate) const DISLOCATED_ACHES: f32 = 0.5;
pub(crate) const LOOSE_ACHES: f32 = 0.1;
/// How fast a joint that was put back holds again, per second of good care: an hour, half of that in a splint.
pub(crate) const LOOSE_MENDS: f32 = 1.0 / 3600.0;

/// Seconds in which stingers left in pump out most of what they hold (nearly all within a minute or two), and in
/// which a swollen throat goes down.
pub(crate) const STINGER_PUMPS: f32 = 30.0;
pub(crate) const THROAT_LASTS: f32 = 240.0;
/// Air missing from a throat swollen by stings.
pub(crate) const THROAT_CHOKES: f32 = 0.4;
/// Venom above this weighs on the breath, and how much.
pub(crate) const VENOM_CHOKES: (f32, f32) = (0.5, 1.8);
/// Seconds an allergic reaction takes to its height and to fade, and until a mild one passes by itself.
pub(crate) const ALLERGY_RISES: f32 = 120.0;
pub(crate) const ALLERGY_FADES: f32 = 60.0;
pub(crate) const ALLERGY_PASSES: f32 = 600.0;
/// Share of the breath, of the blood pressure and of the air at rest that a full reaction takes.
pub(crate) const ALLERGY_BREATH: f32 = 0.98;
pub(crate) const ALLERGY_PRESSURE: f32 = 0.5;
pub(crate) const ALLERGY_CHOKES: f32 = 0.45;

/// Seconds a local anaesthetic lasts, and the share of a place's pain it takes while fresh.
pub(crate) const NUMBED_LASTS: f32 = 300.0;
pub(crate) const NUMBED_SOOTHES: f32 = 0.9;
/// General anaesthetic in the blood: asleep from here, breathing slows from the second and stops at the third.
pub(crate) const ASLEEP: f32 = 0.5;
pub(crate) const BREATH_SLOWS: f32 = 1.1;
pub(crate) const BREATH_STOPS: f32 = 2.0;
/// What flows from the lungs into the blood each second, and the seconds in which 1 of it leaves again. Below
/// `GROGGY` it leaves this many times as fast, and until then who wakes is unsteady.
pub(crate) const UPTAKE: f32 = 0.12;
pub(crate) const ANAESTHETIC_LASTS: f32 = 420.0;
pub(crate) const GROGGY: f32 = 0.44;
pub(crate) const GROGGY_WEAK: f32 = 0.6;
pub(crate) const CLEARS_FASTER: f32 = 4.0;
/// Seconds of unconsciousness kept ahead of a sleeper; more than adrenaline takes off in one step.
pub(crate) const SLEEPS_ON: f32 = 6.0;
/// Weight a dose is meant for, and how much more a lighter body makes of it.
pub(crate) const ADULT_KG: f32 = 70.0;
pub(crate) const BY_WEIGHT: f32 = 0.35;

/// Seconds after death until a limb for a donor is past its best, and until it is no use; Grafts.java says the same in words.
pub(crate) const DONOR_FRESH: f32 = 300.0;
pub(crate) const DONOR_GONE: f32 = 1200.0;
/// Seconds until a new limb has its strength back (two days of the game), and how much faster with rest or food.
pub(crate) const GRAFT_HEALS: f32 = 2400.0;
pub(crate) const RESTED_HEALS: f32 = 1.5;
pub(crate) const FED_HEALS: f32 = 1.25;
/// Seconds until a limb of someone else is fully rejected, and until medicine has calmed it again.
pub(crate) const REJECTS: f32 = 2400.0;
pub(crate) const CALMS: f32 = 600.0;

/// Holding someone's hand.
pub(crate) const COMPANY_STEADIES: f32 = 0.85;
