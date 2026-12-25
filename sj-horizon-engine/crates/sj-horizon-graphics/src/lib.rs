//! Standalone crate facade for the existing SJHorizonGraphics contract.
//! The source module remains in the legacy aggregate crate during migration.
pub extern crate sj_horizon_core;

#[path = "../../../src/sj_horizon_graphics.rs"]
mod implementation;

pub use implementation::*;
