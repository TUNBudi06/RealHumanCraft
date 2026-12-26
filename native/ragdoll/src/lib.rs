//! Bodies that fall. `rig` builds one, `solver` moves it on the CPU, `gpu` moves many on a graphics
//! card with ragdoll.wgsl, and `world` keeps them all and chooses between the two.

pub mod gpu;
mod rig;
mod solver;
pub mod world;
