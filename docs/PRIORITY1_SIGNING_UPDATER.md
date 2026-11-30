# Priority 1 — постоянная dev-подпись и встроенные обновления

Статус этого документа: контракт проверки для Aurora Connect. Он не создаёт production-ключ и не заменяет проверку на реальном устройстве.

## Каналы подписи

- `dev`: публичный постоянный keystore/password, пригоден только для disposable test configuration.
- `release`: закрытая подпись только при наличии полного набора secrets.
- Если не задан ни один signing secret — workflow собирает dev.
- Если задана только часть signing secrets — workflow завершается ошибкой (fail closed).
- Dev и release fingerprint не смешиваются. Каждый канал проверяется своим pinned certificate.

Обязательные CI-проверки:

1. `apksigner verify` для APK выбранного канала.
2. Сравнение certificate fingerprint с pin канала.
3. Повторная сборка того же канала и сравнение сертификата.
4. Сравнение с предыдущим APK того же канала, если он доступен.
5. Монотонный `versionCode`; `versionName` содержит short SHA.

## Публикация

Публикуемый prerelease обязан содержать APK и `update.json` с:

- каналом;
- package name;
- strictly newer `versionCode`;
- `versionName`;
- SHA-256;
- размером;
- датой/временем UTC;
- русскими notes.

Публикация использует встроенный `GITHUB_TOKEN` с `contents: write`; PAT не используется.

## Updater

Updater обязан:

- использовать HTTPS к доверенному репозиторию;
- принимать только точный package name;
- принимать только новый `versionCode`;
- проверять размер в bounded limit;
- вычислять SHA-256 и отклонять tampering;
- сравнивать signingInfo сертификат установленного APK и нового APK без ослабления проверки;
- блокировать проверку/подготовку установки при connecting/active VPN без явного согласия;
- показывать bounded progress и поддерживать cancel;
- передавать установку PackageInstaller для системного подтверждения;
- не писать секреты, токены, IP, MAC, serial, SSID или private config в логи.

Ежедневная проверка выполняется через WorkManager. Уведомления имеют opt-out.

## Тесты

Минимальный набор unit/instrumented tests:

- JSON schema и обязательные поля;
- monotonic version;
- SHA-256 и tampering;
- package name;
- bounded size;
- certificate match и cross-channel rejection;
- активный/подключающийся VPN;
- cancelable download;
- PackageInstaller hand-off.

## Owner-controlled release key

Production/release key создаётся владельцем в доверенной среде. Автоматизация не генерирует production key.

Для мобильного GitHub допустим только заранее подготовленный пользователем encrypted artifact с одноразовым workflow_dispatch и пользовательским секретом шифрования. Пароль не вводится в dispatch input, не попадает в логи и удаляется вместе с артефактом после использования.

Переход старый→dev и dev→release требует однократной переустановки и повторного импорта конфигурации.

## Threat model

Публичный dev keystore/password означает, что любой, кто получит dev APK, потенциально может подписывать APK dev-канала. Поэтому dev-сборка не является production trust boundary и не должна содержать реальный VPN-конфиг, реальные токены или приватные данные.
