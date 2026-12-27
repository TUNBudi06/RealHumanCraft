//! Bodies that fall. `rig` builds one, `solver` moves it on the CPU, `gpu` sends many to a graphics card
//! with ragdoll.wgsl, and `world` keeps them all and divides the work.

mod gpu;
mod rig;
mod solver;
pub mod world;
