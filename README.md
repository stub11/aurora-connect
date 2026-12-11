# Aurora Connect

Мониторинг домашнего роутера с телефона: приложение Android и агент на роутере.
Телефон ходит обычным HTTPS — **свой VPN приложение не поднимает**, белый IP и входящие
порты дома не нужны.

---

## Скачать

Страница релиза: **https://github.com/stub11/aurora-connect/releases/latest**

| Файл | Что это | Прямая ссылка |
|---|---|---|
| `app-pilot.apk` | приложение для Android 8+ | `…/releases/latest/download/app-pilot.apk` |
| `aurora-agent-linux-arm64` | агент для `aarch64` / `arm64` | `…/releases/latest/download/aurora-agent-linux-arm64` |
| `aurora-agent-linux-armv7` | агент для `armv7l` / `armv6l` | `…/releases/latest/download/aurora-agent-linux-armv7` |
| `aurora-agent-linux-mipsle` | агент для `mipsel` | `…/releases/latest/download/aurora-agent-linux-mipsle` |
| `aurora-agent-linux-mips` | агент для `mips` | `…/releases/latest/download/aurora-agent-linux-mips` |
| `aurora-agent-linux-mips64le` | агент для `mips64el` | `…/releases/latest/download/aurora-agent-linux-mips64le` |
| `install.sh` | установщик агента | `…/releases/latest/download/install.sh` |
| `SHA256SUMS` | контрольные суммы всех файлов | `…/releases/latest/download/SHA256SUMS` |

Вместо `…` подставьте `https://github.com/stub11/aurora-connect`.

Старые сборки `dev-*` в списке релизов относятся к прежней версии проекта — для установки
они не нужны.

## Проверка файлов релиза

В релизе лежат три файла для проверки: `SHA256SUMS` (суммы), `SHA256SUMS.sig` (подпись сумм
релизным ключом) и `aurora-connect-release.pem` (сертификат ключа).

```sh
sha256sum -c SHA256SUMS --ignore-missing

openssl x509 -in aurora-connect-release.pem -pubkey -noout > release-pub.pem
openssl dgst -sha256 -verify release-pub.pem -signature SHA256SUMS.sig SHA256SUMS
```

Вторая команда должна ответить `Verified OK`. Если файлы подменили, будет
`Verification failure`.

Отпечаток сертификата (SHA-256):
`D8:78:0E:69:D9:F7:0E:C5:FF:A5:FB:F1:1D:64:37:CB:5B:61:2B:DB:CD:57:51:CF:10:93:32:12:61:8F:D2:CD`.
Он же показан в приложении: **Инструменты → О приложении**.

---

## Что нужно

- роутер с Entware или OpenWrt и доступом по SSH под `root`;
- телефон на Android 8 или новее;
- бесплатный аккаунт Tailscale;
- компьютер для копирования файлов на роутер (или интернет на самом роутере).

---

## Установка

### Шаг 1. Tailscale на роутере

```sh
mkdir -p /opt/tmp/aurora && cd /opt/tmp/aurora
VER=$(curl -sS https://pkgs.tailscale.com/stable/ | grep -oE 'tailscale_[0-9.]+_arm64\.tgz' | head -1)
curl -fL -o ts.tgz "https://pkgs.tailscale.com/stable/$VER"
tar xzf ts.tgz

mkdir -p /opt/tmp/aurora/ts-var
/opt/tmp/aurora/tailscale_*/tailscaled --statedir=/opt/tmp/aurora/ts-var \
  --socket=/opt/tmp/aurora/ts.sock --tun=tailscale0 > /opt/tmp/aurora/tsd.log 2>&1 &

/opt/tmp/aurora/tailscale_*/tailscale --socket=/opt/tmp/aurora/ts.sock \
  up --auth-key="ВАШ_КЛЮЧ" --hostname=мой-роутер --accept-dns=false
```

`ВАШ_КЛЮЧ` — auth key из `login.tailscale.com` → **Settings → Keys → Generate auth key**.

Проверка: `/opt/tmp/aurora/tailscale_*/tailscale --socket=/opt/tmp/aurora/ts.sock status`
показывает `100.x.x.x  мой-роутер  Running`.

### Шаг 2. Агент на роутере

**2.1. Узнайте архитектуру роутера.** Подключитесь по SSH и выполните:

```sh
uname -m
```

| Вывод `uname -m` | Какой файл агента брать |
|---|---|
| `aarch64` или `arm64` | `aurora-agent-linux-arm64` |
| `armv7l`, `armv6l` или `arm` | `aurora-agent-linux-armv7` |
| `mipsel` | `aurora-agent-linux-mipsle` |
| `mips` | `aurora-agent-linux-mips` |
| `mips64el` | `aurora-agent-linux-mips64le` |

