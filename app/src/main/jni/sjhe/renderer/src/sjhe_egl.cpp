#include "sjhe/renderer/sjhe_egl.h"

#include <mutex>
#include <limits>
#include <cmath>
#include <unordered_set>
#include <unordered_map>

#if defined(__ANDROID__)
#include <EGL/egl.h>
#include <EGL/eglext.h>
#include <android/native_window.h>
#include <GLES2/gl2.h>
#include <GLES2/gl2ext.h>
#endif

namespace {
std::mutex g_mutex;
#if defined(__ANDROID__)
EGLDisplay g_display = EGL_NO_DISPLAY;
EGLContext g_context = EGL_NO_CONTEXT;
EGLSurface g_surface = EGL_NO_SURFACE;
uint32_t g_major = 0;
uint32_t g_width = 0;
uint32_t g_height = 0;
bool g_current = false;
bool g_frame_open = false;
std::unordered_set<GLuint> g_shaders;
std::unordered_set<GLuint> g_programs;
std::unordered_map<GLuint, uint32_t> g_buffers;
std::unordered_set<GLuint> g_textures;
#endif
}

extern "C" {

sjhe_egl_status sjhe_egl_create(uintptr_t borrowed_window, uint32_t gles_major) {
    if (borrowed_window == 0u || (gles_major != 2u && gles_major != 3u)) {
        return SJHE_EGL_INVALID_ARGUMENT;
    }
#if !defined(__ANDROID__)
    return SJHE_EGL_UNSUPPORTED;
#else
    std::lock_guard<std::mutex> lock(g_mutex);
    if (g_display != EGL_NO_DISPLAY || g_context != EGL_NO_CONTEXT
            || g_surface != EGL_NO_SURFACE) return SJHE_EGL_INVALID_STATE;

    EGLDisplay display = eglGetDisplay(EGL_DEFAULT_DISPLAY);
    if (display == EGL_NO_DISPLAY) return SJHE_EGL_INITIALIZATION_FAILED;
    EGLint major = 0, minor = 0;
    if (eglInitialize(display, &major, &minor) != EGL_TRUE) {
        return SJHE_EGL_INITIALIZATION_FAILED;
    }

    const EGLint renderable = gles_major == 3u ? EGL_OPENGL_ES3_BIT_KHR : EGL_OPENGL_ES2_BIT;
    const EGLint attributes[] = {
        EGL_SURFACE_TYPE, EGL_WINDOW_BIT,
        EGL_RENDERABLE_TYPE, renderable,
        EGL_RED_SIZE, 8, EGL_GREEN_SIZE, 8, EGL_BLUE_SIZE, 8, EGL_ALPHA_SIZE, 8,
        EGL_DEPTH_SIZE, 24, EGL_STENCIL_SIZE, 8,
        EGL_NONE
    };
    EGLConfig config = nullptr;
    EGLint count = 0;
    if (eglChooseConfig(display, attributes, &config, 1, &count) != EGL_TRUE || count < 1) {
        eglTerminate(display);
        return SJHE_EGL_CONFIG_FAILED;
    }

    const EGLint context_attributes[] = {
        EGL_CONTEXT_CLIENT_VERSION, static_cast<EGLint>(gles_major), EGL_NONE
    };
    EGLContext context = eglCreateContext(display, config, EGL_NO_CONTEXT, context_attributes);
    if (context == EGL_NO_CONTEXT) {
        eglTerminate(display);
        return SJHE_EGL_CONTEXT_FAILED;
    }

    EGLSurface surface = eglCreateWindowSurface(display, config,
            reinterpret_cast<ANativeWindow*>(borrowed_window), nullptr);
    if (surface == EGL_NO_SURFACE) {
        eglDestroyContext(display, context);
        eglTerminate(display);
        return SJHE_EGL_SURFACE_FAILED;
    }

    g_display = display;
    g_context = context;
    g_surface = surface;
    g_major = gles_major;
    g_width = 0;
    g_height = 0;
    g_current = false;
    return SJHE_EGL_OK;
#endif
}

sjhe_egl_status sjhe_egl_make_current(void) {
#if !defined(__ANDROID__)
    return SJHE_EGL_UNSUPPORTED;
#else
    std::lock_guard<std::mutex> lock(g_mutex);
    if (g_display == EGL_NO_DISPLAY || g_context == EGL_NO_CONTEXT
            || g_surface == EGL_NO_SURFACE) return SJHE_EGL_INVALID_STATE;
    if (eglMakeCurrent(g_display, g_surface, g_surface, g_context) != EGL_TRUE) {
        return eglGetError() == EGL_CONTEXT_LOST ? SJHE_EGL_CONTEXT_LOST
                                                 : SJHE_EGL_INITIALIZATION_FAILED;
    }
    g_current = true;
    return SJHE_EGL_OK;
#endif
}

sjhe_egl_status sjhe_egl_clear_current(void) {
#if !defined(__ANDROID__)
    return SJHE_EGL_UNSUPPORTED;
#else
    std::lock_guard<std::mutex> lock(g_mutex);
    if (g_display == EGL_NO_DISPLAY || g_context == EGL_NO_CONTEXT)
        return SJHE_EGL_INVALID_STATE;
    if (eglGetCurrentContext() != g_context) return SJHE_EGL_INVALID_STATE;
    if (eglMakeCurrent(g_display, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT) != EGL_TRUE)
        return SJHE_EGL_INITIALIZATION_FAILED;
    g_current = false;
    g_frame_open = false;
    return SJHE_EGL_OK;
#endif
}

sjhe_egl_status sjhe_egl_resize(uint32_t width, uint32_t height) {
    if (width == 0u || height == 0u) return SJHE_EGL_INVALID_ARGUMENT;
#if !defined(__ANDROID__)
    return SJHE_EGL_UNSUPPORTED;
#else
    std::lock_guard<std::mutex> lock(g_mutex);
    if (g_display == EGL_NO_DISPLAY || g_surface == EGL_NO_SURFACE)
        return SJHE_EGL_INVALID_STATE;
    EGLint actual_width = 0, actual_height = 0;
    if (eglQuerySurface(g_display, g_surface, EGL_WIDTH, &actual_width) != EGL_TRUE
            || eglQuerySurface(g_display, g_surface, EGL_HEIGHT, &actual_height) != EGL_TRUE) {
        return eglGetError() == EGL_CONTEXT_LOST ? SJHE_EGL_CONTEXT_LOST
                                                 : SJHE_EGL_SURFACE_FAILED;
    }
    g_width = actual_width > 0 ? static_cast<uint32_t>(actual_width) : width;
    g_height = actual_height > 0 ? static_cast<uint32_t>(actual_height) : height;
    return SJHE_EGL_OK;
#endif
}

sjhe_egl_status sjhe_egl_begin_frame(float red, float green, float blue, float alpha) {
    if (red < 0.0f || red > 1.0f || green < 0.0f || green > 1.0f
            || blue < 0.0f || blue > 1.0f || alpha < 0.0f || alpha > 1.0f)
        return SJHE_EGL_INVALID_ARGUMENT;
#if !defined(__ANDROID__)
    return SJHE_EGL_UNSUPPORTED;
#else
    std::lock_guard<std::mutex> lock(g_mutex);
    if (g_display == EGL_NO_DISPLAY || g_context == EGL_NO_CONTEXT
            || g_surface == EGL_NO_SURFACE || g_frame_open)
        return SJHE_EGL_INVALID_STATE;
    if (eglMakeCurrent(g_display, g_surface, g_surface, g_context) != EGL_TRUE)
        return eglGetError() == EGL_CONTEXT_LOST ? SJHE_EGL_CONTEXT_LOST
                                                 : SJHE_EGL_INITIALIZATION_FAILED;
    g_current = true;
    EGLint width = 0, height = 0;
    if (eglQuerySurface(g_display, g_surface, EGL_WIDTH, &width) != EGL_TRUE
            || eglQuerySurface(g_display, g_surface, EGL_HEIGHT, &height) != EGL_TRUE
            || width <= 0 || height <= 0) {
        return eglGetError() == EGL_CONTEXT_LOST ? SJHE_EGL_CONTEXT_LOST
                                                 : SJHE_EGL_SURFACE_FAILED;
    }
    g_width = static_cast<uint32_t>(width);
    g_height = static_cast<uint32_t>(height);
    glViewport(0, 0, width, height);
    glClearColor(red, green, blue, alpha);
    glClear(GL_COLOR_BUFFER_BIT);
    if (glGetError() != GL_NO_ERROR) return SJHE_EGL_INITIALIZATION_FAILED;
    g_frame_open = true;
    return SJHE_EGL_OK;
#endif
}

sjhe_egl_status sjhe_egl_end_frame(void) {
#if !defined(__ANDROID__)
    return SJHE_EGL_UNSUPPORTED;
#else
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!g_frame_open || g_display == EGL_NO_DISPLAY || g_surface == EGL_NO_SURFACE)
        return SJHE_EGL_INVALID_STATE;
    if (eglSwapBuffers(g_display, g_surface) != EGL_TRUE) {
        g_frame_open = false;
        return eglGetError() == EGL_CONTEXT_LOST ? SJHE_EGL_CONTEXT_LOST
                                                 : SJHE_EGL_SURFACE_FAILED;
    }
    g_frame_open = false;
    return SJHE_EGL_OK;
#endif
}

