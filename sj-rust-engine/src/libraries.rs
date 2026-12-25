use crate::error::EngineError;
use std::path::{Path, PathBuf};

#[derive(Debug, Clone)]
pub struct LibraryManager {
    pub library_dir: PathBuf,
}

impl LibraryManager {
    pub fn new(library_dir: PathBuf) -> Self {
        Self { library_dir }
    }

    pub fn validate(&self, library: &Path) -> Result<(), EngineError> {
        let full_path = self.library_dir.join(library);

        if !full_path.is_file() {
            return Err(EngineError::MissingLibrary(
                full_path.display().to_string(),
            ));
        }

        Ok(())
    }
}
