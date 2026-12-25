use crate::config::EngineConfig;
use crate::error::EngineError;
use std::path::Path;

pub struct SJEngine {
    config: EngineConfig,
}

impl SJEngine {
    pub fn new(config: EngineConfig) -> Self {
        Self { config }
    }

    pub fn config(&self) -> &EngineConfig {
        &self.config
    }

    pub fn validate(&self) -> Result<(), EngineError> {
        if !self.config.game_dir.is_dir() {
            return Err(EngineError::InvalidConfig(
                "Game directory does not exist".to_string(),
            ));
        }

        if !self.config.java_home.is_dir() {
            return Err(EngineError::MissingRuntime(
                "Java home directory does not exist".to_string(),
            ));
        }

        let java_path = if cfg!(windows) {
            self.config.java_home.join("bin").join("java.exe")
        } else {
            self.config.java_home.join("bin").join("java")
        };

        if !java_path.is_file() {
            return Err(EngineError::MissingRuntime(
                format!("Java executable not found: {}", java_path.display()),
            ));
        }

        if !self.config.natives_dir.is_dir() {
            return Err(EngineError::InvalidConfig(
                "Natives directory does not exist".to_string(),
            ));
        }

        if self.config.version.trim().is_empty() {
            return Err(EngineError::InvalidConfig(
                "Minecraft version is empty".to_string(),
            ));
        }

        if self.config.renderer.trim().is_empty() {
            return Err(EngineError::InvalidConfig(
                "Renderer is not selected".to_string(),
            ));
        }

        Ok(())
    }

    pub fn path_exists(path: &Path) -> bool {
        path.exists()
    }
}
