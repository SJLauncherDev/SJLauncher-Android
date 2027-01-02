//! Minimal, read-only C ABI boundary between SJHE and Starling's 26.3 protocol crate.
//!
//! This stage exposes version metadata only. It does not claim packet/session or
//! gameplay integration; those require dedicated APIs and runtime tests.

use std::ffi::c_char;

// C requires a NUL-terminated string. The test below verifies this pinned value
// against horizon_protocol::GAME_VERSION so a source-version drift is detected.
const GAME_VERSION_C: &[u8] = b"26.3\0";

/// ABI revision for SJHE's Starling bridge.
#[unsafe(no_mangle)]
pub extern "C" fn sjhe_starling_bridge_abi_version() -> u32 {
    1
}

/// Protocol version compiled from Starling's horizon-protocol crate.
#[unsafe(no_mangle)]
pub extern "C" fn sjhe_starling_protocol_version() -> i32 {
    horizon_protocol::PROTOCOL_VERSION
}

/// Minecraft data version compiled from Starling's horizon-core crate.
#[unsafe(no_mangle)]
pub extern "C" fn sjhe_starling_data_version() -> i32 {
    horizon_core::version::DATA_VERSION
}

/// NUL-terminated Minecraft version string with static lifetime.
#[unsafe(no_mangle)]
pub extern "C" fn sjhe_starling_game_version() -> *const c_char {
    GAME_VERSION_C.as_ptr().cast()
}

// JNI metadata entry points used by SJHEStarlingNativeBridge. Keep these
// dependency-free: the functions only forward the stable C ABI values.
#[unsafe(no_mangle)]
pub extern "system" fn Java_com_eka_sjlauncher_engine_sjhe_SJHEStarlingNativeBridge_nativeAbiVersion(
    _env: *mut std::ffi::c_void,
    _class: *mut std::ffi::c_void,
) -> i32 {
    sjhe_starling_bridge_abi_version() as i32
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_eka_sjlauncher_engine_sjhe_SJHEStarlingNativeBridge_nativeProtocolVersion(
    _env: *mut std::ffi::c_void,
    _class: *mut std::ffi::c_void,
) -> i32 {
    sjhe_starling_protocol_version()
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_eka_sjlauncher_engine_sjhe_SJHEStarlingNativeBridge_nativeDataVersion(
    _env: *mut std::ffi::c_void,
    _class: *mut std::ffi::c_void,
) -> i32 {
    sjhe_starling_data_version()
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn jni_entry_points_forward_the_verified_metadata() {
        let env = std::ptr::null_mut();
        let class = std::ptr::null_mut();
        assert_eq!(
            Java_com_eka_sjlauncher_engine_sjhe_SJHEStarlingNativeBridge_nativeAbiVersion(env, class),
            1
        );
        assert_eq!(
            Java_com_eka_sjlauncher_engine_sjhe_SJHEStarlingNativeBridge_nativeProtocolVersion(env, class),
            777
        );
        assert_eq!(
            Java_com_eka_sjlauncher_engine_sjhe_SJHEStarlingNativeBridge_nativeDataVersion(env, class),
            5023
        );
    }

    #[test]
    fn exposes_starling_26_3_protocol_identity() {
        assert_eq!(sjhe_starling_bridge_abi_version(), 1);
        assert_eq!(sjhe_starling_protocol_version(), 777);
        assert_eq!(sjhe_starling_data_version(), 5023);
        let version = unsafe { std::ffi::CStr::from_ptr(sjhe_starling_game_version()) };
        assert_eq!(version.to_str().unwrap(), horizon_protocol::GAME_VERSION);
        assert_eq!(horizon_protocol::GAME_VERSION, "26.3");
    }
}
