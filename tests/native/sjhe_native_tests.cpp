#include "sjhe/core/sjhe_core.h"
#include "sjhe/host/sjhe_host.h"
#include "sjhe/renderer/sjhe_renderer.h"
#include "sjhe/renderer/sjhe_egl.h"
#include "sjhe/renderer/sjhe_transform.h"
#include "sjhe/platform/sjhe_platform.h"
#include "sjhe/exec/sjhe_exec.h"
#include "sjhe/resource/sjhe_resource.h"
#include "sjhe/compat/sjhe_compat.h"
#include "sjhe/runtime/sjhe_runtime.h"
#include "sjhe/coordinator/sjhe_coordinator.h"

#include <cstdio>
#include <cstring>

namespace {
int failures = 0;
#define CHECK(expr) do { if (!(expr)) { \
    std::fprintf(stderr, "FAIL %s:%d: %s\\n", __FILE__, __LINE__, #expr); \
    ++failures; \
} } while (0)

void test_core_and_host() {
    CHECK(sjhe_core_get_abi_version() == SJHE_CORE_ABI_VERSION);
    sjhe_core_info core{};
    core.struct_size = sizeof(core);
    CHECK(sjhe_core_get_info(&core) == SJHE_CORE_STATUS_OK);
    CHECK(core.abi_version == SJHE_CORE_ABI_VERSION);
    CHECK(core.version_major == 0 && core.version_minor == 1 && core.version_patch == 0);
    CHECK(sjhe_core_get_info(nullptr) == SJHE_CORE_STATUS_INVALID_ARGUMENT);
    CHECK(sjhe_core_shutdown() == SJHE_CORE_STATUS_INVALID_STATE);

    CHECK(sjhe_host_get_abi_version() == SJHE_HOST_ABI_VERSION);
    sjhe_host_info host{};
    host.struct_size = sizeof(host);
    CHECK(sjhe_host_get_info(&host) == SJHE_HOST_STATUS_OK);
    CHECK(host.core_abi_version == SJHE_CORE_ABI_VERSION);
    CHECK(sjhe_host_initialize() == SJHE_HOST_STATUS_OK);
    CHECK(sjhe_host_initialize() == SJHE_HOST_STATUS_OK);
    CHECK(sjhe_host_get_state() == SJHE_HOST_STATE_INITIALIZED);
    CHECK(sjhe_core_get_state() == SJHE_CORE_STATE_INITIALIZED);
}

void test_compat_and_runtime() {
    CHECK(sjhe_compat_get_abi_version() == SJHE_COMPAT_ABI_VERSION);
    CHECK(sjhe_compat_profile_count() == 3u);
    sjhe_compat_profile compat{};
    compat.struct_size = sizeof(compat);
    CHECK(sjhe_compat_resolve("26.3", &compat) == SJHE_COMPAT_OK);
    CHECK(std::strcmp(compat.game_version, "26.3") == 0);
    CHECK(std::strcmp(compat.adapter_id, "sjhe-compat-26.3") == 0);
    CHECK(compat.flags == 0u);
    CHECK(sjhe_compat_resolve("26.4", &compat) == SJHE_COMPAT_OK);
    CHECK(sjhe_compat_resolve("26.4.1", &compat) == SJHE_COMPAT_OK);
    CHECK(sjhe_compat_resolve("26.4.2", &compat) == SJHE_COMPAT_UNSUPPORTED_VERSION);
    CHECK(sjhe_compat_resolve(nullptr, &compat) == SJHE_COMPAT_INVALID_ARGUMENT);

    CHECK(sjhe_runtime_get_abi_version() == SJHE_RUNTIME_ABI_VERSION);
    CHECK(sjhe_runtime_select_profile("26.4.1") == SJHE_RUNTIME_STATUS_OK);
    CHECK(sjhe_runtime_select_profile("26.4.2") == SJHE_RUNTIME_STATUS_UNSUPPORTED_VERSION);
    sjhe_runtime_profile_info runtime{};
    runtime.struct_size = sizeof(runtime);
    CHECK(sjhe_runtime_get_selected_profile(&runtime) == SJHE_RUNTIME_STATUS_OK);
    CHECK(std::strcmp(runtime.game_version, "26.4.1") == 0);
    CHECK(sjhe_runtime_initialize() == SJHE_RUNTIME_STATUS_OK);
    CHECK(sjhe_runtime_get_state() == SJHE_RUNTIME_STATE_INITIALIZED);
    CHECK(sjhe_runtime_select_profile("26.3") == SJHE_RUNTIME_STATUS_INVALID_STATE);
    CHECK(sjhe_runtime_shutdown() == SJHE_RUNTIME_STATUS_OK);
    CHECK(sjhe_runtime_get_state() == SJHE_RUNTIME_STATE_SHUTDOWN);

    CHECK(sjhe_host_shutdown() == SJHE_HOST_STATUS_OK);
    CHECK(sjhe_host_get_state() == SJHE_HOST_STATE_SHUTDOWN);
    CHECK(sjhe_core_get_state() == SJHE_CORE_STATE_SHUTDOWN);
}

