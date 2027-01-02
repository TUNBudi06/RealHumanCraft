//! What mobs decide: where to go and what to do there. Java tells what is around and carries it out.

mod boss;
mod build;
mod drive;
mod feast;
mod folk;
mod group;
mod guard;
mod land;
mod melee;
pub mod nav;
mod path;
mod patrol;
mod pursue;
mod tactics;
mod water;
pub mod tuning;
mod zombie;

pub use boss::ask as boss;
pub use build::{house, site, BED, DOOR, FLOOR, LAMP, PIECE, PLAN_IN, POST, ROOF, SITE_CELL, SITE_HEAD, SITE_OUT, TAKEN, TREE, WALL, WATER};
pub use drive::{Drive, AI_HEAD, AI_IN, AI_OUT};
pub use folk::{choose, folk, needs, CHOOSE_IN, CHOOSE_OUT, FOLK_IN, FOLK_OUT, NEEDS, NEEDS_IN};
pub use feast::{feast, FEASTER, FEAST_HEAD, FEAST_OUT, FEAST_TOP};
pub use group::{horde, mood, Mood};
pub use guard::{guard, GUARD_CRY, GUARD_FOE, GUARD_HEAD, GUARD_OUT};
pub use melee::{melee, FIGHTER, FIGHTER_OUT};
pub use path::step;
pub use patrol::{odds, plan, skirmish, watch, Duty, Plan, WATCH_FOE, WATCH_HEAD, WATCH_OUT, WATCH_POINT};
pub use pursue::{pursue, PURSUER, PURSUE_OUT};
pub use tactics::{TAC_IN, TAC_OUT};
pub use land::{LAND_IN, LAND_OUT};
pub use water::{SEA_IN, SEA_OUT};
pub use zombie::{think, Act, HEAD, SCENT, TARGET, ZOMBIE, ZOMBIE_OUT};
