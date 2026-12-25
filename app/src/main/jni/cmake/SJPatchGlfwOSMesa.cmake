# Apply the SJ Android OSMesa presentation bridge to the pinned GLFW submodule.
# This is deliberately source-pinned: fail configuration if upstream changes the
# expected integration points instead of silently building a partial renderer.

set(_sj_glfw "${CMAKE_CURRENT_SOURCE_DIR}/../../../../glfw")
set(_sj_android_header "${_sj_glfw}/src/android_platform.h")
set(_sj_android_window "${_sj_glfw}/src/android_window.c")
set(_sj_osmesa_context "${_sj_glfw}/src/osmesa_context.c")

foreach(_file IN ITEMS "${_sj_android_header}" "${_sj_android_window}" "${_sj_osmesa_context}")
    if(NOT EXISTS "${_file}")
        message(FATAL_ERROR "SJ OSMesa bridge requires pinned GLFW source: ${_file}")
    endif()
endforeach()

# 1. Declare the Android native-window presentation entry point.
file(READ "${_sj_android_header}" _header)
if(NOT _header MATCHES "_glfwAndroidPresentOSMesaBuffer")
    set(_needle "void* _glfwLoadVulkanDriverAndroid(void);")
    set(_replacement "GLFWbool _glfwAndroidPresentOSMesaBuffer(const void* rgba, int width, int height);\n${_needle}")
    string(FIND "${_header}" "${_needle}" _at)
    if(_at EQUAL -1)
        message(FATAL_ERROR "Pinned GLFW android_platform.h changed; OSMesa bridge declaration was not applied")
    endif()
    string(REPLACE "${_needle}" "${_replacement}" _header "${_header}")
    file(WRITE "${_sj_android_header}" "${_header}")
endif()

# 2. Present OSMesa RGBA frames through a retained ANativeWindow reference.
file(READ "${_sj_android_window}" _window)
if(NOT _window MATCHES "_glfwAndroidPresentOSMesaBuffer")
    set(_presenter [=[
GLFWbool _glfwAndroidPresentOSMesaBuffer(const void* rgba, int width, int height)
{
    if (!rgba || width <= 0 || height <= 0)
        return GLFW_FALSE;

    ANativeWindow* target = NULL;
    pthread_mutex_lock(&nw_egl_mutex);
    if (!surfaceDestroyed && nativeWindow)
    {
        target = nativeWindow;
        ANativeWindow_acquire(target);
    }
    pthread_mutex_unlock(&nw_egl_mutex);

    if (!target)
        return GLFW_FALSE;

    ANativeWindow_Buffer output;
    if (ANativeWindow_lock(target, &output, NULL) != 0)
    {
        ANativeWindow_release(target);
        return GLFW_FALSE;
    }

    GLFWbool copied = GLFW_FALSE;
    if (output.bits && output.width > 0 && output.height > 0 &&
        output.stride >= output.width)
    {
        const unsigned char* source = (const unsigned char*) rgba;
        const size_t sourceStride = (size_t) width * 4;
        for (int y = 0; y < output.height; ++y)
        {
            const int sourceY = height - 1 -
                    ((long long) y * height / output.height);
            const unsigned char* src = source + (size_t) sourceY * sourceStride;
            if (output.format == WINDOW_FORMAT_RGBA_8888 ||
                output.format == WINDOW_FORMAT_RGBX_8888)
            {
                unsigned char* dst = (unsigned char*) output.bits +
                        (size_t) y * output.stride * 4;
                for (int x = 0; x < output.width; ++x)
                {
                    const int sourceX = (long long) x * width / output.width;
                    const unsigned char* pixel = src + (size_t) sourceX * 4;
                    dst[(size_t) x * 4 + 0] = pixel[0];
                    dst[(size_t) x * 4 + 1] = pixel[1];
                    dst[(size_t) x * 4 + 2] = pixel[2];
                    dst[(size_t) x * 4 + 3] =
                            output.format == WINDOW_FORMAT_RGBX_8888 ? 255 : pixel[3];
                }
                copied = GLFW_TRUE;
            }
            else if (output.format == WINDOW_FORMAT_RGB_565)
            {
                unsigned short* dst = (unsigned short*) output.bits +
                        (size_t) y * output.stride;
                for (int x = 0; x < output.width; ++x)
                {
                    const int sourceX = (long long) x * width / output.width;
                    const unsigned char* pixel = src + (size_t) sourceX * 4;
                    dst[x] = (unsigned short) (((pixel[0] >> 3) << 11) |
                                         ((pixel[1] >> 2) << 5) |
                                         (pixel[2] >> 3));
                }
                copied = GLFW_TRUE;
            }
        }
    }

    const int postResult = ANativeWindow_unlockAndPost(target);
    ANativeWindow_release(target);
    return copied && postResult == 0 ? GLFW_TRUE : GLFW_FALSE;
}

]=])
    set(_needle "void _glfwPollEventsAndroid(void)\n{")
    string(FIND "${_window}" "${_needle}" _at)
    if(_at EQUAL -1)
        message(FATAL_ERROR "Pinned GLFW android_window.c changed; OSMesa presenter insertion point not found")
    endif()
    string(REPLACE "${_needle}" "${_presenter}\n${_needle}" _window "${_window}")
    file(WRITE "${_sj_android_window}" "${_window}")
