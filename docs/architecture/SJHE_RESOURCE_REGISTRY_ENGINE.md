# SJHE Resource Schema Validation & Runtime Integration

## Resource layout

The selected exact Minecraft version owns an isolated resource directory:

```text
<engineHome>/.local/horizon-client/
├── 26.3/
│   ├── attributes.json
│   ├── registries.json
│   └── .sj_horizon_resources_installed
├── 26.4/
│   ├── attributes.json
│   ├── registries.json
│   └── .sj_horizon_resources_installed
└── 26.4.1/
    ├── attributes.json
    ├── registries.json
    └── .sj_horizon_resources_installed
```

`HorizonInstanceStorage.getResourceDirectory(context, version)` accepts only
26.3, 26.4, and 26.4.1. Instance creation installs and records the directory
for the selected version; it no longer always writes to 26.3.

## Structural validation

`SJHEResourceSchemaValidator` checks both required JSON files:

- `attributes.json`
- `registries.json`

It verifies regular files within the resource root, non-empty content, an
8 MiB per-file limit, valid JSON syntax, and an object or array root.
The installer runs this validation against staging before publishing and
`isInstalled` repeats the structural check before reporting installed.

## Registry runtime integration

`SJHEJsonResourceRegistryService` performs read-only lookup of registry
entries and resource attributes using Gson. It bounds JSON file size, validates
namespaced identifiers, limits recursive traversal to depth 64 and 100,000
visited nodes, and caches parsed documents for the service instance.

`HorizonInstanceStorage.getSharedEngineServices(context, version)` binds the
shared service bundle to the validated resource directory for that exact
version. During instance creation, a registry and attribute read probe forces
both JSON documents to be parsed before instance metadata is published.

Instance metadata records:

- `resource_directory`
- `resource_version`
- `resource_state = installed_structurally_validated`
- `resource_registry_state = json_readable`

## Important validation boundary

This is structural JSON validation and runtime readability validation only.
The exact semantic schema of the supplied Horizon resource archive has not
been confirmed against authoritative version-specific format documentation.
The probe deliberately uses a synthetic identifier and does not claim that
any particular registry entry exists or that 26.3/26.4/26.4.1 resource formats
are semantically interchangeable.

No resource archive is modified after installation. No native runtime is
loaded. Gameplay, world, renderer, and network services remain fail-closed.
Native launch remains disabled.