**2.2. Положите на роутер три файла:** `install.sh`, выбранный `aurora-agent-…` и `SHA256SUMS`.

Вариант А — с компьютера. Нужен `scp` (Windows 10/11: встроенный OpenSSH) или `pscp` из PuTTY:

```sh
# Linux, macOS, Windows (PowerShell/cmd) со встроенным scp
scp -O -P 22 install.sh aurora-agent-linux-arm64 SHA256SUMS root@192.168.1.1:/opt/tmp/
```

`-O` включает старый протокол SCP: на роутере нет `sftp-server`, без него `scp` падает с
ошибкой «sftp-server: not found». Если `-O` не поддерживается, используйте PuTTY:

```
pscp -scp -P 22 install.sh aurora-agent-linux-arm64 SHA256SUMS root@192.168.1.1:/opt/tmp/
```

`192.168.1.1` и порт `22` замените на адрес и порт своего роутера.

Вариант Б — прямо на роутере, если у него есть интернет:

```sh
cd /opt/tmp
wget -O install.sh       https://github.com/stub11/aurora-connect/releases/latest/download/install.sh
wget -O SHA256SUMS       https://github.com/stub11/aurora-connect/releases/latest/download/SHA256SUMS
wget -O aurora-agent-linux-arm64 \
     https://github.com/stub11/aurora-connect/releases/latest/download/aurora-agent-linux-arm64
```

Если `wget` ругается на сертификат, скачайте файлы на компьютер (вариант А).

**2.3. Проверьте контрольную сумму:**

```sh
cd /opt/tmp
sha256sum -c SHA256SUMS --ignore-missing
```

Ожидаемо: `aurora-agent-linux-arm64: OK`, `install.sh: OK`.

**2.4. Посмотрите план установки и установите:**

```sh
cd /opt/tmp
sh install.sh --dry-run
sh install.sh --agent ./aurora-agent-linux-arm64 \
  --sha256 "$(grep ' aurora-agent-linux-arm64$' SHA256SUMS | cut -d' ' -f1)"
```

`--sha256` необязателен, но без него установщик не проверит бинарник. Хеш можно взять и
глазами: первая колонка строки `aurora-agent-linux-arm64` в файле `SHA256SUMS`.

**2.5. Что покажет установщик.** В конце вывода:

```
Готово.
НОВЫЙ ТОКЕН (сохраните, второй раз не покажется):
  <длинная строка>
Запуск:      /opt/etc/init.d/S99aurora-agent start
Проверка:    /opt/etc/init.d/S99aurora-agent status
Адрес:       127.0.0.1:18080 (наружу только через Funnel)
```

Сохраните токен — он понадобится в приложении. Агент ставится в `/opt/tmp/aurora`,
автозапуск — `/opt/etc/init.d/S99aurora-agent`. Повторный запуск установщика безопасен:
токен не меняется.

**2.6. Проверьте, что агент отвечает.** На роутере:

```sh
/opt/etc/init.d/S99aurora-agent status
curl -s -o /dev/null -w "%{http_code}\n" http://127.0.0.1:18080/api/status
curl -s -o /dev/null -w "%{http_code}\n" -H "X-Aurora-Token: ВАШ_ТОКЕН" \
  http://127.0.0.1:18080/api/status
```

Ожидаемо: `работает, pid …`, затем `401` (без токена) и `200` (с токеном).

### Шаг 3. Публичный адрес

```sh
/opt/tmp/aurora/tailscale_*/tailscale --socket=/opt/tmp/aurora/ts.sock funnel --bg 18080
```

Первый раз Tailscale попросит включить Funnel — откройте предложенную ссылку и нажмите
**Enable Funnel**. Команда выдаст адрес вида:

```
https://мой-роутер.<ваша-сеть>.ts.net/
```

### Шаг 4. Приложение

1. Скачайте `app-pilot.apk` со страницы релиза и установите. Проверить файл:
   ```sh
   sha256sum app-pilot.apk
   ```
   Сверьте с `SHA256SUMS`. В приложении отпечаток ключа виден на экране
   **Инструменты → О приложении**.
2. Откройте приложение и выберите **«Агент (удалённо)»**.
3. Введите адрес агента (`https://мой-роутер.<ваша-сеть>.ts.net`) и токен из шага 2.5.
4. Нажмите «Проверить подключение», затем «Подключиться».

Признак успеха: живые цифры температуры, памяти, служб и растущий счётчик измерений.

---

## Обновление

**Приложение.** Установите новый APK поверх старого — профиль и настройки сохраняются.
Если Android отказывается ставить поверх («подпись не совпадает»), удалите старую сборку и
установите заново.

