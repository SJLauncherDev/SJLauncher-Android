#pragma once

namespace sj {
namespace renderer {

enum class Backend {
    KRYPTON,
    GL4ES,
    MOBILEGLUES,
    KOPPER_ZINK,
    VIRGL,
    FREEDRENO,
    PANFROST,
    ANGLE,
    SOFTWARE
};

struct Config {
    const char* id;
    Backend backend;
    int minimumGlesMajor;
    bool requiresVulkan;
};

// Resolves a saved/UI renderer identifier into known renderer metadata.
// Returns false for unknown identifiers. This does not load a graphics driver.
bool resolve(const char* rendererId, Config* outConfig);

const char* backendName(Backend backend);

} // namespace renderer
} // namespace sj
