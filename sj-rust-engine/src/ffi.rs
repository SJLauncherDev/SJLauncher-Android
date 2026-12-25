//! Stable C ABI for Android's native shadow-validation adapter.
//!
//! The ABI is validation-only. It never starts a JVM, mutates process state,
//! downloads files, or changes the Java launch decision.

use crate::contract::{validate_request, LaunchRequest, CONTRACT_VERSION};
use std::ffi::{c_char, CStr};
use std::path::PathBuf;
use std::slice;

pub const SJ_CONTRACT_INVALID: u64 = 1 << 0;
pub const SJ_CONTRACT_MISSING_RUNTIME: u64 = 1 << 1;
pub const SJ_CONTRACT_MISSING_JVM: u64 = 1 << 2;
pub const SJ_CONTRACT_MISSING_GAME: u64 = 1 << 3;
pub const SJ_CONTRACT_MISSING_NATIVES: u64 = 1 << 4;
pub const SJ_CONTRACT_MISSING_CLASSPATH: u64 = 1 << 5;
pub const SJ_CONTRACT_UNSUPPORTED_RENDERER: u64 = 1 << 6;
pub const SJ_CONTRACT_INVALID_INPUT: u64 = 1 << 7;

const MAX_CLASSPATH_ENTRIES: usize = 16_384;

/// ABI v1 request. Strings are UTF-8, NUL-terminated and borrowed for one call.
#[repr(C)]
pub struct SjLaunchRequestV1 {
    pub contract_version: u32,
    pub request_id: *const c_char,
    pub java_home: *const c_char,
    pub java_executable: *const c_char,
    pub jvm_library: *const c_char,
    pub game_directory: *const c_char,
    pub natives_directory: *const c_char,
    pub minecraft_version: *const c_char,
    pub renderer_id: *const c_char,
    pub classpath_entries: *const *const c_char,
    pub classpath_len: usize,
}

fn read_utf8(value: *const c_char) -> Option<String> {
    if value.is_null() {
        return None;
    }
    // SAFETY: The ABI caller guarantees a readable NUL-terminated string.
    let bytes = unsafe { CStr::from_ptr(value) };
    bytes.to_str().ok().map(str::to_owned)
}

#[unsafe(no_mangle)]
pub extern "C" fn sj_contract_abi_version() -> u32 {
    1
}

