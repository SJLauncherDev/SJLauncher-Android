cmake_minimum_required(VERSION 3.22.1)

project(sjlaunch LANGUAGES C CXX)

# The native source is intentionally architecture-neutral across the Android
# ABIs supported by SJ Launcher. Keep this list aligned with JavaRuntimeManager.
if(ANDROID)
    set(SJ_SUPPORTED_ANDROID_ABIS
            arm64-v8a
            armeabi-v7a
            x86
            x86_64)
    if(NOT CMAKE_ANDROID_ARCH_ABI IN_LIST SJ_SUPPORTED_ANDROID_ABIS)
        message(FATAL_ERROR
                "Unsupported SJ Launcher Android ABI: ${CMAKE_ANDROID_ARCH_ABI}")
    endif()
endif()

# --------------------------------------------------
# SJ Horizon Engine - Unified Native Core
# --------------------------------------------------
add_library(sjhe_core SHARED sjhe/core/src/sjhe_core.cpp)
target_include_directories(sjhe_core PUBLIC ${CMAKE_CURRENT_SOURCE_DIR}/sjhe/core/include)
target_compile_features(sjhe_core PRIVATE cxx_std_17)
target_compile_options(sjhe_core PRIVATE -Wall -Wextra -Werror)
set_target_properties(sjhe_core PROPERTIES
    OUTPUT_NAME "sjhe_core"
    CXX_VISIBILITY_PRESET hidden
    VISIBILITY_INLINES_HIDDEN YES
)

# --------------------------------------------------
# SJ Horizon Engine - Renderer Interface / Backend Selector
# This module selects from externally probed capabilities. It does not yet
# create Vulkan/GLES contexts or render frames.
# --------------------------------------------------
add_library(sjhe_renderer SHARED
    sjhe/renderer/src/sjhe_renderer.cpp
    sjhe/renderer/src/sjhe_egl.cpp
    sjhe/renderer/src/sjhe_transform.cpp
)
target_include_directories(sjhe_renderer PUBLIC
    ${CMAKE_CURRENT_SOURCE_DIR}/sjhe/renderer/include
)
target_compile_features(sjhe_renderer PRIVATE cxx_std_17)
target_compile_options(sjhe_renderer PRIVATE -Wall -Wextra -Werror)
if(ANDROID)
    find_library(SJHE_EGL_LIBRARY EGL REQUIRED)
    find_library(SJHE_GLES_LIBRARY GLESv2 REQUIRED)
    target_link_libraries(sjhe_renderer PRIVATE ${SJHE_EGL_LIBRARY} ${SJHE_GLES_LIBRARY} android)
endif()
set_target_properties(sjhe_renderer PROPERTIES
    OUTPUT_NAME "sjhe_renderer"
    CXX_VISIBILITY_PRESET hidden
    VISIBILITY_INLINES_HIDDEN YES
)

# --------------------------------------------------
# SJ Horizon Engine - Android Native Host
# The host coordinates the core lifecycle and owns the SJHE JNI boundary.
# --------------------------------------------------
add_library(sjhe_host SHARED
    sjhe/host/src/sjhe_host.cpp
    sjhe/host/src/sjhe_host_jni.cpp
    sjhe/coordinator/src/sjhe_coordinator.cpp
)
target_include_directories(sjhe_host PUBLIC
    ${CMAKE_CURRENT_SOURCE_DIR}/sjhe/host/include
    ${CMAKE_CURRENT_SOURCE_DIR}/sjhe/coordinator/include
)
target_include_directories(sjhe_host PRIVATE
    ${CMAKE_CURRENT_SOURCE_DIR}/sjhe/runtime/include
    ${CMAKE_CURRENT_SOURCE_DIR}/sjhe/renderer/include
    ${CMAKE_CURRENT_SOURCE_DIR}/sjhe/platform/include
    ${CMAKE_CURRENT_SOURCE_DIR}/sjhe/exec/include
    ${CMAKE_CURRENT_SOURCE_DIR}/sjhe/resource/include
)
target_include_directories(sjhe_host PRIVATE
    ${CMAKE_CURRENT_SOURCE_DIR}/sjhe/core/include
)
target_compile_features(sjhe_host PRIVATE cxx_std_17)
target_compile_options(sjhe_host PRIVATE -Wall -Wextra -Werror)
target_link_libraries(sjhe_host PRIVATE sjhe_core android)
set_target_properties(sjhe_host PROPERTIES
    OUTPUT_NAME "sjhe_host"
    CXX_VISIBILITY_PRESET hidden
    VISIBILITY_INLINES_HIDDEN YES
)

