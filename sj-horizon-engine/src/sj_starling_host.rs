//! Starling host lifecycle adapter contracts.
//! This crate does not embed or pretend to start upstream Starling by itself.

use crate::sj_horizon_core::{HorizonModule, ModuleContext, ModuleFailure};

pub const MODULE_ID: &str = "SJStarlingHost";

#[derive(Clone, Copy, Debug, Eq, PartialEq)]
pub enum ModuleState { Uninitialized, Ready, Unavailable, Failed }

#[derive(Clone, Debug, Eq, PartialEq)]
pub struct ModuleHealth { pub state: ModuleState, pub detail: String }

/// Platform adapter implemented by the Android/Starling integration layer.
pub trait StarlingHostBackend {
    fn start_host(&mut self, session_id: u64) -> Result<(), ModuleFailure>;
    fn stop_host(&mut self) -> Result<(), ModuleFailure>;
}

/// Lifecycle owner registered with SJHorizonCore's ModuleManager.
pub struct StarlingHostModule<B> {
    backend: B,
    session_id: Option<u64>,
    health: ModuleHealth,
}

impl<B: StarlingHostBackend> StarlingHostModule<B> {
    pub fn new(backend: B) -> Self {
        Self {
            backend,
            session_id: None,
            health: ModuleHealth {
                state: ModuleState::Uninitialized,
                detail: "Starling host has not been started".into(),
            },
        }
    }

    pub fn health(&self) -> &ModuleHealth { &self.health }
    pub fn backend(&self) -> &B { &self.backend }
}

impl<B: StarlingHostBackend> HorizonModule for StarlingHostModule<B> {
    fn id(&self) -> &'static str { MODULE_ID }

    fn dependencies(&self) -> &'static [&'static str] {
        &["SJHorizonCore"]
    }

    fn health_snapshot(&self) -> crate::sj_horizon_core::ModuleHealthSnapshot {
        use crate::sj_horizon_core::ModuleState as CoreState;
        let state = match self.health.state {
            ModuleState::Uninitialized => CoreState::Uninitialized,
            ModuleState::Ready => CoreState::Ready,
            ModuleState::Unavailable => CoreState::Unavailable,
            ModuleState::Failed => CoreState::Failed,
        };
        crate::sj_horizon_core::ModuleHealthSnapshot { module_id: self.id(), state, detail: self.health.detail.clone() }
    }

    fn initialize(&mut self, context: &ModuleContext) -> Result<(), ModuleFailure> {
        if self.session_id.is_some() {
            return Err(ModuleFailure::new("Starling host is already active"));
        }
        match self.backend.start_host(context.session_id) {
            Ok(()) => {
                self.session_id = Some(context.session_id);
                self.health = ModuleHealth {
                    state: ModuleState::Ready,
                    detail: format!("Host started for session {}", context.session_id),
                };
                Ok(())
            }
            Err(error) => {
                self.health = ModuleHealth {
                    state: ModuleState::Failed,
                    detail: error.message.clone(),
                };
                Err(error)
            }
        }
    }

    fn shutdown(&mut self) -> Result<(), ModuleFailure> {
        if self.session_id.is_none() { return Ok(()); }
        match self.backend.stop_host() {
            Ok(()) => {
                self.session_id = None;
                self.health = ModuleHealth {
                    state: ModuleState::Unavailable,
                    detail: "Starling host stopped".into(),
                };
                Ok(())
            }
            Err(error) => {
                self.health = ModuleHealth {
                    state: ModuleState::Failed,
                    detail: error.message.clone(),
                };
                Err(error)
            }
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::cell::RefCell;
    use std::rc::Rc;

    struct FakeHost(Rc<RefCell<Vec<String>>>);
    impl StarlingHostBackend for FakeHost {
        fn start_host(&mut self, session_id: u64) -> Result<(), ModuleFailure> {
            self.0.borrow_mut().push(format!("start:{session_id}"));
            Ok(())
        }
        fn stop_host(&mut self) -> Result<(), ModuleFailure> {
            self.0.borrow_mut().push("stop".into());
            Ok(())
        }
    }

    #[test]
    fn declares_core_dependency_and_starts_stops_backend() {
        let events = Rc::new(RefCell::new(Vec::new()));
        let mut module = StarlingHostModule::new(FakeHost(Rc::clone(&events)));
        assert_eq!(module.dependencies(), &["SJHorizonCore"]);
        module.initialize(&ModuleContext { session_id: 42 }).unwrap();
        assert_eq!(module.health().state, ModuleState::Ready);
        module.shutdown().unwrap();
        assert_eq!(&*events.borrow(), &["start:42", "stop"]);
    }

    #[test]
    fn failed_start_is_reported_without_marking_ready() {
        struct BrokenHost;
        impl StarlingHostBackend for BrokenHost {
            fn start_host(&mut self, _: u64) -> Result<(), ModuleFailure> {
                Err(ModuleFailure::new("host unavailable"))
            }
            fn stop_host(&mut self) -> Result<(), ModuleFailure> { Ok(()) }
        }
        let mut module = StarlingHostModule::new(BrokenHost);
        assert!(module.initialize(&ModuleContext::default()).is_err());
        assert_eq!(module.health().state, ModuleState::Failed);
    }
}
