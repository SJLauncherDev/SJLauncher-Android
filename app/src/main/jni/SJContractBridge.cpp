#include <jni.h>
#include <android/log.h>
#include <dlfcn.h>
#include <stdint.h>

#include <string>
#include <vector>
#include <utility>

#include "rust/sj_contract_ffi.h"

#define SJ_CONTRACT_TAG "SJContractBridge"
#define SJ_CONTRACT_LOGE(...) __android_log_print(ANDROID_LOG_ERROR, SJ_CONTRACT_TAG, __VA_ARGS__)

namespace {

using AbiVersionFn = uint32_t (*)();
using ContractVersionFn = uint32_t (*)();
using ValidateFn = uint64_t (*)(const SjLaunchRequestV1*);

constexpr jlong SJ_RUST_UNAVAILABLE = -1;
constexpr jlong SJ_RUST_ABI_MISMATCH = -2;
constexpr jsize SJ_MAX_CLASSPATH_ENTRIES = 16384;

bool toUtf8(JNIEnv* env, jstring input, std::string& output) {
    if (env == nullptr || input == nullptr) return false;
    const jsize length = env->GetStringLength(input);
    const jchar* chars = env->GetStringChars(input, nullptr);
    if (chars == nullptr) return false;

    output.clear();
    output.reserve(static_cast<size_t>(length) * 3);

    for (jsize i = 0; i < length; ++i) {
        uint32_t codepoint = chars[i];
        if (codepoint >= 0xD800 && codepoint <= 0xDBFF) {
            if (i + 1 >= length) {
                env->ReleaseStringChars(input, chars);
                return false;
            }
            const uint32_t low = chars[++i];
            if (low < 0xDC00 || low > 0xDFFF) {
                env->ReleaseStringChars(input, chars);
                return false;
            }
            codepoint = 0x10000 + ((codepoint - 0xD800) << 10)
                    + (low - 0xDC00);
        } else if (codepoint >= 0xDC00 && codepoint <= 0xDFFF) {
            env->ReleaseStringChars(input, chars);
            return false;
        }

        if (codepoint <= 0x7F) {
            output.push_back(static_cast<char>(codepoint));
        } else if (codepoint <= 0x7FF) {
            output.push_back(static_cast<char>(0xC0 | (codepoint >> 6)));
            output.push_back(static_cast<char>(0x80 | (codepoint & 0x3F)));
        } else if (codepoint <= 0xFFFF) {
            output.push_back(static_cast<char>(0xE0 | (codepoint >> 12)));
            output.push_back(static_cast<char>(0x80 | ((codepoint >> 6) & 0x3F)));
            output.push_back(static_cast<char>(0x80 | (codepoint & 0x3F)));
        } else {
            output.push_back(static_cast<char>(0xF0 | (codepoint >> 18)));
            output.push_back(static_cast<char>(0x80 | ((codepoint >> 12) & 0x3F)));
            output.push_back(static_cast<char>(0x80 | ((codepoint >> 6) & 0x3F)));
            output.push_back(static_cast<char>(0x80 | (codepoint & 0x3F)));
        }
    }

    env->ReleaseStringChars(input, chars);
    return true;
}

bool getString(
        JNIEnv* env,
        jstring value,
        std::string& output) {
    return toUtf8(env, value, output);
}

} // namespace

