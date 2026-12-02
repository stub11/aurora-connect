# Inventory

Дата проверки: 2026-12-02

## Работает / подтверждено

- Репозиторий доступен; README содержит предупреждение о dev-сборках и запрете размещения реальных конфигов/секретов.
- В main присутствуют разделение dev/release-каналов, проверка package/versionCode/размера/SHA-256 и сертификата, а также fail-closed для неподходящего канала.
- Для PR #22 exact head подтверждены Router preflight CI, Legacy runner check и Android CI — success.
- Для PR #2 exact head подтверждён Preflight CI — success.
- Документирован запрет на Telegram-публикации Aurora Connect без прямой просьбы и на любые действия с роутером/D2K/DoQ через CI.

## В разработке

- Owner-controlled release signing: закрытый ключ, release fingerprint и trusted main/tag workflow.
- Реальная проверка установки поверх предыдущей beta/dev-сборки с резервированием и откатом.
- Доказательная публикация APK/update.json и проверка пост-merge exact-head CI.

## Сломано / блокирует

- PR #22 имеет mergeable=false; безопасное слияние без устранения причины GitHub не подтверждено.
- Производственная подпись и release fingerprint не подтверждены.

## НЕ ПРОВЕРЕНО

- Физическая установка, dev→dev без переустановки, release-канал на устройстве, WorkManager и активный VPN gate.
- Секреты release-канала и Telegram-интеграция; публикация не запускалась.
- Полный аудит всех веток, Issues, PR, workflow, релизов и тегов не считается завершённым только по этому документу; перечислены лишь проверенные границы текущего запуска.
