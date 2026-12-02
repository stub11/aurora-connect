# Priority 1 automation checkpoint — 2026-12-02

Scope: `stub11/aurora-connect` only. PR #22 and unrelated router/D2K/DoQ work remain untouched.

## Checked

- Open PR scan: no open signing/updater PR; only PR #68, PR #22, and legacy PR #2 were open.
- Main documentation still records the public permanent dev signing path, channel separation, fail-closed secret selection, updater integrity gates, and the warning not to import real configuration into dev builds.
- Exact post-merge workflow lookup for main commit `b31d9d35615593d03542a02c0cb1b5b8c73fa170`: no workflow runs returned at check time.
- Therefore post-merge CI, prerelease APK/`update.json`, real release fingerprint, production-secret setup, and device acceptance remain **НЕ ПРОВЕРЕНО**.

## Not performed

- No production key generation.
- No secret creation or commit.
- No router, PC, D2K/DoQ, Telegram, or hardware actions.
- No direct push to `main`.

## Required owner-controlled evidence

1. Configure release secrets only with owner approval.
2. Run exact-head CI and retain logs.
3. Publish main prerelease APK plus SHA-256/`update.json`.
4. Record separate dev/release fingerprints.
5. Verify install-over-previous-build and device acceptance.
