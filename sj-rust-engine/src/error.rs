use std::fmt;
use std::io;

#[derive(Debug)]
pub enum EngineError {
    Io(io::Error),
    InvalidConfig(String),
    MissingRuntime(String),
    MissingLibrary(String),
    LaunchFailed(String),
}

impl fmt::Display for EngineError {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        match self {
            EngineError::Io(err) => write!(f, "I/O error: {}", err),
            EngineError::InvalidConfig(msg) => {
                write!(f, "Invalid configuration: {}", msg)
            }
            EngineError::MissingRuntime(msg) => {
                write!(f, "Missing Java runtime: {}", msg)
            }
            EngineError::MissingLibrary(msg) => {
                write!(f, "Missing library: {}", msg)
            }
            EngineError::LaunchFailed(msg) => {
                write!(f, "Launch failed: {}", msg)
            }
        }
    }
}

impl std::error::Error for EngineError {}

impl From<io::Error> for EngineError {
    fn from(err: io::Error) -> Self {
        EngineError::Io(err)
    }
}
