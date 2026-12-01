# Priority 1 — next verification gates

This document is intentionally limited to `stub11/aurora-connect` signing and the embedded updater. It does not change PR #22, router code, D2K/DoQ, Telegram transport work, or any production secret.

## Current implementation boundary

The repository already contains the Priority 1 contract and channel-aware UI/updater work. This run does not claim release readiness merely from source inspection.

The following evidence must be observed from the exact main commit that publishes an APK:

1. CI logs show the selected channel (`dev` or `release`) and reject partial private-signing secrets.
2. `apksigner verify` succeeds and the certificate fingerprint is compared with the previous APK from the same channel.
3. Two consecutive builds of the same channel preserve the pinned certificate and use monotonic `versionCode` with short-SHA `versionName`.
4. The prerelease APK, `update.json`, SHA-256, byte size, UTC timestamp, and Russian notes are present in the published artifact set.
5. The updater rejects wrong package name, non-increasing versionCode, SHA-256 tampering, oversized downloads, cross-channel certificate mismatch, and installed-certificate mismatch.
6. Device evidence confirms system PackageInstaller approval, bounded/cancelable progress, daily WorkManager notification with opt-out, and fail-closed behavior while connecting to or actively using a VPN.

## Owner-controlled release-key gate

Do not generate a production key in automation. The owner must create it in a trusted environment, add `ANDROID_KEYSTORE_B64` and all required password secrets to GitHub Actions, and remove any temporary encrypted artifact after import. A mobile-only workflow_dispatch fallback must use a pre-existing user encryption secret; passwords and key material must never be supplied as dispatch inputs or printed to logs.

Until those owner-controlled steps and exact-head logs exist, release fingerprint and device acceptance remain **НЕ ПРОВЕРЕНО**.

## Privacy boundary

Diagnostics and CI output must mask IP addresses, MAC addresses, serials, SSIDs, tokens, and keys. No such values belong in Issues, pull requests, CI logs, or repository documentation.
