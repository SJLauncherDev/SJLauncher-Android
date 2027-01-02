# SJHE Native Runtime — Module 03

## Purpose

Module 03 establishes a native C ABI boundary for exact Minecraft game-version
profile selection and runtime integration lifecycle. It is a foundation for
future adapters, not a Minecraft runtime implementation.

## Current implementation

- CMake target: sjhe_runtime
- Output: libsjhe_runtime.so
- Public header: app/src/main/jni/sjhe/runtime/include/sjhe/runtime/sjhe_runtime.h
- Implementation: app/src/main/jni/sjhe/runtime/src/sjhe_runtime.cpp
- Required dependency: sjhe_core

## Registered profiles

The initial exact-match profile registry contains:
- 26.3
- 26.4
- 26.4.1

Version strings are compared exactly. Unknown values are rejected; the module
does not silently map a requested version to a nearby profile.

Each profile currently declares adapter ABI version 1. This is an interface
placeholder, not evidence that a functional game-version adapter exists.

## Lifecycle

1. The caller selects an exact supported profile.
2. The caller initializes sjhe_core through the host/core lifecycle.
3. The caller explicitly initializes sjhe_runtime.
4. Runtime shutdown changes only the SJHE runtime integration state.

Initialization fails closed if no profile has been selected or core is not
initialized. Repeated initialization is safe. The runtime module does not
initialize or shut down core itself.

## Deliberate non-goals

This increment does not:
- attach to or launch a Minecraft process;
- load game classes or modify game behavior;
- provide Java runtime/JVM installation;
- load Horizon, Starling, Diamond or other upstream binaries;
- implement gameplay, networking, world access or rendering;
- claim compatibility beyond profile-name registration.

Existing sjruntime and launcher paths remain unchanged. Native game launch
remains disabled pending real adapter implementations, runtime validation,
ABI/package verification and device tests.

## Build verification

The four-ABI CI matrix now builds and audits libsjhe_runtime.so alongside the
existing SJHE native modules. A configured workflow is not proof of a passing
build; inspect the actual GitHub Actions result before treating this module as
validated.