/// Return 0 when accepted; otherwise return the stable diagnostic bitmask.
/// A nonzero result must never be used as the authoritative launch decision.
///
/// # Safety
/// All non-null pointers must remain readable for this call. Strings must be
/// NUL-terminated UTF-8. The classpath array must contain classpath_len valid
/// string pointers. classpath_len is capped to prevent unreasonable reads.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn sj_contract_validate_v1(
    request: *const SjLaunchRequestV1,
) -> u64 {
    if request.is_null() {
        return SJ_CONTRACT_INVALID_INPUT;
    }

    // SAFETY: The caller guarantees that request points to a readable struct.
    let request = unsafe { &*request };
    if request.classpath_len > MAX_CLASSPATH_ENTRIES
        || (request.classpath_len > 0 && request.classpath_entries.is_null())
    {
        return SJ_CONTRACT_INVALID_INPUT;
    }

    let Some(request_id) = read_utf8(request.request_id) else { return SJ_CONTRACT_INVALID_INPUT; };
    let Some(java_home) = read_utf8(request.java_home) else { return SJ_CONTRACT_INVALID_INPUT; };
    let Some(java_executable) = read_utf8(request.java_executable) else { return SJ_CONTRACT_INVALID_INPUT; };
    let Some(jvm_library) = read_utf8(request.jvm_library) else { return SJ_CONTRACT_INVALID_INPUT; };
    let Some(game_directory) = read_utf8(request.game_directory) else { return SJ_CONTRACT_INVALID_INPUT; };
    let Some(natives_directory) = read_utf8(request.natives_directory) else { return SJ_CONTRACT_INVALID_INPUT; };
    let Some(minecraft_version) = read_utf8(request.minecraft_version) else { return SJ_CONTRACT_INVALID_INPUT; };
    let Some(renderer_id) = read_utf8(request.renderer_id) else { return SJ_CONTRACT_INVALID_INPUT; };

    let mut classpath = Vec::with_capacity(request.classpath_len);
    if request.classpath_len > 0 {
        // SAFETY: The caller guarantees an array of classpath_len pointers.
        let entries = unsafe {
            slice::from_raw_parts(request.classpath_entries, request.classpath_len)
        };
        for entry in entries {
            let Some(path) = read_utf8(*entry) else { return SJ_CONTRACT_INVALID_INPUT; };
            classpath.push(PathBuf::from(path));
        }
    }

    let launch_request = LaunchRequest {
        contract_version: request.contract_version,
        request_id,
        java_home: PathBuf::from(java_home),
        java_executable: PathBuf::from(java_executable),
        jvm_library: PathBuf::from(jvm_library),
        game_directory: PathBuf::from(game_directory),
        natives_directory: PathBuf::from(natives_directory),
        minecraft_version,
        renderer_id,
        classpath_entries: classpath,
    };

    let report = validate_request(&launch_request);
    let mut mask = 0_u64;
    for error in report.errors {
        mask |= match error.code {
            crate::contract::ValidationErrorCode::InvalidContract => SJ_CONTRACT_INVALID,
            crate::contract::ValidationErrorCode::MissingRuntime => SJ_CONTRACT_MISSING_RUNTIME,
            crate::contract::ValidationErrorCode::MissingJvmLibrary => SJ_CONTRACT_MISSING_JVM,
            crate::contract::ValidationErrorCode::MissingGameDirectory => SJ_CONTRACT_MISSING_GAME,
            crate::contract::ValidationErrorCode::MissingNativesDirectory => SJ_CONTRACT_MISSING_NATIVES,
            crate::contract::ValidationErrorCode::MissingClasspathEntry => SJ_CONTRACT_MISSING_CLASSPATH,
            crate::contract::ValidationErrorCode::UnsupportedRenderer => SJ_CONTRACT_UNSUPPORTED_RENDERER,
        };
    }
    mask
}

#[unsafe(no_mangle)]
pub extern "C" fn sj_contract_version() -> u32 {
    CONTRACT_VERSION
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::ffi::CString;

    #[test]
    fn exports_expected_abi_and_contract_versions() {
        assert_eq!(sj_contract_abi_version(), 1);
        assert_eq!(sj_contract_version(), CONTRACT_VERSION);
    }

    #[test]
    fn null_request_returns_invalid_input() {
        let result = unsafe { sj_contract_validate_v1(std::ptr::null()) };
        assert_eq!(result, SJ_CONTRACT_INVALID_INPUT);
    }

    #[test]
    fn rejects_invalid_classpath_pointer_shape() {
        let values: Vec<CString> = [
            "id", "/runtime", "/runtime/bin/java", "/runtime/lib/server/libjvm.so",
            "/game", "/natives", "1.20.1", "opengles2",
        ].iter().map(|s| CString::new(*s).unwrap()).collect();
        let request = SjLaunchRequestV1 {
            contract_version: CONTRACT_VERSION,
            request_id: values[0].as_ptr(),
            java_home: values[1].as_ptr(),
            java_executable: values[2].as_ptr(),
            jvm_library: values[3].as_ptr(),
            game_directory: values[4].as_ptr(),
            natives_directory: values[5].as_ptr(),
            minecraft_version: values[6].as_ptr(),
            renderer_id: values[7].as_ptr(),
            classpath_entries: std::ptr::null(),
            classpath_len: 1,
        };
        let result = unsafe { sj_contract_validate_v1(&request) };
        assert_eq!(result, SJ_CONTRACT_INVALID_INPUT);
    }
}
