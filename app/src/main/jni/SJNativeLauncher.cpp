#include <jni.h>
#include <android/log.h>
#include <android/fdsan.h>
#include "renderer/RendererLoader.h"
#include <sjexec.h>

#include <dlfcn.h>
#include <elf.h>
#include <stdint.h>
#include <string>
#include <unistd.h>
#include <cerrno>
#include <cstring>
#include <cstdlib>
#include <cstdio>
#include <fcntl.h>
#include <sys/stat.h>
#include <limits.h>
#include <vector>
#include <algorithm>
#include <mutex>

#define TAG "SJNativeLauncher"

#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN, TAG, __VA_ARGS__)

static void* gJvmLibrary = nullptr;
static std::string gJvmLibraryPath;
static JavaVM* gJavaVM = nullptr;

// JVM state and renderer environment are process-wide. Keep the complete
// native launch (not only renderer activation) single-threaded.
static std::mutex gNativeLaunchMutex;

// LWJGL 3 asks DynamicLinkLoader.ndlopen() for its OpenGL/Vulkan providers.
// Route the SJ aliases to the EGL/Vulkan handles prepared by SJExec.
static jlong JNICALL sjLwjglNdlopen(
        JNIEnv*,
        jclass,
        jlong filenamePointer,
        jint mode) {
    const char* filename = reinterpret_cast<const char*>(
            static_cast<intptr_t>(filenamePointer));
    if (filename == nullptr || *filename == '\0') return 0;

    if (std::strncmp(filename, "libvulkan.so", 12) == 0) {
        void* handle = sjexec_acq_vulkan_handle();
        if (handle == nullptr) {
            LOGE("LWJGL dlopen hook: SJExec Vulkan provider is unavailable");
            return 0;
        }
        LOGI("LWJGL dlopen hook: routed libvulkan.so to SJExec");
        return static_cast<jlong>(reinterpret_cast<intptr_t>(handle));
    }

    if (std::strcmp(filename, "libGLSJ.so") == 0) {
        // OSMesa providers expose desktop GL directly and must not be routed
        // through SJExec's EGL namespace. GLFW obtains context functions from
        // OSMesaGetProcAddress after creating the OSMesa context.
        void* mesaHandle = sj::renderer::activeOsMesaHandle();
        if (mesaHandle != nullptr) {
            LOGI("LWJGL dlopen hook: routed libGLSJ.so to active OSMesa provider");
            return static_cast<jlong>(reinterpret_cast<intptr_t>(mesaHandle));
        }

        void* handle = sjexec_acq_egl_handle();
        if (handle == nullptr) {
            LOGE("LWJGL dlopen hook: SJExec EGL provider is unavailable");
            return 0;
        }
        LOGI("LWJGL dlopen hook: routed libGLSJ.so to selected EGL renderer");
        return static_cast<jlong>(reinterpret_cast<intptr_t>(handle));
    }

    dlerror();
    void* handle = dlopen(filename, mode);
    if (handle == nullptr) {
        const char* error = dlerror();
        LOGE("LWJGL dlopen hook failed for %s: %s",
                filename, error ? error : "unknown");
    }
    return static_cast<jlong>(reinterpret_cast<intptr_t>(handle));
}

static bool sjInstallLwjglDlopenHook(
        JNIEnv* env,
        jobject gameClassLoader,
        jmethodID loadClassMethod) {
    if (env == nullptr || gameClassLoader == nullptr || loadClassMethod == nullptr) {
        return false;
    }

    jstring className = env->NewStringUTF(
            "org.lwjgl.system.linux.DynamicLinkLoader");
    if (className == nullptr) return false;

    jclass loaderClass = static_cast<jclass>(
            env->CallObjectMethod(gameClassLoader, loadClassMethod, className));
    env->DeleteLocalRef(className);

    if (env->ExceptionCheck() || loaderClass == nullptr) {
        if (env->ExceptionCheck()) env->ExceptionClear();
        LOGE("LWJGL 3 DynamicLinkLoader class was not found in the game classpath");
        return false;
    }

    JNINativeMethod method = {
            const_cast<char*>("ndlopen"),
            const_cast<char*>("(JI)J"),
            reinterpret_cast<void*>(sjLwjglNdlopen)
    };
    const jint result = env->RegisterNatives(loaderClass, &method, 1);
    env->DeleteLocalRef(loaderClass);

    if (result != JNI_OK || env->ExceptionCheck()) {
        if (env->ExceptionCheck()) env->ExceptionClear();
        LOGE("Could not install LWJGL 3 DynamicLinkLoader hook");
        return false;
    }

    LOGI("LWJGL 3 renderer/Vulkan dlopen hook installed");
    return true;
}

typedef jint (JNICALL *CreateJavaVMFunc)(
        JavaVM**,
        void**,
        void*
);

typedef jint (JNICALL *GetCreatedJavaVMsFunc)(
        JavaVM**,
        jsize,
        jsize*
);

// --------------------------------------------------
// Mojo-style ELF dependency hinter.
// Android's linker may need Java runtime DT_NEEDED dependencies loaded
// before HotSpot initializes. Resolve and preload the dependency chain
// for AWT, NIO, and (when agents are used) Instrument.
// --------------------------------------------------

static bool sjFindLibraryPath(const char* name, std::string& result) {
    if (name == nullptr || *name == '\0') return false;
    if (name[0] == '/') {
        if (access(name, R_OK) == 0) {
            result = name;
            return true;
        }
        return false;
    }

    const char* search = std::getenv("LD_LIBRARY_PATH");
    if (search != nullptr) {
        std::string paths(search);
        size_t start = 0;
        while (start <= paths.size()) {
            size_t end = paths.find(':', start);
            std::string dir = paths.substr(
                    start, end == std::string::npos ? std::string::npos : end - start);
            if (!dir.empty()) {
                std::string candidate = dir + "/" + name;
                if (access(candidate.c_str(), R_OK) == 0) {
                    result = candidate;
                    return true;
                }
            }
            if (end == std::string::npos) break;
            start = end + 1;
        }
    }

    // Let Android resolve platform libraries outside the explicit runtime path.
    result = name;
    return true;
}