sjhe_egl_status sjhe_egl_swap_buffers(void) {
#if !defined(__ANDROID__)
    return SJHE_EGL_UNSUPPORTED;
#else
    std::lock_guard<std::mutex> lock(g_mutex);
    if (g_display == EGL_NO_DISPLAY || g_surface == EGL_NO_SURFACE || !g_current)
        return SJHE_EGL_INVALID_STATE;
    if (eglSwapBuffers(g_display, g_surface) != EGL_TRUE) {
        return eglGetError() == EGL_CONTEXT_LOST ? SJHE_EGL_CONTEXT_LOST
                                                 : SJHE_EGL_SURFACE_FAILED;
    }
    return SJHE_EGL_OK;
#endif
}

sjhe_egl_status sjhe_gles_create_shader(
        uint32_t shader_type, const char* source, uint32_t source_length, uint32_t* shader_id) {
    if (source == nullptr || source_length == 0u || shader_id == nullptr
            || source_length > static_cast<uint32_t>(std::numeric_limits<int32_t>::max()))
        return SJHE_EGL_INVALID_ARGUMENT;
#if !defined(__ANDROID__)
    (void) shader_type;
    return SJHE_EGL_UNSUPPORTED;
#else
    std::lock_guard<std::mutex> lock(g_mutex);
    if (eglGetCurrentContext() != g_context || g_context == EGL_NO_CONTEXT)
        return SJHE_EGL_INVALID_STATE;
    if (shader_type != GL_VERTEX_SHADER && shader_type != GL_FRAGMENT_SHADER)
        return SJHE_EGL_INVALID_ARGUMENT;
    const GLuint shader = glCreateShader(shader_type);
    if (shader == 0u) return SJHE_EGL_INITIALIZATION_FAILED;
    const GLint length = static_cast<GLint>(source_length);
    glShaderSource(shader, 1, &source, &length);
    glCompileShader(shader);
    GLint compiled = GL_FALSE;
    glGetShaderiv(shader, GL_COMPILE_STATUS, &compiled);
    if (compiled != GL_TRUE || glGetError() != GL_NO_ERROR) {
        glDeleteShader(shader);
        return SJHE_EGL_INITIALIZATION_FAILED;
    }
    g_shaders.insert(shader);
    *shader_id = shader;
    return SJHE_EGL_OK;
#endif
}

