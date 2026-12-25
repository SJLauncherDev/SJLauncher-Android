#include <sys/system_properties.h>

#include <string>

namespace sj {
namespace renderer {

const char* deviceAbi() {
#if defined(__aarch64__)
    return "arm64-v8a";
#elif defined(__arm__)
    return "armeabi-v7a";
#elif defined(__x86_64__)
    return "x86_64";
#elif defined(__i386__)
    return "x86";
#else
    return "unknown";
#endif
}

std::string gpuHint() {
    char value[PROP_VALUE_MAX] = {};
    if (__system_property_get("ro.hardware.egl", value) > 0) {
        return value;
    }
    if (__system_property_get("ro.hardware", value) > 0) {
        return value;
    }
    return "unknown";
}

} // namespace renderer
} // namespace sj
