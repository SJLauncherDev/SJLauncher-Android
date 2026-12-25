# SJHorizonRuntime

Owns Horizon-side runtime discovery, capability validation, runtime selection, and lifecycle contracts.

Responsibilities:
- Describe runtime requirements without assuming desktop Mojang runtimes are Android-compatible.
- Validate runtime metadata and supported ABI before use.
- Coordinate runtime readiness with Core and Network.
- Report structured failures to Diagnostics.

Status: module boundary/documentation scaffold; concrete runtime adapter is pending.
