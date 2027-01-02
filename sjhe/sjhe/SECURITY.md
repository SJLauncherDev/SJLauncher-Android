# SJHE Security

- Keep OAuth tokens and account secrets out of manifests and logs.
- Validate filesystem paths against app-private or user-selected roots.
- Never accept arbitrary native library paths from untrusted profile data.
- Acquire an exclusive world lease before writes; recover stale leases only after crash checks.
- Treat imported manifests and runtime metadata as untrusted.
- Never log device codes, access/refresh tokens or personal account data.
