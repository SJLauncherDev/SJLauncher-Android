# SJHE Migration Plan

1. **Scaffold** — establish module boundaries; do not change existing launch behavior.
2. **Audit** — pin official Horizon revision/licence; map Android entry, JNI callbacks, lifecycle, storage, renderers and ABI support.
3. **Contracts** — implement launch request, capabilities, session state, world lease and diagnostics with tests.
4. **Java adapter** — wrap existing JVM/LWJGL path without behavioral changes.
5. **Native prototype** — validate a separate Android host, first-frame, picker, storage, input, pause/resume and shutdown on arm64-v8a.
6. **Integration** — enable only explicit compatibility allowlist entries; run builds, unit/instrumentation and device smoke tests.

Rollback: disable native Horizon through backend policy without deleting the Java backend or user worlds.
