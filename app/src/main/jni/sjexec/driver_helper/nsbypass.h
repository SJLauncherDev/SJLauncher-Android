//
// Created by maks on 05.06.2023.
//

#ifndef SJLAUNCHER_NSBYPASS_H
#define SJLAUNCHER_NSBYPASS_H

/*
 * Keep this tag at file scope. Without the forward declaration, the tag in
 * each prototype parameter list has prototype scope and can become a
 * different type from the definition included by android_namespace_func.h.
 */
struct android_namespace_t;

struct android_namespace_t *linker_ns_load(const char* lib_search_path, const char* name);
void* linker_ns_dlopen(struct android_namespace_t *namespace, const char* name, int flag);
void* linker_ns_dlopen_unique(struct android_namespace_t *namespace, const char* tmpdir, const char* name, const char* patch_name, int flag);

#endif //SJLAUNCHER_NSBYPASS_H