static bool sjReadElfNeeded(
        const std::string& path,
        std::vector<std::string>& dependencies) {
    int fd = open(path.c_str(), O_RDONLY | O_CLOEXEC);
    if (fd < 0) return false;

    struct stat st{};
    if (fstat(fd, &st) != 0 || st.st_size < (off_t) sizeof(Elf64_Ehdr)
            || (uint64_t) st.st_size > 64ULL * 1024ULL * 1024ULL) {
        close(fd);
        return false;
    }

    std::vector<unsigned char> bytes((size_t) st.st_size);
    size_t readOffset = 0;
    while (readOffset < bytes.size()) {
        ssize_t count = read(fd, bytes.data() + readOffset, bytes.size() - readOffset);
        if (count <= 0) {
            close(fd);
            return false;
        }
        readOffset += (size_t) count;
    }
    close(fd);

    if (bytes.size() < sizeof(Elf64_Ehdr)) return false;
    const Elf64_Ehdr* eh = reinterpret_cast<const Elf64_Ehdr*>(bytes.data());
    if (std::memcmp(eh->e_ident, ELFMAG, SELFMAG) != 0
            || eh->e_ident[EI_DATA] != ELFDATA2LSB
            || eh->e_ident[EI_VERSION] != EV_CURRENT) {
        return false;
    }

    // The dependency walker below reads Elf64 structures. On 32-bit
    // Android ABIs, valid runtime libraries are ELF32; let dlopen resolve
    // their dependencies instead of treating the ELF class as corruption.
    // Reject unknown ELF classes rather than silently treating them as ELF32.
    if (eh->e_ident[EI_CLASS] == ELFCLASS32) {
        LOGI("ELF hinter: skipping dependency scan for non-ELF64 library: %s",
                path.c_str());
        return true;
    }
    if (eh->e_ident[EI_CLASS] != ELFCLASS64) return false;

    // Read DT_NEEDED from PT_DYNAMIC instead of section headers.
    // Release builds may strip section headers while retaining the program
    // headers required by the dynamic linker.
    if (eh->e_phnum == 0 || eh->e_phnum == PN_XNUM
            || eh->e_phentsize != sizeof(Elf64_Phdr)
            || eh->e_phoff > bytes.size()) {
        return false;
    }

    const size_t programBytes = (size_t) eh->e_phnum * sizeof(Elf64_Phdr);
    if (programBytes > bytes.size() - (size_t) eh->e_phoff) return false;

    const Elf64_Phdr* programs = reinterpret_cast<const Elf64_Phdr*>(
            bytes.data() + eh->e_phoff);
    const Elf64_Phdr* dynamicProgram = nullptr;
    for (Elf64_Half i = 0; i < eh->e_phnum; ++i) {
        if (programs[i].p_type == PT_DYNAMIC) {
            dynamicProgram = &programs[i];
            break;
        }
    }
    if (dynamicProgram == nullptr) return true;
    if (dynamicProgram->p_offset > bytes.size()
            || dynamicProgram->p_filesz > bytes.size() - (size_t) dynamicProgram->p_offset
            || dynamicProgram->p_filesz % sizeof(Elf64_Dyn) != 0) {
        return false;
    }

    const Elf64_Dyn* entries = reinterpret_cast<const Elf64_Dyn*>(
            bytes.data() + dynamicProgram->p_offset);
    const size_t entryCount = (size_t) dynamicProgram->p_filesz / sizeof(Elf64_Dyn);
    Elf64_Addr stringTableAddress = 0;
    size_t stringTableSize = 0;
    std::vector<Elf64_Xword> neededOffsets;
    bool dynamicTerminated = false;

    for (size_t i = 0; i < entryCount; ++i) {
        if (entries[i].d_tag == DT_NULL) {
            dynamicTerminated = true;
            break;
        }
        if (entries[i].d_tag == DT_STRTAB) {
            stringTableAddress = entries[i].d_un.d_ptr;
        } else if (entries[i].d_tag == DT_STRSZ) {
            stringTableSize = (size_t) entries[i].d_un.d_val;
        } else if (entries[i].d_tag == DT_NEEDED) {
            neededOffsets.push_back(entries[i].d_un.d_val);
        }
    }

    if (!dynamicTerminated) return false;
    if (neededOffsets.empty()) return true;
    if (stringTableAddress == 0 || stringTableSize == 0) return false;

    bool stringTableFound = false;
    const char* strings = nullptr;
    for (Elf64_Half i = 0; i < eh->e_phnum; ++i) {
        const Elf64_Phdr& program = programs[i];
        if (program.p_type != PT_LOAD
                || stringTableAddress < program.p_vaddr) {
            continue;
        }
        const Elf64_Addr relative = stringTableAddress - program.p_vaddr;
        if (relative > program.p_filesz
                || stringTableSize > program.p_filesz - relative
                || program.p_offset > bytes.size()
                || relative > bytes.size() - (size_t) program.p_offset
                || stringTableSize > bytes.size()
                        - (size_t) program.p_offset - (size_t) relative) {
            continue;
        }
        strings = reinterpret_cast<const char*>(
                bytes.data() + program.p_offset + relative);
        stringTableFound = true;
        break;
    }
    if (!stringTableFound) return false;

    for (Elf64_Xword offsetValue : neededOffsets) {
        if (offsetValue >= stringTableSize) return false;
        const size_t offset = (size_t) offsetValue;
        const char* dependency = strings + offset;
        const void* terminator = std::memchr(
                dependency, '\0', stringTableSize - offset);
        if (terminator == nullptr) return false;
        dependencies.emplace_back(dependency);
    }
    return true;
}

static bool sjHinterProcess(
        const char* name,
        std::vector<void*>& handles,
        int depth = 0) {
    if (name == nullptr || depth > 48) return false;

    static thread_local std::vector<std::string> activeDependencies;
    const std::string dependencyName(name);
    if (std::find(activeDependencies.begin(), activeDependencies.end(),
            dependencyName) != activeDependencies.end()) {
        // Break DT_NEEDED cycles; the parent dlopen resolves the cycle
        // after the dependency chain has been inspected.
        return true;
    }
    activeDependencies.push_back(dependencyName);
    struct ActiveDependencyGuard {
        std::vector<std::string>& values;
        ~ActiveDependencyGuard() { values.pop_back(); }
    } activeGuard{activeDependencies};

    // A library may already be present in the linker namespace but have
    // been loaded with RTLD_LOCAL. Reopen it with RTLD_GLOBAL so its symbols
    // are visible to later JNI libraries that depend on this runtime library.
    void* alreadyLoaded = dlopen(
            name, RTLD_NOW | RTLD_NOLOAD | RTLD_GLOBAL);
    if (alreadyLoaded != nullptr) {
        dlclose(alreadyLoaded);
        LOGI("ELF hinter promoted loaded library to global: %s", name);
        return true;
    }

    std::string path;
    if (!sjFindLibraryPath(name, path)) {
        LOGE("ELF hinter could not resolve %s", name);
        return false;
    }

    std::vector<std::string> dependencies;
    if (path[0] == '/' && !sjReadElfNeeded(path, dependencies)) {
        LOGE("ELF hinter could not inspect dependencies: %s", path.c_str());
        return false;
    }

    for (const std::string& dependency : dependencies) {
        if (!sjHinterProcess(dependency.c_str(), handles, depth + 1)) {
            LOGE("ELF hinter dependency failed: %s -> %s",
                    name, dependency.c_str());
            return false;
        }
    }

    dlerror();
    void* handle = dlopen(path.c_str(), RTLD_NOW | RTLD_GLOBAL);
    if (handle == nullptr && path != name) {
        dlerror();
        handle = dlopen(name, RTLD_NOW | RTLD_GLOBAL);
    }
    if (handle == nullptr) {
        const char* error = dlerror();
        LOGE("ELF hinter dlopen failed for %s: %s",
                name, error ? error : "unknown");
        return false;
    }

    handles.push_back(handle);
    LOGI("ELF hinter loaded: %s", name);
    return true;
}

static void sjHinterFree(std::vector<void*>& handles) {
    for (void* handle : handles) {
        if (handle != nullptr) dlclose(handle);
    }
    handles.clear();
}

// --------------------------------------------------
// Mojo-style ClassLoader native-library hook.
// Before Java loads a JNI library, preload its DT_NEEDED chain so
// Android's linker can resolve runtime and LWJGL dependencies.
// --------------------------------------------------

typedef jboolean (*SjNativeLibrariesLoad21)(
        JNIEnv*, jclass, jobject, jstring, jboolean, jboolean);
typedef jboolean (*SjNativeLibrariesLoad17)(
        JNIEnv*, jclass, jobject, jstring, jboolean, jboolean, jboolean);
typedef void (*SjClassLoaderNativeLibraryLoad8)(
        JNIEnv*, jobject, jstring, jboolean);

static SjNativeLibrariesLoad21 gOriginalNativeLoad21 = nullptr;
static SjNativeLibrariesLoad17 gOriginalNativeLoad17 = nullptr;
static SjClassLoaderNativeLibraryLoad8 gOriginalNativeLoad8 = nullptr;
static void* gLibJavaHandle = nullptr;
static bool gClassLoaderHooksInstalled = false;

