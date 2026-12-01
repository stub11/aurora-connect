# Priority 1 — automation evidence report

This branch is limited to the permanent public **dev** APK signing channel and the in-app updater. PR #22 (router WireGuard planner) is out of scope and is not modified.

## Current implementation

- Public permanent dev keystore is committed as base64 test material; its password is intentionally public and is not a production trust boundary.
- Main workflow selects **release** only when all five release values are present:
  `ANDROID_KEYSTORE_B64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`, and `ANDROID_RELEASE_CERT_SHA256`.
- No values means **dev**; any partial set fails closed.
- Dev and release certificates are pinned separately and verified with `apksigner verify --print-certs`.
- Build metadata uses a monotonically increasing workflow run number for `versionCode` and the short commit SHA in `versionName`.
- Main publication uses the built-in `GITHUB_TOKEN` with `contents:write`, publishes channel-scoped prereleases, and writes APK SHA-256, size, UTC date, channel, and Russian notes to `update.json`.
- The repository contains the exact user-facing warning: **«Не импортируй реальный конфиг в dev-сборку»**.
- Release-key handoff remains owner-controlled; automation must not generate a production key.

## Evidence gate

A Priority 1 PASS still requires fresh logs for the exact head of this branch and, for release, owner-supplied secrets plus a real installed-APK verification. Until then, do not claim a release fingerprint or a successful dev→dev installation test.

## Security boundary

Never publish IP addresses, MAC addresses, serial numbers, SSIDs, tokens, private VPN configuration, passwords, or keystore contents in Issues, pull requests, CI logs, or documentation.
