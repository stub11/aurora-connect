# Progress
2026-11-27: PR #4 merged after runner tooling CI success (45964505646). Stage 0 documentation and read-only probe prepared in feature/bootstrap-stage-zero, issue #5. Bootstrap and physical tests НЕ ПРОВЕРЕНО. Next: Android scaffold and CI.

2026-11-27: Android skeleton implemented on feature/android-skeleton, refs #9. CI and APK pending. Milestones evidence unavailable; connector cannot create milestones or dispatch workflows. No physical tests.

2026-11-27: PR #14 merged (0eded271). Android CI lint/unit/assembleDebug/upload/gitleaks success: https://github.com/stub11/aurora-connect/actions/runs/45967088420 ; APK artifact aurora-debug-apk: https://github.com/stub11/aurora-connect/actions/runs/45967088420#artifacts . Bootstrap success: https://github.com/stub11/aurora-connect/issues/3#issuecomment-7213683171 . Stage 1 backend foundation refs #15; UI import, bound endpoint probe, retry orchestration and physical tests pending.


## 2026-11-30 — dev signing/updater hardening
- Main already contains the dedicated dev/release channel split, public dev certificate pin, fail-closed private signing selection, APK certificate verification, repeat-build certificate comparison, prerelease `update.json`, SHA-256 assets and `GITHUB_TOKEN` publication path.
- Added a unit-test guard that rejects updater assets above the bounded 100 MiB APK limit.
- Still not proven by logs: physical dev→dev update without reinstall, production key setup/fingerprint, WorkManager daily notification opt-out, active-VPN update blocking, and a real release fingerprint report.
- PR22 remains untouched.
