# SJHE Execution Services — Module 06

## Scope
`libsjhe_exec.so` is a narrow SJHE C-ABI adapter over the existing in-tree
`sjexec` target. It does not replace, fork or duplicate SJExec. Its first
contract covers validated render-spec configuration and an explicit
big-core affinity request.

## Existing SJExec surface
The audited public header is `app/src/main/jni/sjexec/include/sjexec.h`.
It exposes `sjexec_renderspec`, `sjexec_native_dir`,
`sjexec_acq_vulkan_handle`, `sjexec_acq_egl_handle` and
`sjexec_make_bigcore_affine`. Raw EGL/Vulkan handles are not re-exported
because the current interface has no matching release/ownership contract.

## Configuration
The caller supplies a struct-size-tagged render specification. The GLES flag
must be 0 or 1; version override and dimensions cannot be negative; width and
height must both be zero or both non-zero; refresh rate cannot be negative.
Values are copied into the existing SJExec global structure.

Configure before starting SJExec worker/renderer threads. Legacy code accesses
the same global without this wrapper mutex, so concurrent reconfiguration
while legacy readers are active is unsupported.

## Affinity
`sjhe_exec_apply_bigcore_affinity` explicitly forwards to the existing
`sjexec_make_bigcore_affine`. It is never called automatically. Scheduler
effects require device testing.

## Non-goals and remaining work
This adapter does not launch Minecraft, create processes, load drivers or
acquire graphics handles. Remaining work: document handle lifetime/release
APIs, improve shared configuration ownership, add native tests, and validate
all four Android ABIs and device behavior.
