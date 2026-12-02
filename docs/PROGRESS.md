# Progress
2026-11-27: PR #4 merged after runner tooling CI success (45964505646). Stage 0 documentation and read-only probe prepared in feature/bootstrap-stage-zero, issue #5. Bootstrap and physical tests НЕ ПРОВЕРЕНО. Next: Android scaffold and CI.

2026-11-27: Android skeleton implemented on feature/android-skeleton, refs #9. CI and APK pending. Milestones evidence unavailable; connector cannot create milestones or dispatch workflows. No physical tests.

2026-11-27: PR #14 merged (0eded271). Android CI lint/unit/assembleDebug/upload/gitleaks success: https://github.com/stub11/aurora-connect/actions/runs/45967088420 ; APK artifact aurora-debug-apk: https://github.com/stub11/aurora-connect/actions/runs/45967088420#artifacts . Bootstrap success: https://github.com/stub11/aurora-connect/issues/3#issuecomment-7213683171 . Stage 1 backend foundation refs #15; UI import, bound endpoint probe, retry orchestration and physical tests pending.

## 2026-11-30 — dev signing/updater hardening
- PR #42 merged into main: separate dev/release signing selection, fail-closed partial secrets, distinct certificate pins and channel tags.
- PR #43 merged into main: bounded 100 MiB updater APK guard and documented baseline.
- Main contains the public dev keystore, public dev certificate pin, APK certificate verification, repeat-build certificate comparison, monotonic run-number versionCode, short-SHA versionName, prerelease update.json, SHA-256 assets and GITHUB_TOKEN publication path.
- Still not proven by logs: physical dev→dev update without reinstall, production key setup/fingerprint, WorkManager daily notification opt-out, active-VPN update blocking, and a real release fingerprint report.
- The next gate is owner-controlled release-secret setup plus device evidence. Do not generate a production key automatically.
- PR22 remains untouched.

2026-11-30 automation verification: checked main merge commit `82f6bbdd6016c748f84fc43f766755b49cb121c1`; GitHub returned no workflow runs for that commit at this check. Therefore post-merge CI, release publication and real release fingerprint remain unverified. No production key/secrets created; PR22/router/D2K/DoQ untouched.


## 2026-12-01 — automation continuation
- Step 0 continuation: release-channel gates restated without changing application behavior.
- No real signing keys, secrets, Telegram publication, router access, OTA, or hardware actions were performed.
- Release fingerprint, install-over-previous-build, and device acceptance remain **НЕ ПРОВЕРЕНО** until owner-controlled steps are completed.


## 2026-12-01 — automation run 11
- Scanned open PRs: only unrelated PR #22 and legacy bootstrap PR #2 were open; no Priority 1 signing/updater PR was open.
- Added `docs/PRIORITY1_AUTOMATION_RUN11.md` with exact evidence gates for signing, updater integrity, publication, and device acceptance.
- No production key/secrets, router access, D2K/DoQ, Telegram transport, or hardware actions were performed.
- Release fingerprint and post-merge/device acceptance remain **НЕ ПРОВЕРЕНО** until exact workflow logs and owner-controlled device evidence exist.


## 2026-12-02 — automation run 12
- PR #61 was merged to `main` at exact merge commit `67b113c200e097938e3054d02caef82836c1d036`.
- The merged change is limited to Priority №1 updater cancellation: bounded download cancellation remains cooperative and preserves HTTPS, package/version/size/SHA-256/certificate checks plus VPN fail-closed behavior.
- Post-merge workflow lookup for the exact merge commit returned no workflow runs at this check. Therefore post-merge CI, prerelease publication, and real release fingerprint remain **НЕ ПРОВЕРЕНО**.
- No production key/secrets, router access, D2K/DoQ, Telegram transport, or hardware actions were performed. PR22 remains untouched.


## 2026-12-02 — automation run 13
- Added `docs/PRIORITY1_AUTOMATION_RUN13.md` as a documentation-only checkpoint for the signing/update gate.
- No production key/secrets, router access, D2K/DoQ, Telegram transport, or hardware actions were performed.
- Exact workflow evidence, release fingerprint, install-over-previous-build, and device acceptance remain **НЕ ПРОВЕРЕНО**.


## 2026-12-02 — automation run 11 post-merge check
- Main is at exact merge commit `5a58ec2dfa416ac9f1e864930ff994c0537dc3e1` from PR #66.
- GitHub Actions lookup for that exact merge commit returned no workflow runs at this check.
- Therefore post-merge CI, main prerelease APK/`update.json` publication, real release fingerprint, and device acceptance remain **НЕ ПРОВЕРЕНО**.
- No production key/secrets, router access, D2K/DoQ, Telegram transport, or hardware actions were performed. PR22 remains untouched.


## 2026-12-02 — automation run 11 step 0
- Added documentation-only inventory and feedback policy on branch `docs/step0-inventory-20261202-run11`.
- Confirmed PR #22 exact-head CI success for Router preflight, Legacy runner check and Android CI; mergeability remains false and no merge was attempted.
- Confirmed PR #2 exact-head Preflight CI success; no merge was attempted.
- Release signing, production fingerprint, device installation, Telegram and router/D2K/DoQ remain НЕ ПРОВЕРЕНО.


## 2026-12-02 — automation run 14
- Open PR scan found only unrelated PR #22 and legacy bootstrap PR #2; no Priority 1 signing/updater PR was open.
- Added `docs/PRIORITY1_AUTOMATION_RUN14.md` with owner-controlled signing, updater, publication, and device-evidence gates.
- No production key/secrets, PAT, router access, D2K/DoQ, Telegram transport, or hardware actions were performed.
- Exact workflow logs, real release fingerprint, and device acceptance remain **НЕ ПРОВЕРЕНО**.


## 2026-12-02 — automation run 15
- Audited only `stub11/aurora-connect` Priority №1 on `main`.
- No open Priority №1 signing/updater PR was found; PR #22 and unrelated work were not touched.
- README still contains the dev-build trust warning. Main documentation still marks production fingerprint, owner-controlled production secret setup, exact post-merge CI publication, and device acceptance as НЕ ПРОВЕРЕНО.
- No production key, secret, PAT, router/PC access, D2K/DoQ change, or hardware action was performed.
