//! What mobs decide: where to go and what to do there. Java tells what is around and carries it out.

pub mod tuning;
mod zombie;

pub use zombie::{think, Act, HEAD, SCENT, TARGET, ZOMBIE, ZOMBIE_OUT};
