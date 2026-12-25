//! Public crate facade for the existing Horizon input lifecycle contract.
pub extern crate sj_horizon_core;

#[path = "../../../src/sj_horizon_input.rs"]
mod implementation;

pub use implementation::*;
