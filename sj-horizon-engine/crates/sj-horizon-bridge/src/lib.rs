//! Public crate facade for the existing Horizon bridge lifecycle contract.
pub extern crate sj_horizon_core;

#[path = "../../../src/sj_horizon_bridge.rs"]
mod implementation;

pub use implementation::*;
