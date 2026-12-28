//! What mobs decide: where to go and what to do there. Java tells what is around and carries it out.

mod group;
mod path;
pub mod tuning;
mod zombie;

pub use group::{horde, mood, Mood};
pub use path::step;
pub use zombie::{think, Act, HEAD, SCENT, TARGET, ZOMBIE, ZOMBIE_OUT};
