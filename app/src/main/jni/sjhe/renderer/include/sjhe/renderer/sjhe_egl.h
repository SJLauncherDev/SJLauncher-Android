#ifndef SJHE_EGL_H
#define SJHE_EGL_H

#include <stdint.h>
#include "sjhe/renderer/sjhe_renderer.h"

#ifdef __cplusplus
extern "C" {
#endif

typedef enum sjhe_egl_status {
    SJHE_EGL_OK = 0,
    SJHE_EGL_INVALID_ARGUMENT = 1,
    SJHE_EGL_INVALID_STATE = 2,
    SJHE_EGL_UNSUPPORTED = 3,
    SJHE_EGL_INITIALIZATION_FAILED = 4,
    SJHE_EGL_CONFIG_FAILED = 5,
    SJHE_EGL_CONTEXT_FAILED = 6,
    SJHE_EGL_SURFACE_FAILED = 7,
    SJHE_EGL_CONTEXT_LOST = 8
} sjhe_egl_status;

typedef struct sjhe_egl_info {
    uint32_t struct_size;
    uint32_t gles_major;
    uint32_t width;
    uint32_t height;
    uint32_t display_initialized;
    uint32_t context_created;
    uint32_t window_surface_created;
    uint32_t current_on_calling_thread;
} sjhe_egl_info;

/* Android implementation. The native window is borrowed and must outlive destroy(). */
SJHE_RENDERER_API sjhe_egl_status sjhe_egl_create(
        uintptr_t borrowed_native_window, uint32_t gles_major);
SJHE_RENDERER_API sjhe_egl_status sjhe_egl_make_current(void);
SJHE_RENDERER_API sjhe_egl_status sjhe_egl_clear_current(void);
SJHE_RENDERER_API sjhe_egl_status sjhe_egl_resize(uint32_t width, uint32_t height);
SJHE_RENDERER_API sjhe_egl_status sjhe_egl_begin_frame(float red, float green, float blue, float alpha);
SJHE_RENDERER_API sjhe_egl_status sjhe_egl_end_frame(void);
SJHE_RENDERER_API sjhe_egl_status sjhe_egl_swap_buffers(void);

typedef enum sjhe_gles_resource_type {
    SJHE_GLES_RESOURCE_SHADER = 1,
    SJHE_GLES_RESOURCE_PROGRAM = 2,
    SJHE_GLES_RESOURCE_BUFFER = 3,
    SJHE_GLES_RESOURCE_TEXTURE = 4
} sjhe_gles_resource_type;

/* GLES resources are valid only for the current EGL context. */
SJHE_RENDERER_API sjhe_egl_status sjhe_gles_create_shader(
        uint32_t shader_type, const char* source, uint32_t source_length, uint32_t* shader_id);
SJHE_RENDERER_API sjhe_egl_status sjhe_gles_create_program(
        uint32_t vertex_shader, uint32_t fragment_shader, uint32_t* program_id);
/* Module 24: tracked GPU buffer updates and accounting (bytes are estimates from uploads). */
SJHE_RENDERER_API sjhe_egl_status sjhe_gles_update_buffer(
        uint32_t buffer_id, uint32_t offset_bytes, const void* data, uint32_t size_bytes);
SJHE_RENDERER_API sjhe_egl_status sjhe_gles_get_buffer_size(uint32_t buffer_id, uint32_t* size_bytes);
SJHE_RENDERER_API sjhe_egl_status sjhe_gles_get_memory_stats(
        uint32_t* buffer_count, uint64_t* buffer_bytes, uint32_t* texture_count);

/* Module 25: replace the contents of an existing tracked RGBA8 texture. */
SJHE_RENDERER_API sjhe_egl_status sjhe_gles_update_texture_rgba(
        uint32_t texture_id, uint32_t width, uint32_t height, const void* rgba_pixels);

/* Module 26: per-frame depth and stencil state. */
SJHE_RENDERER_API sjhe_egl_status sjhe_gles_set_depth_state(
        uint32_t enabled, uint32_t write_enabled, uint32_t compare_function);
SJHE_RENDERER_API sjhe_egl_status sjhe_gles_set_stencil_state(
        uint32_t enabled, uint32_t compare_function, int32_t reference,
        uint32_t compare_mask, uint32_t write_mask,
        uint32_t stencil_fail, uint32_t depth_fail, uint32_t depth_pass);
SJHE_RENDERER_API sjhe_egl_status sjhe_gles_clear_depth_stencil(
        uint32_t clear_depth, float depth, uint32_t clear_stencil, int32_t stencil_value);

SJHE_RENDERER_API sjhe_egl_status sjhe_gles_create_buffer(
        uint32_t target, const void* data, uint32_t size_bytes, uint32_t usage, uint32_t* buffer_id);
SJHE_RENDERER_API sjhe_egl_status sjhe_gles_create_texture_rgba(
        uint32_t width, uint32_t height, const void* rgba_pixels, uint32_t* texture_id);
SJHE_RENDERER_API sjhe_egl_status sjhe_gles_delete_resource(uint32_t resource_type, uint32_t resource_id);
SJHE_RENDERER_API sjhe_egl_status sjhe_gles_release_all_resources(void);

/* Geometry submission APIs; call between begin_frame() and end_frame(). */
SJHE_RENDERER_API sjhe_egl_status sjhe_gles_use_program(uint32_t program_id);
SJHE_RENDERER_API sjhe_egl_status sjhe_gles_bind_array_buffer(uint32_t buffer_id);
SJHE_RENDERER_API sjhe_egl_status sjhe_gles_bind_element_buffer(uint32_t buffer_id);
SJHE_RENDERER_API sjhe_egl_status sjhe_gles_set_vertex_attribute(
        uint32_t location, uint32_t components, uint32_t data_type,
        uint32_t normalized, uint32_t stride_bytes, uintptr_t offset_bytes);
SJHE_RENDERER_API sjhe_egl_status sjhe_gles_draw_arrays(
        uint32_t mode, int32_t first_vertex, uint32_t vertex_count);
SJHE_RENDERER_API sjhe_egl_status sjhe_gles_draw_elements(
        uint32_t mode, uint32_t index_count, uint32_t index_type, uintptr_t index_offset);
SJHE_RENDERER_API sjhe_egl_status sjhe_gles_bind_texture_2d(uint32_t texture_id, uint32_t texture_unit);

SJHE_RENDERER_API sjhe_egl_status sjhe_gles_get_uniform_location(uint32_t program_id, const char* name, int32_t* location);
SJHE_RENDERER_API sjhe_egl_status sjhe_gles_set_uniform_int(int32_t location, int32_t value);
SJHE_RENDERER_API sjhe_egl_status sjhe_gles_set_uniform_float(int32_t location, float value);
SJHE_RENDERER_API sjhe_egl_status sjhe_gles_set_uniform_vec(int32_t location, uint32_t components, const float* values);
SJHE_RENDERER_API sjhe_egl_status sjhe_gles_set_uniform_mat4(int32_t location, const float* values, uint32_t count);
SJHE_RENDERER_API sjhe_egl_status sjhe_gles_bind_material(uint32_t program_id, int32_t color_location, int32_t sampler_location, const float* rgba, uint32_t texture_id, uint32_t texture_unit);
SJHE_RENDERER_API sjhe_egl_status sjhe_egl_get_info(sjhe_egl_info* info);
SJHE_RENDERER_API sjhe_egl_status sjhe_egl_destroy(void);
SJHE_RENDERER_API const char* sjhe_egl_status_string(sjhe_egl_status status);

#ifdef __cplusplus
}
#endif
#endif