sjhe_egl_status sjhe_gles_create_program(
        uint32_t vertex_shader, uint32_t fragment_shader, uint32_t* program_id) {
    if (vertex_shader == 0u || fragment_shader == 0u || program_id == nullptr)
        return SJHE_EGL_INVALID_ARGUMENT;
#if !defined(__ANDROID__)
    return SJHE_EGL_UNSUPPORTED;
#else
    std::lock_guard<std::mutex> lock(g_mutex);
    if (eglGetCurrentContext() != g_context || g_context == EGL_NO_CONTEXT)
        return SJHE_EGL_INVALID_STATE;
    if (g_shaders.count(vertex_shader) == 0u || g_shaders.count(fragment_shader) == 0u)
        return SJHE_EGL_INVALID_ARGUMENT;
    const GLuint program = glCreateProgram();
    if (program == 0u) return SJHE_EGL_INITIALIZATION_FAILED;
    glAttachShader(program, vertex_shader);
    glAttachShader(program, fragment_shader);
    glLinkProgram(program);
    GLint linked = GL_FALSE;
    glGetProgramiv(program, GL_LINK_STATUS, &linked);
    if (linked != GL_TRUE || glGetError() != GL_NO_ERROR) {
        glDeleteProgram(program);
        return SJHE_EGL_INITIALIZATION_FAILED;
    }
    g_programs.insert(program);
    *program_id = program;
    return SJHE_EGL_OK;
#endif
}

sjhe_egl_status sjhe_gles_create_buffer(
        uint32_t target, const void* data, uint32_t size_bytes, uint32_t usage,
        uint32_t* buffer_id) {
    if (buffer_id == nullptr || size_bytes == 0u || data == nullptr
            || size_bytes > static_cast<uint32_t>(std::numeric_limits<int32_t>::max()))
        return SJHE_EGL_INVALID_ARGUMENT;
#if !defined(__ANDROID__)
    (void) target; (void) usage;
    return SJHE_EGL_UNSUPPORTED;
#else
    std::lock_guard<std::mutex> lock(g_mutex);
    if (eglGetCurrentContext() != g_context || g_context == EGL_NO_CONTEXT)
        return SJHE_EGL_INVALID_STATE;
    if ((target != GL_ARRAY_BUFFER && target != GL_ELEMENT_ARRAY_BUFFER)
            || (usage != GL_STATIC_DRAW && usage != GL_DYNAMIC_DRAW && usage != GL_STREAM_DRAW))
        return SJHE_EGL_INVALID_ARGUMENT;
    GLuint buffer = 0u;
    glGenBuffers(1, &buffer);
    if (buffer == 0u) return SJHE_EGL_INITIALIZATION_FAILED;
    glBindBuffer(target, buffer);
    glBufferData(target, static_cast<GLsizeiptr>(size_bytes), data, usage);
    const GLenum error = glGetError();
    glBindBuffer(target, 0u);
    if (error != GL_NO_ERROR) {
        glDeleteBuffers(1, &buffer);
        return SJHE_EGL_INITIALIZATION_FAILED;
    }
    g_buffers.emplace(buffer, size_bytes);
    *buffer_id = buffer;
    return SJHE_EGL_OK;
#endif
}

sjhe_egl_status sjhe_gles_create_texture_rgba(
        uint32_t width, uint32_t height, const void* rgba_pixels, uint32_t* texture_id) {
    if (width == 0u || height == 0u || texture_id == nullptr
            || width > static_cast<uint32_t>(std::numeric_limits<int32_t>::max())
            || height > static_cast<uint32_t>(std::numeric_limits<int32_t>::max())
            || static_cast<uint64_t>(width) * height
                    > static_cast<uint64_t>(std::numeric_limits<int32_t>::max()) / 4u)
        return SJHE_EGL_INVALID_ARGUMENT;
#if !defined(__ANDROID__)
    (void) rgba_pixels;
    return SJHE_EGL_UNSUPPORTED;
#else
    std::lock_guard<std::mutex> lock(g_mutex);
    if (eglGetCurrentContext() != g_context || g_context == EGL_NO_CONTEXT)
        return SJHE_EGL_INVALID_STATE;
    GLuint texture = 0u;
    glGenTextures(1, &texture);
    if (texture == 0u) return SJHE_EGL_INITIALIZATION_FAILED;
    glBindTexture(GL_TEXTURE_2D, texture);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
    glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, static_cast<GLsizei>(width),
            static_cast<GLsizei>(height), 0, GL_RGBA, GL_UNSIGNED_BYTE, rgba_pixels);
    const GLenum error = glGetError();
    glBindTexture(GL_TEXTURE_2D, 0u);
    if (error != GL_NO_ERROR) {
        glDeleteTextures(1, &texture);
        return SJHE_EGL_INITIALIZATION_FAILED;
    }
    g_textures.insert(texture);
    *texture_id = texture;
    return SJHE_EGL_OK;
#endif
}

