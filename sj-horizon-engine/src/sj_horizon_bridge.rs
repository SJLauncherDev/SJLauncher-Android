//! Horizon bridge lifecycle adapter contracts.
//! Android JNI bindings are supplied by an external backend; no JNI success is fabricated here.

use crate::sj_horizon_core::{HorizonModule, ModuleContext, ModuleFailure};

pub const MODULE_ID: &str = "SJHorizonBridge";

#[derive(Clone, Copy, Debug, Eq, PartialEq)]
pub enum ModuleState { Uninitialized, Ready, Unavailable, Failed }

#[derive(Clone, Debug, Eq, PartialEq)]
pub struct ModuleHealth { pub state: ModuleState, pub detail: String }

/// Platform adapter implemented by the verified Android/JNI bridge.
pub trait HorizonBridgeBackend {
    fn attach_session(&mut self, session_id: u64) -> Result<(), ModuleFailure>;
    fn detach_session(&mut self) -> Result<(), ModuleFailure>;
}

/// Bridge lifecycle owner. StarlingHost must be initialized first by ModuleManager.
pub struct HorizonBridgeModule<B> {
    backend: B,
    session_id: Option<u64>,
    health: ModuleHealth,
}

impl<B: HorizonBridgeBackend> HorizonBridgeModule<B> {
    pub fn new(backend: B) -> Self {
        Self {
            backend,
            session_id: None,
            health: ModuleHealth {
                state: ModuleState::Uninitialized,
                detail: "Horizon bridge has not been attached".into(),
            },
        }
    }

    pub fn health(&self) -> &ModuleHealth { &self.health }
    pub fn backend(&self) -> &B { &self.backend }
}

impl<B: HorizonBridgeBackend> HorizonModule for HorizonBridgeModule<B> {
    fn id(&self) -> &'static str { MODULE_ID }

    fn dependencies(&self) -> &'static [&'static str] {
        &["SJHorizonCore", "SJStarlingHost"]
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
            return Err(ModuleFailure::new("Horizon bridge is already attached"));
        }
        match self.backend.attach_session(context.session_id) {
            Ok(()) => {
                self.session_id = Some(context.session_id);
                self.health = ModuleHealth {
                    state: ModuleState::Ready,
                    detail: format!("Bridge attached to session {}", context.session_id),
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
        match self.backend.detach_session() {
            Ok(()) => {
                self.session_id = None;
                self.health = ModuleHealth {
                    state: ModuleState::Unavailable,
                    detail: "Horizon bridge detached".into(),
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

    struct FakeBridge(Rc<RefCell<Vec<String>>>);
    impl HorizonBridgeBackend for FakeBridge {
        fn attach_session(&mut self, session_id: u64) -> Result<(), ModuleFailure> {
            self.0.borrow_mut().push(format!("attach:{session_id}"));
            Ok(())
        }
        fn detach_session(&mut self) -> Result<(), ModuleFailure> {
            self.0.borrow_mut().push("detach".into());
            Ok(())
        }
    }

    #[test]
    fn depends_on_core_and_starling_host() {
        let events = Rc::new(RefCell::new(Vec::new()));
        let module = HorizonBridgeModule::new(FakeBridge(events));
        assert_eq!(module.dependencies(), &["SJHorizonCore", "SJStarlingHost"]);
    }

    #[test]
    fn attaches_and_detaches_backend_for_session() {
        let events = Rc::new(RefCell::new(Vec::new()));
        let mut module = HorizonBridgeModule::new(FakeBridge(Rc::clone(&events)));
        module.initialize(&ModuleContext { session_id: 9 }).unwrap();
        assert_eq!(module.health().state, ModuleState::Ready);
        module.shutdown().unwrap();
        assert_eq!(&*events.borrow(), &["attach:9", "detach"]);
    }
}
