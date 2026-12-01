# Priority 1 — mobile release-key handoff

1. На доверенном устройстве владельца сгенерировать production/release keystore локально; автоматизация ключ не создаёт.
2. Проверить fingerprint локально через `apksigner verify --print-certs` и сохранить только SHA-256 сертификата.
3. В GitHub Settings → Secrets and variables → Actions добавить `ANDROID_KEYSTORE_B64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`, `ANDROID_RELEASE_CERT_SHA256`.
4. Если работа ведётся только с мобильного GitHub: заранее зашифровать keystore пользовательским секретом, запустить одноразовый workflow_dispatch без пароля в inputs, скачать encrypted artifact и удалить его сразу после проверки.
5. Проверить логи: секреты, пароли, токены и содержимое keystore не должны присутствовать; при любом partial-secret workflow должен завершиться fail closed.
6. Установить release APK только после подтверждения реального fingerprint и проверить переход old→release с однократной переустановкой и повторным импортом конфигурации.
7. После проверки удалить временный encrypted artifact и локальные копии/пароли из небезопасных мест; не публиковать ключ и реальный конфиг в Issues, PR, CI или docs.

Риски: публичный dev-ключ позволяет переподписывать dev APK; dev-канал не является production trust boundary. Production/release ключ нельзя генерировать или восстанавливать без владельца.
