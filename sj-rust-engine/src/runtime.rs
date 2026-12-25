//! Java runtime discovery and validation for SJ Launcher.
//!
//! This module locates an already-installed Java runtime. It does not download,
//! install, or start Minecraft; the launch layer must still build JVM arguments
//! and invoke the platform-specific Java/JVM bridge.

use crate::error::EngineError;
use std::fs;
use std::path::{Path, PathBuf};

#[derive(Debug, Clone)]
pub struct JavaRuntime {
    /// Root directory of the selected JRE/JDK.
    pub home: PathBuf,
    /// Java launcher executable (`bin/java` or `bin/java.exe`).
    pub executable: PathBuf,
    /// Optional HotSpot JVM shared library, when present in this runtime.
    /// Some Android launcher runtimes use a separate JNI loading mechanism,
    /// so this is deliberately optional.
    pub jvm_library: Option<PathBuf>,
}

impl JavaRuntime {
    /// Discover a runtime at an exact Java home directory.
    ///
    /// Expected layout: `<java_home>/bin/java` (or `java.exe` on Windows).
    /// The executable must exist and be executable on Unix-like systems.
    pub fn discover(java_home: &Path) -> Result<Self, EngineError> {
        if !java_home.is_dir() {
            return Err(EngineError::MissingRuntime(format!(
                "Java home directory does not exist: {}",
                java_home.display()
            )));
        }

        let executable = Self::java_executable_path(java_home);
        if !executable.is_file() {
            return Err(EngineError::MissingRuntime(format!(
                "Java executable not found: {}",
                executable.display()
            )));
        }

        if !Self::is_executable(&executable)? {
            return Err(EngineError::MissingRuntime(format!(
                "Java executable does not have execute permission: {}",
                executable.display()
            )));
        }

        let jvm_library = Self::find_jvm_library(java_home);

        Ok(Self {
            home: java_home.to_path_buf(),
            executable,
            jvm_library,
        })
    }

    /// Try multiple known runtime homes in order and return the first usable one.
    /// Pass paths such as `files/runtime/java-21` or `files/jre/21` from Java.
    pub fn discover_auto(runtime_homes: &[PathBuf]) -> Result<Self, EngineError> {
        let mut failures = Vec::new();

        for home in runtime_homes {
            match Self::discover(home) {
                Ok(runtime) => return Ok(runtime),
                Err(error) => failures.push(error.to_string()),
            }
        }

        Err(EngineError::MissingRuntime(if failures.is_empty() {
            "No Java runtime locations were supplied".to_string()
        } else {
            format!("No usable Java runtime found. {}", failures.join("; "))
        }))
    }

    /// Re-check the runtime immediately before constructing a launch plan.
    pub fn validate(&self) -> Result<(), EngineError> {
        if !self.home.is_dir() {
            return Err(EngineError::MissingRuntime(format!(
                "Java home is unavailable: {}",
                self.home.display()
            )));
        }

        if !self.executable.is_file() || !Self::is_executable(&self.executable)? {
            return Err(EngineError::MissingRuntime(format!(
                "Java executable is unavailable or not executable: {}",
                self.executable.display()
            )));
        }

        if let Some(path) = &self.jvm_library {
            if !path.is_file() {
                return Err(EngineError::MissingRuntime(format!(
                    "JVM library is unavailable: {}",
                    path.display()
                )));
            }
        }

        Ok(())
    }

    /// Return the detected JVM shared library, if this runtime contains one.
    pub fn jvm_library(&self) -> Option<&Path> {
        self.jvm_library.as_deref()
    }

    /// Return the Java home directory.
    pub fn home(&self) -> &Path {
        &self.home
    }

    /// Return the Java launcher executable.
    pub fn executable(&self) -> &Path {
        &self.executable
    }

    fn java_executable_path(java_home: &Path) -> PathBuf {
        if cfg!(windows) {
            java_home.join("bin").join("java.exe")
        } else {
            java_home.join("bin").join("java")
        }
    }

    fn is_executable(path: &Path) -> Result<bool, EngineError> {
        #[cfg(unix)]
        {
            use std::os::unix::fs::PermissionsExt;
            let metadata = fs::metadata(path)?;
            Ok(metadata.permissions().mode() & 0o111 != 0)
        }

        #[cfg(not(unix))]
        {
            let _ = path;
            Ok(true)
        }
    }

    fn find_jvm_library(java_home: &Path) -> Option<PathBuf> {
        let candidates = [
            java_home.join("lib/server/libjvm.so"),
            java_home.join("lib/aarch64/server/libjvm.so"),
            java_home.join("lib/arm64/server/libjvm.so"),
            java_home.join("lib/arm/server/libjvm.so"),
            java_home.join("lib/amd64/server/libjvm.so"),
            java_home.join("jre/lib/arm/server/libjvm.so"),
            java_home.join("jre/lib/aarch64/server/libjvm.so"),
            java_home.join("bin/server/jvm.dll"),
            java_home.join("bin/client/jvm.dll"),
            java_home.join("lib/server/libjvm.dylib"),
        ];

        candidates.into_iter().find(|path| path.is_file())
    }
}

#[cfg(test)]
mod tests {
    use super::JavaRuntime;
    use std::fs;
    use std::path::PathBuf;
    use std::time::{SystemTime, UNIX_EPOCH};

    fn temporary_home() -> PathBuf {
        let stamp = SystemTime::now()
            .duration_since(UNIX_EPOCH)
            .expect("system clock error")
            .as_nanos();
        std::env::temp_dir().join(format!("sj-runtime-test-{stamp}"))
    }

    #[test]
    fn discovers_runtime_with_java_executable() {
        let home = temporary_home();
        let bin = home.join("bin");
        fs::create_dir_all(&bin).expect("create bin directory");

        let java = if cfg!(windows) { bin.join("java.exe") } else { bin.join("java") };
        fs::write(&java, b"test-java").expect("create java file");

        #[cfg(unix)]
        {
            use std::os::unix::fs::PermissionsExt;
            let mut permissions = fs::metadata(&java).unwrap().permissions();
            permissions.set_mode(0o755);
            fs::set_permissions(&java, permissions).unwrap();
        }

        let runtime = JavaRuntime::discover(&home).expect("runtime should be discovered");
        assert_eq!(runtime.home, home);
        assert_eq!(runtime.executable, java);
        runtime.validate().expect("runtime should validate");

        fs::remove_dir_all(&home).expect("remove temporary runtime");
    }
}