void test_egl_contract() {
    sjhe_egl_info info{};
    info.struct_size = sizeof(info);
    CHECK(sjhe_egl_create(static_cast<uintptr_t>(1), 3u) == SJHE_EGL_UNSUPPORTED);
    CHECK(sjhe_egl_make_current() == SJHE_EGL_UNSUPPORTED);
    CHECK(sjhe_egl_clear_current() == SJHE_EGL_UNSUPPORTED);
    CHECK(sjhe_egl_resize(1280u, 720u) == SJHE_EGL_UNSUPPORTED);
    CHECK(sjhe_egl_begin_frame(0.1f, 0.2f, 0.3f, 1.0f) == SJHE_EGL_UNSUPPORTED);
    CHECK(sjhe_egl_end_frame() == SJHE_EGL_UNSUPPORTED);
    CHECK(sjhe_egl_begin_frame(-0.1f, 0.2f, 0.3f, 1.0f) == SJHE_EGL_INVALID_ARGUMENT);
    CHECK(sjhe_egl_begin_frame(0.1f, 0.2f, 0.3f, 1.1f) == SJHE_EGL_INVALID_ARGUMENT);
    CHECK(sjhe_egl_swap_buffers() == SJHE_EGL_UNSUPPORTED);
    CHECK(sjhe_egl_get_info(&info) == SJHE_EGL_UNSUPPORTED);
    CHECK(sjhe_egl_destroy() == SJHE_EGL_UNSUPPORTED);
    uint32_t resource_id = 0;
    const char shader_source[] = "void main() {}";
    CHECK(sjhe_gles_create_shader(0x8B31u, shader_source,
            static_cast<uint32_t>(sizeof(shader_source) - 1u), &resource_id) == SJHE_EGL_UNSUPPORTED);
    CHECK(sjhe_gles_create_shader(0x8B31u, nullptr, 1u, &resource_id) == SJHE_EGL_INVALID_ARGUMENT);
    CHECK(sjhe_gles_create_program(1u, 2u, &resource_id) == SJHE_EGL_UNSUPPORTED);
    CHECK(sjhe_gles_create_buffer(0x8892u, shader_source,
            static_cast<uint32_t>(sizeof(shader_source)), 0x88E4u, &resource_id) == SJHE_EGL_UNSUPPORTED);
    CHECK(sjhe_gles_create_buffer(0x8892u, nullptr, 4u, 0x88E4u, &resource_id) == SJHE_EGL_INVALID_ARGUMENT);
    CHECK(sjhe_gles_create_texture_rgba(1u, 1u, nullptr, &resource_id) == SJHE_EGL_UNSUPPORTED);
    CHECK(sjhe_gles_create_texture_rgba(0u, 1u, nullptr, &resource_id) == SJHE_EGL_INVALID_ARGUMENT);
    CHECK(sjhe_gles_delete_resource(SJHE_GLES_RESOURCE_BUFFER, 1u) == SJHE_EGL_UNSUPPORTED);
    CHECK(sjhe_gles_release_all_resources() == SJHE_EGL_UNSUPPORTED);
    CHECK(sjhe_gles_use_program(1u) == SJHE_EGL_UNSUPPORTED);
    CHECK(sjhe_gles_bind_array_buffer(1u) == SJHE_EGL_UNSUPPORTED);
    CHECK(sjhe_gles_bind_element_buffer(1u) == SJHE_EGL_UNSUPPORTED);
    CHECK(sjhe_gles_set_vertex_attribute(0u, 5u, 0x1406u, 0u, 0u, 0u)
            == SJHE_EGL_INVALID_ARGUMENT);
    CHECK(sjhe_gles_set_vertex_attribute(0u, 3u, 0x1406u, 0u, 0u, 0u)
            == SJHE_EGL_UNSUPPORTED);
    CHECK(sjhe_gles_draw_arrays(0x0004u, 0, 0u) == SJHE_EGL_INVALID_ARGUMENT);
    CHECK(sjhe_gles_draw_arrays(0x0004u, 0, 3u) == SJHE_EGL_UNSUPPORTED);
    CHECK(sjhe_gles_draw_elements(0x0004u, 3u, 0x1405u, 0u)
            == SJHE_EGL_INVALID_ARGUMENT);
    CHECK(sjhe_gles_draw_elements(0x0004u, 3u, 0x1403u, 0u)
            == SJHE_EGL_UNSUPPORTED);
    CHECK(sjhe_gles_bind_texture_2d(1u, 0u) == SJHE_EGL_UNSUPPORTED);

    CHECK(sjhe_gles_get_uniform_location(1u,"uColor",nullptr)==SJHE_EGL_INVALID_ARGUMENT);
    int32_t uniform_location=-1;
    CHECK(sjhe_gles_get_uniform_location(1u,"uColor",&uniform_location)==SJHE_EGL_UNSUPPORTED);
    CHECK(sjhe_gles_set_uniform_int(0,2)==SJHE_EGL_UNSUPPORTED);
    CHECK(sjhe_gles_set_uniform_int(-1,2)==SJHE_EGL_INVALID_ARGUMENT);
    CHECK(sjhe_gles_set_uniform_float(0,0.5f)==SJHE_EGL_UNSUPPORTED);
    const float uniform_values[4]={1.0f,0.5f,0.25f,1.0f};
    CHECK(sjhe_gles_set_uniform_vec(0,4u,uniform_values)==SJHE_EGL_UNSUPPORTED);
    CHECK(sjhe_gles_set_uniform_vec(0,1u,uniform_values)==SJHE_EGL_INVALID_ARGUMENT);
    CHECK(sjhe_gles_set_uniform_mat4(0,uniform_values,1u)==SJHE_EGL_INVALID_ARGUMENT);
    CHECK(sjhe_gles_bind_material(1u,0,1,uniform_values,0u,0u)==SJHE_EGL_UNSUPPORTED);
    CHECK(sjhe_egl_create(0u, 3u) == SJHE_EGL_INVALID_ARGUMENT);
    CHECK(sjhe_egl_create(static_cast<uintptr_t>(1), 4u) == SJHE_EGL_INVALID_ARGUMENT);
}

