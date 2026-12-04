# Priority 1 — automation run 16 evidence boundary

This checkpoint is limited to permanent dev APK signing and the embedded updater in `stub11/aurora-connect`. It does not modify PR #22, PR #2, router code, D2K/DoQ, Telegram, Material icons, VPN-bound diagnostics, or transport templates.

## Repository state checked on 2026-12-04

- `main` exact head: `8d696fe66a08f02b47bb7c721772dae4d6352bc8`.
- No open Priority 1 signing/updater PR was found; only PR #22 and PR #2 remain open.
- README contains the public permanent dev-keystore warning and the Russian warning: **«Не импортируй реальный конфиг в dev-сборку.»**
- `docs/HUMAN_TASKS_RELEASE_KEY.md` contains the owner-controlled 7-step release-key handoff, the mobile-only encrypted-artifact fallback, fail-closed partial-secret rule, and deletion risks.
- `docs/PRIORITY1_NEXT_GATES.md` still marks exact-head release fingerprint, post-merge publication evidence, and device acceptance as required gates.

## Evidence boundary

Source inspection confirms the intended implementation and documentation boundary. It does **not** by itself prove:

- a real production/release fingerprint;
- owner-controlled release secrets configured in GitHub;
- exact-head post-merge CI for a newly created commit;
- a fresh prerelease asset set for this checkpoint;
- physical old→dev, dev→dev, or dev→release installation evidence;
- WorkManager daily opt-out notification, active-VPN fail-closed behavior, or PackageInstaller acceptance on a device.

No production key was generated, no secrets or PAT were entered, and no secret-bearing logs were produced.

## Next required owner-controlled actions

1. Generate the production/release key locally in a trusted environment.
2. Add `ANDROID_KEYSTORE_B64`, all required password secrets, and the pinned release certificate fingerprint to GitHub Actions.
3. Run the exact-head CI and retain only sanitized logs.
4. Verify `apksigner`, same-channel certificate continuity, monotonic `versionCode`, short-SHA `versionName`, `update.json`, SHA-256, byte size, UTC timestamp, and Russian notes.
5. Perform device acceptance, including one-time reinstall across old→dev and dev→release, then repeat config import.
6. Delete the temporary encrypted artifact and unsafe local copies immediately after verification.

Status: **НЕ ПРОВЕРЕНО** until these owner-controlled and device gates are observed in logs/evidence.
