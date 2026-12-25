#include "RendererLoader.h"
#include "RendererManager.h"

#include <android/log.h>
#include <dlfcn.h>
#include <cstdlib>
#include <cstring>
#include <string>
#include <unistd.h>
#include <mutex>

#define TAG "SJRenderer"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN, TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

namespace sj {
namespace renderer {

namespace {
std::mutex gRendererActivationMutex;
std::string gLastRendererNativeDirectory;

std::string buildRendererSearchPath(const std::string& nativeDirectory) {
    // SJ prepends its renderer directory. Remove only that exact component
    // from the current environment, preserving runtime paths that Java may
    // have changed since the previous Minecraft launch.
    const char* current = std::getenv("LD_LIBRARY_PATH");
    std::string basePath = current == nullptr ? "" : current;
    if (!gLastRendererNativeDirectory.empty()) {
        const std::string previousPrefix = gLastRendererNativeDirectory + ":";
        if (basePath.compare(0, previousPrefix.size(), previousPrefix) == 0) {
            basePath.erase(0, previousPrefix.size());
        } else if (basePath == gLastRendererNativeDirectory) {
            basePath.clear();
        }
    }

    gLastRendererNativeDirectory = nativeDirectory;
    if (basePath.empty()) return nativeDirectory;
    return nativeDirectory + ":" + basePath;
}

bool clearRendererEnvironment() {
    // Renderer settings are process-wide. A previous Minecraft session may
    // have selected a different backend, so remove backend-specific values
    // before applying the next renderer's complete configuration.
    static const char* variables[] = {
            "LIBGL_GL", "LIBGL_USE_MC_COLOR", "LIBGL_MIPMAP",
            "LIBGL_NOINTOVLHACK", "LIBGL_EGL", "LIBGL_GLES",
            "LIBGL_ES", "LIBGL_NORMALIZE", "LIBGL_NOERROR", "LIBGL_NOBANNER",
            "MESA_LOADER_DRIVER_OVERRIDE", "MESA_ANDROID_NO_KMS_SWRAST",
            "MESA_GL_VERSION_OVERRIDE", "MESA_GLSL_VERSION_OVERRIDE",
            "GALLIUM_DRIVER", "LIB_MESA_NAME", "POJAV_NATIVEDIR",
            "ANGLE_DEFAULT_PLATFORM", "MG_COUNT_LAUNCH",
            "ZINK_MAX_SSBO_SIZE_MB", "ZINK_DEBUG",
            "allow_higher_compat_version", "POJAV_RENDERER", "POJAVEXEC_EGL",
            "SDL_EGL_LIBRARY", "SDL_OPENGL_LIBRARY"
    };
    for (const char* variable : variables) {
        if (unsetenv(variable) != 0) {
            LOGE("Unable to clear stale renderer environment: %s", variable);
            return false;
        }
    }
    return true;
}

void* gGl4esHandle = nullptr;
void* gKryptonHandle = nullptr;
void* gMobileGluesHandle = nullptr;
void* gKopperEglHandle = nullptr;
void* gKopperGlHandle = nullptr;
void* gAngleEglHandle = nullptr;
void* gAngleGlesHandle = nullptr;

void* gVirglOsMesaHandle = nullptr;
void* gFreedrenoOsMesaHandle = nullptr;
void* gPanfrostOsMesaHandle = nullptr;
void* gActiveOsMesaHandle = nullptr;

int loadNativeBackend(const char* fileName,
                      const char* rendererId,
                      const char* displayName,
                      int glesVersion,
                      void** retainedHandle) {
    if (retainedHandle == nullptr) return -1;
    if (!clearRendererEnvironment()) return -22;

    // Reapply the selected renderer environment on every launch. The process
    // may launch a second game after another backend changed its environment.
    // Keep an already-loaded handle, but never skip the environment setup.

    // Resolve this function's containing library to locate sibling jniLibs.
    Dl_info launcherInfo{};
    if (dladdr(reinterpret_cast<void*>(&loadNativeBackend), &launcherInfo) == 0
            || launcherInfo.dli_fname == nullptr) {
        LOGE("Cannot resolve libsjlaunch.so location");
        return -20;
    }

    std::string launcherPath(launcherInfo.dli_fname);
    const std::size_t slash = launcherPath.find_last_of('/');
    if (slash == std::string::npos) {
        LOGE("Unexpected launcher library path: %s", launcherPath.c_str());
        return -20;
    }

    const std::string nativeLibraryDir = launcherPath.substr(0, slash);
    const std::string libraryPath = nativeLibraryDir + "/" + fileName;
    if (access(libraryPath.c_str(), R_OK) != 0) {
        LOGE("%s library is missing for this ABI: %s",
             displayName, libraryPath.c_str());
        return -21;
    }

    const std::string searchPath = buildRendererSearchPath(nativeLibraryDir);

    const std::string esVersion = std::to_string(glesVersion);
    // Match the renderer environment expected by the Pojav/Zalith SDL bridge.
    // Krypton is an ES 3 wrapper even though its saved SJ renderer ID is "krypton".
    const bool isKrypton = std::strcmp(rendererId, "krypton") == 0;
    const char* bridgeRendererId = isKrypton ? "opengles3" : rendererId;
    if (setenv("LD_LIBRARY_PATH", searchPath.c_str(), 1) != 0
            || setenv("POJAV_NATIVEDIR", nativeLibraryDir.c_str(), 1) != 0
            || setenv("LIBGL_ES", esVersion.c_str(), 1) != 0
            || setenv("LIBGL_NOBANNER", "1", 1) != 0
            || setenv("POJAV_RENDERER", bridgeRendererId, 1) != 0
            // GL4ES/Krypton provide the desktop-GL wrapper, not EGL.
            // Keep Android's EGL implementation as the context provider and
            // let SDL/LWJGL load the selected wrapper for OpenGL symbols.
            || setenv("POJAVEXEC_EGL", "libEGL.so", 1) != 0
            || setenv("SDL_EGL_LIBRARY", "libEGL.so", 1) != 0
            || setenv("SDL_OPENGL_LIBRARY", libraryPath.c_str(), 1) != 0) {
        LOGE("Unable to configure %s environment", displayName);
        return -22;
    }

    if (isKrypton) {
        // Match Zalith's NG-GL4ES configuration. GL4ES itself does not
        // force a desktop GL version; Krypton advertises the 3.1 profile.
        if (setenv("LIBGL_GL", "31", 1) != 0
                || setenv("LIBGL_USE_MC_COLOR", "1", 1) != 0
                || setenv("LIBGL_NORMALIZE", "1", 1) != 0
                || setenv("LIBGL_NOERROR", "1", 1) != 0) {
            LOGE("Unable to configure Krypton Wrapper environment");
            return -22;
        }
    }

    if (glesVersion == 2) {
        if (setenv("LIBGL_MIPMAP", "3", 1) != 0
                || setenv("LIBGL_NOERROR", "1", 1) != 0
                || setenv("LIBGL_NOINTOVLHACK", "1", 1) != 0
                || setenv("LIBGL_NORMALIZE", "1", 1) != 0) {
            LOGE("Unable to configure GL4ES environment");
            return -22;
        }
    }

    if (*retainedHandle == nullptr) {
        dlerror();
        *retainedHandle = dlopen(libraryPath.c_str(), RTLD_NOW | RTLD_GLOBAL);
        if (*retainedHandle == nullptr) {
            const char* error = dlerror();
            LOGE("%s dlopen failed (%s): %s",
                 displayName, libraryPath.c_str(),
                 error ? error : "unknown");
            return -23;
        }
    }

    LOGI("%s native backend ready: %s",
         displayName, libraryPath.c_str());
    return 0;
}
} // namespace

int loadMobileGluesBackend(void** retainedHandle) {
    if (retainedHandle == nullptr) return -1;
    if (!clearRendererEnvironment()) return -22;
    // Refresh MobileGlues environment for repeated launches in this process.

    Dl_info launcherInfo{};
    if (dladdr(reinterpret_cast<void*>(&loadMobileGluesBackend), &launcherInfo) == 0
            || launcherInfo.dli_fname == nullptr) {
        LOGE("Cannot resolve libsjlaunch.so location for MobileGlues");
        return -20;
    }

    std::string launcherPath(launcherInfo.dli_fname);
    const std::size_t slash = launcherPath.find_last_of('/');
    if (slash == std::string::npos) {
        LOGE("Unexpected launcher library path: %s", launcherPath.c_str());
        return -20;
    }

    const std::string libraryPath =
            launcherPath.substr(0, slash) + "/libmobileglues.so";
    if (access(libraryPath.c_str(), R_OK) != 0) {
        LOGE("MobileGlues library is missing for this ABI: %s",
             libraryPath.c_str());
        return -21;
    }

    const std::string searchPath = buildRendererSearchPath(
            launcherPath.substr(0, slash));
    if (setenv("LD_LIBRARY_PATH", searchPath.c_str(), 1) != 0
            || setenv("POJAV_NATIVEDIR",
                    launcherPath.substr(0, slash).c_str(), 1) != 0) {
        LOGE("Unable to configure MobileGlues native library search path");
        return -22;
    }

    const char* mgDirectory = std::getenv("MG_DIR_PATH");
    if (mgDirectory == nullptr || mgDirectory[0] == '\0') {
        LOGE("MG_DIR_PATH is not configured before MobileGlues activation");
        return -24;
    }

    if (setenv("LIBGL_ES", "3", 1) != 0
            || setenv("LIBGL_EGL", "libmobileglues.so", 1) != 0
            || setenv("LIBGL_GLES", libraryPath.c_str(), 1) != 0
            || setenv("POJAV_RENDERER", "opengles3_mobileglues", 1) != 0
            || setenv("POJAVEXEC_EGL", "libmobileglues.so", 1) != 0
            || setenv("SDL_EGL_LIBRARY", "libmobileglues.so", 1) != 0
            || setenv("SDL_OPENGL_LIBRARY", "libmobileglues.so", 1) != 0
            || setenv("MG_COUNT_LAUNCH", "1", 1) != 0) {
        LOGE("Unable to configure MobileGlues environment");
        return -22;
    }

    if (*retainedHandle == nullptr) {
        dlerror();
        *retainedHandle = dlopen(libraryPath.c_str(), RTLD_NOW | RTLD_GLOBAL);
        if (*retainedHandle == nullptr) {
            const char* error = dlerror();
            LOGE("MobileGlues dlopen failed (%s): %s",
                 libraryPath.c_str(), error ? error : "unknown");
            return -23;
        }
    }

    LOGI("MobileGlues native backend activated: %s (data=%s)",
         libraryPath.c_str(), mgDirectory);
    return 0;
}

int loadKopperZinkBackend() {
    if (!clearRendererEnvironment()) return -22;
    // Reapply environment settings for every launch. Keep loaded handles
    // instead of returning early or overwriting them with another dlopen.

    Dl_info launcherInfo{};
    if (dladdr(reinterpret_cast<void*>(&loadKopperZinkBackend), &launcherInfo) == 0
            || launcherInfo.dli_fname == nullptr) {
        LOGE("Cannot resolve libsjlaunch.so location for Kopper Zink");
        return -20;
    }

    std::string launcherPath(launcherInfo.dli_fname);
    const std::size_t slash = launcherPath.find_last_of('/');
    if (slash == std::string::npos) return -20;
    const std::string nativeDir = launcherPath.substr(0, slash);

    // Validate the complete Kopper/Zink dependency set. The Android build
    // extracts available renderer libraries from the pinned official Zalith
    // APK for this ABI; missing compatibility shims fail closed.
    const char* required[] = {
            "libEGL_mesa.so", "libgallium_dri.so", "libglxshim.so",
            "libcutils.so", "libhardware.so"
    };
    for (const char* name : required) {
        const std::string path = nativeDir + "/" + name;
        if (access(path.c_str(), R_OK) != 0) {
            LOGE("Kopper Zink library missing for this ABI: %s", path.c_str());
            return -21;
        }
    }

    const std::string searchPath = buildRendererSearchPath(nativeDir);

    if (setenv("LD_LIBRARY_PATH", searchPath.c_str(), 1) != 0
            || setenv("POJAV_NATIVEDIR", nativeDir.c_str(), 1) != 0
            || setenv("LIBGL_ES", "3", 1) != 0
            || setenv("MESA_LOADER_DRIVER_OVERRIDE", "zink", 1) != 0
            || setenv("GALLIUM_DRIVER", "zink", 1) != 0
            || setenv("MESA_ANDROID_NO_KMS_SWRAST", "1", 1) != 0
            || setenv("LIB_MESA_NAME", "libglxshim.so", 1) != 0
            || setenv("MESA_GL_VERSION_OVERRIDE", "4.6", 1) != 0
            || setenv("MESA_GLSL_VERSION_OVERRIDE", "460", 1) != 0
            || setenv("allow_higher_compat_version", "true", 1) != 0
            || setenv("ZINK_MAX_SSBO_SIZE_MB", "128", 1) != 0
            || setenv("ZINK_DEBUG", "norp", 1) != 0
            || setenv("POJAV_RENDERER", "opengles3_desktopgl_zink_kopper", 1) != 0
            || setenv("POJAVEXEC_EGL", "libEGL_mesa.so", 1) != 0
            || setenv("SDL_EGL_LIBRARY", "libEGL_mesa.so", 1) != 0
            || setenv("SDL_OPENGL_LIBRARY", "libglxshim.so", 1) != 0) {
        LOGE("Unable to configure Kopper Zink environment");
        return -22;
    }

    if (gKopperEglHandle == nullptr) {
        dlerror();
        gKopperEglHandle = dlopen((nativeDir + "/libEGL_mesa.so").c_str(),
                                  RTLD_NOW | RTLD_GLOBAL);
        if (gKopperEglHandle == nullptr) {
            const char* error = dlerror();
            LOGE("Kopper Zink EGL load failed: %s", error ? error : "unknown");
            return -23;
        }
    }

    if (gKopperGlHandle == nullptr) {
        dlerror();
        gKopperGlHandle = dlopen((nativeDir + "/libglxshim.so").c_str(),
                                 RTLD_NOW | RTLD_GLOBAL);
        if (gKopperGlHandle == nullptr) {
            const char* error = dlerror();
            LOGE("Kopper Zink GL shim load failed: %s", error ? error : "unknown");
            if (gKopperEglHandle != nullptr) {
                dlclose(gKopperEglHandle);
                gKopperEglHandle = nullptr;
            }
            return -24;
        }
    }

    LOGI("Kopper Zink Mesa libraries loaded from %s; using the system Vulkan driver",
         nativeDir.c_str());
    return 0;
}

int loadAngleBackend() {
    if (!clearRendererEnvironment()) return -22;
    // Reapply environment settings for every launch while retaining
    // libraries already loaded by this process.

    Dl_info launcherInfo{};
    if (dladdr(reinterpret_cast<void*>(&loadAngleBackend), &launcherInfo) == 0
            || launcherInfo.dli_fname == nullptr) {
        LOGE("Cannot resolve libsjlaunch.so location for ANGLE");
        return -20;
    }

    std::string launcherPath(launcherInfo.dli_fname);
    const std::size_t slash = launcherPath.find_last_of('/');
    if (slash == std::string::npos) return -20;
    const std::string nativeDir = launcherPath.substr(0, slash);
    const std::string eglPath = nativeDir + "/libEGL_angle.so";
    const std::string glesPath = nativeDir + "/libGLESv2_angle.so";

    if (access(eglPath.c_str(), R_OK) != 0 || access(glesPath.c_str(), R_OK) != 0) {
        LOGE("ANGLE libraries for the current ABI are missing from %s", nativeDir.c_str());
        return -21;
    }

    const std::string searchPath = buildRendererSearchPath(nativeDir);

    if (setenv("LD_LIBRARY_PATH", searchPath.c_str(), 1) != 0
            || setenv("POJAV_NATIVEDIR", nativeDir.c_str(), 1) != 0
            || setenv("LIBGL_ES", "3", 1) != 0
            // Zalith's EGL loader selects ANGLE by this GLES library name,
            // then pairs it with libEGL_angle.so. Use the GLES3 bridge ID so
            // the renderer context path is recognized by the EGL bridge.
            || setenv("LIBGL_GLES", "libGLESv2_angle.so", 1) != 0
            || setenv("ANGLE_DEFAULT_PLATFORM", "vulkan", 1) != 0
            || setenv("POJAV_RENDERER", "opengles3", 1) != 0
            || setenv("POJAVEXEC_EGL", "libEGL_angle.so", 1) != 0
            || setenv("SDL_EGL_LIBRARY", "libEGL_angle.so", 1) != 0
            || setenv("SDL_OPENGL_LIBRARY", "libGLESv2_angle.so", 1) != 0) {
        LOGE("Unable to configure ANGLE environment");
        return -22;
    }

    if (gAngleEglHandle == nullptr) {
        dlerror();
        gAngleEglHandle = dlopen(eglPath.c_str(), RTLD_NOW | RTLD_GLOBAL);
        if (gAngleEglHandle == nullptr) {
            const char* error = dlerror();
            LOGE("ANGLE EGL load failed: %s", error ? error : "unknown");
            return -23;
        }
    }

    if (gAngleGlesHandle == nullptr) {
        dlerror();
        gAngleGlesHandle = dlopen(glesPath.c_str(), RTLD_NOW | RTLD_GLOBAL);
        if (gAngleGlesHandle == nullptr) {
            const char* error = dlerror();
            LOGE("ANGLE GLES load failed: %s", error ? error : "unknown");
            if (gAngleEglHandle != nullptr) {
                dlclose(gAngleEglHandle);
                gAngleEglHandle = nullptr;
            }
            return -24;
        }
    }

    LOGI("ANGLE EGL/GLES backend loaded from %s", nativeDir.c_str());
    return 0;
}

int loadOsMesaBackend(const char* rendererId) {
    if (rendererId == nullptr) return -1;
    if (!clearRendererEnvironment()) return -22;

    const char* fileName = nullptr;
    const char* galliumDriver = nullptr;
    const char* displayName = nullptr;
    void** retainedHandle = nullptr;

    if (std::strcmp(rendererId, "gallium_virgl") == 0) {
        fileName = "libOSMesa_2121.so";
        galliumDriver = "virpipe";
        displayName = "VirGLRenderer";
        retainedHandle = &gVirglOsMesaHandle;
    } else if (std::strcmp(rendererId, "gallium_freedreno") == 0) {
        fileName = "libOSMesa_8.so";
        galliumDriver = "freedreno";
        displayName = "Freedreno";
        retainedHandle = &gFreedrenoOsMesaHandle;
    } else if (std::strcmp(rendererId, "gallium_panfrost") == 0) {
        fileName = "libOSMesa_2300d.so";
        galliumDriver = "panfrost";
        displayName = "Panfrost";
        retainedHandle = &gPanfrostOsMesaHandle;
    } else {
        return -1;
    }

    // VirGL is not an ordinary OSMesa framebuffer backend. It needs the
    // vtest_main server thread plus a dedicated host EGL context and swap
    // callback. Do not report it ready until that lifecycle is integrated.
    if (std::strcmp(rendererId, "gallium_virgl") == 0) {
        LOGE("VirGL activation blocked: vtest server/EGL host lifecycle is not integrated");
        return -25;
    }

    Dl_info launcherInfo{};
    if (dladdr(reinterpret_cast<void*>(&loadOsMesaBackend), &launcherInfo) == 0
            || launcherInfo.dli_fname == nullptr) {
        LOGE("Cannot resolve libsjlaunch.so location for %s", displayName);
        return -20;
    }

    std::string launcherPath(launcherInfo.dli_fname);
    const std::size_t slash = launcherPath.find_last_of('/');
    if (slash == std::string::npos) return -20;
    const std::string nativeDir = launcherPath.substr(0, slash);
    const std::string libraryPath = nativeDir + "/" + fileName;
    if (access(libraryPath.c_str(), R_OK) != 0) {
        LOGE("%s OSMesa library is missing for this ABI: %s",
             displayName, libraryPath.c_str());
        return -21;
    }

    const std::string searchPath = buildRendererSearchPath(nativeDir);
    if (setenv("LD_LIBRARY_PATH", searchPath.c_str(), 1) != 0
            || setenv("POJAV_NATIVEDIR", nativeDir.c_str(), 1) != 0
            || setenv("LIB_MESA_NAME", libraryPath.c_str(), 1) != 0
            || setenv("GALLIUM_DRIVER", galliumDriver, 1) != 0
            || setenv("LIBGL_NOBANNER", "1", 1) != 0) {
        LOGE("Unable to configure %s OSMesa environment", displayName);
        return -22;
    }

    if (*retainedHandle == nullptr) {
        dlerror();
        void* handle = dlopen(libraryPath.c_str(), RTLD_NOW | RTLD_GLOBAL);
        if (handle == nullptr) {
            const char* error = dlerror();
            LOGE("%s OSMesa dlopen failed (%s): %s",
                 displayName, libraryPath.c_str(),
                 error ? error : "unknown");
            return -23;
        }

        // GLFW's OSMesa implementation resolves these symbols dynamically.
        // Validate the exact ABI contract before allowing GLFW to create a context.
        const char* requiredSymbols[] = {
                "OSMesaCreateContextExt",
                "OSMesaDestroyContext",
                "OSMesaMakeCurrent",
                "OSMesaGetColorBuffer",
                "OSMesaGetDepthBuffer",
                "OSMesaGetProcAddress"
        };
        for (const char* symbol : requiredSymbols) {
            dlerror();
            if (dlsym(handle, symbol) == nullptr || dlerror() != nullptr) {
                LOGE("%s OSMesa is missing required GLFW symbol: %s",
                     displayName, symbol);
                dlclose(handle);
                return -24;
            }
        }

        *retainedHandle = handle;
    }

    gActiveOsMesaHandle = *retainedHandle;
    LOGI("%s OSMesa provider loaded; GLFW Android presentation bridge selected: %s",
         displayName, libraryPath.c_str());
    return 0;
}

int inspectBackend(const char* rendererId) {
    Config config{};
    if (!resolve(rendererId, &config)) {
        LOGW("Unknown renderer identifier: %s",
             rendererId ? rendererId : "(null)");
        return -1;
    }

    LOGI("Renderer selected: %s (ID=%s, minimum GLES=%d%s)",
         backendName(config.backend),
         config.id,
         config.minimumGlesMajor,
         config.requiresVulkan ? ", Vulkan required" : "");
    return 0;
}

int activateBackend(const char* rendererId) {
    // Renderer environment and native handles are process-wide. Serialize
    // activation so two launch requests cannot interleave backend setup.
    std::lock_guard<std::mutex> activationLock(gRendererActivationMutex);
    gActiveOsMesaHandle = nullptr;

    Config config{};
    if (!resolve(rendererId, &config)) {
        LOGE("Unknown renderer identifier: %s",
             rendererId ? rendererId : "(null)");
        return -1;
    }

    switch (config.backend) {
        case Backend::GL4ES:
            return loadNativeBackend(
                    "libgl4es_114.so", "opengles2", "GL4ES", 2, &gGl4esHandle);
        case Backend::KRYPTON:
            // NG-GL4ES is built with DEFAULT_ES=3 in its Android CMake setup.
            return loadNativeBackend(
                    "libng_gl4es.so", "krypton", "Krypton Wrapper", 3, &gKryptonHandle);
        case Backend::MOBILEGLUES:
            return loadMobileGluesBackend(&gMobileGluesHandle);
        case Backend::VIRGL:
        case Backend::FREEDRENO:
        case Backend::PANFROST:
            // These Mesa backends use GLFW's OSMesa context API. The pinned
            // GLFW Android patch presents its RGBA framebuffer to ANativeWindow.
            return loadOsMesaBackend(config.id);
        case Backend::KOPPER_ZINK:
            return loadKopperZinkBackend();
        case Backend::ANGLE:
            return loadAngleBackend();
        case Backend::SOFTWARE:
            LOGE("Legacy Software renderer has no bundled software GL backend");
            return -31;
        default:
            LOGE("%s has no activation implementation in this build",
                 backendName(config.backend));
            return -32;
    }
}

void* activeOsMesaHandle() {
    return gActiveOsMesaHandle;
}

} // namespace renderer
} // namespace sj
