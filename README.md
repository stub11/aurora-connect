# Aurora Connect

VPN client prototype for WireGuard-based connectivity.

## Security warning

Development builds use a public, permanent dev keystore so that dev-to-dev updates can be installed without reinstallation. This is intentionally not a production trust boundary.

**Не импортируй реальный конфиг в dev-сборку.** Use only disposable test configuration in dev builds.

Do not place real VPN configs, tokens, private keys, IP addresses, MAC addresses, serials, or SSIDs in issues, pull requests, CI logs, or documentation.

## Threat model

See [THREAT_MODEL.md](THREAT_MODEL.md) for the dev/release signing boundary, updater checks, and operational risks.