# --------------------------------------------------
# SJ Horizon Engine - Exact-version Compatibility Bridge
# Resolves registered compatibility slots; no game patching or runtime hooks.
# --------------------------------------------------
add_library(sjhe_compat SHARED sjhe/compat/src/sjhe_compat.cpp)
target_include_directories(sjhe_compat PUBLIC ${CMAKE_CURRENT_SOURCE_DIR}/sjhe/compat/include)
target_compile_features(sjhe_compat PRIVATE cxx_std_17)
target_compile_options(sjhe_compat PRIVATE -Wall -Wextra -Werror)
set_target_properties(sjhe_compat PROPERTIES
    OUTPUT_NAME "sjhe_compat"
    CXX_VISIBILITY_PRESET hidden
    VISIBILITY_INLINES_HIDDEN YES
)

# --------------------------------------------------
# SJ Horizon Engine - Runtime Integration
# Exact-version profile dispatch foundation; no game process attachment.
# --------------------------------------------------
add_library(sjhe_runtime SHARED sjhe/runtime/src/sjhe_runtime.cpp)
target_include_directories(sjhe_runtime PUBLIC
    ${CMAKE_CURRENT_SOURCE_DIR}/sjhe/runtime/include
)
target_include_directories(sjhe_runtime PRIVATE
    ${CMAKE_CURRENT_SOURCE_DIR}/sjhe/core/include
    ${CMAKE_CURRENT_SOURCE_DIR}/sjhe/compat/include
)
target_compile_features(sjhe_runtime PRIVATE cxx_std_17)
target_compile_options(sjhe_runtime PRIVATE -Wall -Wextra -Werror)
target_link_libraries(sjhe_runtime PRIVATE sjhe_core sjhe_compat)
set_target_properties(sjhe_runtime PROPERTIES
    OUTPUT_NAME "sjhe_runtime"
    CXX_VISIBILITY_PRESET hidden
    VISIBILITY_INLINES_HIDDEN YES
)

# --------------------------------------------------
# SJ Horizon Engine - Android Platform Services
# Validates host-supplied capabilities and tracks borrowed window lifecycle.
# --------------------------------------------------
add_library(sjhe_platform SHARED sjhe/platform/src/sjhe_platform.cpp)
target_include_directories(sjhe_platform PUBLIC
    ${CMAKE_CURRENT_SOURCE_DIR}/sjhe/platform/include
)
target_compile_features(sjhe_platform PRIVATE cxx_std_17)
target_compile_options(sjhe_platform PRIVATE -Wall -Wextra -Werror)
set_target_properties(sjhe_platform PROPERTIES
    OUTPUT_NAME "sjhe_platform"
    CXX_VISIBILITY_PRESET hidden
    VISIBILITY_INLINES_HIDDEN YES
)

# --------------------------------------------------
# SJ Horizon Engine - Resource metadata and registry bridge
# No file I/O or archive extraction is performed by this module.
add_library(sjhe_resource SHARED sjhe/resource/src/sjhe_resource.cpp)
target_include_directories(sjhe_resource PUBLIC ${CMAKE_CURRENT_SOURCE_DIR}/sjhe/resource/include)
target_compile_features(sjhe_resource PRIVATE cxx_std_17)
target_compile_options(sjhe_resource PRIVATE -Wall -Wextra -Werror)
set_target_properties(sjhe_resource PROPERTIES
    OUTPUT_NAME "sjhe_resource"
    CXX_VISIBILITY_PRESET hidden
    VISIBILITY_INLINES_HIDDEN YES
)

