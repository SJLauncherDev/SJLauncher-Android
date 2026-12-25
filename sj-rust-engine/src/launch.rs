use crate::classpath::Classpath;
use crate::config::EngineConfig;
use crate::error::EngineError;
use crate::runtime::JavaRuntime;
use std::path::PathBuf;

#[derive(Debug, Clone)]
pub struct LaunchPlan {
    pub java_executable: PathBuf,
    pub game_directory: PathBuf,
    pub natives_directory: PathBuf,
    pub classpath: String,
    pub version: String,
    pub renderer: String,
}

impl LaunchPlan {
    pub fn build(
        config: &EngineConfig,
        runtime: &JavaRuntime,
        classpath: &Classpath,
    ) -> Result<Self, EngineError> {
        if !config.game_dir.is_dir() {
            return Err(EngineError::InvalidConfig(
                "Game directory does not exist".into(),
            ));
        }

        if !config.natives_dir.is_dir() {
            return Err(EngineError::InvalidConfig(
                "Natives directory does not exist".into(),
            ));
        }

        Ok(Self {
            java_executable: runtime.executable.clone(),
            game_directory: config.game_dir.clone(),
            natives_directory: config.natives_dir.clone(),
            classpath: classpath.to_string()?,
            version: config.version.clone(),
            renderer: config.renderer.clone(),
        })
    }
}