void test_renderer() {
    CHECK(sjhe_renderer_get_abi_version() == SJHE_RENDERER_ABI_VERSION);
    sjhe_render_capabilities caps{};
    caps.struct_size = sizeof(caps);
    caps.vulkan_available = 1;
    caps.opengles_available = 1;
    caps.compatibility_available = 1;
    caps.vulkan_api_version = 1;
    caps.opengles_major = 3;
    sjhe_render_selection selection{};
    selection.struct_size = sizeof(selection);
    CHECK(sjhe_renderer_select_backend(SJHE_RENDER_BACKEND_AUTO, &caps, &selection)
            == SJHE_RENDER_STATUS_OK);
    CHECK(selection.selected_backend == SJHE_RENDER_BACKEND_VULKAN);
    CHECK(sjhe_renderer_prepare_backend(&selection) == SJHE_RENDER_STATUS_OK);
    CHECK(sjhe_renderer_get_state() == SJHE_RENDERER_STATE_PREPARED);
    CHECK(sjhe_renderer_get_active_backend() == SJHE_RENDER_BACKEND_VULKAN);
    CHECK(sjhe_renderer_release_backend() == SJHE_RENDER_STATUS_OK);

    caps.vulkan_available = 0;
    selection.struct_size = sizeof(selection);
    CHECK(sjhe_renderer_select_backend(SJHE_RENDER_BACKEND_VULKAN, &caps, &selection)
            == SJHE_RENDER_STATUS_UNSUPPORTED_BACKEND);
    CHECK(sjhe_renderer_select_backend(SJHE_RENDER_BACKEND_AUTO, nullptr, &selection)
            == SJHE_RENDER_STATUS_INVALID_ARGUMENT);
}


