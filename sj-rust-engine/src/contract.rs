//! Versioned, side-effect-free contract between the Android Java core and Rust.
//!
//! Validation never starts a JVM/process, downloads files, mutates environment
//! variables, creates files, or loads a renderer. Java remains the launch gate.

use std::path::PathBuf;

pub const CONTRACT_VERSION: u32 = 1;

const SUPPORTED_RENDERERS: &[&str] = &[
    "krypton",
    "opengles2",
    "mobileglues",
    "opengles3_desktopgl_zink_kopper",
    "virgl",
    "freedreno",
    "panfrost",
    "angle",
    "zink",
    "software",
];

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct LaunchRequest {
    pub contract_version: u32,
    pub request_id: String,
    pub java_home: PathBuf,
    pub java_executable: PathBuf,
    pub jvm_library: PathBuf,
    pub game_directory: PathBuf,
    pub natives_directory: PathBuf,
    pub minecraft_version: String,
    /// Canonical renderer ID normalized by SJ Java before this request is built.
    pub renderer_id: String,
    /// Ordered classpath entries supplied by Java. Never reorder these entries.
    pub classpath_entries: Vec<PathBuf>,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum ValidationErrorCode {
    InvalidContract,
    MissingRuntime,
    MissingJvmLibrary,
    MissingGameDirectory,
    MissingNativesDirectory,
    MissingClasspathEntry,
    UnsupportedRenderer,
}

impl ValidationErrorCode {
    pub fn as_str(self) -> &'static str {
        match self {
            Self::InvalidContract => "INVALID_CONTRACT",
            Self::MissingRuntime => "MISSING_RUNTIME",
            Self::MissingJvmLibrary => "MISSING_JVM_LIBRARY",
            Self::MissingGameDirectory => "MISSING_GAME_DIRECTORY",
            Self::MissingNativesDirectory => "MISSING_NATIVES_DIRECTORY",
            Self::MissingClasspathEntry => "MISSING_CLASSPATH_ENTRY",
            Self::UnsupportedRenderer => "UNSUPPORTED_RENDERER",
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct ValidationError {
    pub code: ValidationErrorCode,
    pub message: String,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct ValidationReport {
    pub contract_version: u32,
    pub request_id: String,
    pub accepted: bool,
    pub normalized_renderer_id: Option<String>,
    pub errors: Vec<ValidationError>,
    pub warnings: Vec<String>,
}

/// Validate a Java-produced launch snapshot without changing the filesystem.
///
/// This is suitable for independent tests and eventual shadow validation.
/// It deliberately does not replace Java's authoritative launch validation.
pub fn validate_request(request: &LaunchRequest) -> ValidationReport {
    let mut errors = Vec::new();

    let mut push_error = |code, message: String| {
        errors.push(ValidationError { code, message });
    };

    if request.contract_version != CONTRACT_VERSION || request.request_id.trim().is_empty() {
        push_error(
            ValidationErrorCode::InvalidContract,
            format!(
                "Expected contract version {} and a non-empty request ID",
                CONTRACT_VERSION
            ),
        );
    }

    if !request.java_home.is_dir() || !request.java_executable.is_file() {
        push_error(
            ValidationErrorCode::MissingRuntime,
            "Java home or Java executable is unavailable".to_string(),
        );
    }

    if !request.jvm_library.is_file() {
        push_error(
            ValidationErrorCode::MissingJvmLibrary,
            format!("JVM library is unavailable: {}", request.jvm_library.display()),
        );
    }

    if !request.game_directory.is_dir() {
        push_error(
            ValidationErrorCode::MissingGameDirectory,
            format!("Game directory is unavailable: {}", request.game_directory.display()),
        );
    }

    if !request.natives_directory.is_dir() {
        push_error(
            ValidationErrorCode::MissingNativesDirectory,
            format!("Natives directory is unavailable: {}", request.natives_directory.display()),
        );
    }

    if request.minecraft_version.trim().is_empty() {
        push_error(
            ValidationErrorCode::InvalidContract,
            "Minecraft version is empty".to_string(),
        );
    }

    let normalized_renderer = request.renderer_id.trim().to_ascii_lowercase();
    let renderer_is_supported = SUPPORTED_RENDERERS.contains(&normalized_renderer.as_str());
    if !renderer_is_supported {
        push_error(
            ValidationErrorCode::UnsupportedRenderer,
            format!("Unsupported canonical renderer ID: {}", request.renderer_id),
        );
    }

    if request.classpath_entries.is_empty() {
        push_error(
            ValidationErrorCode::MissingClasspathEntry,
            "Classpath is empty".to_string(),
        );
    } else {
        for entry in &request.classpath_entries {
            if !entry.is_file() {
                push_error(
                    ValidationErrorCode::MissingClasspathEntry,
                    format!("Classpath entry is unavailable: {}", entry.display()),
                );
            }
        }
    }

    ValidationReport {
        contract_version: CONTRACT_VERSION,
        request_id: request.request_id.clone(),
        accepted: errors.is_empty(),
        normalized_renderer_id: renderer_is_supported.then_some(normalized_renderer),
        errors,
        warnings: Vec::new(),
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::fs;
    use std::sync::atomic::{AtomicU64, Ordering};

    static NEXT_FIXTURE_ID: AtomicU64 = AtomicU64::new(1);

    struct Fixture {
        root: PathBuf,
        request: LaunchRequest,
    }

    impl Fixture {
        fn valid() -> Self {
            let id = NEXT_FIXTURE_ID.fetch_add(1, Ordering::Relaxed);
            let root = std::env::temp_dir().join(format!(
                "sj-contract-test-{}-{id}",
                std::process::id()
            ));
            let java_home = root.join("runtime");
            let game_directory = root.join("game");
            let natives_directory = root.join("natives");
            fs::create_dir_all(java_home.join("bin")).unwrap();
            fs::create_dir_all(game_directory.join("assets")).unwrap();
            fs::create_dir_all(&natives_directory).unwrap();

            let java_executable = java_home.join("bin/java");
            let jvm_library = java_home.join("lib/server/libjvm.so");
            let classpath_a = root.join("libraries/a.jar");
            let classpath_b = root.join("libraries/b.jar");
            fs::create_dir_all(jvm_library.parent().unwrap()).unwrap();
            fs::create_dir_all(classpath_a.parent().unwrap()).unwrap();
            fs::write(&java_executable, b"java-test").unwrap();
            fs::write(&jvm_library, b"jvm-test").unwrap();
            fs::write(&classpath_a, b"a").unwrap();
            fs::write(&classpath_b, b"b").unwrap();

            let request = LaunchRequest {
                contract_version: CONTRACT_VERSION,
                request_id: format!("test-{id}"),
                java_home,
                java_executable,
                jvm_library,
                game_directory,
                natives_directory,
                minecraft_version: "1.20.1".to_string(),
                renderer_id: "opengles2".to_string(),
                classpath_entries: vec![classpath_a, classpath_b],
            };

            Self { root, request }
        }
    }

    impl Drop for Fixture {
        fn drop(&mut self) {
            let _ = fs::remove_dir_all(&self.root);
        }
    }

    fn has_error(report: &ValidationReport, code: ValidationErrorCode) -> bool {
        report.errors.iter().any(|error| error.code == code)
    }

    #[test]
    fn accepts_a_complete_valid_request() {
        let fixture = Fixture::valid();
        let report = validate_request(&fixture.request);

        assert!(report.accepted, "{:?}", report.errors);
        assert!(report.errors.is_empty());
        assert_eq!(report.contract_version, CONTRACT_VERSION);
        assert_eq!(report.request_id, fixture.request.request_id);
        assert_eq!(report.normalized_renderer_id.as_deref(), Some("opengles2"));
    }

    #[test]
    fn rejects_unknown_contract_version() {
        let mut fixture = Fixture::valid();
        fixture.request.contract_version = CONTRACT_VERSION + 1;
        assert!(has_error(
            &validate_request(&fixture.request),
            ValidationErrorCode::InvalidContract
        ));
    }

    #[test]
    fn rejects_blank_request_id() {
        let mut fixture = Fixture::valid();
        fixture.request.request_id = "  ".to_string();
        assert!(has_error(
            &validate_request(&fixture.request),
            ValidationErrorCode::InvalidContract
        ));
    }

    #[test]
    fn rejects_missing_runtime_and_jvm_library() {
        let mut fixture = Fixture::valid();
        fixture.request.java_executable = fixture.root.join("missing-java");
        fixture.request.jvm_library = fixture.root.join("missing-libjvm.so");
        let report = validate_request(&fixture.request);
        assert!(has_error(&report, ValidationErrorCode::MissingRuntime));
        assert!(has_error(&report, ValidationErrorCode::MissingJvmLibrary));
    }

    #[test]
    fn rejects_missing_game_and_natives_directories() {
        let mut fixture = Fixture::valid();
        fixture.request.game_directory = fixture.root.join("missing-game");
        fixture.request.natives_directory = fixture.root.join("missing-natives");
        let report = validate_request(&fixture.request);
        assert!(has_error(&report, ValidationErrorCode::MissingGameDirectory));
        assert!(has_error(&report, ValidationErrorCode::MissingNativesDirectory));
    }

    #[test]
    fn rejects_missing_classpath_entry() {
        let mut fixture = Fixture::valid();
        fixture.request.classpath_entries.push(fixture.root.join("missing.jar"));
        assert!(has_error(
            &validate_request(&fixture.request),
            ValidationErrorCode::MissingClasspathEntry
        ));
    }

    #[test]
    fn rejects_empty_classpath() {
        let mut fixture = Fixture::valid();
        fixture.request.classpath_entries.clear();
        assert!(has_error(
            &validate_request(&fixture.request),
            ValidationErrorCode::MissingClasspathEntry
        ));
    }

    #[test]
    fn rejects_empty_minecraft_version() {
        let mut fixture = Fixture::valid();
        fixture.request.minecraft_version = " ".to_string();
        assert!(has_error(
            &validate_request(&fixture.request),
            ValidationErrorCode::InvalidContract
        ));
    }

    #[test]
    fn rejects_non_canonical_renderer_alias() {
        let mut fixture = Fixture::valid();
        fixture.request.renderer_id = "GL4ES".to_string();
        assert!(has_error(
            &validate_request(&fixture.request),
            ValidationErrorCode::UnsupportedRenderer
        ));
    }

    #[test]
    fn accepts_every_canonical_sj_renderer_id() {
        let fixture = Fixture::valid();
        for renderer in SUPPORTED_RENDERERS {
            let mut request = fixture.request.clone();
            request.renderer_id = (*renderer).to_string();
            let report = validate_request(&request);
            assert!(
                report.accepted,
                "renderer {renderer} rejected: {:?}",
                report.errors
            );
            assert_eq!(report.normalized_renderer_id.as_deref(), Some(*renderer));
        }
    }

    #[test]
    fn preserves_classpath_order_and_does_not_mutate_request() {
        let fixture = Fixture::valid();
        let before = fixture.request.clone();
        let report = validate_request(&fixture.request);

        assert!(report.accepted);
        assert_eq!(fixture.request, before);
        assert_eq!(
            fixture.request.classpath_entries,
            before.classpath_entries
        );
    }

    #[test]
    fn validation_is_read_only_and_does_not_create_files() {
        let fixture = Fixture::valid();
        let absent = fixture.root.join("must-not-be-created");
        let before_java = fs::read(&fixture.request.java_executable).unwrap();

        let _ = validate_request(&fixture.request);

        assert!(!absent.exists());
        assert_eq!(
            fs::read(&fixture.request.java_executable).unwrap(),
            before_java
        );
    }

    #[test]
    fn report_echoes_contract_version_and_request_id() {
        let fixture = Fixture::valid();
        let report = validate_request(&fixture.request);
        assert_eq!(report.contract_version, CONTRACT_VERSION);
        assert_eq!(report.request_id, fixture.request.request_id);
    }

    #[test]
    fn error_codes_are_stable_machine_readable_values() {
        assert_eq!(
            ValidationErrorCode::InvalidContract.as_str(),
            "INVALID_CONTRACT"
        );
        assert_eq!(
            ValidationErrorCode::MissingRuntime.as_str(),
            "MISSING_RUNTIME"
        );
        assert_eq!(
            ValidationErrorCode::UnsupportedRenderer.as_str(),
            "UNSUPPORTED_RENDERER"
        );
    }
}
