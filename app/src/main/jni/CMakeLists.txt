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
# This is the first native SJHE module. It exposes a stable C ABI and
# deliberately has no dependency on host, renderer, runtime, or platform
# modules. Gradle/AGP builds it for each configured Android ABI.
# --------------------------------------------------

add_library(
    sjhe_core
    SHARED
    sjhe/core/src/sjhe_core.cpp
)

target_include_directories(
    sjhe_core
    PUBLIC
    ${CMAKE_CURRENT_SOURCE_DIR}/sjhe/core/include
)

target_compile_features(sjhe_core PRIVATE cxx_std_17)
target_compile_options(sjhe_core PRIVATE -Wall -Wextra -Werror)
set_target_properties(
    sjhe_core
    PROPERTIES
    OUTPUT_NAME "sjhe_core"
    CXX_VISIBILITY_PRESET hidden
    VISIBILITY_INLINES_HIDDEN YES
)

# --------------------------------------------------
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
add_subdirectory("${SJ_UPSTREAM_ROOT}/glfw" "${CMAKE_CURRENT_BINARY_DIR}/glfw")
target_compile_options(glfw PRIVATE -Wno-nullability-completeness)

# --------------------------------------------------
# SJ Launcher Native Launch Engine
# --------------------------------------------------

add_library(
    sjlaunch
    SHARED
    SJNativeLauncher.cpp
    SJContractBridge.cpp
    RendererBridge.cpp
)

target_compile_features(
    sjlaunch
    PRIVATE
    cxx_std_17
)

target_compile_options(
    sjlaunch
    PRIVATE
    -Wall
    -Wextra
)

# --------------------------------------------------
# SJ Launcher Native Runtime
# --------------------------------------------------

add_library(
    sjruntime
    SHARED
    SJNativeRuntime.cpp
)

target_compile_features(
    sjruntime
    PRIVATE
    cxx_std_17
)

target_compile_options(
    sjruntime
    PRIVATE
    -Wall
    -Wextra
)

# --------------------------------------------------
# Android System Libraries
# --------------------------------------------------

find_library(
    android_log_lib
    log
)

find_library(
    android_dl_lib
    dl
)

# --------------------------------------------------
# Link Existing Native Libraries
# --------------------------------------------------

target_link_libraries(
    sjlaunch
    PRIVATE
    ${android_log_lib}
    ${android_dl_lib}
    sjexec
)

target_link_libraries(
    sjruntime
    PRIVATE
    ${android_log_lib}
    ${android_dl_lib}
)

# --------------------------------------------------
# SJ Launcher Renderer Foundation
# Builds libsjrenderer.so independently so the existing
# launcher/runtime JNI libraries remain unchanged.
# --------------------------------------------------

add_library(
    sjrenderer
    STATIC
    renderer/RendererManager.cpp
    renderer/RendererDetector.cpp
    renderer/RendererLoader.cpp
)

set_target_properties(
    sjrenderer
    PROPERTIES POSITION_INDEPENDENT_CODE ON
)

target_include_directories(
    sjrenderer
    PRIVATE
    ${CMAKE_CURRENT_SOURCE_DIR}/renderer
)

target_compile_features(
    sjrenderer
    PRIVATE
    cxx_std_17
)

target_compile_options(
    sjrenderer
    PRIVATE
    -Wall
    -Wextra
)

target_link_libraries(
    sjrenderer
    PRIVATE
    ${android_log_lib}
    ${android_dl_lib}
)

# Link renderer metadata into libsjlaunch.so. This avoids requiring
# a separately loaded libsjrenderer.so in the Java launch process.
target_link_libraries(
    sjlaunch
    PRIVATE
    sjrenderer
)


# --------------------------------------------------
# Mojo-compatible AWT bridge for Forge/NeoForge/OptiFine installers
# --------------------------------------------------

add_library(
    sjawt
    SHARED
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