sjhe_egl_status sjhe_gles_delete_resource(uint32_t resource_type, uint32_t resource_id) {
    if (resource_id == 0u) return SJHE_EGL_INVALID_ARGUMENT;
#if !defined(__ANDROID__)
    (void) resource_type;
    return SJHE_EGL_UNSUPPORTED;
#else
    std::lock_guard<std::mutex> lock(g_mutex);
    if (eglGetCurrentContext() != g_context || g_context == EGL_NO_CONTEXT)
        return SJHE_EGL_INVALID_STATE;
    switch (resource_type) {
        case SJHE_GLES_RESOURCE_SHADER:
            if (g_shaders.erase(resource_id) == 0u) return SJHE_EGL_INVALID_ARGUMENT;
            glDeleteShader(resource_id);
            break;
        case SJHE_GLES_RESOURCE_PROGRAM:
            if (g_programs.erase(resource_id) == 0u) return SJHE_EGL_INVALID_ARGUMENT;
            glDeleteProgram(resource_id);
            break;
        case SJHE_GLES_RESOURCE_BUFFER:
            if (g_buffers.erase(resource_id) == 0u) return SJHE_EGL_INVALID_ARGUMENT;
            glDeleteBuffers(1, &resource_id);
            break;
        case SJHE_GLES_RESOURCE_TEXTURE:
            if (g_textures.erase(resource_id) == 0u) return SJHE_EGL_INVALID_ARGUMENT;
            glDeleteTextures(1, &resource_id);
            break;
        default: return SJHE_EGL_INVALID_ARGUMENT;
    }
    return glGetError() == GL_NO_ERROR ? SJHE_EGL_OK : SJHE_EGL_INITIALIZATION_FAILED;
#endif
}

sjhe_egl_status sjhe_gles_release_all_resources(void) {
#if !defined(__ANDROID__)
    return SJHE_EGL_UNSUPPORTED;
#else
    std::lock_guard<std::mutex> lock(g_mutex);
    if (eglGetCurrentContext() != g_context || g_context == EGL_NO_CONTEXT)
        return SJHE_EGL_INVALID_STATE;
    for (GLuint id : g_programs) glDeleteProgram(id);
    for (GLuint id : g_shaders) glDeleteShader(id);
    for (const auto& entry : g_buffers) { GLuint id = entry.first; glDeleteBuffers(1, &id); }
    for (GLuint id : g_textures) glDeleteTextures(1, &id);
    g_programs.clear();
    g_shaders.clear();
    g_buffers.clear();
    g_textures.clear();
    return glGetError() == GL_NO_ERROR ? SJHE_EGL_OK : SJHE_EGL_INITIALIZATION_FAILED;
#endif
}

namespace {
bool sjhe_valid_draw_mode(uint32_t mode) {
    return mode == 0x0000u || mode == 0x0001u || mode == 0x0003u
            || mode == 0x0002u || mode == 0x0004u || mode == 0x0005u
            || mode == 0x0006u;
}
bool sjhe_valid_vertex_type(uint32_t type) {
    return type == 0x1400u || type == 0x1401u || type == 0x1402u
            || type == 0x1403u || type == 0x1406u;
}
}

sjhe_egl_status sjhe_gles_use_program(uint32_t program_id) {
    if (program_id == 0u) return SJHE_EGL_INVALID_ARGUMENT;
#if !defined(__ANDROID__)
    return SJHE_EGL_UNSUPPORTED;
#else
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!g_frame_open || eglGetCurrentContext() != g_context) return SJHE_EGL_INVALID_STATE;
    if (g_programs.count(program_id) == 0u) return SJHE_EGL_INVALID_ARGUMENT;
    glUseProgram(program_id);
    return glGetError() == GL_NO_ERROR ? SJHE_EGL_OK : SJHE_EGL_INITIALIZATION_FAILED;
#endif
}

sjhe_egl_status sjhe_gles_bind_array_buffer(uint32_t buffer_id) {
#if !defined(__ANDROID__)
    (void) buffer_id;
    return SJHE_EGL_UNSUPPORTED;
#else
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!g_frame_open || eglGetCurrentContext() != g_context) return SJHE_EGL_INVALID_STATE;
    if (buffer_id != 0u && g_buffers.count(buffer_id) == 0u) return SJHE_EGL_INVALID_ARGUMENT;
    glBindBuffer(GL_ARRAY_BUFFER, buffer_id);
    return glGetError() == GL_NO_ERROR ? SJHE_EGL_OK : SJHE_EGL_INITIALIZATION_FAILED;
#endif
}

sjhe_egl_status sjhe_gles_bind_element_buffer(uint32_t buffer_id) {
#if !defined(__ANDROID__)
    (void) buffer_id;
    return SJHE_EGL_UNSUPPORTED;
#else
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!g_frame_open || eglGetCurrentContext() != g_context) return SJHE_EGL_INVALID_STATE;
    if (buffer_id != 0u && g_buffers.count(buffer_id) == 0u) return SJHE_EGL_INVALID_ARGUMENT;
    glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, buffer_id);
    return glGetError() == GL_NO_ERROR ? SJHE_EGL_OK : SJHE_EGL_INITIALIZATION_FAILED;
#endif
}