static void sjPreloadForJavaLibrary(
        JNIEnv* env, jstring name, std::vector<void*>& handles) {
    if (env == nullptr || name == nullptr) return;
    const char* libraryName = env->GetStringUTFChars(name, nullptr);
    if (libraryName == nullptr) {
        if (env->ExceptionCheck()) env->ExceptionClear();
        return;
    }
    // Keep dependency handles alive until the original Java loader has
    // loaded the requested library. Releasing them before that call would
    // unload the very dependencies this hinter is preparing.
    sjHinterProcess(libraryName, handles);
    env->ReleaseStringUTFChars(name, libraryName);
}

static void sjHookNativeLoad8(
        JNIEnv* env, jobject receiver, jstring name, jboolean builtin) {
    std::vector<void*> handles;
    sjPreloadForJavaLibrary(env, name, handles);
    if (gOriginalNativeLoad8 != nullptr) {
        gOriginalNativeLoad8(env, receiver, name, builtin);
    }
    sjHinterFree(handles);
}

static jboolean sjHookNativeLoad17(
        JNIEnv* env, jclass type, jobject library, jstring name,
        jboolean builtin, jboolean isJni, jboolean throwOnFail) {
    std::vector<void*> handles;
    sjPreloadForJavaLibrary(env, name, handles);
    jboolean result = gOriginalNativeLoad17 != nullptr
            ? gOriginalNativeLoad17(env, type, library, name,
                    builtin, isJni, throwOnFail)
            : JNI_FALSE;
    sjHinterFree(handles);
    return result;
}

static jboolean sjHookNativeLoad21(
        JNIEnv* env, jclass type, jobject library, jstring name,
        jboolean builtin, jboolean throwOnFail) {
    std::vector<void*> handles;
    sjPreloadForJavaLibrary(env, name, handles);
    jboolean result = gOriginalNativeLoad21 != nullptr
            ? gOriginalNativeLoad21(env, type, library, name,
                    builtin, throwOnFail)
            : JNI_FALSE;
    sjHinterFree(handles);
    return result;
}
static bool sjHasStaticNativeMethod(
        JNIEnv* env, jclass type, const char* signature) {
    jmethodID method = env->GetStaticMethodID(type, "load", signature);
    if (method != nullptr) return true;
    if (env->ExceptionCheck()) env->ExceptionClear();
    return false;
}

static bool sjInstallClassLoaderHooks(JNIEnv* env) {
    if (env == nullptr) return false;
    if (gClassLoaderHooksInstalled) {
        LOGI("Mojo native-library hook already installed; reusing it");
        return true;
    }

    // A previous installation attempt may have failed after acquiring libjava.
    // Release that temporary reference before retrying to avoid leaking handles.
    if (gLibJavaHandle != nullptr) {
        dlclose(gLibJavaHandle);
        gLibJavaHandle = nullptr;
    }
    gLibJavaHandle = dlopen("libjava.so", RTLD_NOW | RTLD_NOLOAD);
    if (gLibJavaHandle == nullptr) {
        const char* error = dlerror();
        LOGE("Mojo native-library hook: libjava.so is not loaded: %s",
                error ? error : "unknown");
        return false;
    }

    jclass hookClass = env->FindClass("java/lang/ClassLoader$NativeLibrary");
    if (hookClass != nullptr) {
        gOriginalNativeLoad8 =
                reinterpret_cast<SjClassLoaderNativeLibraryLoad8>(
                        dlsym(gLibJavaHandle,
                                "Java_java_lang_ClassLoader_00024NativeLibrary_load"));
        if (gOriginalNativeLoad8 != nullptr) {
            JNINativeMethod hook = {
                    const_cast<char*>("load"),
                    const_cast<char*>("(Ljava/lang/String;Z)V"),
                    reinterpret_cast<void*>(sjHookNativeLoad8)
            };
            jint result = env->RegisterNatives(hookClass, &hook, 1);
            if (result == JNI_OK) {
                env->DeleteLocalRef(hookClass);
                gClassLoaderHooksInstalled = true;
                LOGI("Mojo Java 8 ClassLoader native-library hook installed");
                return true;
            }
            if (env->ExceptionCheck()) env->ExceptionClear();
            LOGW("Mojo Java 8 ClassLoader hook registration failed: %d; trying JDK hook",
                    result);
        } else {
            LOGI("Java 8 ClassLoader native-load symbol unavailable; checking JDK hook");
        }
        env->DeleteLocalRef(hookClass);
    } else if (env->ExceptionCheck()) {
        env->ExceptionClear();
    }

    hookClass = env->FindClass("jdk/internal/loader/NativeLibraries");
    if (hookClass == nullptr) {
        if (env->ExceptionCheck()) env->ExceptionClear();
        LOGW("Mojo native-library hook target class unavailable");
        return false;
    }

    void* original = dlsym(
            gLibJavaHandle,
            "Java_jdk_internal_loader_NativeLibraries_load");
    if (original == nullptr) {
        LOGE("Mojo native-library hook: JDK original load symbol missing");
        env->DeleteLocalRef(hookClass);
        return false;
    }

    JNINativeMethod hook{};
    hook.name = const_cast<char*>("load");

    if (sjHasStaticNativeMethod(env, hookClass,
            "(Ljdk/internal/loader/NativeLibraries$NativeLibraryImpl;Ljava/lang/String;ZZZ)Z")) {
        gOriginalNativeLoad17 =
                reinterpret_cast<SjNativeLibrariesLoad17>(original);
        hook.signature = const_cast<char*>(
                "(Ljdk/internal/loader/NativeLibraries$NativeLibraryImpl;Ljava/lang/String;ZZZ)Z");
        hook.fnPtr = reinterpret_cast<void*>(sjHookNativeLoad17);
    } else if (sjHasStaticNativeMethod(env, hookClass,
            "(Ljdk/internal/loader/NativeLibraries$NativeLibraryImpl;Ljava/lang/String;ZZ)Z")) {
        gOriginalNativeLoad21 =
                reinterpret_cast<SjNativeLibrariesLoad21>(original);
        hook.signature = const_cast<char*>(
                "(Ljdk/internal/loader/NativeLibraries$NativeLibraryImpl;Ljava/lang/String;ZZ)Z");
        hook.fnPtr = reinterpret_cast<void*>(sjHookNativeLoad21);
    } else {
        LOGW("Mojo native-library hook: no supported JDK load signature");
        env->DeleteLocalRef(hookClass);
        return false;
    }

    jint result = env->RegisterNatives(hookClass, &hook, 1);
    env->DeleteLocalRef(hookClass);
    if (result == JNI_OK) {
        gClassLoaderHooksInstalled = true;
        LOGI("Mojo JDK native-library hook installed");
        return true;
    }
    if (env->ExceptionCheck()) env->ExceptionClear();
    LOGE("Mojo JDK native-library hook registration failed: %d", result);
    return false;
}