endif()

# 2b. Select OSMesa context creation whenever SJ has selected an OSMesa provider.
set(_old_reconfigure [=[
static void android_reconfigure_context(const _GLFWctxconfig *ctxconfig, _GLFWctxconfig *target) {
    memcpy(target, ctxconfig, sizeof (_GLFWctxconfig));
    if(target->client == GLFW_NO_API) return;

    if(mojoexec_renderspec.force_gles_context) {
        target->client = GLFW_OPENGL_ES_API;
        target->major = mojoexec_renderspec.override_major_version;
        target->minor = 0;
    }
}
]=])
set(_new_reconfigure [=[
static void android_reconfigure_context(const _GLFWctxconfig *ctxconfig, _GLFWctxconfig *target) {
    memcpy(target, ctxconfig, sizeof (_GLFWctxconfig));
    if(target->client == GLFW_NO_API) return;

    // LIB_MESA_NAME is installed only by SJ's validated OSMesa backend loader.
    // Select desktop OpenGL + OSMesa before the normal EGL/GLES override.
    const char* osmesaProvider = getenv("LIB_MESA_NAME");
    if (osmesaProvider && osmesaProvider[0]) {
        target->source = GLFW_OSMESA_CONTEXT_API;
        target->client = GLFW_OPENGL_API;
        return;
    }

    if(mojoexec_renderspec.force_gles_context) {
        target->client = GLFW_OPENGL_ES_API;
        target->major = mojoexec_renderspec.override_major_version;
        target->minor = 0;
    }
}
]=])
string(FIND "${_window}" "target->source = GLFW_OSMESA_CONTEXT_API" _reconfigure_at)
if(_reconfigure_at EQUAL -1)
    string(FIND "${_window}" "${_old_reconfigure}" _reconfigure_at)
    if(_reconfigure_at EQUAL -1)
        message(FATAL_ERROR "Pinned GLFW android_window.c changed; OSMesa context selection patch point not found")
    endif()
    string(REPLACE "${_old_reconfigure}" "${_new_reconfigure}" _window "${_window}")
endif()

# OSMesa has no EGL config from which to obtain visualId. Give Android a
# known RGBA window format instead of passing the unset EGL visual value.
set(_old_geometry "    ANativeWindow_setBuffersGeometry(nativeWindow, 0, 0, window->android.visualId);")
set(_new_geometry [=[
    const int bufferFormat = getenv("LIB_MESA_NAME")
            ? WINDOW_FORMAT_RGBA_8888 : window->android.visualId;
    ANativeWindow_setBuffersGeometry(nativeWindow, 0, 0, bufferFormat);
]=])
string(FIND "${_window}" "const int bufferFormat = getenv(\"LIB_MESA_NAME\")" _geometry_at)
if(_geometry_at EQUAL -1)
    string(FIND "${_window}" "${_old_geometry}" _geometry_at)
    if(_geometry_at EQUAL -1)
        message(FATAL_ERROR "Pinned GLFW android_window.c changed; native buffer format patch point not found")
    endif()
    string(REPLACE "${_old_geometry}" "${_new_geometry}" _window "${_window}")
endif()

# Protect nativeWindow lifetime while the OSMesa presenter acquires a reference.
set(_old_created [=[
    ANativeWindow* window = ANativeWindow_fromSurface(env, surface);
    ANativeWindow_acquire(window);
    LOGI("Acquired native window: %p", window);
    nativeWindow = window;
    surfaceDestroyed = false;
]=])
set(_new_created [=[
    ANativeWindow* window = ANativeWindow_fromSurface(env, surface);
    if (!window)
    {
        LOGE("ANativeWindow_fromSurface returned null");
        return;
    }
    pthread_mutex_lock(&nw_egl_mutex);
    if (nativeWindow)
        ANativeWindow_release(nativeWindow);
    nativeWindow = window; // fromSurface already returns an acquired reference
    surfaceDestroyed = false;
    pthread_mutex_unlock(&nw_egl_mutex);
    LOGI("Acquired native window: %p", window);
]=])
string(FIND "${_window}" "ANativeWindow_acquire(window)" _created_at)
if(NOT _created_at EQUAL -1)
    string(REPLACE "${_old_created}" "${_new_created}" _window "${_window}")