void test_transform_and_lighting() {
    float identity[16]={};
    CHECK(sjhe_mat4_identity(identity)==SJHE_TRANSFORM_OK);
    CHECK(identity[0]==1.0f && identity[5]==1.0f && identity[10]==1.0f && identity[15]==1.0f);
    float translation[16]={}, scale[16]={}, combined[16]={};
    CHECK(sjhe_mat4_translation(2.0f,3.0f,4.0f,translation)==SJHE_TRANSFORM_OK);
    CHECK(sjhe_mat4_scale(2.0f,2.0f,2.0f,scale)==SJHE_TRANSFORM_OK);
    CHECK(sjhe_mat4_multiply(translation,scale,combined)==SJHE_TRANSFORM_OK);
    CHECK(combined[12]==2.0f && combined[13]==3.0f && combined[14]==4.0f);
    float rotation[16]={};
    CHECK(sjhe_mat4_rotation_axis(1.0f,0.0f,1.0f,0.0f,rotation)==SJHE_TRANSFORM_OK);
    CHECK(sjhe_mat4_rotation_axis(1.0f,0.0f,0.0f,0.0f,rotation)==SJHE_TRANSFORM_DEGENERATE);
    CHECK(sjhe_mat4_perspective(1.0f,16.0f/9.0f,0.1f,100.0f,combined)==SJHE_TRANSFORM_OK);
    CHECK(sjhe_mat4_perspective(1.0f,0.0f,0.1f,100.0f,combined)==SJHE_TRANSFORM_INVALID_ARGUMENT);
    const float eye[3]={0.0f,0.0f,3.0f}, center[3]={0.0f,0.0f,0.0f}, up[3]={0.0f,1.0f,0.0f};
    CHECK(sjhe_mat4_look_at(eye,center,up,combined)==SJHE_TRANSFORM_OK);
    CHECK(sjhe_mat4_look_at(eye,eye,up,combined)==SJHE_TRANSFORM_DEGENERATE);
    const float normal[3]={0.0f,0.0f,1.0f}, light[3]={0.0f,0.0f,1.0f};
    const float ambient[4]={0.1f,0.1f,0.1f,1.0f}, diffuse[4]={0.7f,0.5f,0.3f,0.0f};
    float color[4]={};
    CHECK(sjhe_lighting_directional(normal,light,ambient,diffuse,color)==SJHE_TRANSFORM_OK);
    CHECK(color[0]>0.79f && color[0]<0.81f && color[3]==1.0f);
    const float zero[3]={0.0f,0.0f,0.0f};
    CHECK(sjhe_lighting_directional(zero,light,ambient,diffuse,color)==SJHE_TRANSFORM_DEGENERATE);
    CHECK(sjhe_mat4_identity(nullptr)==SJHE_TRANSFORM_INVALID_ARGUMENT);
}

