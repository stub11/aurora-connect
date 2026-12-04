# Aurora Connect Threat Model

## Scope

This document covers the public permanent **dev** signing channel and the separate owner-controlled **release** signing channel.

## Dev signing boundary

The repository intentionally contains a public dev keystore and its password so that dev-to-dev updates can be installed without reinstalling the application. This is a convenience channel only:

- anyone who obtains the public dev keystore/password can produce APKs that verify as **dev**;
- the dev certificate must never be trusted for production distribution;
- dev builds must use disposable test configuration only;
- **Не импортируй реальный конфиг в dev-сборку.**

The dev channel is therefore not an authenticity boundary for real VPN configuration, tokens, private keys, or production endpoints.

## Release signing boundary

Release signing is owner-controlled and must use GitHub Actions secrets only when all required values are present:

- `ANDROID_KEYSTORE_B64`
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`
- `ANDROID_RELEASE_CERT_SHA256`

No secrets means a dev build. A partial set must fail closed. Production signing material must never be committed, printed, uploaded as a normal artifact, or entered into a workflow dispatch input.

## Update trust checks

The updater must accept an APK only after all of the following checks pass:

1. HTTPS retrieval from the trusted repository;
2. manifest channel, package name, versionCode, versionName, filename, byte size, and SHA-256 match;
3. versionCode is newer than the installed version;
4. the new APK signer exactly matches the installed APK signer;
5. the update is handed to Android PackageInstaller for system confirmation.

Connecting or active VPN state must block installation unless the user explicitly consents.

## Privacy and diagnostics

Diagnostics must mask IP addresses, MAC addresses, serials, SSIDs, access tokens, private keys, and other secrets. These values must not appear in issues, pull requests, CI logs, release notes, or documentation.

## Operational risks

- A leaked dev keystore can produce indistinguishable dev APKs; rotate by changing the dev channel only after a coordinated reinstall.
- A leaked release secret can compromise the release channel; revoke and replace the GitHub secrets and publish a new release certificate.
- Switching between old, dev, and release signing certificates requires a one-time uninstall/reinstall and a fresh config import.
