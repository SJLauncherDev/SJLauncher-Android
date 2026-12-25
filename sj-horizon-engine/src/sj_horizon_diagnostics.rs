//! SJHorizonDiagnostics lifecycle adapter contract.
//! Concrete log collection and crash reporting are supplied by a platform backend.

use crate::sj_horizon_core::{FailureStage, FailureTrace, DependencyValidationReport, HorizonModule, LifecycleTiming, LifecycleTimingStage, ModuleContext, ModuleFailure};

pub const MODULE_ID: &str = "SJHorizonDiagnostics";

#[derive(Clone, Copy, Debug, Eq, PartialEq)]
pub enum ModuleState { Uninitialized, Ready, Unavailable, Failed }

#[derive(Clone, Debug, Eq, PartialEq)]
pub struct ModuleHealth { pub state: ModuleState, pub detail: String }


/// Render dependency graph validation findings for the diagnostics screen.
pub fn format_dependency_report(report: &DependencyValidationReport) -> String {
    if report.is_valid() {
        return "Horizon dependency graph: valid.".into();
    }
    let mut output = String::from("Horizon dependency graph: invalid.");
    for issue in &report.missing_dependencies {
        output.push_str(&format!("\\n- Missing dependency: {} requires {}", issue.module, issue.dependency));
    }
    if !report.cycle_modules.is_empty() {
        output.push_str(&format!("\\n- Circular dependency involves: {}", report.cycle_modules.join(", ")));
    }
    output
}

/// Convert a core failure trace into a compact diagnostics entry.
pub fn format_failure_trace(trace: &FailureTrace) -> String {
    let stage = match trace.stage {
        FailureStage::Initialize => "initialize",
        FailureStage::Rollback => "rollback",
        FailureStage::Shutdown => "shutdown",
    };
    let module = trace.failed_module.unwrap_or("multiple modules");
    let affected = if trace.affected_modules.is_empty() {
        "none".to_string()
    } else {
        trace.affected_modules.join(", ")
    };
    let mut output = format!("Horizon {stage} failure in {module}: {}. Affected modules: {affected}.", trace.cause);
    if !trace.rollback_failures.is_empty() {
        let rollback = trace.rollback_failures.iter()
            .map(|(id, message)| format!("{id}: {message}"))
            .collect::<Vec<_>>().join("; ");
        output.push_str(&format!(" Rollback failures: {rollback}."));
    }
    output
}


/// Render a targeted module recovery outcome for logs and diagnostics UI.
pub fn format_recovery_report(report: &crate::sj_horizon_core::RecoveryReport) -> String {
    let status = if report.recovered { "recovered" } else if report.rolled_back { "failed; previous state restored" } else { "failed; restoration incomplete" };
    let mut output = format!(
        "Horizon recovery for {}: {}. Affected modules: {}.",
        report.failed_module, status,
        if report.affected_modules.is_empty() { "none".into() } else { report.affected_modules.join(", ") }
    );
    for (id, message) in &report.shutdown_failures {
        output.push_str(&format!(" Shutdown failure [{id}]: {message}."));
    }
    for (id, message) in &report.reinitialize_failures {
        output.push_str(&format!(" Reinitialization failure [{id}]: {message}."));
    }
    for (id, message) in &report.rollback_failures {
        output.push_str(&format!(" Rollback failure [{id}]: {message}."));
    }
    output
}

/// Format per-module lifecycle durations and identify the slowest callback.
pub fn format_lifecycle_timings(timings: &[LifecycleTiming]) -> String {
    if timings.is_empty() { return "Horizon lifecycle timings: no callbacks recorded.".into(); }
    let mut output = String::from("Horizon lifecycle timings:");
    for timing in timings {
        let stage = match timing.stage {
            LifecycleTimingStage::Initialize => "initialize",
            LifecycleTimingStage::Rollback => "rollback",
            LifecycleTimingStage::Shutdown => "shutdown",
        };
        output.push_str(&format!("\n- {}: {} = {} µs", timing.module_id, stage, timing.duration_micros));
    }
    if let Some(slowest) = timings.iter().max_by_key(|timing| timing.duration_micros) {
        output.push_str(&format!("\nSlowest callback: {} ({} µs)", slowest.module_id, slowest.duration_micros));
    }
    output
}

/// Platform backend for session-scoped diagnostics collection.
pub trait DiagnosticsBackend {
    fn start_diagnostics(&mut self, session_id: u64) -> Result<(), ModuleFailure>;
    fn stop_diagnostics(&mut self) -> Result<(), ModuleFailure>;
}

/// Owns diagnostics collection for one Horizon session.
pub struct SJHorizonDiagnosticsModule<B> {
    backend: B,
    session_id: Option<u64>,
    health: ModuleHealth,
}

impl<B: DiagnosticsBackend> SJHorizonDiagnosticsModule<B> {
    pub fn new(backend: B) -> Self {
        Self {
            backend,
            session_id: None,
            health: ModuleHealth {
                state: ModuleState::Uninitialized,
                detail: "Diagnostics have not been initialized".into(),
            },
        }
    }

    pub fn health(&self) -> &ModuleHealth { &self.health }
    pub fn backend(&self) -> &B { &self.backend }
}

