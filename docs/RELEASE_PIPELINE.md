# Release Pipeline

## Channels

- dev-<номер>: prerelease, permanent dev key, in-app update, no Telegram publication.
- beta vX.Y.Z-beta.N: prerelease, release key shared with stable, read-only router scope, no Telegram publication before explicit approval in an Issue.
- stable: preserve the existing trigger, format, chat/topic, and release behavior.

## Gates

- monotonic versionCode; package match; artifact SHA-256; signature verification with apksigner verify.
- release fingerprint remains **НЕ ПРОВЕРЕНО** until owner-controlled key and install evidence exist.
- cross-channel/tamper cases fail closed.
- secret names only in trusted main/tag workflows; values never in logs or artifacts.
- first real beta Telegram publication requires explicit Issue approval after dry-run and format tests.

## Boundary

CI/PR automation does not access routers, perform OTA, write D2K/DoQ/Keenetic, or perform hardware installation. Those actions remain reversible HUMAN_TASKS only.
