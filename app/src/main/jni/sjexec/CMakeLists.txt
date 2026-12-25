cmake_minimum_required(VERSION 3.22.1)

project(sjexec LANGUAGES C)

add_library(sjexec SHARED
        sjexec.c
        egl_provider_cache.c
        vulkan_loader.c
        utils.c
        affinity.c
        driver_helper/nsbypass.c
        driver_helper/elf_soname_patch.c
        driver_helper/fake_dlfcn.c
        driver_helper/func_locator.c)

target_include_directories(sjexec PRIVATE
        "${CMAKE_CURRENT_SOURCE_DIR}"
        "${CMAKE_CURRENT_SOURCE_DIR}/driver_helper")
target_include_directories(sjexec PUBLIC include)
target_link_libraries(sjexec PRIVATE log dl android)
target_compile_definitions(sjexec PRIVATE ENABLE_VULKAN_OVERRIDE)

add_library(sjlinkerhook SHARED driver_helper/hook.c)
target_link_options(sjlinkerhook PRIVATE "-Wl,-z,global")

if(CMAKE_ANDROID_ARCH_ABI STREQUAL "arm64-v8a")
    target_sources(sjexec PRIVATE driver_helper/arm64_func_locator.c)
    target_compile_definitions(sjexec PRIVATE USE_ARM64_LOCATOR ENABLE_QGL_REDIRECT)

    add_library(sjfopenhook SHARED driver_helper/fopen_hook.c)
    target_include_directories(sjfopenhook PRIVATE "${CMAKE_CURRENT_SOURCE_DIR}")
    target_link_options(sjfopenhook PRIVATE "-Wl,-z,global")
endif()

target_link_options(sjexec PRIVATE
        "-Wl,--version-script=${CMAKE_CURRENT_SOURCE_DIR}/version.script")
set_target_properties(sjexec PROPERTIES
        LINK_DEPENDS "${CMAKE_CURRENT_SOURCE_DIR}/version.script")
