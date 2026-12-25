//! Declarative module registry for the SJ Horizon subsystem graph.
//! Concrete Android/Starling adapters register their implementations with ModuleManager.

use std::collections::{HashMap, HashSet};

use crate::sj_horizon_core::{CoreError, HorizonModule, ModuleContext, ModuleManager};

#[derive(Clone, Copy, Debug, Eq, PartialEq)]
pub struct ModuleSpec {
    pub id: &'static str,
    pub dependencies: &'static [&'static str],
    pub required: bool,
}

pub const STANDARD_MODULES: &[ModuleSpec] = &[
    ModuleSpec { id: "SJHorizonCore", dependencies: &[], required: true },
    ModuleSpec { id: "SJStarlingHost", dependencies: &["SJHorizonCore"], required: true },
    ModuleSpec { id: "SJHorizonBridge", dependencies: &["SJHorizonCore", "SJStarlingHost"], required: true },
    ModuleSpec { id: "SJHorizonRuntime", dependencies: &["SJHorizonCore"], required: true },
    ModuleSpec { id: "SJHorizonNetwork", dependencies: &["SJHorizonRuntime"], required: true },
    ModuleSpec { id: "SJHorizonAssets", dependencies: &["SJHorizonNetwork"], required: true },
    ModuleSpec { id: "SJHorizonGraphics", dependencies: &["SJHorizonBridge"], required: true },
    ModuleSpec { id: "SJHorizonInput", dependencies: &["SJHorizonBridge"], required: true },
    ModuleSpec { id: "SJHorizonModAPI", dependencies: &["SJHorizonRuntime", "SJHorizonAssets"], required: false },
    ModuleSpec { id: "SJHorizonCompatibility", dependencies: &["SJHorizonModAPI", "SJHorizonGraphics"], required: false },
    ModuleSpec { id: "SJHorizonDiagnostics", dependencies: &["SJHorizonCore"], required: true },
];

