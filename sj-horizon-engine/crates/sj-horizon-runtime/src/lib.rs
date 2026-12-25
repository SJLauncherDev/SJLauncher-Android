//! Public crate facade for the existing Horizon runtime lifecycle contract.
pub extern crate sj_horizon_core;

#[path = "../../../src/sj_horizon_runtime.rs"]
mod implementation;

pub use implementation::*;
