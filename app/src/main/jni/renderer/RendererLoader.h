#pragma once

namespace sj {
namespace renderer {

// Resolves a saved/UI renderer identifier into known renderer metadata.
int inspectBackend(const char* rendererId);

// Loads the selected native backend before JVM startup.
// Activates the selected native backend when its ABI libraries are packaged.
// Freedreno/Panfrost use the pinned GLFW OSMesa context and Android presenter.
// VirGL remains fail-closed until its vtest server/EGL lifecycle is integrated.
int activateBackend(const char* rendererId);

// Returns the active OSMesa provider handle for the LWJGL native loader hook,
// or nullptr when the selected renderer uses the EGL path.
void* activeOsMesaHandle();

} // namespace renderer
} // namespace sj
