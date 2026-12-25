//! Renderer configuration helpers for SJ Launcher Rust engine.
//!
//! This module describes the rendering preference selected in Rust Settings.
//! It does not create an Android Vulkan/OpenGL context; the Android/native
//! renderer bridge must apply the selected mode during game startup.

use crate::config::{RenderingMode, RustSettings};

/// Rendering backend preference understood by the Rust engine configuration.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum RendererBackend {
    /// Prefer the Vulkan-compatible rendering path when the platform bridge
    /// reports that it is available.
    VulkanCompatibility,
    /// Prefer the OpenGL-compatible rendering path.
    OpenGlCompatibility,
    /// Let the platform bridge choose a supported rendering path.
    Automatic,
}

impl Default for RendererBackend {
    fn default() -> Self {
        Self::VulkanCompatibility
    }
}

impl From<RenderingMode> for RendererBackend {
    fn from(mode: RenderingMode) -> Self {
        match mode {
            RenderingMode::VulkanCompatibility => Self::VulkanCompatibility,
            RenderingMode::OpenGlCompatibility => Self::OpenGlCompatibility,
            RenderingMode::Automatic => Self::Automatic,
        }
    }
}

/// Renderer settings passed from the Rust Settings configuration.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct RendererConfig {
    pub backend: RendererBackend,
    /// Resolution scale in percent, clamped to 50..=150.
    pub resolution_scale: u8,
}

impl Default for RendererConfig {
    fn default() -> Self {
        Self {
            backend: RendererBackend::default(),
            resolution_scale: 100,
        }
    }
}

impl RendererConfig {
    /// Builds renderer configuration from the eight-option settings object.
    pub fn from_settings(settings: &RustSettings) -> Self {
        Self {
            backend: settings.rendering_mode.into(),
            resolution_scale: settings.resolution_scale.clamp(50, 150),
        }
    }

    /// Updates the resolution scale while enforcing the supported range.
    pub fn set_resolution_scale(&mut self, scale: u8) {
        self.resolution_scale = scale.clamp(50, 150);
    }

    /// Returns the scaled dimension, rounded to the nearest whole pixel.
    /// A zero input dimension remains zero.
    pub fn scale_dimension(&self, dimension: u32) -> u32 {
        if dimension == 0 {
            return 0;
        }

        let scaled = (dimension as u64 * self.resolution_scale as u64 + 50) / 100;
        scaled.min(u32::MAX as u64) as u32
    }

    /// Stable preference string for logging or passing to a platform bridge.
    pub fn backend_id(&self) -> &'static str {
        match self.backend {
            RendererBackend::VulkanCompatibility => "vulkan_compatibility",
            RendererBackend::OpenGlCompatibility => "opengl_compatibility",
            RendererBackend::Automatic => "automatic",
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn defaults_to_vulkan_compatibility_at_full_scale() {
        let config = RendererConfig::default();
        assert_eq!(config.backend, RendererBackend::VulkanCompatibility);
        assert_eq!(config.resolution_scale, 100);
    }

    #[test]
    fn reads_renderer_preferences_from_rust_settings() {
        let settings = RustSettings::default();
        let config = RendererConfig::from_settings(&settings);
        assert_eq!(config.backend, RendererBackend::VulkanCompatibility);
        assert_eq!(config.resolution_scale, 100);
    }

    #[test]
    fn scales_dimensions_correctly() {
        let mut config = RendererConfig::default();
        assert_eq!(config.scale_dimension(1920), 1920);

        config.set_resolution_scale(50);
        assert_eq!(config.scale_dimension(1920), 960);

        config.set_resolution_scale(150);
        assert_eq!(config.scale_dimension(1920), 2880);
    }

    #[test]
    fn clamps_resolution_scale() {
        let mut config = RendererConfig::default();
        config.set_resolution_scale(200);
        assert_eq!(config.resolution_scale, 150);
        config.set_resolution_scale(10);
        assert_eq!(config.resolution_scale, 50);
    }
}