void test_platform() {
    CHECK(sjhe_platform_get_abi_version() == SJHE_PLATFORM_ABI_VERSION);
    sjhe_platform_info info{};
    info.struct_size = sizeof(info);
    info.android_api_level = 35;
    info.vulkan_available = 1;
    info.vulkan_api_version = 1;
    info.opengles_available = 1;
    info.opengles_major = 3;
    info.egl_available = 1;
    info.native_window_available = 1;
    CHECK(sjhe_platform_initialize(&info) == SJHE_PLATFORM_STATUS_OK);
    CHECK(sjhe_platform_attach_window(static_cast<uintptr_t>(1)) == SJHE_PLATFORM_STATUS_OK);
    CHECK(sjhe_platform_get_state() == SJHE_PLATFORM_STATE_SURFACE_ATTACHED);
    CHECK(sjhe_platform_update_surface_size(0, 720) == SJHE_PLATFORM_STATUS_INVALID_ARGUMENT);
    CHECK(sjhe_platform_update_surface_size(1280, 720) == SJHE_PLATFORM_STATUS_OK);
    uint32_t surface_width = 0, surface_height = 0;
    CHECK(sjhe_platform_get_surface_size(&surface_width, &surface_height) == SJHE_PLATFORM_STATUS_OK);
    CHECK(surface_width == 1280 && surface_height == 720);
    CHECK(sjhe_platform_detach_window() == SJHE_PLATFORM_STATUS_OK);
    CHECK(sjhe_platform_get_surface_size(&surface_width, &surface_height) == SJHE_PLATFORM_STATUS_INVALID_STATE);
    CHECK(sjhe_platform_update_info(&info) == SJHE_PLATFORM_STATUS_OK);
    CHECK(sjhe_platform_shutdown() == SJHE_PLATFORM_STATUS_OK);
    CHECK(sjhe_platform_attach_window(static_cast<uintptr_t>(1)) == SJHE_PLATFORM_STATUS_INVALID_STATE);
}

void test_exec() {
    CHECK(sjhe_exec_get_abi_version() == SJHE_EXEC_ABI_VERSION);
    sjhe_exec_render_spec spec{};
    spec.struct_size = sizeof(spec);
    CHECK(sjhe_exec_get_render_spec(&spec) == SJHE_EXEC_STATUS_INVALID_STATE);
    spec.force_gles_context = 1;
    spec.override_major_version = 3;
    spec.display_width = 1920;
    spec.display_height = 1080;
    spec.display_refresh_rate = 60.0f;
    CHECK(sjhe_exec_configure_render_spec(&spec) == SJHE_EXEC_STATUS_OK);
    sjhe_exec_render_spec actual{};
    actual.struct_size = sizeof(actual);
    CHECK(sjhe_exec_get_render_spec(&actual) == SJHE_EXEC_STATUS_OK);
    CHECK(actual.display_width == 1920 && actual.display_height == 1080);
    CHECK(actual.force_gles_context == 1);
    CHECK(sjhe_exec_apply_bigcore_affinity() == SJHE_EXEC_STATUS_OK);
    spec.display_height = 0;
    CHECK(sjhe_exec_configure_render_spec(&spec) == SJHE_EXEC_STATUS_INVALID_ARGUMENT);
}

