//! SJHorizonCompatibility lifecycle adapter contract. Concrete integration is supplied by a platform backend.

use crate::sj_horizon_core::{HorizonModule, ModuleContext, ModuleFailure};

pub const MODULE_ID: &str = "SJHorizonCompatibility";

#[derive(Clone, Copy, Debug, Eq, PartialEq)]
pub enum ModuleState { Uninitialized, Ready, Unavailable, Failed }

#[derive(Clone, Debug, Eq, PartialEq)]
pub struct ModuleHealth { pub state: ModuleState, pub detail: String }

pub trait CompatibilityBackend {
    fn initialize_compatibility(&mut self, session_id: u64) -> Result<(), ModuleFailure>;
    fn shutdown_compatibility(&mut self) -> Result<(), ModuleFailure>;
}

pub struct SJHorizonCompatibilityModule<B> {
    backend: B,
    session_id: Option<u64>,
    health: ModuleHealth,
}

impl<B: CompatibilityBackend> SJHorizonCompatibilityModule<B> {
    pub fn new(backend: B) -> Self {
        Self {
            backend,
            session_id: None,
            health: ModuleHealth {
                state: ModuleState::Uninitialized,
                detail: "Compatibility has not been initialized".into(),
            },
        }
    }

    pub fn health(&self) -> &ModuleHealth { &self.health }
    pub fn backend(&self) -> &B { &self.backend }
}

impl<B: CompatibilityBackend> HorizonModule for SJHorizonCompatibilityModule<B> {
    fn id(&self) -> &'static str { MODULE_ID }

    fn dependencies(&self) -> &'static [&'static str] {
        &["SJHorizonModAPI", "SJHorizonGraphics"]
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
            return Err(ModuleFailure::new("Compatibility is already initialized"));
        }
        match self.backend.initialize_compatibility(context.session_id) {
            Ok(()) => {
                self.session_id = Some(context.session_id);
                self.health = ModuleHealth {
                    state: ModuleState::Ready,
                    detail: format!("Compatibility ready for session {}", context.session_id),
                };
                Ok(())
            }
            Err(error) => {
                self.health = ModuleHealth { state: ModuleState::Failed, detail: error.message.clone() };
                Err(error)
            }
        }
    }

    fn shutdown(&mut self) -> Result<(), ModuleFailure> {
        if self.session_id.is_none() { return Ok(()); }
        match self.backend.shutdown_compatibility() {
            Ok(()) => {
                self.session_id = None;
                self.health = ModuleHealth { state: ModuleState::Unavailable, detail: "Compatibility stopped".into() };
                Ok(())
            }
            Err(error) => {
                self.health = ModuleHealth { state: ModuleState::Failed, detail: error.message.clone() };
                Err(error)
            }
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::{cell::RefCell, rc::Rc};

    struct FakeBackend(Rc<RefCell<Vec<String>>>);
    impl CompatibilityBackend for FakeBackend {
        fn initialize_compatibility(&mut self, session_id: u64) -> Result<(), ModuleFailure> {
            self.0.borrow_mut().push(format!("start:{session_id}"));
            Ok(())
        }
        fn shutdown_compatibility(&mut self) -> Result<(), ModuleFailure> {
            self.0.borrow_mut().push("stop".into());
            Ok(())
        }
    }

    #[test]
    fn declares_standard_dependencies() {
        let module = SJHorizonCompatibilityModule::new(FakeBackend(Rc::new(RefCell::new(Vec::new()))));
        assert_eq!(module.dependencies(), &["SJHorizonModAPI", "SJHorizonGraphics"]);
    }

    #[test]
    fn starts_and_stops_session_backend() {
        let events = Rc::new(RefCell::new(Vec::new()));
        let mut module = SJHorizonCompatibilityModule::new(FakeBackend(Rc::clone(&events)));
        module.initialize(&ModuleContext { session_id: 55 }).unwrap();
        assert_eq!(module.health().state, ModuleState::Ready);
        module.shutdown().unwrap();
        assert_eq!(&*events.borrow(), &["start:55", "stop"]);
    }
    #[test]
    fn rejects_duplicate_initialization() {
        let mut module = SJHorizonCompatibilityModule::new(FakeBackend(Rc::new(RefCell::new(Vec::new()))));
        module.initialize(&ModuleContext { session_id: 56 }).unwrap();
        assert!(module.initialize(&ModuleContext { session_id: 57 }).is_err());
        assert_eq!(module.health().state, ModuleState::Ready);
    }

    #[test]
    fn reports_backend_initialization_failure() {
        struct BrokenBackend;
        impl CompatibilityBackend for BrokenBackend {
            fn initialize_compatibility(&mut self, _: u64) -> Result<(), ModuleFailure> {
                Err(ModuleFailure::new("compatibility backend unavailable"))
            }
            fn shutdown_compatibility(&mut self) -> Result<(), ModuleFailure> { Ok(()) }
        }
        let mut module = SJHorizonCompatibilityModule::new(BrokenBackend);
        assert!(module.initialize(&ModuleContext::default()).is_err());
        assert_eq!(module.health().state, ModuleState::Failed);
    }

}