endif()

set(_old_destroyed [=[
    surfaceDestroyed = true;
    if(!ownedByVulkan && surfaceInUse) {
        pthread_mutex_lock(&nw_egl_mutex);
        pthread_cond_wait(&nw_egl_cond, &nw_egl_mutex);
        LOGI("Unhalted after window destruction");
        ANativeWindow_release(nativeWindow);
        nativeWindow = NULL;
        pthread_mutex_unlock(&nw_egl_mutex);
    }else {
        ANativeWindow_release(nativeWindow);
        nativeWindow = NULL;
    }
]=])
set(_new_destroyed [=[
    pthread_mutex_lock(&nw_egl_mutex);
    // The OSMesa presenter reads surfaceDestroyed while holding this mutex.
    // Publish destruction under the same lock before waiting or releasing.
    surfaceDestroyed = true;
    while (!ownedByVulkan && surfaceInUse)
        pthread_cond_wait(&nw_egl_cond, &nw_egl_mutex);
    if (nativeWindow)
    {
        ANativeWindow_release(nativeWindow);
        nativeWindow = NULL;
    }
    pthread_mutex_unlock(&nw_egl_mutex);
]=])
string(FIND "${_window}" "if(!ownedByVulkan && surfaceInUse)" _destroyed_at)
if(NOT _destroyed_at EQUAL -1)
    string(REPLACE "${_old_destroyed}" "${_new_destroyed}" _window "${_window}")
endif()
file(WRITE "${_sj_android_window}" "${_window}")

# 3. Let GLFW load the exact OSMesa soname selected by SJ's renderer loader.
file(READ "${_sj_osmesa_context}" _osmesa)
string(FIND "${_osmesa}" "getenv(\"LIB_MESA_NAME\")" _configured_at)
if(_configured_at EQUAL -1)
    set(_old_loop [=[
    for (i = 0;  sonames[i];  i++)
    {
        _glfw.osmesa.handle = _glfwPlatformLoadModule(sonames[i]);
        if (_glfw.osmesa.handle)
            break;
    }
]=])
    set(_new_loop [=[
    // SJ may bundle multiple OSMesa builds with distinct sonames. Prefer the
    // absolute path selected by RendererLoader, then retain GLFW's defaults.
    const char* configured = getenv("LIB_MESA_NAME");
    if (configured && configured[0])
        _glfw.osmesa.handle = _glfwPlatformLoadModule(configured);

    for (i = 0; !_glfw.osmesa.handle && sonames[i]; i++)
    {
        _glfw.osmesa.handle = _glfwPlatformLoadModule(sonames[i]);
        if (_glfw.osmesa.handle)
            break;
    }
]=])
    string(FIND "${_osmesa}" "${_old_loop}" _at)
    if(_at EQUAL -1)
        message(FATAL_ERROR "Pinned GLFW osmesa_context.c changed; soname loader patch point not found")
    endif()
    string(REPLACE "${_old_loop}" "${_new_loop}" _osmesa "${_osmesa}")
endif()

set(_old_swap [=[
static void swapBuffersOSMesa(_GLFWwindow* window)
{
    // No double buffering on OSMesa
}
]=])
set(_new_swap [=[
static void swapBuffersOSMesa(_GLFWwindow* window)
{
#if defined(_GLFW_ANDROID)
    if (window->context.osmesa.buffer &&
        !_glfwAndroidPresentOSMesaBuffer(window->context.osmesa.buffer,
                                         window->context.osmesa.width,
                                         window->context.osmesa.height))
    {
        _glfwInputError(GLFW_PLATFORM_ERROR,
                        "OSMesa: Android native-window presentation failed");
    }
#else
    (void) window;
#endif
}
]=])
if(_osmesa MATCHES "No double buffering on OSMesa")
    string(REPLACE "${_old_swap}" "${_new_swap}" _osmesa "${_osmesa}")
endif()
if(NOT _osmesa MATCHES "_glfwAndroidPresentOSMesaBuffer")
    message(FATAL_ERROR "SJ OSMesa Android presentation patch was not applied")
endif()
file(WRITE "${_sj_osmesa_context}" "${_osmesa}")