**Агент.** Скопируйте новый бинарник и перезапустите службу:

```sh
/opt/etc/init.d/S99aurora-agent stop
cd /opt/tmp && sh install.sh --agent ./aurora-agent-linux-arm64 --sha256 <хеш>
/opt/etc/init.d/S99aurora-agent start
```

Перед заменой полезна резервная копия: `sh install.sh --restore` вернёт файлы из последней
копии, если что-то пошло не так.

---

## Удаление

На телефоне:

1. **Инструменты → «Удалить профиль и ключ»** — удаляет профиль, адрес и токен с телефона.
2. Удалите приложение обычным способом.

На роутере:

```sh
sh /opt/tmp/install.sh --uninstall            # остановить и убрать автозапуск
sh /opt/tmp/install.sh --uninstall --purge    # то же и удалить каталог установки
kill $(pidof tailscaled) 2>/dev/null
cp -p /opt/tmp/aurora/hosts.bak /etc/hosts    # если правили /etc/hosts
rm -rf /opt/tmp/aurora
```

В консоли Tailscale: **Machines → ⋯ → Remove** — устройство исчезнет из вашей сети.

---

## Управление роутером

По умолчанию агент **только читает**. Уровень управления задаётся при установке:

| Уровень | Что разрешено |
|---|---|
| `readonly` (по умолчанию) | только чтение |
| `config` | DNS-серверы и DoH |
| `full` | плюс перезагрузка роутера |

```sh
cd /opt/tmp
sh install.sh --agent ./aurora-agent-linux-arm64 \
  --sha256 "$(grep ' aurora-agent-linux-arm64$' SHA256SUMS | cut -d' ' -f1)" \
  --control-level config
```

После этого в приложении появится раздел **Инструменты → Управление роутером**:

- список DNS-серверов роутера, добавление и удаление;
- переключатель DNS-over-HTTPS, если прошивка его поддерживает (иначе приложение честно
  пишет «не поддерживает» и не даёт включить);
- кнопка «Перезагрузить роутер» — только на уровне `full`, с подтверждением словом.

Что важно знать:

- приложение показывает только то, что подтвердил агент: `GET /api/capabilities` отдаёт
  уровень, платформу и набор возможностей;
- удалить локальный резолвер роутера из приложения нельзя: через него работает локальный DNS;
- перед каждым изменением агент сохраняет копию конфигурации в `/opt/tmp/aurora-backup/`
  вместе с метаданными операции;
- после записи агент перечитывает конфигурацию и подтверждает результат;
- каждая операция попадает в журнал операций агента, вместе с результатом.

---

## Копия настроек

**Инструменты → «Настройки: копия и восстановление»** — сохранить настройки в файл и
загрузить их на другом телефоне. В файле нет пароля, токена и ключей: после загрузки профиль
попадает в форму подключения, а пароль и токен вводятся заново.

---

## Безопасность — коротко

- Токен передаётся только заголовком, никогда в адресе; приложение принимает лишь `https://`.
- Агент слушает только `127.0.0.1` — снаружи доступен через Funnel и только с токеном.
- Токен на телефоне хранится в зашифрованном виде (Android Keystore).
- Токен меняется одной кнопкой: **Инструменты → Безопасность доступа → Ротация токена**.
- Отчёты об ошибках выключены по умолчанию; включаются вручную, и до включения видно, что уйдёт.
- Обновления приложения проверяются по отпечатку релизного ключа; APK с другим ключом не ставится.
- Приложение не поднимает VPN, не меняет DNS, маршруты и split tunneling телефона.
- Службы D2K и DoQ приложение только показывает: команды запуска и остановки не выполняются.
- Управление (DNS, перезагрузка) включается уровнем агента `-control-level` и требует
  подтверждения в каждом запросе; без него агент работает только на чтение.

---

## Документы

| Файл | Что внутри |
|---|---|
| [docs/SPEC_RU.md](docs/SPEC_RU.md) | требования и жёсткие ограничения |
| [docs/PLAN_RU.md](docs/PLAN_RU.md) | как устроено: компоненты, запрос, API агента |
| [docs/TASKS_RU.md](docs/TASKS_RU.md) | проверяемые задачи |
| [docs/USER_GUIDE_RU.md](docs/USER_GUIDE_RU.md) | пошаговая инструкция с нуля |
| [docs/TESTER_GUIDE_RU.md](docs/TESTER_GUIDE_RU.md) | то же для тестера, с проверками |
| [agent/main.go](agent/main.go) | исходник агента (Go, стандартная библиотека) |

---

## Лицензия

MIT — см. [LICENSE](LICENSE).
