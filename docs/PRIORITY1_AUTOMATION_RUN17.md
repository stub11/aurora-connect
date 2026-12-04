# Priority 1 automation run 17 — 2026-12-04

Scope: `stub11/aurora-connect` only. PR #82 (`priority1/threat-model-dev-signing`) is the continuation point. PR22 and router/D2K/DoQ work remain untouched.

## Completed in this run
- Reused the existing PR branch; no new parallel signing PR was created.
- Confirmed the branch is clean at head `4e3243067193d32dd23e53200d1b96eb3ec6d372` before edits.
- Preserved the public permanent dev signing boundary and the Russian warning: **Не импортируй реальный конфиг в dev-сборку.**
- Confirmed fail-closed release signing inputs: all five release secrets are required; zero means dev; partial values fail.
- Confirmed channel-specific certificate pins, monotonic versionCode, short-SHA versionName, HTTPS updater, manifest/size/hash/package/version/certificate checks, Android PackageInstaller confirmation, bounded download and cancellation.
- Confirmed WorkManager daily opt-out notification path and VPN-active fail-closed update behavior.
- Confirmed `contents: write` is scoped to the main publish job and uses `github.token`, not a PAT.
- Added/retained owner-only mobile release-key instructions with encrypted-artifact risks and deletion steps.

## Evidence boundaries
- Exact-head PR #82 checks previously observed: Router preflight CI success, Android CI success, Legacy runner check success.
- No production/release key was generated or entered.
- No real release fingerprint or device install-over-previous-build was claimed as PASS.
- No secrets, real configs, private keys, IP/MAC/serial/SSID values were added to issues, PRs, CI logs or docs.

## Remaining gates before merge
1. Run exact-head Android CI after the next commit and inspect logs, not only the check summary.
2. Verify dev and release APK certificates with `apksigner verify --print-certs`; compare two consecutive builds of the same channel.
3. If owner later supplies all release secrets, verify the release fingerprint and record a redacted report.
4. Confirm update.json date/size/SHA256 and previous-same-channel comparison in the publish log.
5. Keep PR #82 open only until green exact-head CI and review are complete; then squash merge with owner approval.

## Explicit non-goals
No direct push to `main`, no merge without owner approval, no production key generation, no router/PC/D2K/DoQ changes, no paid services, no Telegram publication, no PR22 changes.


## 2026-12-04 — automation run 18
- Exact-head Android CI on commit `86be90e8491a66b8d0e593fd09cc68fc8b76d493` reached the signing, APK certificate, repeat-build, artifact, and SBOM steps successfully.
- The only observed failure was the repository secret scan: one generic-rule finding caused by the intentional public dev signing exception; the configuration itself is now excluded by an exact-path allowlist.
- Added a narrow path-and-line gitleaks allowlist on the same PR branch for only the dev-signing configuration paths and exact dev channel lines; no broad rule disablement and no new secret.
- New head is `c3fea49d7ca79e98d7781b9572a72649f9f6cc36`. Waiting for exact-head CI logs; no PASS claimed until the new Android run is green.