# GLFW Android Surface backend + SJExec EGL/Vulkan provider.
# GLFW remains a pinned upstream submodule; SJExec is ported in-tree.
# --------------------------------------------------
set(GLFW_BUILD_WAYLAND OFF CACHE BOOL "" FORCE)
set(GLFW_BUILD_X11 OFF CACHE BOOL "" FORCE)
set(GLFW_BUILD_ANDROID ON CACHE BOOL "" FORCE)
set(GLFW_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(GLFW_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(GLFW_INSTALL OFF CACHE BOOL "" FORCE)
set(BUILD_SHARED_LIBS ON CACHE BOOL "" FORCE)

set(SJ_UPSTREAM_ROOT "${CMAKE_CURRENT_SOURCE_DIR}/../../../../")
include("${CMAKE_CURRENT_SOURCE_DIR}/cmake/SJPatchGlfwOSMesa.cmake")
add_subdirectory("${CMAKE_CURRENT_SOURCE_DIR}/sjexec" "${CMAKE_CURRENT_BINARY_DIR}/sjexec")
# Mojo GLFW Android backend expects the MojoExec target name/API.
# SJExec provides the compatible implementation used by this launcher.
add_library(mojoexec ALIAS sjexec)

# --------------------------------------------------
# SJ Horizon Engine - Execution Services adapter
# Narrow C ABI over the existing sjexec target.
# --------------------------------------------------
add_library(sjhe_exec SHARED sjhe/exec/src/sjhe_exec.cpp)
target_include_directories(sjhe_exec PUBLIC ${CMAKE_CURRENT_SOURCE_DIR}/sjhe/exec/include)
target_include_directories(sjhe_exec PRIVATE ${CMAKE_CURRENT_SOURCE_DIR}/sjexec/include)
target_compile_features(sjhe_exec PRIVATE cxx_std_17)
target_compile_options(sjhe_exec PRIVATE -Wall -Wextra -Werror)
target_link_libraries(sjhe_exec PRIVATE sjexec)
set_target_properties(sjhe_exec PROPERTIES
    OUTPUT_NAME "sjhe_exec"
    CXX_VISIBILITY_PRESET hidden
    VISIBILITY_INLINES_HIDDEN YES
)

add_subdirectory("${SJ_UPSTREAM_ROOT}/glfw" "${CMAKE_CURRENT_BINARY_DIR}/glfw")
target_compile_options(glfw PRIVATE -Wno-nullability-completeness)

# --------------------------------------------------
# SJ Launcher Native Launch Engine
# --------------------------------------------------
add_library(sjlaunch SHARED SJNativeLauncher.cpp SJContractBridge.cpp RendererBridge.cpp)
target_compile_features(sjlaunch PRIVATE cxx_std_17)
target_compile_options(sjlaunch PRIVATE -Wall -Wextra)

# --------------------------------------------------
# SJ Launcher Native Runtime
# --------------------------------------------------
add_library(sjruntime SHARED SJNativeRuntime.cpp)
target_compile_features(sjruntime PRIVATE cxx_std_17)
target_compile_options(sjruntime PRIVATE -Wall -Wextra)

# --------------------------------------------------
# Android System Libraries
# --------------------------------------------------
find_library(android_log_lib log)
find_library(android_dl_lib dl)

# --------------------------------------------------
# Link Existing Native Libraries
# --------------------------------------------------
target_link_libraries(sjlaunch PRIVATE ${android_log_lib} ${android_dl_lib} sjexec)
target_link_libraries(sjruntime PRIVATE ${android_log_lib} ${android_dl_lib})

# --------------------------------------------------
# Existing SJ Launcher Renderer Foundation (unchanged)
# --------------------------------------------------
add_library(sjrenderer STATIC
    renderer/RendererManager.cpp
    renderer/RendererDetector.cpp
    renderer/RendererLoader.cpp
)
set_target_properties(sjrenderer PROPERTIES POSITION_INDEPENDENT_CODE ON)
target_include_directories(sjrenderer PRIVATE ${CMAKE_CURRENT_SOURCE_DIR}/renderer)
target_compile_features(sjrenderer PRIVATE cxx_std_17)
target_compile_options(sjrenderer PRIVATE -Wall -Wextra)
target_link_libraries(sjrenderer PRIVATE ${android_log_lib} ${android_dl_lib})
target_link_libraries(sjlaunch PRIVATE sjrenderer)

# The host JNI boundary contains the runtime coordinator and therefore owns
# the native dependency closure for the explicitly requested SJHE startup.
target_link_libraries(sjhe_host PRIVATE
    sjhe_runtime
    sjhe_renderer
    sjhe_platform
    sjhe_exec
)

# --------------------------------------------------
# Mojo-compatible AWT bridge for Forge/NeoForge/OptiFine installers
# --------------------------------------------------
add_library(sjawt SHARED
    awt/awt.c
    awt/awt_window.c
    awt/awt_util.c
    awt/awt_input.c
    awt/awt_clipboard.c
    awt/awt_mapper.c
)
target_compile_features(sjawt PRIVATE c_std_11)
target_compile_options(sjawt PRIVATE -Wno-unused-parameter)
target_link_libraries(sjawt PRIVATE ${android_log_lib} ${android_dl_lib} android)

add_library(awt_headless SHARED awt_xawt/dummy.c)
add_library(awt_xawt SHARED awt_xawt/xawt_fake.c)
target_link_libraries(awt_xawt PRIVATE awt_headless)
