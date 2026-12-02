# Priority 1 automation run 14 — signing and embedded updater evidence

Date: 2026-12-02

Scope is limited to the permanent dev APK signing and embedded updater work in `stub11/aurora-connect`. PR #22 and all router/D2K/DoQ, Telegram, Material Icons, VPN-bound diagnostics, and later roadmap work remain out of scope.

## Current repository state

- Open PR scan found only PR #22 and legacy PR #2; neither is a Priority 1 signing/updater PR.
- Main already contains the public permanent dev signing warning, channel separation, fail-closed production-secret selection, updater integrity checks, and owner-controlled release-key gate.
- No production key, keystore secret, PAT, router access, PC access, or hardware validation was used in this run.

## Evidence gates

The following must be proven by exact-head logs or owner-controlled device evidence before claiming PASS:

1. Main workflow behavior:
   - all release secrets present → private signing;
   - none present → dev signing;
   - partial release secrets → fail closed.
2. Dev/release channel separation:
   - distinct APK certificate pins;
   - `apksigner verify`;
   - previous APK comparison within the same channel;
   - repeat-build certificate comparison.
3. Publication:
   - monotonic `versionCode`;
   - short-SHA `versionName`;
   - prerelease APK, SHA-256, size, date, and Russian notes in `update.json`;
   - `contents:write` `GITHUB_TOKEN`, no PAT.
4. Updater:
   - HTTPS trusted repository only;
   - bounded download with cancellation;
   - strict package name, newer versionCode, SHA-256, and installed/new signing certificate equality;
   - system PackageInstaller confirmation;
   - active/connecting VPN block unless explicitly allowed;
   - no secret-bearing logs.
5. Owner tasks:
   - generate production key locally in a trusted environment, or use one-time encrypted artifact workflow;
   - configure `ANDROID_KEYSTORE_B64` and all password secrets;
   - never put passwords in dispatch inputs or logs;
   - delete encrypted artifact after retrieval and record the real release fingerprint.
6. Device evidence:
   - dev→dev update without reinstall;
   - old→dev and dev→release one-time reinstall boundaries;
   - updater notification opt-out and daily scheduling;
   - release-channel install and fingerprint report.

Until these gates have exact logs or device evidence, the status remains **НЕ ПРОВЕРЕНО**.

## Run result

No implementation change was made during this run. This document records the current evidence boundary so future changes do not accidentally report unverified signing or updater behavior as PASS.
