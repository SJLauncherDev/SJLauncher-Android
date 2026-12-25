use std::path::PathBuf;

/// Core paths and Minecraft launch information used by SJEngine.
#[derive(Debug, Clone)]
pub struct EngineConfig {
    pub game_dir: PathBuf,
    pub java_home: PathBuf,
    pub natives_dir: PathBuf,
    pub version: String,
    pub renderer: String,
}

impl EngineConfig {
    pub fn new(
        game_dir: PathBuf,
        java_home: PathBuf,
        natives_dir: PathBuf,
        version: String,
        renderer: String,
    ) -> Self {
        Self {
            game_dir,
            java_home,
            natives_dir,
            version,
            renderer,
        }
    }
}

/// Rendering mode selected in the Rust Settings screen.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum RenderingMode {
    VulkanCompatibility,
    OpenGlCompatibility,
    Automatic,
}

impl Default for RenderingMode {
    fn default() -> Self {
        Self::VulkanCompatibility
    }
}

/// Input handling preference.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum InputMode {
    Automatic,
    Touch,
    Keyboard,
    Controller,
}

impl Default for InputMode {
    fn default() -> Self {
        Self::Automatic
    }
}

/// Preferred game orientation. This is a preference value; Android must apply it.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum ScreenOrientation {
    Landscape,
    Portrait,
    Automatic,
}

impl Default for ScreenOrientation {
    fn default() -> Self {
        Self::Landscape
    }
}

/// Preset configuration profile.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum EngineProfile {
    Default,
    Performance,
    Compatibility,
    Custom,
}

impl Default for EngineProfile {
    fn default() -> Self {
        Self::Default
    }
}

/// Maximum worker count for chunk processing.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum ChunkWorkerLimit {
    Auto,
    Fixed(u8),
}

impl Default for ChunkWorkerLimit {
    fn default() -> Self {
        Self::Auto
    }
}

/// RAM cache preference. EngineDefault leaves sizing to the engine.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum RamCacheMode {
    EngineDefault,
    Low,
    Medium,
    High,
}

impl Default for RamCacheMode {
    fn default() -> Self {
        Self::EngineDefault
    }
}

/// All eight options displayed by the SJ Launcher Rust Settings screen.
/// Defaults intentionally match the UI defaults agreed for SJ Launcher.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct RustSettings {
    pub enabled: bool,
    pub rendering_mode: RenderingMode,
    /// Percentage from 50 to 150. Default is 100%.
    pub resolution_scale: u8,
    pub input_mode: InputMode,
    pub screen_orientation: ScreenOrientation,
    pub profile: EngineProfile,
    pub chunk_worker_limit: ChunkWorkerLimit,
    pub ram_cache: RamCacheMode,
}

impl Default for RustSettings {
    fn default() -> Self {
        Self {
            enabled: false,
            rendering_mode: RenderingMode::VulkanCompatibility,
            resolution_scale: 100,
            input_mode: InputMode::Automatic,
            screen_orientation: ScreenOrientation::Landscape,
            profile: EngineProfile::Default,
            chunk_worker_limit: ChunkWorkerLimit::Auto,
            ram_cache: RamCacheMode::EngineDefault,
        }
    }
}

impl RustSettings {
    /// Creates settings with validated resolution scale.
    pub fn new(resolution_scale: u8) -> Self {
        Self {
            resolution_scale: resolution_scale.clamp(50, 150),
            ..Self::default()
        }
    }

    /// Updates resolution scale while keeping it inside the supported UI range.
    pub fn set_resolution_scale(&mut self, scale: u8) {
        self.resolution_scale = scale.clamp(50, 150);
    }

    /// Sets a fixed chunk worker count. Values outside 1..=8 are rejected.
    pub fn set_chunk_worker_count(&mut self, workers: u8) -> Result<(), &'static str> {
        if !(1..=8).contains(&workers) {
            return Err("Chunk worker count must be between 1 and 8");
        }
        self.chunk_worker_limit = ChunkWorkerLimit::Fixed(workers);
        Ok(())
    }

    /// Restores all eight settings to their agreed defaults.
    pub fn reset(&mut self) {
        *self = Self::default();
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn defaults_match_sj_launcher_settings() {
        let settings = RustSettings::default();
        assert!(!settings.enabled);
        assert_eq!(settings.rendering_mode, RenderingMode::VulkanCompatibility);
        assert_eq!(settings.resolution_scale, 100);
        assert_eq!(settings.input_mode, InputMode::Automatic);
        assert_eq!(settings.screen_orientation, ScreenOrientation::Landscape);
        assert_eq!(settings.profile, EngineProfile::Default);
        assert_eq!(settings.chunk_worker_limit, ChunkWorkerLimit::Auto);
        assert_eq!(settings.ram_cache, RamCacheMode::EngineDefault);
    }

    #[test]
    fn resolution_scale_is_clamped() {
        let mut settings = RustSettings::default();
        settings.set_resolution_scale(200);
        assert_eq!(settings.resolution_scale, 150);
        settings.set_resolution_scale(10);
        assert_eq!(settings.resolution_scale, 50);
    }
}