sjhe_egl_status sjhe_gles_set_vertex_attribute(
        uint32_t location, uint32_t components, uint32_t data_type,
        uint32_t normalized, uint32_t stride_bytes, uintptr_t offset_bytes) {
    if (components < 1u || components > 4u || !sjhe_valid_vertex_type(data_type)
            || normalized > 1u || stride_bytes > 255u) return SJHE_EGL_INVALID_ARGUMENT;
#if !defined(__ANDROID__)
    (void) location; (void) offset_bytes;
    return SJHE_EGL_UNSUPPORTED;
#else
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!g_frame_open || eglGetCurrentContext() != g_context) return SJHE_EGL_INVALID_STATE;
    GLint bound = 0;
    glGetIntegerv(GL_ARRAY_BUFFER_BINDING, &bound);
    const auto buffer = g_buffers.find(static_cast<uint32_t>(bound));
    const uint32_t scalar_bytes = (data_type == 0x1400u || data_type == 0x1401u) ? 1u
            : ((data_type == 0x1402u || data_type == 0x1403u) ? 2u : 4u);
    if (bound == 0 || buffer == g_buffers.end()
            || offset_bytes > buffer->second
            || static_cast<uint64_t>(components) * scalar_bytes > buffer->second - offset_bytes)
        return SJHE_EGL_INVALID_STATE;
    glVertexAttribPointer(location, static_cast<GLint>(components), data_type,
            normalized ? GL_TRUE : GL_FALSE, static_cast<GLsizei>(stride_bytes),
            reinterpret_cast<const void*>(offset_bytes));
    glEnableVertexAttribArray(location);
    return glGetError() == GL_NO_ERROR ? SJHE_EGL_OK : SJHE_EGL_INITIALIZATION_FAILED;
#endif
}

sjhe_egl_status sjhe_gles_draw_arrays(
        uint32_t mode, int32_t first_vertex, uint32_t vertex_count) {
    if (!sjhe_valid_draw_mode(mode) || first_vertex < 0 || vertex_count == 0u
            || vertex_count > static_cast<uint32_t>(std::numeric_limits<int32_t>::max()))
        return SJHE_EGL_INVALID_ARGUMENT;
#if !defined(__ANDROID__)
    return SJHE_EGL_UNSUPPORTED;
#else
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!g_frame_open || eglGetCurrentContext() != g_context) return SJHE_EGL_INVALID_STATE;
    GLint program = 0;
    glGetIntegerv(GL_CURRENT_PROGRAM, &program);
    if (program == 0 || g_programs.count(static_cast<uint32_t>(program)) == 0u)
        return SJHE_EGL_INVALID_STATE;
    glDrawArrays(mode, first_vertex, static_cast<GLsizei>(vertex_count));
    return glGetError() == GL_NO_ERROR ? SJHE_EGL_OK : SJHE_EGL_INITIALIZATION_FAILED;
#endif
}

sjhe_egl_status sjhe_gles_draw_elements(
        uint32_t mode, uint32_t index_count, uint32_t index_type, uintptr_t index_offset) {
    if (!sjhe_valid_draw_mode(mode) || index_count == 0u
            || index_count > static_cast<uint32_t>(std::numeric_limits<int32_t>::max())
            || (index_type != 0x1401u && index_type != 0x1403u))
        return SJHE_EGL_INVALID_ARGUMENT;
#if !defined(__ANDROID__)
    (void) index_offset;
    return SJHE_EGL_UNSUPPORTED;
#else
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!g_frame_open || eglGetCurrentContext() != g_context) return SJHE_EGL_INVALID_STATE;
    GLint program = 0, element_buffer = 0;
    glGetIntegerv(GL_CURRENT_PROGRAM, &program);
    glGetIntegerv(GL_ELEMENT_ARRAY_BUFFER_BINDING, &element_buffer);
    const auto index_buffer = g_buffers.find(static_cast<uint32_t>(element_buffer));
    const uint32_t index_bytes = index_type == 0x1401u ? 1u : 2u;
    if (program == 0 || g_programs.count(static_cast<uint32_t>(program)) == 0u
            || element_buffer == 0 || index_buffer == g_buffers.end()
            || index_offset > index_buffer->second
            || static_cast<uint64_t>(index_count) * index_bytes
                    > index_buffer->second - index_offset)
        return SJHE_EGL_INVALID_STATE;
    glDrawElements(mode, static_cast<GLsizei>(index_count), index_type,
            reinterpret_cast<const void*>(index_offset));
    return glGetError() == GL_NO_ERROR ? SJHE_EGL_OK : SJHE_EGL_INITIALIZATION_FAILED;
#endif
}

sjhe_egl_status sjhe_gles_bind_texture_2d(uint32_t texture_id, uint32_t texture_unit) {
#if !defined(__ANDROID__)
    (void) texture_id; (void) texture_unit;
    return SJHE_EGL_UNSUPPORTED;
#else
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!g_frame_open || eglGetCurrentContext() != g_context) return SJHE_EGL_INVALID_STATE;
    GLint units = 0;
    glGetIntegerv(GL_MAX_COMBINED_TEXTURE_IMAGE_UNITS, &units);
    if (texture_unit >= static_cast<uint32_t>(units)) return SJHE_EGL_INVALID_ARGUMENT;
    if (texture_id != 0u && g_textures.count(texture_id) == 0u)
        return SJHE_EGL_INVALID_ARGUMENT;
    glActiveTexture(GL_TEXTURE0 + texture_unit);
    glBindTexture(GL_TEXTURE_2D, texture_id);
    return glGetError() == GL_NO_ERROR ? SJHE_EGL_OK : SJHE_EGL_INITIALIZATION_FAILED;
#endif
}