void test_resource() {
    CHECK(sjhe_resource_get_abi_version() == SJHE_RESOURCE_ABI_VERSION);
    sjhe_resource_registry_clear();
    CHECK(sjhe_resource_validate_id("textures.blocks.stone") == SJHE_RESOURCE_OK);
    CHECK(sjhe_resource_validate_id("../escape") == SJHE_RESOURCE_INVALID_ID);
    CHECK(sjhe_resource_validate_relative_path("assets/minecraft/stone.png") == SJHE_RESOURCE_OK);
    CHECK(sjhe_resource_validate_relative_path("../outside") == SJHE_RESOURCE_INVALID_PATH);
    CHECK(sjhe_resource_validate_relative_path("/absolute/path") == SJHE_RESOURCE_INVALID_PATH);

    sjhe_resource_descriptor descriptor{};
    descriptor.struct_size = sizeof(descriptor);
    descriptor.schema_version = 1;
    descriptor.resource_type = SJHE_RESOURCE_TYPE_ASSET;
    std::strncpy(descriptor.resource_id, "test.asset", sizeof(descriptor.resource_id) - 1);
    std::strncpy(descriptor.relative_path, "assets/test.bin", sizeof(descriptor.relative_path) - 1);
    CHECK(sjhe_resource_register(&descriptor) == SJHE_RESOURCE_OK);
    CHECK(sjhe_resource_register(&descriptor) == SJHE_RESOURCE_ALREADY_EXISTS);
    CHECK(sjhe_resource_registry_count() == 1u);

    sjhe_resource_descriptor fetched{};
    fetched.struct_size = sizeof(fetched);
    CHECK(sjhe_resource_get("test.asset", &fetched) == SJHE_RESOURCE_OK);
    CHECK(std::strcmp(fetched.relative_path, "assets/test.bin") == 0);
    CHECK(sjhe_resource_remove("test.asset") == SJHE_RESOURCE_OK);
    CHECK(sjhe_resource_remove("test.asset") == SJHE_RESOURCE_NOT_FOUND);
    CHECK(sjhe_resource_registry_count() == 0u);
}

void test_coordinator() {
    CHECK(sjhe_coordinator_get_abi_version() == SJHE_COORDINATOR_ABI_VERSION);
    sjhe_coordinator_config config{};
    config.struct_size = sizeof(config);
    config.game_version = "26.4.1";
    config.platform.struct_size = sizeof(config.platform);
    config.platform.android_api_level = 35;
    config.platform.opengles_available = 1;
    config.platform.opengles_major = 3;
    config.platform.egl_available = 1;
    config.platform.native_window_available = 1;
    config.requested_backend = SJHE_RENDER_BACKEND_OPENGL_ES;
    config.compatibility_available = 1;
    config.execution.struct_size = sizeof(config.execution);
    config.execution.force_gles_context = 1;
    config.execution.override_major_version = 3;
    config.execution.display_width = 1920;
    config.execution.display_height = 1080;
    config.execution.display_refresh_rate = 60.0f;

    CHECK(sjhe_coordinator_start(&config) == SJHE_COORDINATOR_OK);
    CHECK(sjhe_coordinator_get_state() == SJHE_COORDINATOR_RUNNING);
    CHECK(sjhe_host_get_state() == SJHE_HOST_STATE_INITIALIZED);
    CHECK(sjhe_runtime_get_state() == SJHE_RUNTIME_STATE_INITIALIZED);
    CHECK(sjhe_platform_get_state() == SJHE_PLATFORM_STATE_READY);
    CHECK(sjhe_renderer_get_state() == SJHE_RENDERER_STATE_PREPARED);
    CHECK(sjhe_renderer_get_active_backend() == SJHE_RENDER_BACKEND_OPENGL_ES);

    CHECK(sjhe_coordinator_shutdown() == SJHE_COORDINATOR_OK);
    CHECK(sjhe_coordinator_get_state() == SJHE_COORDINATOR_STOPPED);
    CHECK(sjhe_renderer_get_state() == SJHE_RENDERER_STATE_RELEASED);
    CHECK(sjhe_platform_get_state() == SJHE_PLATFORM_STATE_SHUTDOWN);
    CHECK(sjhe_runtime_get_state() == SJHE_RUNTIME_STATE_SHUTDOWN);
    CHECK(sjhe_host_get_state() == SJHE_HOST_STATE_SHUTDOWN);
}

}

int main() {
    test_core_and_host();
    test_compat_and_runtime();
    test_renderer();
    test_egl_contract();
    test_transform_and_lighting();
    test_platform();
    test_exec();
    test_resource();
    test_coordinator();
    if (failures != 0) {
        std::fprintf(stderr, "SJHE native tests: %d failure(s)\\n", failures);
        return 1;
    }
    std::puts("SJHE native tests: all checks passed");
    return 0;
}