#[derive(Clone, Debug, Eq, PartialEq)]
pub enum RegistryError {
    DuplicateId(&'static str),
    MissingDependency { module: &'static str, dependency: &'static str },
    DependencyCycle(&'static str),
    UnknownModule(&'static str),
    MissingRequiredModule(&'static str),
    MissingRegisteredDependency { module: &'static str, dependency: &'static str },
}

/// Return the stable dependency-respecting startup order.
pub fn initialization_plan(specs: &[ModuleSpec]) -> Result<Vec<&'static str>, RegistryError> {
    let mut indices = HashMap::new();
    for (index, spec) in specs.iter().enumerate() {
        if indices.insert(spec.id, index).is_some() {
            return Err(RegistryError::DuplicateId(spec.id));
        }
    }

    for spec in specs {
        for dependency in spec.dependencies {
            if !indices.contains_key(*dependency) {
                return Err(RegistryError::MissingDependency {
                    module: spec.id,
                    dependency,
                });
            }
        }
    }

    let mut completed = HashSet::new();
    let mut ordered = Vec::with_capacity(specs.len());
    while ordered.len() < specs.len() {
        let next = specs.iter().enumerate().find_map(|(index, spec)| {
            if completed.contains(&index) {
                return None;
            }
            spec.dependencies.iter().all(|dependency| {
                indices.get(*dependency).is_some_and(|dep_index| completed.contains(dep_index))
            }).then_some(index)
        });

        match next {
            Some(index) => {
                completed.insert(index);
                ordered.push(specs[index].id);
            }
            None => {
                let blocked = specs.iter().enumerate()
                    .find(|(index, _)| !completed.contains(index))
                    .map(|(_, spec)| spec.id)
                    .unwrap_or("SJHorizonCore");
                return Err(RegistryError::DependencyCycle(blocked));
            }
        }
    }
    Ok(ordered)
}


/// Validate that each registered module belongs to the standard registry and
/// that its declared dependencies are also registered.
pub fn validate_manager_registration(manager: &ModuleManager) -> Result<(), RegistryError> {
    let registered = manager.module_ids();
    for spec in STANDARD_MODULES.iter().filter(|spec| spec.required) {
        if !registered.contains(&spec.id) {
            return Err(RegistryError::MissingRequiredModule(spec.id));
        }
    }
    for id in &registered {
        let spec = STANDARD_MODULES.iter().find(|spec| spec.id == *id)
            .ok_or(RegistryError::UnknownModule(id))?;
        let actual = manager.module_dependencies(id).unwrap_or(&[]);
        if actual != spec.dependencies {
            return Err(RegistryError::MissingRegisteredDependency {
                module: spec.id,
                dependency: spec.dependencies.iter()
                    .find(|dependency| !actual.contains(dependency))
                    .copied().unwrap_or(spec.id),
            });
        }
        for dependency in spec.dependencies {
            if !registered.contains(dependency) {
                return Err(RegistryError::MissingRegisteredDependency {
                    module: spec.id,
                    dependency,
                });
            }
        }
    }
    Ok(())
}

/// Validate the standard registry, then delegate lifecycle ordering and
/// rollback to SJHorizonCore's ModuleManager.
pub fn initialize_registered_modules(
    manager: &mut ModuleManager,
    context: &ModuleContext,
) -> Result<(), RegisteredInitializationError> {
    validate_manager_registration(manager).map_err(RegisteredInitializationError::Registry)?;
    manager.initialize_all(context).map_err(RegisteredInitializationError::Core)
}

#[derive(Clone, Debug, Eq, PartialEq)]
pub enum RegisteredInitializationError {
    Registry(RegistryError),
    Core(CoreError),
}

pub fn standard_initialization_plan() -> Result<Vec<&'static str>, RegistryError> {
    initialization_plan(STANDARD_MODULES)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn standard_graph_has_all_eleven_modules() {
        assert_eq!(STANDARD_MODULES.len(), 11);
        assert_eq!(standard_initialization_plan().unwrap().len(), 11);
    }

    #[test]
    fn dependencies_precede_dependents() {
        let order = standard_initialization_plan().unwrap();
        for spec in STANDARD_MODULES {
            let module_index = order.iter().position(|id| *id == spec.id).unwrap();
            for dependency in spec.dependencies {
                let dependency_index = order.iter().position(|id| id == dependency).unwrap();
                assert!(dependency_index < module_index);
            }
        }
    }

    #[test]
    fn reports_missing_dependency() {
        let specs = [ModuleSpec { id: "graphics", dependencies: &["bridge"], required: true }];
        assert_eq!(
            initialization_plan(&specs),
            Err(RegistryError::MissingDependency { module: "graphics", dependency: "bridge" })
        );
    }

    #[test]
    fn reports_dependency_cycle() {
        let specs = [
            ModuleSpec { id: "a", dependencies: &["b"], required: true },
            ModuleSpec { id: "b", dependencies: &["a"], required: true },
        ];
        assert!(matches!(initialization_plan(&specs), Err(RegistryError::DependencyCycle(_))));
    }


    struct RegistryTestModule {
        id: &'static str,
        dependencies: &'static [&'static str],
    }
    impl HorizonModule for RegistryTestModule {
        fn id(&self) -> &'static str { self.id }
        fn dependencies(&self) -> &'static [&'static str] { self.dependencies }
        fn initialize(&mut self, _: &ModuleContext) -> Result<(), crate::sj_horizon_core::ModuleFailure> { Ok(()) }
        fn shutdown(&mut self) -> Result<(), crate::sj_horizon_core::ModuleFailure> { Ok(()) }
    }

    #[test]
    fn rejects_incomplete_required_module_set() {
        let mut manager = ModuleManager::new();
        manager.register(RegistryTestModule { id: "SJHorizonCore", dependencies: &[] }).unwrap();
        assert_eq!(
            validate_manager_registration(&manager),
            Err(RegistryError::MissingRequiredModule("SJStarlingHost"))
        );
    }

    #[test]
    fn rejects_empty_manager() {
        let manager = ModuleManager::new();
        assert_eq!(
            validate_manager_registration(&manager),
            Err(RegistryError::MissingRequiredModule("SJHorizonCore"))
        );
    }

    #[test]
    fn rejects_registered_module_with_missing_dependency() {
        let mut manager = ModuleManager::new();
        manager.register(RegistryTestModule {
            id: "SJHorizonBridge",
            dependencies: &["SJHorizonCore", "SJStarlingHost"],
        }).unwrap();
        assert_eq!(
            validate_manager_registration(&manager),
            Err(RegistryError::MissingRegisteredDependency {
                module: "SJHorizonBridge",
                dependency: "SJHorizonCore",
            })
        );
    }

    #[test]
    fn rejects_modules_outside_standard_registry() {
        let mut manager = ModuleManager::new();
        manager.register(RegistryTestModule { id: "NotAHorizonModule", dependencies: &[] }).unwrap();
        assert_eq!(
            validate_manager_registration(&manager),
            Err(RegistryError::UnknownModule("NotAHorizonModule"))
        );
    }

    #[test]
    fn reports_duplicate_ids() {
        let specs = [
            ModuleSpec { id: "core", dependencies: &[], required: true },
            ModuleSpec { id: "core", dependencies: &[], required: true },
        ];
        assert_eq!(initialization_plan(&specs), Err(RegistryError::DuplicateId("core")));
    }
}