sjhe_egl_status sjhe_gles_get_uniform_location(uint32_t id,const char* name,int32_t* out){if(!id||!name||name[0]==0||!out)return SJHE_EGL_INVALID_ARGUMENT;
#if !defined(__ANDROID__)
return SJHE_EGL_UNSUPPORTED;
#else
std::lock_guard<std::mutex> lock(g_mutex);if(!g_frame_open||eglGetCurrentContext()!=g_context)return SJHE_EGL_INVALID_STATE;if(!g_programs.count(id))return SJHE_EGL_INVALID_ARGUMENT;GLint loc=glGetUniformLocation(id,name);if(loc<0)return SJHE_EGL_INVALID_ARGUMENT;*out=static_cast<int32_t>(loc);return glGetError()==GL_NO_ERROR?SJHE_EGL_OK:SJHE_EGL_INITIALIZATION_FAILED;
#endif
}
sjhe_egl_status sjhe_gles_set_uniform_int(int32_t loc,int32_t value){if(loc<0)return SJHE_EGL_INVALID_ARGUMENT;
#if !defined(__ANDROID__)
(void)value;return SJHE_EGL_UNSUPPORTED;
#else
std::lock_guard<std::mutex> lock(g_mutex);GLint p=0;glGetIntegerv(GL_CURRENT_PROGRAM,&p);if(!g_frame_open||eglGetCurrentContext()!=g_context||p==0||!g_programs.count(static_cast<uint32_t>(p)))return SJHE_EGL_INVALID_STATE;glUniform1i(loc,value);return glGetError()==GL_NO_ERROR?SJHE_EGL_OK:SJHE_EGL_INITIALIZATION_FAILED;
#endif
}
sjhe_egl_status sjhe_gles_set_uniform_float(int32_t loc,float value){if(loc<0||!std::isfinite(value))return SJHE_EGL_INVALID_ARGUMENT;
#if !defined(__ANDROID__)
return SJHE_EGL_UNSUPPORTED;
#else
std::lock_guard<std::mutex> lock(g_mutex);GLint p=0;glGetIntegerv(GL_CURRENT_PROGRAM,&p);if(!g_frame_open||eglGetCurrentContext()!=g_context||p==0||!g_programs.count(static_cast<uint32_t>(p)))return SJHE_EGL_INVALID_STATE;glUniform1f(loc,value);return glGetError()==GL_NO_ERROR?SJHE_EGL_OK:SJHE_EGL_INITIALIZATION_FAILED;
#endif
}
sjhe_egl_status sjhe_gles_set_uniform_vec(int32_t loc,uint32_t n,const float* v){if(loc<0||n<2u||n>4u||!v)return SJHE_EGL_INVALID_ARGUMENT;for(uint32_t i=0;i<n;++i)if(!std::isfinite(v[i]))return SJHE_EGL_INVALID_ARGUMENT;
#if !defined(__ANDROID__)
return SJHE_EGL_UNSUPPORTED;
#else
std::lock_guard<std::mutex> lock(g_mutex);GLint p=0;glGetIntegerv(GL_CURRENT_PROGRAM,&p);if(!g_frame_open||eglGetCurrentContext()!=g_context||p==0||!g_programs.count(static_cast<uint32_t>(p)))return SJHE_EGL_INVALID_STATE;if(n==2u)glUniform2fv(loc,1,v);else if(n==3u)glUniform3fv(loc,1,v);else glUniform4fv(loc,1,v);return glGetError()==GL_NO_ERROR?SJHE_EGL_OK:SJHE_EGL_INITIALIZATION_FAILED;
#endif
}
sjhe_egl_status sjhe_gles_set_uniform_mat4(int32_t loc,const float* v,uint32_t count){if(loc<0||!v||count!=1u)return SJHE_EGL_INVALID_ARGUMENT;for(uint32_t i=0;i<16u;++i)if(!std::isfinite(v[i]))return SJHE_EGL_INVALID_ARGUMENT;
#if !defined(__ANDROID__)
return SJHE_EGL_UNSUPPORTED;
#else
std::lock_guard<std::mutex> lock(g_mutex);GLint p=0;glGetIntegerv(GL_CURRENT_PROGRAM,&p);if(!g_frame_open||eglGetCurrentContext()!=g_context||p==0||!g_programs.count(static_cast<uint32_t>(p)))return SJHE_EGL_INVALID_STATE;glUniformMatrix4fv(loc,1,GL_FALSE,v);return glGetError()==GL_NO_ERROR?SJHE_EGL_OK:SJHE_EGL_INITIALIZATION_FAILED;
#endif
}
sjhe_egl_status sjhe_gles_bind_material(uint32_t id,int32_t color_loc,int32_t sampler_loc,const float* rgba,uint32_t texture,uint32_t unit){if(!id||color_loc< -1||sampler_loc< -1||!rgba)return SJHE_EGL_INVALID_ARGUMENT;for(uint32_t i=0;i<4u;++i)if(!std::isfinite(rgba[i]))return SJHE_EGL_INVALID_ARGUMENT;
#if !defined(__ANDROID__)
(void)texture;(void)unit;return SJHE_EGL_UNSUPPORTED;
#else
std::lock_guard<std::mutex> lock(g_mutex);GLint p=0,units=0;glGetIntegerv(GL_CURRENT_PROGRAM,&p);glGetIntegerv(GL_MAX_COMBINED_TEXTURE_IMAGE_UNITS,&units);if(!g_frame_open||eglGetCurrentContext()!=g_context||static_cast<uint32_t>(p)!=id)return SJHE_EGL_INVALID_STATE;if(!g_programs.count(id)||unit>=static_cast<uint32_t>(units)||(texture&&!g_textures.count(texture)))return SJHE_EGL_INVALID_ARGUMENT;if(color_loc>=0)glUniform4fv(color_loc,1,rgba);if(sampler_loc>=0){glActiveTexture(GL_TEXTURE0+unit);glBindTexture(GL_TEXTURE_2D,texture);glUniform1i(sampler_loc,static_cast<GLint>(unit));}return glGetError()==GL_NO_ERROR?SJHE_EGL_OK:SJHE_EGL_INITIALIZATION_FAILED;
#endif
}

