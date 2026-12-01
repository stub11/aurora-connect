# Hardware batch (pending)
On Windows PowerShell, download reviewed router/preflight.sh from the merged repository to D:\AI\preflight.sh, then run:
```powershell
Get-Content -Raw D:\AI\preflight.sh | ssh -p 222 root@<router-LAN-address> sh | Tee-Object -FilePath D:\AI\aurora-preflight.txt
```
Replace placeholder locally. Post sanitized report in hardware issue; no IPs, keys or credentials. Compare WAN IP with external IP locally and report equal/different and private/CGNAT/public classification. On phone disable Wi-Fi, test existing authorized endpoints with ready clients, record operator, restrictions, transport, actual traffic and DNS/IPv6 results. No configured endpoint = НЕ ПРОВЕРЕНО. PASS preflight means report collected, not VPN functional. No router configuration changes.

## Подготовка закрытого ключа Android (владелец)

Это подготовка к отдельному каналу release, а не подтверждение его готовности. Пока CI не поддерживает закрытую подпись, не запускайте production-публикацию.

1. Предпочтительно в доверенной локальной среде с JDK создайте отдельный PKCS12 keystore командой `keytool -genkeypair -storetype PKCS12 -keystore aurora-release.p12 -alias aurora-release -keyalg RSA -keysize 3072 -validity 10000`. Пароль вводите интерактивно, не в аргументах. Не используйте публичный dev-ключ.
2. Сохраните зашифрованную резервную копию ключа и пароль отдельно. Получите SHA-256 сертификата через `keytool -list -v -keystore aurora-release.p12 -alias aurora-release`. Публиковать можно только отпечаток сертификата, не ключ.
3. Если ПК недоступен, используйте доверенную локальную среду на телефоне. Облачный запасной вариант допустим только после отдельного аудита одноразового workflow_dispatch: заранее задайте случайный секрет шифрования в GitHub Secrets, не в dispatch input. Workflow должен выдавать исключительно аутентифицированно зашифрованный артефакт, без ключей и паролей в логах. Такой workflow пока не готов. Облачный runner и код workflow получают доступ к ключу; это дополнительный риск.
4. В мобильном браузере откройте GitHub → репозиторий → Settings → Secrets and variables → Actions → New repository secret (при необходимости включите полную версию сайта). Для закрытой подписи CI ожидает `ANDROID_KEYSTORE_B64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD` и `ANDROID_RELEASE_CERT_SHA256`. Base64 не является шифрованием. Не отправляйте значения в чат, Issues или PR.
5. Закрепите публичный SHA-256 сертификата release отдельно от dev через проверенный PR. При облачной генерации скачайте и проверьте резервную копию, удалите артефакт, одноразовый секрет шифрования и отключите workflow генерации. Не генерируйте ключ повторно для очередного обновления.
6. После реализации CI проверьте `apksigner verify --print-certs` на двух последовательных APK одного канала и сравните сертификаты с закреплённым fingerprint. Переход старый → dev и dev → release требует однократного удаления прежнего APK, установки нового и повторного импорта конфигурации.
7. До владельческой проверки не считать release-канал готовым: production-ключ не создавался, release fingerprint и установка на устройстве НЕ ПРОВЕРЕНЫ. Для dev-сборки всегда действует предупреждение: «Не импортируй реальный конфиг в dev-сборку».


## Mobile-only Secrets checklist

1. Open GitHub repository Settings → Secrets and variables → Actions in the mobile app/browser.
2. Add only the required secret names; choose the password yourself and never send it in chat.
3. Keep secret values out of Issues, PRs, logs, artifacts, and dispatch inputs.
4. Restrict signing workflows to trusted main/tag contexts.
5. Run a dry-run that exposes only package, versionCode, SHA-256, and verification result.
6. Perform installation over the previous beta/dev build only with backup and rollback available.
7. Record the result in an Issue; until then release fingerprint and hardware acceptance remain **НЕ ПРОВЕРЕНО**.