extern "C" JNIEXPORT jlong JNICALL
Java_com_eka_sjlauncher_NativeLaunchBridge_nativeValidateContract(
        JNIEnv* env,
        jclass,
        jint contractVersion,
        jstring requestId,
        jstring javaHome,
        jstring javaExecutable,
        jstring jvmLibrary,
        jstring gameDirectory,
        jstring nativesDirectory,
        jstring minecraftVersion,
        jstring rendererId,
        jobjectArray classpathEntries) {
    if (env == nullptr || classpathEntries == nullptr) {
        return static_cast<jlong>(SJ_CONTRACT_INVALID_INPUT);
    }

    const jsize classpathLength = env->GetArrayLength(classpathEntries);
    if (classpathLength < 0 || classpathLength > SJ_MAX_CLASSPATH_ENTRIES) {
        return static_cast<jlong>(SJ_CONTRACT_INVALID_INPUT);
    }

    std::string requestIdValue;
    std::string javaHomeValue;
    std::string javaExecutableValue;
    std::string jvmLibraryValue;
    std::string gameDirectoryValue;
    std::string nativesDirectoryValue;
    std::string minecraftVersionValue;
    std::string rendererIdValue;

    if (!getString(env, requestId, requestIdValue)
            || !getString(env, javaHome, javaHomeValue)
            || !getString(env, javaExecutable, javaExecutableValue)
            || !getString(env, jvmLibrary, jvmLibraryValue)
            || !getString(env, gameDirectory, gameDirectoryValue)
            || !getString(env, nativesDirectory, nativesDirectoryValue)
            || !getString(env, minecraftVersion, minecraftVersionValue)
            || !getString(env, rendererId, rendererIdValue)) {
        return static_cast<jlong>(SJ_CONTRACT_INVALID_INPUT);
    }

    std::vector<std::string> classpath;
    std::vector<const char*> classpathPointers;
    classpath.reserve(static_cast<size_t>(classpathLength));
    classpathPointers.reserve(static_cast<size_t>(classpathLength));

    for (jsize i = 0; i < classpathLength; ++i) {
        auto entry = static_cast<jstring>(
                env->GetObjectArrayElement(classpathEntries, i));
        if (entry == nullptr) {
            return static_cast<jlong>(SJ_CONTRACT_INVALID_INPUT);
        }

        std::string path;
        const bool converted = toUtf8(env, entry, path);
        env->DeleteLocalRef(entry);
        if (!converted) {
            return static_cast<jlong>(SJ_CONTRACT_INVALID_INPUT);
        }
        classpath.push_back(std::move(path));
    }

    for (const auto& path : classpath) {
        classpathPointers.push_back(path.c_str());
    }

    void* rustHandle = dlopen("libsj_rust_engine.so", RTLD_NOW | RTLD_LOCAL);
    if (rustHandle == nullptr) {
        const char* error = dlerror();
        SJ_CONTRACT_LOGE("Rust shadow library unavailable: %s",
                error == nullptr ? "unknown linker error" : error);
        return SJ_RUST_UNAVAILABLE;
    }

    auto abiVersion = reinterpret_cast<AbiVersionFn>(
            dlsym(rustHandle, "sj_contract_abi_version"));
    auto contractVersionFn = reinterpret_cast<ContractVersionFn>(
            dlsym(rustHandle, "sj_contract_version"));
    auto validate = reinterpret_cast<ValidateFn>(
            dlsym(rustHandle, "sj_contract_validate_v1"));

    if (abiVersion == nullptr || contractVersionFn == nullptr || validate == nullptr
            || abiVersion() != SJ_CONTRACT_ABI_VERSION
            || contractVersionFn() != SJ_CONTRACT_ABI_VERSION) {
        dlclose(rustHandle);
        SJ_CONTRACT_LOGE("Rust shadow library ABI/contract version mismatch");
        return SJ_RUST_ABI_MISMATCH;
    }

    SjLaunchRequestV1 request{};
    request.contract_version = static_cast<uint32_t>(contractVersion);
    request.request_id = requestIdValue.c_str();
    request.java_home = javaHomeValue.c_str();
    request.java_executable = javaExecutableValue.c_str();
    request.jvm_library = jvmLibraryValue.c_str();
    request.game_directory = gameDirectoryValue.c_str();
    request.natives_directory = nativesDirectoryValue.c_str();
    request.minecraft_version = minecraftVersionValue.c_str();
    request.renderer_id = rendererIdValue.c_str();
    request.classpath_entries = classpathPointers.empty()
            ? nullptr : classpathPointers.data();
    request.classpath_len = classpathPointers.size();

    const uint64_t result = validate(&request);
    dlclose(rustHandle);
    return static_cast<jlong>(result);
}