sjhe_egl_status sjhe_gles_update_buffer(
        uint32_t buffer_id, uint32_t offset_bytes, const void* data, uint32_t size_bytes) {
    if (buffer_id == 0u || data == nullptr || size_bytes == 0u)
        return SJHE_EGL_INVALID_ARGUMENT;
#if !defined(__ANDROID__)
    return SJHE_EGL_UNSUPPORTED;
#else
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!g_frame_open || eglGetCurrentContext() != g_context) return SJHE_EGL_INVALID_STATE;
    const auto found = g_buffers.find(buffer_id);
    if (found == g_buffers.end()) return SJHE_EGL_INVALID_ARGUMENT;
    if (offset_bytes > found->second || size_bytes > found->second - offset_bytes)
        return SJHE_EGL_INVALID_ARGUMENT;
    GLint previous = 0;
    glGetIntegerv(GL_ARRAY_BUFFER_BINDING, &previous);
    glBindBuffer(GL_ARRAY_BUFFER, buffer_id);
    glBufferSubData(GL_ARRAY_BUFFER, static_cast<GLintptr>(offset_bytes),
            static_cast<GLsizeiptr>(size_bytes), data);
    const GLenum error = glGetError();
    glBindBuffer(GL_ARRAY_BUFFER, static_cast<GLuint>(previous));
    return error == GL_NO_ERROR ? SJHE_EGL_OK : SJHE_EGL_INITIALIZATION_FAILED;
#endif
}

sjhe_egl_status sjhe_gles_get_buffer_size(uint32_t buffer_id, uint32_t* size_bytes) {
    if (buffer_id == 0u || size_bytes == nullptr) return SJHE_EGL_INVALID_ARGUMENT;
#if !defined(__ANDROID__)
    return SJHE_EGL_UNSUPPORTED;
#else
    std::lock_guard<std::mutex> lock(g_mutex);
    const auto found = g_buffers.find(buffer_id);
    if (found == g_buffers.end()) return SJHE_EGL_INVALID_ARGUMENT;
    *size_bytes = found->second;
    return SJHE_EGL_OK;
#endif
}

sjhe_egl_status sjhe_gles_get_memory_stats(
        uint32_t* buffer_count, uint64_t* buffer_bytes, uint32_t* texture_count) {
    if (buffer_count == nullptr || buffer_bytes == nullptr || texture_count == nullptr)
        return SJHE_EGL_INVALID_ARGUMENT;
#if !defined(__ANDROID__)
    return SJHE_EGL_UNSUPPORTED;
#else
    std::lock_guard<std::mutex> lock(g_mutex);
    uint64_t total = 0u;
    for (const auto& entry : g_buffers) total += entry.second;
    *buffer_count = static_cast<uint32_t>(g_buffers.size());
    *buffer_bytes = total;
    *texture_count = static_cast<uint32_t>(g_textures.size());
    return SJHE_EGL_OK;
#endif
}

sjhe_egl_status sjhe_gles_update_texture_rgba(
        uint32_t texture_id, uint32_t width, uint32_t height, const void* rgba_pixels) {
    if (texture_id == 0u || width == 0u || height == 0u || rgba_pixels == nullptr
            || width > static_cast<uint32_t>(std::numeric_limits<int32_t>::max())
            || height > static_cast<uint32_t>(std::numeric_limits<int32_t>::max())
            || static_cast<uint64_t>(width) * height >
                    static_cast<uint64_t>(std::numeric_limits<int32_t>::max()) / 4u)
        return SJHE_EGL_INVALID_ARGUMENT;
#if !defined(__ANDROID__)
    return SJHE_EGL_UNSUPPORTED;
#else
    std::lock_guard<std::mutex> lock(g_mutex);
    if (eglGetCurrentContext() != g_context || g_context == EGL_NO_CONTEXT)
        return SJHE_EGL_INVALID_STATE;
    if (g_textures.count(texture_id) == 0u) return SJHE_EGL_INVALID_ARGUMENT;
    GLint previous = 0;
    glGetIntegerv(GL_TEXTURE_BINDING_2D, &previous);
    glBindTexture(GL_TEXTURE_2D, texture_id);
    glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, static_cast<GLsizei>(width),
            static_cast<GLsizei>(height), 0, GL_RGBA, GL_UNSIGNED_BYTE, rgba_pixels);
    const GLenum error = glGetError();
    glBindTexture(GL_TEXTURE_2D, static_cast<GLuint>(previous));
    return error == GL_NO_ERROR ? SJHE_EGL_OK : SJHE_EGL_INITIALIZATION_FAILED;
#endif
}

sjhe_egl_status sjhe_gles_set_depth_state(
        uint32_t enabled, uint32_t write_enabled, uint32_t compare_function) {
    if (enabled > 1u || write_enabled > 1u ||
            (compare_function != 0x0200u && compare_function != 0x0201u &&
             compare_function != 0x0202u && compare_function != 0x0203u &&
             compare_function != 0x0204u && compare_function != 0x0205u &&
             compare_function != 0x0206u && compare_function != 0x0207u))
        return SJHE_EGL_INVALID_ARGUMENT;
#if !defined(__ANDROID__)
    return SJHE_EGL_UNSUPPORTED;
#else
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!g_frame_open || eglGetCurrentContext() != g_context) return SJHE_EGL_INVALID_STATE;
    if (enabled) glEnable(GL_DEPTH_TEST); else glDisable(GL_DEPTH_TEST);
    glDepthMask(write_enabled ? GL_TRUE : GL_FALSE);
    glDepthFunc(compare_function);
    return glGetError() == GL_NO_ERROR ? SJHE_EGL_OK : SJHE_EGL_INITIALIZATION_FAILED;
#endif
}

