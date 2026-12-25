//! SJHorizonCore lifecycle and module orchestration.
//! Platform-specific services are supplied by adapters; this crate stays dependency-free.

use std::collections::{HashMap, HashSet};
use std::time::Instant;

pub const MODULE_ID: &str = "SJHorizonCore";

#[derive(Clone, Copy, Debug, Eq, PartialEq)]
pub enum ModuleState {
    Uninitialized,
    Ready,
    Unavailable,
    Failed,
}

#[derive(Clone, Debug, Eq, PartialEq)]
pub struct ModuleHealth {
    pub state: ModuleState,
    pub detail: &'static str,
}


#[derive(Clone, Copy, Debug, Eq, PartialEq)]
pub enum EngineHealthState { Healthy, Degraded, Uninitialized, Failed }

#[derive(Clone, Debug, Eq, PartialEq)]
pub struct ModuleHealthSnapshot { pub module_id: &'static str, pub state: ModuleState, pub detail: String }

#[derive(Clone, Debug, Eq, PartialEq)]
pub struct EngineHealthReport { pub state: EngineHealthState, pub modules: Vec<ModuleHealthSnapshot> }


#[derive(Clone, Copy, Debug, Eq, PartialEq)]
pub enum LifecycleTimingStage { Initialize, Rollback, Shutdown }

#[derive(Clone, Debug, Eq, PartialEq)]
pub struct LifecycleTiming {
    pub module_id: &'static str,
    pub stage: LifecycleTimingStage,
    pub duration_micros: u128,
}

#[derive(Clone, Copy, Debug, Eq, PartialEq)]
pub enum FailureStage { Initialize, Rollback, Shutdown }

#[derive(Clone, Debug, Eq, PartialEq)]
pub struct FailureTrace {
    pub stage: FailureStage,
    pub failed_module: Option<&'static str>,
    pub cause: String,
    pub affected_modules: Vec<&'static str>,
    pub rollback_failures: Vec<(&'static str, String)>,
}

#[derive(Clone, Debug, Eq, PartialEq)]
pub struct DependencyIssue {
    pub module: &'static str,
    pub dependency: &'static str,
}

#[derive(Clone, Debug, Eq, PartialEq, Default)]
pub struct DependencyValidationReport {
    pub missing_dependencies: Vec<DependencyIssue>,
    pub cycle_modules: Vec<&'static str>,
}

impl DependencyValidationReport {
    pub fn is_valid(&self) -> bool {
        self.missing_dependencies.is_empty() && self.cycle_modules.is_empty()
    }
}

pub const fn initial_health() -> ModuleHealth {
    ModuleHealth {
        state: ModuleState::Uninitialized,
        detail: "Platform adapter not connected",
    }
}

/// Minimal services shared during module initialization.
#[derive(Clone, Copy, Debug, Default)]
pub struct ModuleContext {
    /// Monotonic launch/session identifier supplied by the host.
    pub session_id: u64,
}

/// A named failure returned by a module lifecycle callback.
#[derive(Clone, Debug, Eq, PartialEq)]
pub struct ModuleFailure {
    pub message: String,
}

impl ModuleFailure {
    pub fn new(message: impl Into<String>) -> Self {
        Self { message: message.into() }
    }
}

/// Implement this contract for each SJ Horizon subsystem.
pub trait HorizonModule {
    fn id(&self) -> &'static str;

    /// IDs that must have completed initialization before this module.
    fn dependencies(&self) -> &'static [&'static str] {
        &[]
    }

    fn initialize(&mut self, context: &ModuleContext) -> Result<(), ModuleFailure>;

    /// Called only after a successful initialize, in reverse dependency order.
    fn shutdown(&mut self) -> Result<(), ModuleFailure>;