// --------------------------------------------------
// Java Exception Logger
// --------------------------------------------------
static void logJavaException(JNIEnv* env, const char* message) {

    if (env == nullptr || !env->ExceptionCheck()) {
        LOGE("No Java exception at: %s", message);
        return;
    }

    jthrowable exception = env->ExceptionOccurred();
    env->ExceptionClear();

    if (exception == nullptr) {
        LOGE("Unable to obtain exception");
        return;
    }

    LOGE("========== JAVA EXCEPTION: %s ==========", message);

    jclass throwableClass =
            env->FindClass("java/lang/Throwable");

    if (env->ExceptionCheck() || throwableClass == nullptr) {
        env->ExceptionClear();
        LOGE("Cannot find Throwable class");
        env->DeleteLocalRef(exception);
        return;
    }

    jmethodID toStringMethod =
            env->GetMethodID(
                    throwableClass,
                    "toString",
                    "()Ljava/lang/String;"
            );

    jmethodID getCauseMethod =
            env->GetMethodID(
                    throwableClass,
                    "getCause",
                    "()Ljava/lang/Throwable;"
            );

    jstring description = nullptr;

    if (toStringMethod != nullptr) {
        description = (jstring) env->CallObjectMethod(
                exception,
                toStringMethod
        );
    }

    if (env->ExceptionCheck()) {
        env->ExceptionClear();
    }

    if (description != nullptr) {
        const char* chars =
                env->GetStringUTFChars(description, nullptr);

        if (chars != nullptr) {
            LOGE("Exception: %s", chars);
            env->ReleaseStringUTFChars(description, chars);
        }

        env->DeleteLocalRef(description);
    }

    // Print complete stack trace
    jclass stringWriterClass =
            env->FindClass("java/io/StringWriter");

    if (env->ExceptionCheck()) {
        env->ExceptionClear();
    }

    jclass printWriterClass =
            env->FindClass("java/io/PrintWriter");

    if (env->ExceptionCheck()) {
        env->ExceptionClear();
    }

    if (stringWriterClass != nullptr &&
        printWriterClass != nullptr) {

        jmethodID swConstructor =
                env->GetMethodID(
                        stringWriterClass,
                        "<init>",
                        "()V"
                );

        jmethodID pwConstructor =
                env->GetMethodID(
                        printWriterClass,
                        "<init>",
                        "(Ljava/io/Writer;)V"
                );

        jmethodID printStackTrace =
                env->GetMethodID(
                        throwableClass,
                        "printStackTrace",
                        "(Ljava/io/PrintWriter;)V"
                );

        if (env->ExceptionCheck()) {
            env->ExceptionClear();
        }

        if (swConstructor != nullptr &&
            pwConstructor != nullptr &&
            printStackTrace != nullptr) {

            jobject writer =
                    env->NewObject(
                            stringWriterClass,
                            swConstructor
                    );

            jobject printer = nullptr;

            if (writer != nullptr) {
                printer = env->NewObject(
                        printWriterClass,
                        pwConstructor,
                        writer
                );
            }

            if (env->ExceptionCheck()) {
                env->ExceptionClear();
            }

            if (printer != nullptr && writer != nullptr) {

                env->CallVoidMethod(
                        exception,
                        printStackTrace,
                        printer
                );

                if (env->ExceptionCheck()) {
                    env->ExceptionClear();
                }

                jmethodID flushMethod =
                        env->GetMethodID(
                                printWriterClass,
                                "flush",
                                "()V"
                        );

                if (flushMethod != nullptr) {
                    env->CallVoidMethod(printer, flushMethod);
                }

                if (env->ExceptionCheck()) {
                    env->ExceptionClear();
                }

                jmethodID writerToString =
                        env->GetMethodID(
                                stringWriterClass,
                                "toString",
                                "()Ljava/lang/String;"
                        );

                if (writerToString != nullptr) {

                    jstring result = (jstring)
                            env->CallObjectMethod(
                                    writer,
                                    writerToString
                            );

                    if (!env->ExceptionCheck() && result != nullptr) {

                        const char* chars =
                                env->GetStringUTFChars(result, nullptr);

                        if (chars != nullptr) {

                            size_t length = strlen(chars);

                            LOGE("========== FULL JAVA STACK TRACE ==========");

                            for (size_t offset = 0;
                                 offset < length;
                                 offset += 3000) {

                                size_t remaining = length - offset;

                                int chunk = static_cast<int>(
                                        remaining > 3000
                                                ? 3000
                                                : remaining
                                );

                                LOGE(
                                        "JAVA TRACE [%zu]: %.*s",
                                        offset,
                                        chunk,
                                        chars + offset
                                );
                            }

                            env->ReleaseStringUTFChars(result, chars);
                        }

                        env->DeleteLocalRef(result);

                    } else if (env->ExceptionCheck()) {
                        env->ExceptionClear();
                    }
                }

                env->DeleteLocalRef(printer);
                env->DeleteLocalRef(writer);
            }
        }

        env->DeleteLocalRef(stringWriterClass);
        env->DeleteLocalRef(printWriterClass);
    }

    LOGE("========== END JAVA EXCEPTION ==========");

    env->DeleteLocalRef(throwableClass);
    env->DeleteLocalRef(exception);
}

// --------------------------------------------------
// JVM Thread Guard
// --------------------------------------------------

class VmThreadGuard {

public:

    JavaVM* vm;
    bool detach;
    bool destroy;

    VmThreadGuard(JavaVM* javaVM, bool shouldDetach, bool shouldDestroy)
            : vm(javaVM), detach(shouldDetach), destroy(shouldDestroy) {
    }

    ~VmThreadGuard() {

        // DestroyJavaVM must be invoked while this thread is still attached
        // to the VM. Detaching first makes the subsequent invocation invalid.
        // HotSpot performs the final current-thread detach as part of VM
        // destruction, so only explicitly detach when the VM is being reused.
        if (vm != nullptr && destroy) {
            jint result = vm->DestroyJavaVM();
            LOGI("DestroyJavaVM result: %d", result);
            if (result == JNI_OK && gJavaVM == vm) {
                gJavaVM = nullptr;
            }
            if (result == JNI_OK && gLibJavaHandle != nullptr) {
                dlclose(gLibJavaHandle);
                gLibJavaHandle = nullptr;
                gOriginalNativeLoad8 = nullptr;
                gOriginalNativeLoad17 = nullptr;
                gOriginalNativeLoad21 = nullptr;
            }
            if (result == JNI_OK && gJvmLibrary != nullptr) {
                dlclose(gJvmLibrary);
                gJvmLibrary = nullptr;
                gJvmLibraryPath.clear();
            }
        } else if (vm != nullptr && detach) {
            jint result = vm->DetachCurrentThread();
            LOGI("DetachCurrentThread result: %d", result);
            detach = false;
        }
    }
};

