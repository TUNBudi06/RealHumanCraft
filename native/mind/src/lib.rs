//! What mobs decide: where to go and what to do there. Java tells what is around and carries it out.

mod boss;
mod drive;
mod group;
mod land;
mod melee;
pub mod nav;
mod path;
mod tactics;
mod water;
pub mod tuning;
mod zombie;

pub use boss::ask as boss;
pub use drive::{Drive, AI_HEAD, AI_IN, AI_OUT};
pub use group::{horde, mood, Mood};
pub use melee::{melee, FIGHTER, FIGHTER_OUT};
pub use path::step;
pub use tactics::{TAC_IN, TAC_OUT};
pub use land::{LAND_IN, LAND_OUT};
pub use water::{SEA_IN, SEA_OUT};
pub use zombie::{think, Act, HEAD, SCENT, TARGET, ZOMBIE, ZOMBIE_OUT};
