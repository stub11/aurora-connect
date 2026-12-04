# Decisions
2026-11-27: use scoped built-in GITHUB_TOKEN for milestones, no PAT in PR. Main workflow evidence via issue comments and Step Summary; connector main run listing is not authoritative. No physical acceptance claims. Independent Android work may proceed while hardware evidence pending.

2026-11-27: milestone automation remains unverified; direct milestone creation unavailable in connector. Android prototype deliberately refuses connection until configured backend exists; no TUN or routes established.

One-time exception: bootstrap-dev-key workflow may commit only the public dev keystore and certificate fingerprint directly to main. All other changes via PR. Switching to private release signing requires reinstall.


## 2026-12-04 — Priority 1 continuation
- Keep PR #82 as the only signing/updater PR; do not mix PR22 or transport/router work.
- Public dev keystore/password may remain in repository only as a disposable test channel; production/release signing must stay owner-controlled and secret-backed.
- Merge only after exact-head CI, apksigner certificate checks, same-channel repeat comparison, manifest/hash/package/version tests and redacted release evidence.