// --------------------------------------------------
// Build a fallback class loader from the explicit game classpath.
// Some embedded JVM builds do not expose -Djava.class.path through
// the default application class loader consistently.
// --------------------------------------------------
static jobject createClasspathClassLoader(
        JNIEnv* env,
        const std::string& classPath,
        jobject parentLoader) {

    if (env == nullptr || classPath.empty()) {
        return nullptr;
    }

    jclass fileClass = env->FindClass("java/io/File");
    jclass uriClass = env->FindClass("java/net/URI");
    jclass urlClass = env->FindClass("java/net/URL");
    jclass urlLoaderClass = env->FindClass("java/net/URLClassLoader");

    if (env->ExceptionCheck() || !fileClass || !uriClass
            || !urlClass || !urlLoaderClass) {
        logJavaException(env, "Preparing fallback class loader classes failed");
        return nullptr;
    }

    jmethodID fileConstructor = env->GetMethodID(
            fileClass, "<init>", "(Ljava/lang/String;)V");
    jmethodID toUri = env->GetMethodID(
            fileClass, "toURI", "()Ljava/net/URI;");
    jmethodID toUrl = env->GetMethodID(
            uriClass, "toURL", "()Ljava/net/URL;");
    jmethodID newInstance = env->GetStaticMethodID(
            urlLoaderClass,
            "newInstance",
            "([Ljava/net/URL;Ljava/lang/ClassLoader;)Ljava/net/URLClassLoader;");

    if (env->ExceptionCheck() || !fileConstructor || !toUri
            || !toUrl || !newInstance) {
        logJavaException(env, "Fallback URLClassLoader methods unavailable");
        env->DeleteLocalRef(fileClass);
        env->DeleteLocalRef(uriClass);
        env->DeleteLocalRef(urlClass);
        env->DeleteLocalRef(urlLoaderClass);
        return nullptr;
    }

    std::vector<std::string> paths;
    size_t start = 0;
    while (start <= classPath.size()) {
        size_t end = classPath.find(':', start);
        std::string item = classPath.substr(
                start, end == std::string::npos ? std::string::npos : end - start);
        if (!item.empty()) {
            paths.push_back(item);
        }
        if (end == std::string::npos) break;
        start = end + 1;
    }
    jobjectArray urls = env->NewObjectArray(
            static_cast<jsize>(paths.size()), urlClass, nullptr);

    if (!urls) {
        logJavaException(env, "Creating fallback classpath URL array failed");
        env->DeleteLocalRef(fileClass);
        env->DeleteLocalRef(uriClass);
        env->DeleteLocalRef(urlClass);
        env->DeleteLocalRef(urlLoaderClass);
        return nullptr;
    }

    for (size_t i = 0; i < paths.size(); ++i) {
        jstring pathString = env->NewStringUTF(paths[i].c_str());
        jobject file = pathString
                ? env->NewObject(fileClass, fileConstructor, pathString)
                : nullptr;
        jobject uri = file ? env->CallObjectMethod(file, toUri) : nullptr;
        jobject url = uri ? env->CallObjectMethod(uri, toUrl) : nullptr;

        if (env->ExceptionCheck() || !url) {
            logJavaException(env, "Converting classpath entry to URL failed");
            if (url) env->DeleteLocalRef(url);
            if (uri) env->DeleteLocalRef(uri);
            if (file) env->DeleteLocalRef(file);
            if (pathString) env->DeleteLocalRef(pathString);
            env->DeleteLocalRef(urls);
            env->DeleteLocalRef(fileClass);
            env->DeleteLocalRef(uriClass);
            env->DeleteLocalRef(urlClass);
            env->DeleteLocalRef(urlLoaderClass);
            return nullptr;
        }

        env->SetObjectArrayElement(urls, static_cast<jsize>(i), url);
        env->DeleteLocalRef(url);
        env->DeleteLocalRef(uri);
        env->DeleteLocalRef(file);
        env->DeleteLocalRef(pathString);

        if (env->ExceptionCheck()) {
            logJavaException(env, "Adding classpath URL failed");
            env->DeleteLocalRef(urls);
            env->DeleteLocalRef(fileClass);
            env->DeleteLocalRef(uriClass);
            env->DeleteLocalRef(urlClass);
            env->DeleteLocalRef(urlLoaderClass);
            return nullptr;
        }
    }

    jobject loader = env->CallStaticObjectMethod(
            urlLoaderClass, newInstance, urls, parentLoader);

    if (env->ExceptionCheck()) {
        logJavaException(env, "Creating fallback URLClassLoader failed");
        loader = nullptr;
    }

    env->DeleteLocalRef(urls);
    env->DeleteLocalRef(fileClass);
    env->DeleteLocalRef(uriClass);
    env->DeleteLocalRef(urlClass);
    env->DeleteLocalRef(urlLoaderClass);
    return loader;
}

// --------------------------------------------------
// Native Minecraft Launcher
// --------------------------------------------------