sjhe_egl_status sjhe_gles_set_stencil_state(
        uint32_t enabled, uint32_t compare_function, int32_t reference,
        uint32_t compare_mask, uint32_t write_mask,
        uint32_t stencil_fail, uint32_t depth_fail, uint32_t depth_pass) {
    const auto valid_compare = [](uint32_t v) {
        return v >= 0x0200u && v <= 0x0207u;
    };
    const auto valid_operation = [](uint32_t v) {
        return v == 0u || v == 0x1E00u || v == 0x1E01u || v == 0x1E02u ||
               v == 0x1E03u || v == 0x1E04u || v == 0x1E05u || v == 0x1E06u ||
               v == 0x1E07u;
    };
    if (enabled > 1u || !valid_compare(compare_function) ||
            !valid_operation(stencil_fail) || !valid_operation(depth_fail) ||
            !valid_operation(depth_pass))
        return SJHE_EGL_INVALID_ARGUMENT;
#if !defined(__ANDROID__)
    (void)reference; (void)compare_mask; (void)write_mask;
    return SJHE_EGL_UNSUPPORTED;
#else
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!g_frame_open || eglGetCurrentContext() != g_context) return SJHE_EGL_INVALID_STATE;
    if (enabled) glEnable(GL_STENCIL_TEST); else glDisable(GL_STENCIL_TEST);
    glStencilFunc(compare_function, reference, compare_mask);
    glStencilMask(write_mask);
    glStencilOp(stencil_fail, depth_fail, depth_pass);
    return glGetError() == GL_NO_ERROR ? SJHE_EGL_OK : SJHE_EGL_INITIALIZATION_FAILED;
#endif
}

sjhe_egl_status sjhe_gles_clear_depth_stencil(
        uint32_t clear_depth, float depth, uint32_t clear_stencil, int32_t stencil_value) {
    if (clear_depth > 1u || clear_stencil > 1u || !std::isfinite(depth) ||
            depth < 0.0f || depth > 1.0f || (!clear_depth && !clear_stencil))
        return SJHE_EGL_INVALID_ARGUMENT;
#if !defined(__ANDROID__)
    (void)stencil_value;
    return SJHE_EGL_UNSUPPORTED;
#else
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!g_frame_open || eglGetCurrentContext() != g_context) return SJHE_EGL_INVALID_STATE;
    GLbitfield mask = 0u;
    if (clear_depth) { glClearDepthf(depth); mask |= GL_DEPTH_BUFFER_BIT; }
    if (clear_stencil) { glClearStencil(stencil_value); mask |= GL_STENCIL_BUFFER_BIT; }
    glClear(mask);
    return glGetError() == GL_NO_ERROR ? SJHE_EGL_OK : SJHE_EGL_INITIALIZATION_FAILED;
#endif
}

sjhe_egl_status sjhe_egl_get_info(sjhe_egl_info* info) {
    if (info == nullptr || info->struct_size < sizeof(sjhe_egl_info))
        return SJHE_EGL_INVALID_ARGUMENT;
    std::lock_guard<std::mutex> lock(g_mutex);
#if !defined(__ANDROID__)
    return SJHE_EGL_UNSUPPORTED;
#else
    info->gles_major = g_major;
    info->width = g_width;
    info->height = g_height;
    info->display_initialized = g_display != EGL_NO_DISPLAY;
    info->context_created = g_context != EGL_NO_CONTEXT;
    info->window_surface_created = g_surface != EGL_NO_SURFACE;
    info->current_on_calling_thread = g_current && eglGetCurrentContext() == g_context;
    return SJHE_EGL_OK;
#endif
}

sjhe_egl_status sjhe_egl_destroy(void) {
#if !defined(__ANDROID__)
    return SJHE_EGL_UNSUPPORTED;
#else
    std::lock_guard<std::mutex> lock(g_mutex);
    if (g_display == EGL_NO_DISPLAY) return SJHE_EGL_INVALID_STATE;
    if (g_current && eglGetCurrentContext() != g_context) return SJHE_EGL_INVALID_STATE;
    if (eglGetCurrentContext() == g_context) {
        if (eglMakeCurrent(g_display, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT) != EGL_TRUE)
            return SJHE_EGL_INITIALIZATION_FAILED;
    }
    g_current = false;
    g_frame_open = false;
    g_programs.clear();
    g_shaders.clear();
    g_buffers.clear();
    g_textures.clear();
    if (g_surface != EGL_NO_SURFACE) eglDestroySurface(g_display, g_surface);
    if (g_context != EGL_NO_CONTEXT) eglDestroyContext(g_display, g_context);
    eglTerminate(g_display);
    g_display = EGL_NO_DISPLAY;
    g_surface = EGL_NO_SURFACE;
    g_context = EGL_NO_CONTEXT;
    g_major = g_width = g_height = 0;
    return SJHE_EGL_OK;
#endif
}

const char* sjhe_egl_status_string(sjhe_egl_status status) {
    switch (status) {
        case SJHE_EGL_OK: return "ok";
        case SJHE_EGL_INVALID_ARGUMENT: return "invalid_argument";
        case SJHE_EGL_INVALID_STATE: return "invalid_state";
        case SJHE_EGL_UNSUPPORTED: return "unsupported";
        case SJHE_EGL_INITIALIZATION_FAILED: return "initialization_failed";
        case SJHE_EGL_CONFIG_FAILED: return "config_failed";
        case SJHE_EGL_CONTEXT_FAILED: return "context_failed";
        case SJHE_EGL_SURFACE_FAILED: return "surface_failed";
        case SJHE_EGL_CONTEXT_LOST: return "context_lost";
        default: return "unknown_status";
    }
}

}