    fn health_snapshot(&self) -> ModuleHealthSnapshot {
        ModuleHealthSnapshot { module_id: self.id(), state: ModuleState::Uninitialized, detail: "Module has not exposed health reporting".into() }
    }
}

#[derive(Clone, Debug, Eq, PartialEq)]
pub enum CoreError {
    AlreadyInitialized,
    DuplicateModule { id: &'static str },
    MissingDependency { module: &'static str, dependency: &'static str },
    DependencyCycle { module: &'static str },
    InitializationFailed {
        module: &'static str,
        cause: String,
        rollback_failures: Vec<(&'static str, String)>,
    },
    ShutdownFailed { failures: Vec<(&'static str, String)> },
}

/// Outcome of a targeted module recovery attempt.
#[derive(Clone, Debug, Eq, PartialEq)]
pub struct RecoveryReport {
    pub failed_module: &'static str,
    pub affected_modules: Vec<&'static str>,
    pub shutdown_failures: Vec<(&'static str, String)>,
    pub reinitialize_failures: Vec<(&'static str, String)>,
    pub rollback_failures: Vec<(&'static str, String)>,
    pub recovered: bool,
    pub rolled_back: bool,
}

#[derive(Clone, Copy, Debug, Eq, PartialEq)]
enum Lifecycle {
    Registering,
    Running,
    RollbackFailed,
    Stopped,
}

/// Owns module instances and guarantees dependency-aware startup/shutdown.
pub struct ModuleManager {
    modules: Vec<Box<dyn HorizonModule>>,
    initialized: Vec<usize>,
    lifecycle: Lifecycle,
    last_failure: Option<FailureTrace>,
    lifecycle_timings: Vec<LifecycleTiming>,
}

impl Default for ModuleManager {
    fn default() -> Self {
        Self::new()
    }
}

impl ModuleManager {
    pub fn new() -> Self {
        Self {
            modules: Vec::new(),
            initialized: Vec::new(),
            lifecycle: Lifecycle::Registering,
            last_failure: None,
            lifecycle_timings: Vec::new(),
        }
    }

    pub fn register<M: HorizonModule + 'static>(&mut self, module: M) -> Result<(), CoreError> {
        if self.lifecycle != Lifecycle::Registering {
            return Err(CoreError::AlreadyInitialized);
        }
        let id = module.id();
        if self.modules.iter().any(|registered| registered.id() == id) {
            return Err(CoreError::DuplicateModule { id });
        }
        self.modules.push(Box::new(module));
        Ok(())
    }

    pub fn module_ids(&self) -> Vec<&'static str> {
        self.modules.iter().map(|module| module.id()).collect()
    }

    /// Return dependency declarations for a registered module.
    pub fn module_dependencies(&self, id: &str) -> Option<&'static [&'static str]> {
        self.modules.iter().find(|module| module.id() == id).map(|module| module.dependencies())
    }

    /// Most recent lifecycle failure, if any.
    pub fn last_failure_trace(&self) -> Option<&FailureTrace> { self.last_failure.as_ref() }

    /// Per-module callback durations for the most recent lifecycle attempt.
    pub fn lifecycle_timings(&self) -> &[LifecycleTiming] { &self.lifecycle_timings }

    fn record_timing(&mut self, module_id: &'static str, stage: LifecycleTimingStage, started: Instant) {
        self.lifecycle_timings.push(LifecycleTiming { module_id, stage, duration_micros: started.elapsed().as_micros() });
    }

    fn affected_dependents(&self, failed_id: &'static str) -> Vec<&'static str> {
        let mut affected = vec![failed_id];
        let mut changed = true;
        while changed {
            changed = false;
            for module in &self.modules {
                if !affected.contains(&module.id()) && module.dependencies().iter().any(|dep| affected.contains(dep)) {
                    affected.push(module.id());
                    changed = true;
                }
            }
        }
        affected
    }

    /// Validate the graph and initialize modules in stable topological order.
    /// On failure, already-started modules are shut down in reverse order.
    pub fn initialize_all(&mut self, context: &ModuleContext) -> Result<(), CoreError> {
        if self.lifecycle != Lifecycle::Registering {
            return Err(CoreError::AlreadyInitialized);
        }

        self.lifecycle_timings.clear();
        let order = self.initialization_order()?;
        for index in order {
            let id = self.modules[index].id();
            let started = Instant::now();
            let result = self.modules[index].initialize(context);
            self.record_timing(id, LifecycleTimingStage::Initialize, started);
            if let Err(error) = result {
                let mut rollback_failures = Vec::new();
                let mut stopped = Vec::new();
                for started in self.initialized.iter().copied().rev() {
                    let started_id = self.modules[started].id();
                    let rollback_started = Instant::now();
                    let rollback_result = self.modules[started].shutdown();
                    self.record_timing(started_id, LifecycleTimingStage::Rollback, rollback_started);
                    match rollback_result {
                        Ok(()) => stopped.push(started),
                        Err(rollback) => {
                            rollback_failures.push((started_id, rollback.message));
                            // Stop unwinding at the first failure so its dependencies
                            // remain active and tracked for a later shutdown retry.
                            break;
                        }
                    }
                }
                self.initialized.retain(|index| !stopped.contains(index));
                self.lifecycle = if self.initialized.is_empty() {
                    Lifecycle::Stopped
                } else {
                    Lifecycle::RollbackFailed
                };
                let affected_modules = self.affected_dependents(id);
                self.last_failure = Some(FailureTrace {
                    stage: FailureStage::Initialize,
                    failed_module: Some(id),
                    cause: error.message.clone(),
                    affected_modules,
                    rollback_failures: rollback_failures.clone(),
                });
                return Err(CoreError::InitializationFailed {
                    module: id,
                    cause: error.message,
                    rollback_failures,
                });
            }
            self.initialized.push(index);
        }
        self.lifecycle = Lifecycle::Running;
        Ok(())
    }

    /// Shut down initialized modules in reverse startup order.
    /// Stop at the first failure so dependencies remain active, and retain all
    /// modules that have not successfully shut down for a safe retry.
    pub fn shutdown_all(&mut self) -> Result<(), CoreError> {
        if !matches!(self.lifecycle, Lifecycle::Running | Lifecycle::RollbackFailed) {
            return Ok(());
        }
        self.lifecycle_timings.clear();
        let mut failures = Vec::new();
        let mut stopped = Vec::new();
        for index in self.initialized.iter().copied().rev() {
            let id = self.modules[index].id();
            let started = Instant::now();
            let result = self.modules[index].shutdown();
            self.record_timing(id, LifecycleTimingStage::Shutdown, started);
            match result {
                Ok(()) => stopped.push(index),
                Err(error) => {
                    failures.push((id, error.message));
                    break;
                }
            }
        }
        self.initialized.retain(|index| !stopped.contains(index));
        if failures.is_empty() {
            self.lifecycle = Lifecycle::Stopped;
            self.last_failure = None;
            Ok(())
        } else {
            let affected_modules = failures.iter().map(|(id, _)| *id).collect();
            let cause = failures.iter().map(|(id, message)| format!("{id}: {message}")).collect::<Vec<_>>().join("; ");
            self.last_failure = Some(FailureTrace {
                stage: FailureStage::Shutdown,
                failed_module: None,
                cause,
                affected_modules,
                rollback_failures: Vec::new(),
            });
            Err(CoreError::ShutdownFailed { failures })
        }
    }


    /// Recover one failed module and all of its transitive dependents.
    /// Affected modules stop in reverse dependency order and restart in dependency order.
    /// Failed recovery attempts trigger best-effort restoration of the prior running set.
    pub fn recover_module(&mut self, failed_id: &'static str, context: &ModuleContext) -> RecoveryReport {
        let affected_modules = self.affected_dependents(failed_id);
        let unknown = !self.modules.iter().any(|module| module.id() == failed_id);
        if unknown || self.lifecycle != Lifecycle::Running {
            return RecoveryReport {
                failed_module: failed_id,
                affected_modules: if unknown { Vec::new() } else { affected_modules },
                shutdown_failures: Vec::new(),
                reinitialize_failures: vec![(failed_id, if unknown { "Cannot recover an unregistered module".into() } else { "Module manager is not running".into() })],
                rollback_failures: Vec::new(), recovered: false, rolled_back: false,
            };
        }
        self.lifecycle_timings.clear();
        let order = match self.initialization_order() {
            Ok(order) => order,
            Err(error) => return RecoveryReport {
                failed_module: failed_id, affected_modules, shutdown_failures: Vec::new(),
                reinitialize_failures: vec![(failed_id, format!("Dependency plan failed: {error:?}"))],
                rollback_failures: Vec::new(), recovered: false, rolled_back: false,
            },
        };
        let affected: HashSet<usize> = order.iter().copied()
            .filter(|index| affected_modules.contains(&self.modules[*index].id())).collect();
        let was_running: Vec<usize> = self.initialized.iter().copied()
            .filter(|index| affected.contains(index)).collect();
        let mut shutdown_failures = Vec::new();
        let mut stopped = Vec::new();
        for index in was_running.iter().rev().copied() {
            let id = self.modules[index].id();
            let started = Instant::now();
            let result = self.modules[index].shutdown();
            self.record_timing(id, LifecycleTimingStage::Shutdown, started);
            match result {
                Ok(()) => stopped.push(index),
                Err(error) => { shutdown_failures.push((id, error.message)); break; }
            }
        }
        self.initialized.retain(|index| !stopped.contains(index));

        if !shutdown_failures.is_empty() {
            let mut rollback_failures = Vec::new();
            for index in order.iter().copied().filter(|index| stopped.contains(index)) {
                let id = self.modules[index].id();
                let started = Instant::now();
                let result = self.modules[index].initialize(context);
                self.record_timing(id, LifecycleTimingStage::Rollback, started);
                match result { Ok(()) => self.initialized.push(index), Err(error) => rollback_failures.push((id, error.message)) }
            }
            self.initialized.sort_by_key(|index| order.iter().position(|entry| entry == index).unwrap_or(usize::MAX));
            let rolled_back = rollback_failures.is_empty();
            self.last_failure = Some(FailureTrace {
                stage: FailureStage::Rollback, failed_module: Some(failed_id),
                cause: "Recovery shutdown failed".into(), affected_modules: affected_modules.clone(),
                rollback_failures: rollback_failures.clone(),
            });
            return RecoveryReport { failed_module: failed_id, affected_modules, shutdown_failures,
                reinitialize_failures: Vec::new(), rollback_failures, recovered: false, rolled_back };
        }

        let mut reinitialize_failures = Vec::new();
        for index in order.iter().copied().filter(|index| affected.contains(index)) {
            let id = self.modules[index].id();
            let started = Instant::now();
            let result = self.modules[index].initialize(context);
            self.record_timing(id, LifecycleTimingStage::Initialize, started);
            match result {
                Ok(()) => self.initialized.push(index),
                Err(error) => { reinitialize_failures.push((id, error.message)); break; }
            }
        }
        if reinitialize_failures.is_empty() {
            self.initialized.sort_by_key(|index| order.iter().position(|entry| entry == index).unwrap_or(usize::MAX));
            self.last_failure = None;
            return RecoveryReport { failed_module: failed_id, affected_modules, shutdown_failures,
                reinitialize_failures, rollback_failures: Vec::new(), recovered: true, rolled_back: false };
        }

        let mut rollback_failures = Vec::new();
        let mut cleanup_stopped = Vec::new();
        for index in self.initialized.iter().copied().filter(|index| affected.contains(index)).collect::<Vec<_>>().into_iter().rev() {
            let id = self.modules[index].id();
            let started = Instant::now();
            let result = self.modules[index].shutdown();
            self.record_timing(id, LifecycleTimingStage::Rollback, started);
            match result {
                Ok(()) => cleanup_stopped.push(index),
                Err(error) => { rollback_failures.push((id, error.message)); break; }
            }
        }
        // Preserve still-active modules and never initialize them a second time.
        self.initialized.retain(|index| !cleanup_stopped.contains(index));
        let mut restored = Vec::new();
        for index in order.iter().copied().filter(|index| was_running.contains(index) && !self.initialized.contains(index)) {
            let id = self.modules[index].id();
            let started = Instant::now();
            let result = self.modules[index].initialize(context);
            self.record_timing(id, LifecycleTimingStage::Rollback, started);
            match result { Ok(()) => restored.push(index), Err(error) => rollback_failures.push((id, error.message)) }
        }
        self.initialized.extend(restored);
        self.initialized.sort_by_key(|index| order.iter().position(|entry| entry == index).unwrap_or(usize::MAX));
        let rolled_back = rollback_failures.is_empty()
            && self.initialized.iter().filter(|index| affected.contains(index)).count() == was_running.len();
        self.last_failure = Some(FailureTrace {
            stage: FailureStage::Rollback, failed_module: Some(failed_id),
            cause: reinitialize_failures.iter().map(|(id, message)| format!("{id}: {message}")).collect::<Vec<_>>().join("; "),
            affected_modules: affected_modules.clone(), rollback_failures: rollback_failures.clone(),
        });
        RecoveryReport { failed_module: failed_id, affected_modules, shutdown_failures,
            reinitialize_failures, rollback_failures, recovered: false, rolled_back }
    }

    /// Collect normalized health from every registered module.
    pub fn health_report(&self) -> EngineHealthReport {
        let modules: Vec<ModuleHealthSnapshot> = self.modules.iter().map(|module| module.health_snapshot()).collect();
        let state = if modules.is_empty() || modules.iter().any(|m| m.state == ModuleState::Uninitialized) {
            EngineHealthState::Uninitialized
        } else if modules.iter().any(|m| m.state == ModuleState::Failed) {
            EngineHealthState::Failed
        } else if modules.iter().any(|m| m.state == ModuleState::Unavailable) {
            EngineHealthState::Degraded
        } else { EngineHealthState::Healthy };
        EngineHealthReport { state, modules }
    }

    /// Validate registered dependencies without invoking any module callbacks.
    pub fn validate_dependencies(&self) -> DependencyValidationReport {
        let mut report = DependencyValidationReport::default();
        let ids: HashSet<&'static str> = self.modules.iter().map(|module| module.id()).collect();
        for module in &self.modules {
            for dependency in module.dependencies() {
                if !ids.contains(dependency) {
                    report.missing_dependencies.push(DependencyIssue {
                        module: module.id(),
                        dependency,
                    });
                }
            }
        }
        if !report.missing_dependencies.is_empty() {
            return report;
        }

        let mut completed = HashSet::new();
        let mut visiting = HashSet::new();
        let mut cycle_ids = HashSet::new();
        fn visit(
            id: &'static str,
            modules: &[Box<dyn HorizonModule>],
            completed: &mut HashSet<&'static str>,
            visiting: &mut Vec<&'static str>,
            cycle_ids: &mut HashSet<&'static str>,
        ) {
            if completed.contains(id) { return; }
            if let Some(start) = visiting.iter().position(|entry| *entry == id) {
                for member in &visiting[start..] { cycle_ids.insert(*member); }
                return;
            }
            let Some(module) = modules.iter().find(|module| module.id() == id) else { return; };
            visiting.push(id);
            for dependency in module.dependencies() {
                visit(dependency, modules, completed, visiting, cycle_ids);
            }
            visiting.pop();
            completed.insert(id);
        }
        for module in &self.modules {
            visit(module.id(), &self.modules, &mut completed, &mut Vec::new(), &mut cycle_ids);
        }
        report.cycle_modules = self.modules.iter()
            .map(|module| module.id())
            .filter(|id| cycle_ids.contains(id))
            .collect();
        report
    }

    fn initialization_order(&self) -> Result<Vec<usize>, CoreError> {
        let mut indices = HashMap::new();
        for (index, module) in self.modules.iter().enumerate() {
            indices.insert(module.id(), index);
        }

        for module in &self.modules {
            for dependency in module.dependencies() {
                if !indices.contains_key(*dependency) {
                    return Err(CoreError::MissingDependency {
                        module: module.id(),
                        dependency,
                    });
                }
            }
        }

        let mut completed = HashSet::new();
        let mut order = Vec::with_capacity(self.modules.len());
        while order.len() < self.modules.len() {
            let next = self.modules.iter().enumerate().find_map(|(index, module)| {
                if completed.contains(&index) {
                    return None;
                }
                module.dependencies().iter().all(|dependency| {
                    indices.get(*dependency).is_some_and(|dep_index| completed.contains(dep_index))
                }).then_some(index)
            });

            match next {
                Some(index) => {
                    completed.insert(index);
                    order.push(index);
                }
                None => {
                    let blocked = self.modules.iter().enumerate()
                        .find(|(index, _)| !completed.contains(index))
                        .map(|(_, module)| module.id())
                        .unwrap_or(MODULE_ID);
                    return Err(CoreError::DependencyCycle { module: blocked });
                }
            }
        }
        Ok(order)
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::cell::RefCell;
    use std::rc::Rc;

    struct TestModule {
        id: &'static str,
        deps: &'static [&'static str],
        events: Rc<RefCell<Vec<&'static str>>>,
        fail_init: bool,
    }

    impl HorizonModule for TestModule {
        fn id(&self) -> &'static str { self.id }
        fn dependencies(&self) -> &'static [&'static str] { self.deps }
        fn initialize(&mut self, _: &ModuleContext) -> Result<(), ModuleFailure> {
            self.events.borrow_mut().push(self.id);
            if self.fail_init { Err(ModuleFailure::new("test init failure")) } else { Ok(()) }
        }
        fn shutdown(&mut self) -> Result<(), ModuleFailure> {
            self.events.borrow_mut().push(match self.id {
                "graphics" => "stop-graphics",
                "core" => "stop-core",
                "broken" => "stop-broken",
                _ => "stop-other",
            });
            Ok(())
        }
    }

    fn module(id: &'static str, deps: &'static [&'static str], events: &Rc<RefCell<Vec<&'static str>>>) -> TestModule {
        TestModule { id, deps, events: Rc::clone(events), fail_init: false }
    }

    #[test]
    fn health_report_includes_registered_modules() {
        let events = Rc::new(RefCell::new(Vec::new()));
        let mut manager = ModuleManager::new();
        manager.register(module("core", &[], &events)).unwrap();
        let report = manager.health_report();
        assert_eq!(report.state, EngineHealthState::Uninitialized);
        assert_eq!(report.modules.len(), 1);
        assert_eq!(report.modules[0].module_id, "core");
        assert_eq!(report.modules[0].state, ModuleState::Uninitialized);
    }

    #[test]
    fn traces_failed_module_and_transitive_dependents() {
        let events = Rc::new(RefCell::new(Vec::new()));
        let mut manager = ModuleManager::new();
        manager.register(module("core", &[], &events)).unwrap();
        let mut broken = module("bridge", &["core"], &events);
        broken.fail_init = true;
        manager.register(broken).unwrap();
        manager.register(module("graphics", &["bridge"], &events)).unwrap();

        assert!(manager.initialize_all(&ModuleContext::default()).is_err());
        let trace = manager.last_failure_trace().unwrap();
        assert_eq!(trace.stage, FailureStage::Initialize);
        assert_eq!(trace.failed_module, Some("bridge"));
        assert_eq!(trace.affected_modules, vec!["bridge", "graphics"]);
        assert_eq!(trace.cause, "test init failure");
    }

    #[test]
    fn records_initialize_and_shutdown_timings() {
        let events = Rc::new(RefCell::new(Vec::new()));
        let mut manager = ModuleManager::new();
        manager.register(module("core", &[], &events)).unwrap();
        manager.register(module("graphics", &["core"], &events)).unwrap();
        manager.initialize_all(&ModuleContext::default()).unwrap();
        assert_eq!(manager.lifecycle_timings().len(), 2);
        assert!(manager.lifecycle_timings().iter().all(|t| t.stage == LifecycleTimingStage::Initialize));
        manager.shutdown_all().unwrap();
        assert_eq!(manager.lifecycle_timings().len(), 2);
        assert!(manager.lifecycle_timings().iter().all(|t| t.stage == LifecycleTimingStage::Shutdown));
    }

    #[test]
    fn records_failed_initialize_and_rollback_timings() {
        let events = Rc::new(RefCell::new(Vec::new()));
        let mut manager = ModuleManager::new();
        manager.register(module("core", &[], &events)).unwrap();
        let mut broken = module("broken", &["core"], &events);
        broken.fail_init = true;
        manager.register(broken).unwrap();
        assert!(manager.initialize_all(&ModuleContext::default()).is_err());
        assert!(manager.lifecycle_timings().iter().any(|t| t.module_id == "broken" && t.stage == LifecycleTimingStage::Initialize));
        assert!(manager.lifecycle_timings().iter().any(|t| t.module_id == "core" && t.stage == LifecycleTimingStage::Rollback));
    }

    #[test]
    fn dependency_validator_reports_all_missing_edges() {
        let events = Rc::new(RefCell::new(Vec::new()));
        let mut manager = ModuleManager::new();
        manager.register(module("graphics", &["core", "bridge"], &events)).unwrap();
        let report = manager.validate_dependencies();
        assert!(!report.is_valid());
        assert_eq!(report.missing_dependencies.len(), 2);
        assert!(report.missing_dependencies.iter().any(|issue| issue.dependency == "core"));
        assert!(report.missing_dependencies.iter().any(|issue| issue.dependency == "bridge"));
    }

    #[test]
    fn dependency_validator_identifies_every_module_in_cycle() {
        let events = Rc::new(RefCell::new(Vec::new()));
        let mut manager = ModuleManager::new();
        manager.register(module("alpha", &["beta"], &events)).unwrap();
        manager.register(module("beta", &["gamma"], &events)).unwrap();
        manager.register(module("gamma", &["alpha"], &events)).unwrap();
        let report = manager.validate_dependencies();
        assert!(report.missing_dependencies.is_empty());
        assert_eq!(report.cycle_modules, vec!["alpha", "beta", "gamma"]);
        assert!(!report.is_valid());
    }

    #[test]
    fn dependency_validator_accepts_valid_graph() {
        let events = Rc::new(RefCell::new(Vec::new()));
        let mut manager = ModuleManager::new();
        manager.register(module("graphics", &["core"], &events)).unwrap();
        manager.register(module("core", &[], &events)).unwrap();
        assert!(manager.validate_dependencies().is_valid());
    }

    #[test]
    fn module_identity_is_stable() {
        assert_eq!(MODULE_ID, "SJHorizonCore");
    }

    #[test]
    fn remains_uninitialized_until_integrated() {
        assert_eq!(initial_health().state, ModuleState::Uninitialized);
    }

    #[test]
    fn initializes_dependencies_before_dependents_and_shuts_down_in_reverse() {
        let events = Rc::new(RefCell::new(Vec::new()));
        let mut manager = ModuleManager::new();
        manager.register(module("graphics", &["core"], &events)).unwrap();
        manager.register(module("core", &[], &events)).unwrap();

        manager.initialize_all(&ModuleContext { session_id: 7 }).unwrap();
        manager.shutdown_all().unwrap();

        assert_eq!(&*events.borrow(), &["core", "graphics", "stop-graphics", "stop-core"]);
    }

    #[test]
    fn rejects_missing_dependencies() {
        let events = Rc::new(RefCell::new(Vec::new()));
        let mut manager = ModuleManager::new();
        manager.register(module("graphics", &["core"], &events)).unwrap();
        assert_eq!(
            manager.initialize_all(&ModuleContext::default()),
            Err(CoreError::MissingDependency { module: "graphics", dependency: "core" })
        );
    }

    #[test]
    fn rolls_back_started_modules_when_initialization_fails() {
        let events = Rc::new(RefCell::new(Vec::new()));
        let mut manager = ModuleManager::new();
        manager.register(module("core", &[], &events)).unwrap();
        let mut broken = module("broken", &["core"], &events);
        broken.fail_init = true;
        manager.register(broken).unwrap();

        let result = manager.initialize_all(&ModuleContext::default());
        assert!(matches!(result, Err(CoreError::InitializationFailed { module: "broken", .. })));
        assert_eq!(&*events.borrow(), &["core", "broken", "stop-core"]);
    }

    struct RecoverableModule {
        id: &'static str, deps: &'static [&'static str],
        events: Rc<RefCell<Vec<String>>>, fail: Rc<RefCell<bool>>,
    }
    impl HorizonModule for RecoverableModule {
        fn id(&self) -> &'static str { self.id }
        fn dependencies(&self) -> &'static [&'static str] { self.deps }
        fn initialize(&mut self, _: &ModuleContext) -> Result<(), ModuleFailure> {
            self.events.borrow_mut().push(format!("start:{}", self.id));
            if *self.fail.borrow() { Err(ModuleFailure::new("controlled recovery failure")) } else { Ok(()) }
        }
        fn shutdown(&mut self) -> Result<(), ModuleFailure> {
            self.events.borrow_mut().push(format!("stop:{}", self.id)); Ok(())
        }
    }
    fn recoverable(id: &'static str, deps: &'static [&'static str], events: &Rc<RefCell<Vec<String>>>, fail: &Rc<RefCell<bool>>) -> RecoverableModule {
        RecoverableModule { id, deps, events: Rc::clone(events), fail: Rc::clone(fail) }
    }

    #[test]
    fn recovery_restarts_transitive_dependents_in_dependency_order() {
        let events = Rc::new(RefCell::new(Vec::new()));
        let fail = Rc::new(RefCell::new(false));
        let mut manager = ModuleManager::new();
        manager.register(recoverable("graphics", &["bridge"], &events, &fail)).unwrap();
        manager.register(recoverable("core", &[], &events, &fail)).unwrap();
        manager.register(recoverable("bridge", &["core"], &events, &fail)).unwrap();
        manager.initialize_all(&ModuleContext { session_id: 8 }).unwrap();
        events.borrow_mut().clear();
        let report = manager.recover_module("core", &ModuleContext { session_id: 8 });
        assert!(report.recovered);
        assert_eq!(report.affected_modules, vec!["core", "bridge", "graphics"]);
        assert_eq!(&*events.borrow(), &["stop:graphics", "stop:bridge", "stop:core", "start:core", "start:bridge", "start:graphics"]);
    }

    #[test]
    fn failed_reinitialization_reports_failed_restore() {
        let events = Rc::new(RefCell::new(Vec::new()));
        let fail = Rc::new(RefCell::new(false));
        let mut manager = ModuleManager::new();
        manager.register(recoverable("core", &[], &events, &fail)).unwrap();
        manager.register(recoverable("bridge", &["core"], &events, &fail)).unwrap();
        manager.initialize_all(&ModuleContext::default()).unwrap();
        events.borrow_mut().clear();
        *fail.borrow_mut() = true;
        let report = manager.recover_module("core", &ModuleContext::default());
        assert!(!report.recovered);
        assert!(!report.rolled_back);
        assert_eq!(report.reinitialize_failures[0].0, "core");
        assert_eq!(report.rollback_failures[0].0, "core");
        assert!(manager.initialized.is_empty());
        assert_eq!(&*events.borrow(), &["stop:bridge", "stop:core", "start:core", "start:core"]);
    }

    struct CleanupFailureModule {
        id: &'static str, deps: &'static [&'static str],
        events: Rc<RefCell<Vec<String>>>, initialize_calls: usize, shutdown_calls: usize,
        fail_initialize_on: usize, fail_shutdown_on: usize,
    }
    impl HorizonModule for CleanupFailureModule {
        fn id(&self) -> &'static str { self.id }
        fn dependencies(&self) -> &'static [&'static str] { self.deps }
        fn initialize(&mut self, _: &ModuleContext) -> Result<(), ModuleFailure> {
            self.initialize_calls += 1;
            self.events.borrow_mut().push(format!("start:{}", self.id));
            if self.initialize_calls == self.fail_initialize_on { Err(ModuleFailure::new("deterministic initialize failure")) } else { Ok(()) }
        }
        fn shutdown(&mut self) -> Result<(), ModuleFailure> {
            self.shutdown_calls += 1;
            self.events.borrow_mut().push(format!("stop:{}", self.id));
            if self.shutdown_calls == self.fail_shutdown_on { Err(ModuleFailure::new("deterministic shutdown failure")) } else { Ok(()) }
        }
    }

    #[test]
    fn failed_rollback_shutdown_keeps_module_tracked_as_active() {
        let events = Rc::new(RefCell::new(Vec::new()));
        let mut manager = ModuleManager::new();
        manager.register(CleanupFailureModule {
            id: "core", deps: &[], events: Rc::clone(&events),
            initialize_calls: 0, shutdown_calls: 0, fail_initialize_on: usize::MAX, fail_shutdown_on: 2,
        }).unwrap();
        manager.register(CleanupFailureModule {
            id: "bridge", deps: &["core"], events: Rc::clone(&events),
            initialize_calls: 0, shutdown_calls: 0, fail_initialize_on: 2, fail_shutdown_on: usize::MAX,
        }).unwrap();
        manager.initialize_all(&ModuleContext::default()).unwrap();
        events.borrow_mut().clear();
        let report = manager.recover_module("core", &ModuleContext::default());
        assert!(!report.recovered);
        assert!(!report.rolled_back);
        assert_eq!(report.reinitialize_failures[0].0, "bridge");
        assert_eq!(report.rollback_failures[0].0, "core");
        assert_eq!(manager.initialized.len(), 1);
        assert_eq!(manager.modules[manager.initialized[0]].id(), "core");
        assert_eq!(&*events.borrow(), &["stop:bridge", "stop:core", "start:core", "start:bridge", "stop:core"]);
    }

    #[test]
    fn failed_initialization_rollback_preserves_active_modules_for_retry() {
        let events = Rc::new(RefCell::new(Vec::new()));
        let mut manager = ModuleManager::new();
        manager.register(CleanupFailureModule {
            id: "core", deps: &[], events: Rc::clone(&events),
            initialize_calls: 0, shutdown_calls: 0, fail_initialize_on: usize::MAX, fail_shutdown_on: 1,
        }).unwrap();
        manager.register(CleanupFailureModule {
            id: "broken", deps: &["core"], events: Rc::clone(&events),
            initialize_calls: 0, shutdown_calls: 0, fail_initialize_on: 1, fail_shutdown_on: usize::MAX,
        }).unwrap();

        let result = manager.initialize_all(&ModuleContext::default());
        assert!(matches!(result, Err(CoreError::InitializationFailed { module: "broken", .. })));
        assert_eq!(manager.initialized.len(), 1);
        assert_eq!(manager.modules[manager.initialized[0]].id(), "core");
        assert_eq!(manager.lifecycle, Lifecycle::RollbackFailed);

        manager.shutdown_all().unwrap();
        assert!(manager.initialized.is_empty());
        assert_eq!(manager.lifecycle, Lifecycle::Stopped);
        assert_eq!(&*events.borrow(), &["start:core", "start:broken", "stop:core", "stop:core"]);
    }

    #[test]
    fn shutdown_failure_preserves_active_modules_for_safe_retry() {
        let events = Rc::new(RefCell::new(Vec::new()));
        let mut manager = ModuleManager::new();
        manager.register(CleanupFailureModule {
            id: "core", deps: &[], events: Rc::clone(&events),
            initialize_calls: 0, shutdown_calls: 0, fail_initialize_on: usize::MAX, fail_shutdown_on: usize::MAX,
        }).unwrap();
        manager.register(CleanupFailureModule {
            id: "bridge", deps: &["core"], events: Rc::clone(&events),
            initialize_calls: 0, shutdown_calls: 0, fail_initialize_on: usize::MAX, fail_shutdown_on: 1,
        }).unwrap();
        manager.initialize_all(&ModuleContext::default()).unwrap();
        events.borrow_mut().clear();

        assert_eq!(
            manager.shutdown_all(),
            Err(CoreError::ShutdownFailed { failures: vec![("bridge", "deterministic shutdown failure".into())] })
        );
        assert_eq!(manager.initialized.len(), 2);
        assert_eq!(&*events.borrow(), &["stop:bridge"]);

        manager.shutdown_all().unwrap();
        assert!(manager.initialized.is_empty());
        assert_eq!(&*events.borrow(), &["stop:bridge", "stop:bridge", "stop:core"]);
    }

    #[test]
    fn recovery_rejects_unknown_module_without_callbacks() {
        let events = Rc::new(RefCell::new(Vec::new()));
        let fail = Rc::new(RefCell::new(false));
        let mut manager = ModuleManager::new();
        manager.register(recoverable("core", &[], &events, &fail)).unwrap();
        manager.initialize_all(&ModuleContext::default()).unwrap();
        events.borrow_mut().clear();
        let report = manager.recover_module("missing", &ModuleContext::default());
        assert!(!report.recovered);
        assert!(report.affected_modules.is_empty());
        assert!(events.borrow().is_empty());
    }

    #[test]
    fn rejects_duplicate_module_ids() {
        let events = Rc::new(RefCell::new(Vec::new()));
        let mut manager = ModuleManager::new();
        manager.register(module("core", &[], &events)).unwrap();
        assert_eq!(manager.register(module("core", &[], &events)), Err(CoreError::DuplicateModule { id: "core" }));
    }
}
