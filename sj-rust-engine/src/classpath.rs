use crate::error::EngineError;
use std::path::{Path, PathBuf};

#[derive(Debug, Clone, Default)]
pub struct Classpath {
    entries: Vec<PathBuf>,
}

impl Classpath {
    pub fn new() -> Self {
        Self::default()
    }

    pub fn add(&mut self, path: PathBuf) -> Result<(), EngineError> {
        if !path.is_file() {
            return Err(EngineError::MissingLibrary(
                path.display().to_string(),
            ));
        }

        if !self.entries.contains(&path) {
            self.entries.push(path);
        }

        Ok(())
    }

    pub fn entries(&self) -> &[PathBuf] {
        &self.entries
    }

    pub fn to_string(&self) -> Result<String, EngineError> {
        let separator = if cfg!(windows) { ";" } else { ":" };

        let paths: Vec<String> = self
            .entries
            .iter()
            .map(|path| path.to_string_lossy().into_owned())
            .collect();

        Ok(paths.join(separator))
    }

    pub fn contains(&self, path: &Path) -> bool {
        self.entries.iter().any(|entry| entry == path)
    }
}
