# Priority 1 — automation run 11 evidence

This file is limited to `stub11/aurora-connect` permanent dev signing and the embedded updater. It does not modify PR #22, router code, D2K/DoQ, Telegram transport work, or any production secret.

## Checks completed in this run

- Open PR scan: no open Priority 1 signing/updater PR was found; PR #22 remains unrelated and untouched.
- Main was inspected at commit `95a2ed90d3cc9244709705c041f95cf5949b6b87`.
- README warning is present: **Не импортируй реальный конфиг в dev-сборку.**
- Main documentation records the public permanent dev-keystore boundary, separate dev/release channels, fail-closed private-secret policy, pinned-certificate requirement, monotonic versionCode / short-SHA versionName, updater integrity checks, and owner-controlled release-key gate.
- No production key was generated, imported, or committed.
- No IP, MAC, serial, SSID, token, or key material was added to repository content.

## Evidence still required before PASS

The following must be obtained from exact workflow logs and/or a real device; source inspection alone is not PASS:

1. Main workflow chooses dev when all private-signing secrets are absent, chooses release only when `ANDROID_KEYSTORE_B64` plus every required password/alias secret is present, and fails closed on partial secrets.
2. `apksigner verify` succeeds for two consecutive APKs of each channel, with same-channel certificate comparison and cross-channel fingerprint separation.
3. Main prerelease publishes APK, `update.json`, SHA-256, byte size, UTC timestamp, and Russian notes using `GITHUB_TOKEN` with `contents:write` and no PAT.
4. Updater rejects wrong package name, non-increasing versionCode, SHA-256 tampering, oversized downloads, cross-channel certificate mismatch, and installed-certificate mismatch.
5. Device evidence confirms bounded/cancelable progress, PackageInstaller system confirmation, WorkManager daily notification with opt-out, and fail-closed behavior while connecting to or actively using a VPN.
6. Owner verifies the real release fingerprint and the one-time uninstall/reinstall boundary for old → dev and dev → release.

Until these artifacts exist, release fingerprint and hardware acceptance remain **НЕ ПРОВЕРЕНО**.
