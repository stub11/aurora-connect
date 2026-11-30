# Priority 1 — signing and in-app updates

This document is the acceptance contract for the permanent dev APK channel and the in-app updater.

## Channel and signing rules

- Dev and release are separate channels. A dev APK is signed only by the committed public test key and carries the dev certificate pin.
- A release APK is signed by the private key only when all five values are present: `ANDROID_KEYSTORE_B64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`, and `ANDROID_RELEASE_CERT_SHA256`.
- No values means dev. Any partial set fails closed.
- The release certificate must differ from the dev certificate. Fingerprints are never mixed across channels.
- The workflow verifies `apksigner verify --print-certs`, compares the selected channel with the previous APK of that channel, and repeats the build before publishing.
- `versionCode` is monotonic per published channel; `versionName` contains the short commit SHA.
- Public dev builds must display the dev/release channel and must warn: **Не импортируй реальный конфиг в dev-сборку**.

## Update manifest and updater

- Main publishes a prerelease APK, `update.json`, SHA-256, size, UTC date, channel, and Russian notes using the built-in `GITHUB_TOKEN` only.
- The updater accepts only HTTPS GitHub endpoints, the exact package name, a strictly newer `versionCode`, the exact `versionName`, a bounded APK size, the declared SHA-256, and the exact installed-channel certificate.
- The updater must reject tampering, malformed JSON, cross-channel assets, downgrade/replay, and certificate mismatch.
- Download progress is bounded and cancellable. Installation is handed to Android `PackageInstaller` and requires the system confirmation flow.
- Automatic update checks must be daily, notification-based, and opt-out. Connecting or active VPN state blocks installation unless the user explicitly overrides it.
- Logs must not contain secrets, tokens, private configuration, keystore material, IP addresses, MAC addresses, serials, or SSIDs.

## Owner-controlled release key

Production/release key creation is never automated. Prefer local generation in a trusted environment. If the owner has no PC, use a one-time `workflow_dispatch` that accepts only a pre-created encryption secret; never accept key passwords or keystore passwords as dispatch inputs. Store only an encrypted keystore artifact, delete the artifact after retrieval, and configure repository secrets `ANDROID_KEYSTORE_B64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`, and `ANDROID_RELEASE_CERT_SHA256` without printing them.

## Evidence required before PASS

- CI logs for the exact head.
- `apksigner` certificate output for dev and release.
- Two-build certificate comparison and previous same-channel comparison.
- Unit tests for JSON/version/hash/tampering/package/size/certificate.
- Device evidence for dev→dev update without reinstall; old→dev and dev→release require one reinstall and then repeat imports.
- Real release fingerprint report after the owner creates the release key.

No production key or production secret is created by this PR.
