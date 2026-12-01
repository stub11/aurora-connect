# Priority №1 run report

Дата проверки: 30 ноября 2026.

Область работ ограничена `stub11/aurora-connect`. PR №22, router/D2K/DoQ и последующие отдельные этапы не входят в этот отчёт.

## Подтверждено в main

- Раздельные dev/release каналы updater и channel-scoped certificate pinning.
- HTTPS-only updater с проверками package name, versionCode/versionName, размера и SHA-256.
- VPN fail-closed до явного согласия пользователя.
- Системное подтверждение PackageInstaller.
- Ежедневная WorkManager-проверка с opt-out и notification permission.
- Документирован запрет импорта реального конфига в dev-сборку.
- Production/release key не создавался и не публиковался.

## Оставшийся evidence-gate

Следующий merge/release считается завершённым только после подтверждения логами:

1. exact-head CI на merge-коммите;
2. main prerelease APK, `update.json`, SHA-256, размер, дата и русские notes;
3. apksigner verify и fingerprint отчёты отдельно для dev и release;
4. повторная сборка того же канала и сравнение сертификата/артефакта;
5. owner-controlled handoff release secrets без вывода ключей или паролей в логи.

## Безопасность

Не публиковать IP, MAC, serial, SSID, токены, конфиги VPN, keystore, пароли или fingerprint-секреты в Issues, PR, CI logs или docs. Частичные release secrets должны завершаться fail-closed. Production key не генерировать без владельца.

## Следующий допустимый шаг

После появления exact-head CI для main можно выполнять только проверку release evidence и отчёт по fingerprint. Отдельный PR Material icons/VPN-bound diagnostics открывать только после закрытия этого evidence-gate.