impl<B: DiagnosticsBackend> HorizonModule for SJHorizonDiagnosticsModule<B> {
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
            return Err(ModuleFailure::new("Diagnostics are already initialized"));
        }
        match self.backend.start_diagnostics(context.session_id) {
            Ok(()) => {
                self.session_id = Some(context.session_id);
                self.health = ModuleHealth {
                    state: ModuleState::Ready,
                    detail: format!("Diagnostics ready for session {}", context.session_id),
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
        match self.backend.stop_diagnostics() {
            Ok(()) => {
                self.session_id = None;
                self.health = ModuleHealth {
                    state: ModuleState::Unavailable,
                    detail: "Diagnostics stopped".into(),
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
    use std::{cell::RefCell, rc::Rc};

    struct FakeBackend(Rc<RefCell<Vec<String>>>);
    impl DiagnosticsBackend for FakeBackend {
        fn start_diagnostics(&mut self, session_id: u64) -> Result<(), ModuleFailure> {
            self.0.borrow_mut().push(format!("start:{session_id}"));
            Ok(())
        }
        fn stop_diagnostics(&mut self) -> Result<(), ModuleFailure> {
            self.0.borrow_mut().push("stop".into());
            Ok(())
        }
    }

    #[test]
    fn formats_failure_trace_with_affected_modules_and_rollback_errors() {
        use crate::sj_horizon_core::{FailureStage, FailureTrace};
        let trace = FailureTrace {
            stage: FailureStage::Initialize,
            failed_module: Some("SJHorizonBridge"),
            cause: "JNI attach failed".into(),
            affected_modules: vec!["SJHorizonBridge", "SJHorizonGraphics"],
            rollback_failures: vec![("SJStarlingHost", "stop failed".into())],
        };
        let output = format_failure_trace(&trace);
        assert!(output.contains("SJHorizonBridge"));
        assert!(output.contains("SJHorizonGraphics"));
        assert!(output.contains("JNI attach failed"));
        assert!(output.contains("stop failed"));
    }

    #[test]
    fn formats_dependency_validation_findings() {
        use crate::sj_horizon_core::{DependencyIssue, DependencyValidationReport};
        let report = DependencyValidationReport {
            missing_dependencies: vec![DependencyIssue { module: "SJHorizonGraphics", dependency: "SJHorizonBridge" }],
            cycle_modules: vec!["ModuleA", "ModuleB"],
        };
        let output = format_dependency_report(&report);
        assert!(output.contains("SJHorizonGraphics requires SJHorizonBridge"));
        assert!(output.contains("ModuleA, ModuleB"));
    }

    #[test]
    fn formats_recovery_status_and_failure_details() {
        use crate::sj_horizon_core::RecoveryReport;
        let report = RecoveryReport {
            failed_module: "SJHorizonBridge",
            affected_modules: vec!["SJHorizonBridge", "SJHorizonGraphics"],
            shutdown_failures: Vec::new(),
            reinitialize_failures: vec![("SJHorizonBridge", "JNI unavailable".into())],
            rollback_failures: vec![("SJHorizonCore", "restore failed".into())],
            recovered: false,
            rolled_back: false,
        };
        let output = format_recovery_report(&report);
        assert!(output.contains("restoration incomplete"));
        assert!(output.contains("SJHorizonGraphics"));
        assert!(output.contains("JNI unavailable"));
        assert!(output.contains("restore failed"));
    }

    #[test]
    fn formats_lifecycle_timings_and_slowest_callback() {
        let timings = vec![
            LifecycleTiming { module_id: "SJHorizonCore", stage: LifecycleTimingStage::Initialize, duration_micros: 12 },
            LifecycleTiming { module_id: "SJHorizonGraphics", stage: LifecycleTimingStage::Initialize, duration_micros: 45 },
        ];
        let output = format_lifecycle_timings(&timings);
        assert!(output.contains("SJHorizonCore: initialize = 12 µs"));
        assert!(output.contains("Slowest callback: SJHorizonGraphics (45 µs)"));
    }

    #[test]
    fn declares_core_dependency() {
        let module = SJHorizonDiagnosticsModule::new(FakeBackend(Rc::new(RefCell::new(Vec::new()))));
        assert_eq!(module.dependencies(), &["SJHorizonCore"]);
    }

    #[test]
    fn starts_and_stops_session_backend() {
        let events = Rc::new(RefCell::new(Vec::new()));
        let mut module = SJHorizonDiagnosticsModule::new(FakeBackend(Rc::clone(&events)));
        module.initialize(&ModuleContext { session_id: 73 }).unwrap();
        assert_eq!(module.health().state, ModuleState::Ready);
        module.shutdown().unwrap();
        assert_eq!(module.health().state, ModuleState::Unavailable);
        assert_eq!(&*events.borrow(), &["start:73", "stop"]);
    }

    #[test]
    fn reports_backend_start_failure() {
        struct BrokenBackend;
        impl DiagnosticsBackend for BrokenBackend {
            fn start_diagnostics(&mut self, _: u64) -> Result<(), ModuleFailure> {
                Err(ModuleFailure::new("diagnostics unavailable"))
            }
            fn stop_diagnostics(&mut self) -> Result<(), ModuleFailure> { Ok(()) }
        }
        let mut module = SJHorizonDiagnosticsModule::new(BrokenBackend);
        assert!(module.initialize(&ModuleContext::default()).is_err());
        assert_eq!(module.health().state, ModuleState::Failed);
    }

    #[test]
    fn rejects_duplicate_initialization() {
        let events = Rc::new(RefCell::new(Vec::new()));
        let mut module = SJHorizonDiagnosticsModule::new(FakeBackend(events));
        module.initialize(&ModuleContext { session_id: 73 }).unwrap();
        assert!(module.initialize(&ModuleContext { session_id: 74 }).is_err());
    }
}
