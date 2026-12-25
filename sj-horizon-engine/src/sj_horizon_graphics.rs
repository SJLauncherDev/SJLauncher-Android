//! SJHorizonGraphics lifecycle adapter contract. Platform work is supplied by an external backend.

use crate::sj_horizon_core::{HorizonModule, ModuleContext, ModuleFailure};

pub const MODULE_ID: &str = "SJHorizonGraphics";

#[derive(Clone, Copy, Debug, Eq, PartialEq)]
pub enum ModuleState { Uninitialized, Ready, Unavailable, Failed }

#[derive(Clone, Debug, Eq, PartialEq)]
pub struct ModuleHealth { pub state: ModuleState, pub detail: String }

/// Implemented by the verified Android/Starling platform integration.
pub trait GraphicsBackend {
    fn initialize_graphics(&mut self, session_id: u64) -> Result<(), ModuleFailure>;
    fn shutdown_graphics(&mut self) -> Result<(), ModuleFailure>;
}

/// Owns one session-scoped Graphics backend lifecycle.
pub struct SJHorizonGraphicsModule<B> {
    backend: B,
    session_id: Option<u64>,
    health: ModuleHealth,
}

impl<B: GraphicsBackend> SJHorizonGraphicsModule<B> {
    pub fn new(backend: B) -> Self {
        Self {
            backend,
            session_id: None,
            health: ModuleHealth {
                state: ModuleState::Uninitialized,
                detail: "Graphics has not been initialized".into(),
            },
        }
    }

    pub fn health(&self) -> &ModuleHealth { &self.health }
    pub fn backend(&self) -> &B { &self.backend }
}

impl<B: GraphicsBackend> HorizonModule for SJHorizonGraphicsModule<B> {
    fn id(&self) -> &'static str { MODULE_ID }

    fn dependencies(&self) -> &'static [&'static str] {
        &["SJHorizonBridge"]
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
            return Err(ModuleFailure::new("Graphics is already initialized"));
        }
        match self.backend.initialize_graphics(context.session_id) {
            Ok(()) => {
                self.session_id = Some(context.session_id);
                self.health = ModuleHealth {
                    state: ModuleState::Ready,
                    detail: format!("Graphics ready for session {}", context.session_id),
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
        match self.backend.shutdown_graphics() {
            Ok(()) => {
                self.session_id = None;
                self.health = ModuleHealth {
                    state: ModuleState::Unavailable,
                    detail: "Graphics stopped".into(),
                };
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
    use std::cell::RefCell;
    use std::rc::Rc;

    struct FakeBackend(Rc<RefCell<Vec<String>>>);
    impl GraphicsBackend for FakeBackend {
        fn initialize_graphics(&mut self, session_id: u64) -> Result<(), ModuleFailure> {
            self.0.borrow_mut().push(format!("start:{session_id}"));
            Ok(())
        }
        fn shutdown_graphics(&mut self) -> Result<(), ModuleFailure> {
            self.0.borrow_mut().push("stop".into());
            Ok(())
        }
    }

    #[test]
    fn depends_on_horizon_bridge() {
        let module = SJHorizonGraphicsModule::new(FakeBackend(Rc::new(RefCell::new(Vec::new()))));
        assert_eq!(module.dependencies(), &["SJHorizonBridge"]);
    }

    #[test]
    fn starts_and_stops_backend_for_session() {
        let events = Rc::new(RefCell::new(Vec::new()));
        let mut module = SJHorizonGraphicsModule::new(FakeBackend(Rc::clone(&events)));
        module.initialize(&ModuleContext { session_id: 31 }).unwrap();
        assert_eq!(module.health().state, ModuleState::Ready);
        module.shutdown().unwrap();
        assert_eq!(&*events.borrow(), &["start:31", "stop"]);
    }
}
