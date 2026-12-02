# Evidence

- Android 16 on a physical phone. dev-34 started and checked for updates. dev-40 was installed and started, reported no newer build, and the tester confirmed the download progress bar was visible. [dev-40](https://github.com/stub11/aurora-connect/releases/tag/dev-40)
- Android 16, mobile 4G with restricted access. Aurora Connect started a Full tunnel with a Proton Free test profile. The transmit counter increased and receive remained zero over the observed interval. WireGuard handshake and internet reachability were not confirmed. No Wi-Fi control was available.
- GitHub runner tooling passed. [CI run](https://github.com/stub11/aurora-connect/actions/runs/45964505646)
- PR #42 merged: signing channel split and fail-closed secret selection are in main.
- PR #43 merged: updater APK size bound is in main.

Unverified and must not be reported as PASS: physical dev→dev update without reinstall, WorkManager daily notification opt-out, active-VPN update blocking, production release fingerprint, and release-channel device installation.

Live VPN traffic, DNS and IPv6, reconnect and router acceptance remain unverified.


## 2026-11-30 automation verification

- Checked merge commit `82f6bbdd6016c748f84fc43f766755b49cb121c1` with GitHub Actions workflow-run lookup.
- Result: no workflow runs returned for this post-merge commit at the time of check.
- This is a verification gap, not a PASS: post-merge CI, prerelease publication and real release fingerprint remain unverified.


## 2026-12-01 — automation run 11

- Open PR scan found no Priority 1 signing/updater PR; PR #22 was left untouched.
- Repository inspection confirmed the README dev-build warning and the documented owner-controlled release-key gate.
- Added `docs/PRIORITY1_AUTOMATION_RUN11.md`.
- This run did not claim PASS: no exact-head workflow evidence, real release fingerprint, or new device evidence was produced.


## 2026-12-02 — automation run 11 post-merge check

- Exact main merge commit checked: `5a58ec2dfa416ac9f1e864930ff994c0537dc3e1`.
- Workflow lookup returned no runs for this commit at check time.
- This is a verification gap, not a PASS: post-merge CI, prerelease publication, real release fingerprint, and device acceptance remain unverified.


## 2026-12-02 — automation run 11 step 0

- Exact-head CI evidence: PR #22 `875c5131fc5ef7a03e5af45ede57fa1221dccb7a`: Router preflight CI, Legacy runner check, Android CI — success.
- Exact-head CI evidence: PR #2 `5ed0778ced3bc23bf1cafd7eec4f90aaad07a242`: Preflight CI — success.
- No production signing, Telegram publication, router access, D2K/DoQ, or hardware validation performed.


## 2026-12-02 — automation run 14
- Open PR scan found no Priority 1 signing/updater PR; PR #22 and PR #2 were left untouched.
- Added `docs/PRIORITY1_AUTOMATION_RUN14.md` to preserve the evidence boundary and owner-only production signing steps.
- This run did not claim PASS: no exact-head workflow evidence, real release fingerprint, or new device evidence was produced.


## 2026-12-02 — automation run 15
- Read-only audit of current `main` completed for Priority №1.
- Confirmed README warning: «Не импортируй реальный конфиг в dev-сборку».
- No new PASS claimed: no current exact-head workflow logs, real release fingerprint, owner-controlled production signing evidence, or fresh device evidence were produced in this run.
