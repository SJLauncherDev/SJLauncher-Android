# SJHorizonNetwork

Owns network request coordination used by Horizon runtime and asset services.

Responsibilities:
- Coordinate manifest, metadata, and asset requests.
- Expose cancellation, bounded retry, and progress-reporting contracts.
- Keep download integrity checks in the relevant installer/asset layer.
- Report transport failures to Diagnostics.

Status: module boundary/documentation scaffold; concrete network backend is pending.