extern "C"
JNIEXPORT jint JNICALL
Java_com_eka_sjlauncher_NativeLaunchBridge_nativeLaunch(
        JNIEnv* env,
        jclass clazz,
        jstring jvmPath,
        jobjectArray jvmArgs,
        jstring mainClass,
        jobjectArray gameArgs,
        jstring renderer,
        jboolean useLwjgl3RendererBridge
) {

    // A second Activity/launch request must not race the global JVM handles,
    // JNI state, or process-wide renderer environment while a game is running.
    std::unique_lock<std::mutex> launchLock(gNativeLaunchMutex, std::try_to_lock);
    if (!launchLock.owns_lock()) {
        LOGW("A Minecraft launch is already active; rejecting concurrent request");
        return -12;
    }

    (void) clazz;

    if (!jvmPath || !jvmArgs || !mainClass || !gameArgs) {

        LOGE("Invalid launch parameters");

        return -1;
    }

    const char* nativeJvmPath =
            env->GetStringUTFChars(jvmPath, nullptr);

    if (!nativeJvmPath) {
        return -2;
    }

    const char* nativeMainClass =
            env->GetStringUTFChars(mainClass, nullptr);

    if (!nativeMainClass) {

        env->ReleaseStringUTFChars(
                jvmPath,
                nativeJvmPath
        );

        return -2;
    }

    const char* nativeRenderer = nullptr;

    if (renderer != nullptr) {
        nativeRenderer = env->GetStringUTFChars(renderer, nullptr);
        if (!nativeRenderer) {
            env->ReleaseStringUTFChars(mainClass, nativeMainClass);
            env->ReleaseStringUTFChars(jvmPath, nativeJvmPath);
            LOGE("Could not read selected renderer identifier");
            return -2;
        }
    } else {
        LOGI("No renderer supplied; continuing with JVM-only launch");
    }

    auto cleanup = [&]() {

        if (nativeRenderer) {

            env->ReleaseStringUTFChars(
                    renderer,
                    nativeRenderer
            );
        }

        env->ReleaseStringUTFChars(
                mainClass,
                nativeMainClass
        );

        env->ReleaseStringUTFChars(
                jvmPath,
                nativeJvmPath
        );
    };

    // A process can host only one active embedded JVM. Never silently reuse
    // a libjvm handle from a different Java runtime after a failed/unfinished
    // shutdown; its symbols and runtime dependencies would not match JAVA_HOME.
    if (gJvmLibrary != nullptr
            && gJvmLibraryPath != nativeJvmPath) {
        LOGE("Runtime switch rejected: loaded JVM is %s, requested JVM is %s",
                gJvmLibraryPath.c_str(), nativeJvmPath);
        cleanup();
        return -13;
    }

    LOGI("Starting Minecraft launch");

    LOGI("JVM: %s", nativeJvmPath);

    LOGI("Main class: %s", nativeMainClass);

    if (nativeRenderer) {
        LOGI("Renderer: %s", nativeRenderer);
        // Activate the selected native backend before the JVM and game
        // classes load, so LWJGL can resolve the GL4ES library.
        const int rendererStatus =
                sj::renderer::activateBackend(nativeRenderer);
        if (rendererStatus != 0) {
            LOGE("Renderer activation failed: %d", rendererStatus);
            cleanup();
            return rendererStatus;
        }
    }

    // --------------------------------------------------
    // Load JVM library
    // --------------------------------------------------

    void* library = nullptr;

    if (gJvmLibrary != nullptr) {

        library = gJvmLibrary;

        LOGI("Using previously loaded JVM library");

    } else {

        dlerror();

        library = dlopen(
                nativeJvmPath,
                RTLD_NOW | RTLD_GLOBAL
        );

        if (!library) {

            const char* error = dlerror();

            LOGE(
                    "JVM dlopen failed: %s",
                    error ? error : "unknown"
            );

            cleanup();

            return -3;
        }

        gJvmLibrary = library;
        gJvmLibraryPath = nativeJvmPath;
    }

    // --------------------------------------------------
    // Find JNI_CreateJavaVM
    // --------------------------------------------------

    dlerror();

    CreateJavaVMFunc createVM =
            reinterpret_cast<CreateJavaVMFunc>(
                    dlsym(
                            library,
                            "JNI_CreateJavaVM"
                    )
            );

    if (!createVM) {

        const char* error = dlerror();

        LOGE(
                "JNI_CreateJavaVM not found: %s",
                error ? error : "unknown"
        );

        cleanup();

        return -4;
    }

    // --------------------------------------------------
    // Read JVM arguments
    // --------------------------------------------------

    std::vector<std::string> argumentStrings;

    std::vector<JavaVMOption> options;

    jsize argumentCount =
            env->GetArrayLength(jvmArgs);

    for (jsize i = 0; i < argumentCount; i++) {

        jstring argument = (jstring)
                env->GetObjectArrayElement(
                        jvmArgs,
                        i
                );

        if (!argument) {

            LOGE(
                    "Null JVM argument at index %d",
                    i
            );

            cleanup();

            return -5;
        }

        const char* value =
                env->GetStringUTFChars(
                        argument,
                        nullptr
                );

        if (!value) {

            env->DeleteLocalRef(argument);

            cleanup();

            return -5;
        }

        argumentStrings.emplace_back(value);

        env->ReleaseStringUTFChars(
                argument,
                value
        );

        env->DeleteLocalRef(argument);
    }

    for (std::string& argument : argumentStrings) {

        JavaVMOption option{};

        option.optionString =
                const_cast<char*>(
                        argument.c_str()
                );

        option.extraInfo = nullptr;

        options.push_back(option);
    }

    JavaVMInitArgs vmArgs{};

    vmArgs.version = JNI_VERSION_1_6;

    vmArgs.nOptions =
            static_cast<jint>(options.size());

    vmArgs.options =
            options.empty() ? nullptr : options.data();

    // Mojo passes JNI_TRUE so optional JVM flags unsupported by a
    // particular bundled Java version do not abort VM creation.
    vmArgs.ignoreUnrecognized = JNI_TRUE;

    // --------------------------------------------------
    // Create or Reuse JVM
    // --------------------------------------------------

    JavaVM* vm = nullptr;

    JNIEnv* gameEnv = nullptr;

    bool detachGameThread = false;
    bool createdGameVm = false;

    jint vmResult = JNI_OK;

    // Match Mojo's pre-VM dependency preparation. The runtime's LD path
    // has already been configured by SJRuntimeBootstrap.
    std::vector<void*> runtimeHints;

    // Keep preloaded runtime libraries alive for the entire Java launch.
    // Releasing these handles immediately after JNI_CreateJavaVM can unload
    // libnio/libinstrument/AWT while the JVM or its Java agent still uses them.
    struct SjRuntimeHintGuard {
        std::vector<void*>& handles;
        ~SjRuntimeHintGuard() {
            sjHinterFree(handles);
        }
    } runtimeHintGuard{runtimeHints};

    bool hasJavaAgent = false;
    for (const std::string& option : argumentStrings) {
        if (option.compare(0, 11, "-javaagent:") == 0) {
            hasJavaAgent = true;
            break;
        }
    }
    // AWT is only needed by the Java-agent installer runtime. Loading
    // it for ordinary Minecraft startup adds an unnecessary desktop stack
    // to the Android JVM before any game classes are initialized.
    if (hasJavaAgent) {
        LOGI("Java agent requested; preloading optional AWT headless runtime");
        sjHinterProcess("libawt_headless.so", runtimeHints);
    } else {
        LOGI("No Java agent requested; skipping optional AWT headless preload");
    }

    // The supported embedded runtimes require libjava, libnet and libnio.
    // Preload them explicitly before JNI_CreateJavaVM so their DT_NEEDED
    // dependencies are resolved in a deterministic order and libjava is
    // already available when the post-VM ClassLoader hook is installed.
    static const char* requiredRuntimeLibraries[] = {
            "libjava.so",
            "libnet.so",
            "libnio.so"
    };
    for (const char* runtimeLibrary : requiredRuntimeLibraries) {
        if (!sjHinterProcess(runtimeLibrary, runtimeHints)) {
            LOGE("Required Java runtime dependency preload failed: %s",
                    runtimeLibrary);
            cleanup();
            return -5;
        }
    }

    if (hasJavaAgent
            && !sjHinterProcess("libinstrument.so", runtimeHints)) {
        LOGE("Java agent requested but libinstrument.so preload failed");
        cleanup();
        return -5;
    }

    if (gJavaVM != nullptr) {

        LOGI("Existing SJ JVM found");

        vm = gJavaVM;

        vmResult = vm->GetEnv(
                reinterpret_cast<void**>(&gameEnv),
                JNI_VERSION_1_6
        );

        if (vmResult == JNI_EDETACHED) {

            LOGI("Attaching current thread to existing JVM");

            vmResult = vm->AttachCurrentThread(
                    &gameEnv,
                    nullptr
            );

            if (vmResult == JNI_OK) {
                detachGameThread = true;
            }
        }

    } else {

        LOGI("Attempting to create JVM");

        LOGI("Calling JNI_CreateJavaVM with %d options", vmArgs.nOptions);

        // HotSpot's native file-descriptor bookkeeping predates Android's
        // fdsan ownership tags. On Android 10+ some supported HotSpot builds
        // close descriptors that bionic still marks as owned by a FILE*,
        // causing fdsan to abort the entire launcher inside libjvm.so.
        // Keep fdsan enabled in warning mode only for the thread entering
        // JNI_CreateJavaVM; restore the application's strict policy as soon
        // as VM creation returns. This avoids a process-wide fdsan downgrade.
        // fdsan APIs are introduced in Android 10 (API 29), while this
        // launcher supports API 26+. Resolve the setter dynamically so older
        // Android releases can still build and simply skip this compatibility
        // adjustment. The setter returns the previous level, so no getter is
        // needed (the getter is not exposed by older NDK API-level guards).
        using SjFdsanSetErrorLevel =
                enum android_fdsan_error_level (*)(
                        enum android_fdsan_error_level);
        auto setFdsanErrorLevel =
                reinterpret_cast<SjFdsanSetErrorLevel>(
                        dlsym(RTLD_DEFAULT, "android_fdsan_set_error_level"));
        bool restoreFdsanLevel = false;
        enum android_fdsan_error_level previousFdsanLevel =
                ANDROID_FDSAN_ERROR_LEVEL_FATAL;
        if (setFdsanErrorLevel != nullptr) {
            previousFdsanLevel = setFdsanErrorLevel(
                    ANDROID_FDSAN_ERROR_LEVEL_WARN_ALWAYS);
            restoreFdsanLevel = true;
        }
        vmResult = createVM(
                &vm,
                reinterpret_cast<void**>(&gameEnv),
                &vmArgs
        );
        if (restoreFdsanLevel) {
            setFdsanErrorLevel(previousFdsanLevel);
        }

        LOGI("JNI_CreateJavaVM returned result=%d vm=%p env=%p",
                vmResult, static_cast<void*>(vm),
                static_cast<void*>(gameEnv));

        if (vmResult == JNI_OK && vm && gameEnv) {

            LOGI("New JVM created");

            gJavaVM = vm;

            detachGameThread = true;
            createdGameVm = true;

        } else if (vmResult == JNI_EEXIST) {

            LOGI("JVM already exists. Retrieving existing JVM");

            dlerror();

            GetCreatedJavaVMsFunc getCreatedVMs =
                    reinterpret_cast<GetCreatedJavaVMsFunc>(
                            dlsym(
                                    library,
                                    "JNI_GetCreatedJavaVMs"
                            )
                    );
            if (!getCreatedVMs) {

                const char* error = dlerror();

                LOGE(
                        "JNI_GetCreatedJavaVMs not found: %s",
                        error ? error : "unknown"
                );

            } else {

                JavaVM* existingVM = nullptr;

                jsize existingCount = 0;

                jint listResult = getCreatedVMs(
                        &existingVM,
                        1,
                        &existingCount
                );

                if (listResult == JNI_OK
                        && existingCount > 0
                        && existingVM != nullptr) {

                    vm = existingVM;

                    gJavaVM = existingVM;

                    vmResult = vm->GetEnv(
                            reinterpret_cast<void**>(&gameEnv),
                            JNI_VERSION_1_6
                    );

                    if (vmResult == JNI_EDETACHED) {

                        LOGI("Attaching to retrieved JVM");

                        vmResult = vm->AttachCurrentThread(
                                &gameEnv,
                                nullptr
                        );

                        if (vmResult == JNI_OK) {
                            detachGameThread = true;
                        }
                    }

                } else {

                    LOGE(
                            "JNI_GetCreatedJavaVMs failed: result=%d count=%d",
                            listResult,
                            existingCount
                    );
                }
            }
        }
    }

    if (vmResult != JNI_OK || !vm || !gameEnv) {

        LOGE(
                "JVM creation/reuse failed: %d",
                vmResult
        );

        cleanup();

        return -6;
    }

    VmThreadGuard vmGuard(
            vm,
            detachGameThread,
            createdGameVm
    );

    LOGI("JVM ready successfully");

    // Mojo installs this after VM creation so subsequent System.load()
    // calls (including LWJGL and JNA) get dependency preloading.
    sjInstallClassLoaderHooks(gameEnv);

    LOGI(
            "Thread state: %s",
            detachGameThread
                    ? "Attached by SJ Launcher"
                    : "Already attached"
    );

    // --------------------------------------------------
    // Log Java classpath
    // --------------------------------------------------

    jclass systemClass =
            gameEnv->FindClass("java/lang/System");

    if (systemClass) {

        jmethodID getProperty =
                gameEnv->GetStaticMethodID(
                        systemClass,
                        "getProperty",
                        "(Ljava/lang/String;)Ljava/lang/String;"
                );

        if (getProperty) {

            jstring propertyName =
                    gameEnv->NewStringUTF("java.class.path");

            if (propertyName) {

                jstring propertyValue = (jstring)
                        gameEnv->CallStaticObjectMethod(
                                systemClass,
                                getProperty,
                                propertyName
                        );

                if (gameEnv->ExceptionCheck()) {

                    logJavaException(
                            gameEnv,
                            "Reading Java classpath failed"
                    );

                } else if (propertyValue) {

                    const char* cp =
                            gameEnv->GetStringUTFChars(
                                    propertyValue,
                                    nullptr
                            );

                    if (cp) {

                        LOGI(
                                "Java classpath: %s",
                                cp
                        );

                        gameEnv->ReleaseStringUTFChars(
                                propertyValue,
                                cp
                        );
                    }

                    gameEnv->DeleteLocalRef(propertyValue);
                }

                gameEnv->DeleteLocalRef(propertyName);
            }

        } else {

            logJavaException(
                    gameEnv,
                    "System.getProperty method not found"
            );
        }

        gameEnv->DeleteLocalRef(systemClass);

    } else {

        logJavaException(
                gameEnv,
                "System class not found"
        );
    }

    // --------------------------------------------------
    // Normalize Minecraft main class
    // --------------------------------------------------

    std::string javaMainClass(nativeMainClass);

    for (char& c : javaMainClass) {

        if (c == '/') {
            c = '.';
        }
    }

    LOGI(
            "Loading main class: %s",
            javaMainClass.c_str()
    );

    // --------------------------------------------------
    // Find ClassLoader
    // --------------------------------------------------

    jclass classLoaderClass =
            gameEnv->FindClass("java/lang/ClassLoader");

    if (!classLoaderClass) {

        logJavaException(
                gameEnv,
                "ClassLoader class not found"
        );

        cleanup();

        return -71;
    }

    // --------------------------------------------------
    // Get system class loader
    // --------------------------------------------------

    jmethodID getSystemClassLoader =
            gameEnv->GetStaticMethodID(
                    classLoaderClass,
                    "getSystemClassLoader",
                    "()Ljava/lang/ClassLoader;"
            );

    if (!getSystemClassLoader) {

        logJavaException(
                gameEnv,
                "getSystemClassLoader method not found"
        );

        gameEnv->DeleteLocalRef(classLoaderClass);

        cleanup();

        return -72;
    }

    jobject systemLoader =
            gameEnv->CallStaticObjectMethod(
                    classLoaderClass,
                    getSystemClassLoader
            );

    if (gameEnv->ExceptionCheck() || !systemLoader) {

        logJavaException(
                gameEnv,
                "System class loader unavailable"
        );

        gameEnv->DeleteLocalRef(classLoaderClass);

        cleanup();

        return -73;
    }

    LOGI("System class loader obtained");

    // --------------------------------------------------
    // Set context class loader
    // --------------------------------------------------

    jclass threadClass =
            gameEnv->FindClass("java/lang/Thread");

    if (threadClass) {

        jmethodID currentThreadMethod =
                gameEnv->GetStaticMethodID(
                        threadClass,
                        "currentThread",
                        "()Ljava/lang/Thread;"
                );

        jmethodID setContextLoader =
                gameEnv->GetMethodID(
                        threadClass,
                        "setContextClassLoader",
                        "(Ljava/lang/ClassLoader;)V"
                );

        if (currentThreadMethod && setContextLoader) {

            jobject currentThread =
                    gameEnv->CallStaticObjectMethod(
                            threadClass,
                            currentThreadMethod
                    );

            if (gameEnv->ExceptionCheck()) {

                logJavaException(
                        gameEnv,
                        "Thread.currentThread failed"
                );

            } else if (currentThread) {

                gameEnv->CallVoidMethod(
                        currentThread,
                        setContextLoader,
                        systemLoader
                );

                if (gameEnv->ExceptionCheck()) {

                    logJavaException(
                            gameEnv,
                            "Setting context class loader failed"
                    );
                }

                gameEnv->DeleteLocalRef(currentThread);
            }

        } else {

            logJavaException(
                    gameEnv,
                    "Thread class methods unavailable"
            );
        }

        gameEnv->DeleteLocalRef(threadClass);

    } else {

        logJavaException(
                gameEnv,
                "Thread class not found"
        );
    }

    // --------------------------------------------------
    // Get ClassLoader.loadClass()
    // --------------------------------------------------

    jmethodID loadClassMethod =
            gameEnv->GetMethodID(
                    classLoaderClass,
                    "loadClass",
                    "(Ljava/lang/String;)Ljava/lang/Class;"
            );

    if (!loadClassMethod) {

        logJavaException(
                gameEnv,
                "ClassLoader.loadClass method not found"
        );

        gameEnv->DeleteLocalRef(systemLoader);

        gameEnv->DeleteLocalRef(classLoaderClass);

        cleanup();

        return -74;
    }

    // --------------------------------------------------
    // Create main class name
    // --------------------------------------------------

    jstring javaMainClassName =
            gameEnv->NewStringUTF(
                    javaMainClass.c_str()
            );

    if (!javaMainClassName) {

        logJavaException(
                gameEnv,
                "Could not create main class name"
        );

        gameEnv->DeleteLocalRef(systemLoader);

        gameEnv->DeleteLocalRef(classLoaderClass);

        cleanup();

        return -75;
    }

    // --------------------------------------------------
    // Load Minecraft main class
    // --------------------------------------------------

    LOGI(
            "Attempting to load: %s",
            javaMainClass.c_str()
    );

    jclass mainClassObject = (jclass)
            gameEnv->CallObjectMethod(
                    systemLoader,
                    loadClassMethod,
                    javaMainClassName
            );

    if (gameEnv->ExceptionCheck() || !mainClassObject) {
        LOGE("Default class loader could not load: %s",
                javaMainClass.c_str());
        if (gameEnv->ExceptionCheck()) {
            logJavaException(gameEnv, "Default class loader lookup failed");
        }

        std::string gameClassPath;
        const std::string prefix = "-Djava.class.path=";
        for (const std::string& option : argumentStrings) {
            if (option.compare(0, prefix.size(), prefix) == 0) {
                gameClassPath = option.substr(prefix.size());
                break;
            }
        }

        if (!gameClassPath.empty()) {
            LOGI("Trying explicit URLClassLoader fallback (%zu classpath bytes)",
                    gameClassPath.size());
            jobject fallbackLoader = createClasspathClassLoader(
                    gameEnv, gameClassPath, systemLoader);

            if (fallbackLoader) {
                jclass fallbackClass = (jclass)
                        gameEnv->CallObjectMethod(
                                fallbackLoader,
                                loadClassMethod,
                                javaMainClassName);

                if (gameEnv->ExceptionCheck()) {
                    logJavaException(gameEnv,
                            "Fallback URLClassLoader lookup failed");
                } else if (fallbackClass) {
                    mainClassObject = fallbackClass;
                    LOGI("Main class loaded through fallback URLClassLoader");
                    jclass fallbackThreadClass =
                            gameEnv->FindClass("java/lang/Thread");
                    if (fallbackThreadClass) {
                        jmethodID currentThreadMethod = gameEnv->GetStaticMethodID(
                                fallbackThreadClass, "currentThread",
                                "()Ljava/lang/Thread;");
                        jmethodID setContextLoader = gameEnv->GetMethodID(
                                fallbackThreadClass, "setContextClassLoader",
                                "(Ljava/lang/ClassLoader;)V");
                        if (currentThreadMethod && setContextLoader) {
                            jobject currentThread = gameEnv->CallStaticObjectMethod(
                                    fallbackThreadClass, currentThreadMethod);
                            if (!gameEnv->ExceptionCheck() && currentThread) {
                                gameEnv->CallVoidMethod(
                                        currentThread, setContextLoader, fallbackLoader);
                                if (gameEnv->ExceptionCheck()) {
                                    logJavaException(gameEnv,
                                            "Setting fallback context class loader failed");
                                }
                                gameEnv->DeleteLocalRef(currentThread);
                            } else if (gameEnv->ExceptionCheck()) {
                                logJavaException(gameEnv,
                                        "Getting current thread for fallback loader failed");
                            }
                        } else if (gameEnv->ExceptionCheck()) {
                            logJavaException(gameEnv,
                                    "Fallback Thread methods unavailable");
                        }
                        gameEnv->DeleteLocalRef(fallbackThreadClass);
                    } else if (gameEnv->ExceptionCheck()) {
                        logJavaException(gameEnv,
                                "Fallback Thread class unavailable");
                    }
                }
                gameEnv->DeleteLocalRef(fallbackLoader);
            }
        }
    }

    gameEnv->DeleteLocalRef(javaMainClassName);
    gameEnv->DeleteLocalRef(systemLoader);
    gameEnv->DeleteLocalRef(classLoaderClass);

    if (gameEnv->ExceptionCheck() || !mainClassObject) {
        LOGE("Minecraft main class loading failed after fallback: %s",
                javaMainClass.c_str());
        if (gameEnv->ExceptionCheck()) {
            logJavaException(gameEnv, "Minecraft main class exception");
        }
        cleanup();
        return -76;
    }

    LOGI(
            "Minecraft main class loaded: %s",
            javaMainClass.c_str()
    );

    // --------------------------------------------------
    // Find main(String[]) method
    // --------------------------------------------------

    jmethodID mainMethod =
            gameEnv->GetStaticMethodID(
                    mainClassObject,
                    "main",
                    "([Ljava/lang/String;)V"
            );

    if (!mainMethod) {

        logJavaException(
                gameEnv,
                "Minecraft main method not found"
        );

        gameEnv->DeleteLocalRef(mainClassObject);

        cleanup();

        return -8;
    }

    // --------------------------------------------------
    // Create game argument array
    // --------------------------------------------------

    jclass stringClass =
            gameEnv->FindClass("java/lang/String");

    if (!stringClass) {

        logJavaException(
                gameEnv,
                "String class not found"
        );

        gameEnv->DeleteLocalRef(mainClassObject);

        cleanup();

        return -9;
    }

    jsize gameArgumentCount =
            env->GetArrayLength(gameArgs);

    jobjectArray arguments =
            gameEnv->NewObjectArray(
                    gameArgumentCount,
                    stringClass,
                    nullptr
            );

    if (!arguments) {

        logJavaException(
                gameEnv,
                "Could not create game arguments"
        );

        gameEnv->DeleteLocalRef(stringClass);

        gameEnv->DeleteLocalRef(mainClassObject);

        cleanup();

        return -9;
    }

    // --------------------------------------------------
    // Copy game arguments
    // --------------------------------------------------

    for (jsize i = 0; i < gameArgumentCount; i++) {

        jstring argument = (jstring)
                env->GetObjectArrayElement(
                        gameArgs,
                        i
                );

        if (!argument) {

            LOGE(
                    "Null game argument at index %d",
                    i
            );

            gameEnv->DeleteLocalRef(arguments);

            gameEnv->DeleteLocalRef(stringClass);

            gameEnv->DeleteLocalRef(mainClassObject);

            cleanup();

            return -10;
        }

        const char* value =
                env->GetStringUTFChars(
                        argument,
                        nullptr
                );

        if (!value) {

            env->DeleteLocalRef(argument);

            gameEnv->DeleteLocalRef(arguments);

            gameEnv->DeleteLocalRef(stringClass);

            gameEnv->DeleteLocalRef(mainClassObject);

            cleanup();

            return -10;
        }

        jstring gameArgument =
                gameEnv->NewStringUTF(value);

        env->ReleaseStringUTFChars(
                argument,
                value
        );

        env->DeleteLocalRef(argument);

        if (!gameArgument) {

            logJavaException(
                    gameEnv,
                    "Could not create game argument"
            );

            gameEnv->DeleteLocalRef(arguments);

            gameEnv->DeleteLocalRef(stringClass);

            gameEnv->DeleteLocalRef(mainClassObject);

            cleanup();

            return -10;
        }

        gameEnv->SetObjectArrayElement(
                arguments,
                i,
                gameArgument
        );

        gameEnv->DeleteLocalRef(gameArgument);

        if (gameEnv->ExceptionCheck()) {

            logJavaException(
                    gameEnv,
                    "Failed to populate game arguments"
            );

            gameEnv->DeleteLocalRef(arguments);

            gameEnv->DeleteLocalRef(stringClass);

            gameEnv->DeleteLocalRef(mainClassObject);

            cleanup();

            return -10;
        }
    }

    // --------------------------------------------------
    // Launch Minecraft
    // --------------------------------------------------

    LOGI("Calling Minecraft main()");

    gameEnv->CallStaticVoidMethod(
            mainClassObject,
            mainMethod,
            arguments
    );

    if (gameEnv->ExceptionCheck()) {

        logJavaException(
                gameEnv,
                "Minecraft main() exception"
        );

        gameEnv->DeleteLocalRef(arguments);

        gameEnv->DeleteLocalRef(stringClass);

        gameEnv->DeleteLocalRef(mainClassObject);

        cleanup();

        return -11;
    }

    LOGI("Minecraft main() returned");

    // --------------------------------------------------
    // Cleanup local references
    // --------------------------------------------------

    gameEnv->DeleteLocalRef(arguments);

    gameEnv->DeleteLocalRef(stringClass);

    gameEnv->DeleteLocalRef(mainClassObject);

    cleanup();

    return 0;
}
