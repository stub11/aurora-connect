#!/bin/sh
# Проверка install.sh без роутера: всё ставится в подменённый корень.
set -eu

ROOT=/c/Users/Black/AppData/Local/Temp/aurora-inst
ROOT_WIN=/c/Users/Black/AppData/Local/Temp/aurora-inst
SCRIPT="/u/AI work/projects/Aurora-Connect/agent/install.sh"
DIR="$ROOT/opt/tmp/aurora"

fail() { printf 'ПРОВАЛ: %s\n' "$*" >&2; exit 1; }
ok() { printf '  ок: %s\n' "$*"; }

rm -rf "$ROOT"
mkdir -p "$ROOT/opt/etc/init.d"
printf 'fake-agent-binary\n' > "$ROOT/fake-agent"
SUM=$(sha256sum "$ROOT/fake-agent" | awk '{print $1}')

export AURORA_ROOT="$ROOT"

printf '1. dry-run ничего не создаёт\n'
sh "$SCRIPT" --dry-run --agent "$ROOT/fake-agent" --dir "$DIR" | tail -n 3
[ ! -d "$DIR" ] || fail "dry-run создал каталог"
ok "каталога нет"

printf '2. установка с проверкой SHA-256\n'
OUT=$(AURORA_ARCH=aarch64 sh "$SCRIPT" --agent "$ROOT/fake-agent" --sha256 "$SUM" --dir "$DIR")
printf '%s\n' "$OUT" | grep -q 'архитектура : aarch64' || fail "архитектура не определена"
printf '%s\n' "$OUT" | grep -q 'платформа   : entware' || fail "платформа не определена"
# Бит исполнения в MSYS не представим (chmod на Windows меняет только read-only),
# поэтому проверяем содержимое и наличие, а chmod сверяем по тексту скрипта.
[ -f "$DIR/aurora-agent" ] || fail "бинарник не установлен"
cmp -s "$ROOT/fake-agent" "$DIR/aurora-agent" || fail "бинарник скопирован неверно"
grep -q 'chmod 755 "$INSTALL_DIR/aurora-agent"' "$SCRIPT" || fail "нет chmod 755 для бинарника"
[ -f "$DIR/agent.token" ] || fail "токен не создан"
grep -q 'chmod 600 "$INSTALL_DIR/agent.token"' "$SCRIPT" || fail "нет chmod 600 для токена"
TOKEN_LEN=$(wc -c < "$DIR/agent.token" | tr -d ' ')
[ "$TOKEN_LEN" -ge 44 ] || fail "токен короче 43 символов: $TOKEN_LEN"
[ -f "$ROOT/opt/etc/init.d/S99aurora-agent" ] || fail "нет скрипта автозапуска"
grep -q 'start-stop-daemon' "$ROOT/opt/etc/init.d/S99aurora-agent" || fail "init-скрипт не запускает службу"
ok "бинарник, токен и автозапуск на месте"

printf '3. повторная установка идемпотентна\n'
FIRST_TOKEN=$(cat "$DIR/agent.token")
AURORA_ARCH=aarch64 sh "$SCRIPT" --agent "$ROOT/fake-agent" --dir "$DIR" > /dev/null
SECOND_TOKEN=$(cat "$DIR/agent.token")
[ "$FIRST_TOKEN" = "$SECOND_TOKEN" ] || fail "токен изменился при повторной установке"
[ -d "$DIR/backup" ] || fail "нет резервной копии"
ok "токен сохранён, резервная копия есть"

printf '4. неверная сумма отклоняется\n'
if AURORA_ARCH=aarch64 sh "$SCRIPT" --agent "$ROOT/fake-agent" \
	--sha256 0000000000000000000000000000000000000000000000000000000000000000 \
	--dir "$DIR" > /dev/null 2>&1; then
	fail "установка с неверной суммой прошла"
fi
ok "установка прервана"

printf '5. --status\n'
AURORA_ARCH=aarch64 sh "$SCRIPT" --status --dir "$DIR" | grep -q 'токен       : есть' || fail "status не увидел токен"
AURORA_ARCH=aarch64 sh "$SCRIPT" --status --dir "$DIR" | grep -q 'остановлен' || fail "status не показал остановку"
ok "status показывает состояние"

printf '6. --restore возвращает прежний токен\n'
sleep 1
printf 'другой-токен-после-правки\n' > "$DIR/agent.token"
AURORA_ARCH=aarch64 sh "$SCRIPT" --restore --dir "$DIR" > /dev/null
RESTORED=$(cat "$DIR/agent.token")
[ "$RESTORED" = "$FIRST_TOKEN" ] || fail "токен не восстановлен"
ok "токен восстановлен из копии"

printf '7. --uninstall убирает автозапуск, данные оставляет\n'
AURORA_ARCH=aarch64 sh "$SCRIPT" --uninstall --dir "$DIR" > /dev/null
[ ! -f "$ROOT/opt/etc/init.d/S99aurora-agent" ] || fail "скрипт автозапуска остался"
[ -d "$DIR" ] || fail "данные удалены без --purge"
ok "автозапуск убран, данные на месте"

printf '8. --uninstall --purge удаляет каталог\n'
AURORA_ARCH=aarch64 sh "$SCRIPT" --uninstall --purge --dir "$DIR" > /dev/null
[ ! -d "$DIR" ] || fail "каталог не удалён"
ok "каталог удалён"

printf '9. OpenWrt: автозапуск через /etc/init.d и ссылку в /etc/rc.d\n'
rm -rf "$ROOT"
mkdir -p "$ROOT/etc/init.d" "$ROOT/etc/rc.d"
printf 'fake-agent-binary\n' > "$ROOT/fake-agent"
AURORA_ARCH=armv7l sh "$SCRIPT" --agent "$ROOT/fake-agent" --dir "$DIR" > /dev/null
[ -f "$ROOT/etc/init.d/S99aurora-agent" ] || fail "нет скрипта в /etc/init.d"
# MSYS без прав на symlink создаёт копию: принимаем оба варианта, как и на роутере,
# где ln -sf даёт настоящую ссылку.
[ -e "$ROOT/etc/rc.d/S99aurora-agent" ] || fail "нет записи автозапуска в /etc/rc.d"
if [ -L "$ROOT/etc/rc.d/S99aurora-agent" ]; then
	ok "OpenWrt: скрипт и символьная ссылка на месте"
else
	ok "OpenWrt: скрипт на месте, автозапуск создан копией (MSYS без symlink)"
fi

printf '10. неизвестная платформа — понятная ошибка\n'
rm -rf "$ROOT"
mkdir -p "$ROOT"
if sh "$SCRIPT" --agent /dev/null --dir "$DIR" > /dev/null 2>&1; then
	fail "установка прошла без Entware и OpenWrt"
fi
ok "установка отказана"

printf '11. нет бинарника и нет установки — понятная ошибка\n'
mkdir -p "$ROOT/opt/etc/init.d"
if sh "$SCRIPT" --dir "$DIR" > /dev/null 2>&1; then
	fail "установка прошла без бинарника"
fi
ok "установка отказана"

printf '12. tailscale: загрузка с проверкой суммы\n'
rm -rf "$ROOT"
mkdir -p "$ROOT/opt/etc/init.d" "$ROOT/ts-src/tailscale_1.99.9_arm64"
printf 'fake-agent-binary\n' > "$ROOT/fake-agent"
printf '#!/bin/sh\necho fake tailscaled\n' > "$ROOT/ts-src/tailscale_1.99.9_arm64/tailscaled"
tar czf "$ROOT/tailscale_1.99.9_arm64.tgz" -C "$ROOT/ts-src" tailscale_1.99.9_arm64
TS_SUM=$(sha256sum "$ROOT/tailscale_1.99.9_arm64.tgz" | awk '{print $1}')
AURORA_TS_BASE="file:///C:/Users/Black/AppData/Local/Temp/aurora-inst" \
	AURORA_ARCH=aarch64 sh "$SCRIPT" --agent "$ROOT/fake-agent" --dir "$DIR" \
	--with-tailscale --tailscale-version 1.99.9 --tailscale-sha256 "$TS_SUM" > /dev/null
[ -d "$DIR/tailscale/tailscale_1.99.9_arm64" ] || fail "архив не распакован"
[ -f "$DIR/tailscale/tailscale_1.99.9_arm64/tailscaled" ] || fail "в архиве нет tailscaled"
[ ! -d "$DIR/tmp" ] || [ -z "$(ls -A "$DIR/tmp" 2>/dev/null)" ] || fail "архив не убран после распаковки"
ok "tailscale скачан, сумма сверена, архив распакован"

printf '13. tailscale с неверной суммой отклоняется\n'
if AURORA_TS_BASE="file:///C:/Users/Black/AppData/Local/Temp/aurora-inst" \
	AURORA_ARCH=aarch64 sh "$SCRIPT" --agent "$ROOT/fake-agent" --dir "$DIR" \
	--with-tailscale --tailscale-version 1.99.9 \
	--tailscale-sha256 0000000000000000000000000000000000000000000000000000000000000000 \
	> /dev/null 2>&1; then
	fail "загрузка с неверной суммой прошла"
fi
ok "загрузка прервана"

printf '14. --with-tailscale без версии и суммы — отказ\n'
if AURORA_ARCH=aarch64 sh "$SCRIPT" --agent "$ROOT/fake-agent" --dir "$DIR" \
	--with-tailscale > /dev/null 2>&1; then
	fail "загрузка без версии и суммы прошла"
fi
ok "отказ без версии и суммы"

printf '15. автозапуск tailscaled и починка /etc/hosts\n'
rm -rf "$ROOT"
mkdir -p "$ROOT/opt/etc/init.d" "$ROOT/etc"
printf 'fake-agent-binary\n' > "$ROOT/fake-agent"
printf '127.0.0.1 localhost\n' > "$ROOT/etc/hosts"
mkdir -p "$ROOT/opt/tmp/aurora/tailscale_9.9.9_arm64"
printf '#!/bin/sh\n' > "$ROOT/opt/tmp/aurora/tailscale_9.9.9_arm64/tailscaled"
printf '#!/bin/sh\n' > "$ROOT/opt/tmp/aurora/tailscale_9.9.9_arm64/tailscale"
AURORA_ARCH=aarch64 sh "$SCRIPT" --agent "$ROOT/fake-agent" --dir "$DIR" \
	--tailscale-service --hosts-fix > /dev/null
[ -f "$ROOT/opt/etc/init.d/S98tailscaled-aurora" ] || fail "нет автозапуска tailscaled"
grep -q 'find_bin tailscaled' "$ROOT/opt/etc/init.d/S98tailscaled-aurora" \
	|| fail "init-скрипт не ищет бинарник по маске версии"
grep -q 'tailscale\*/' "$ROOT/opt/etc/init.d/S98tailscaled-aurora" \
	|| fail "init-скрипт не ищет каталог с версией"
grep -q 'funnel --bg' "$ROOT/opt/etc/init.d/S98tailscaled-aurora" \
	|| fail "init-скрипт не поднимает Funnel"
grep -q 'controlplane.tailscale.com' "$ROOT/etc/hosts" || fail "нет строки в /etc/hosts"
ls "$ROOT"/etc/hosts.bak.* >/dev/null 2>&1 || fail "нет копии /etc/hosts"
ok "tailscaled в автозапуске, /etc/hosts дополнен с копией"

printf '16. повторный запуск не дублирует строку /etc/hosts\n'
# Бинарник передаём снова: в MSYS бит исполнения не представим, и проверка
# «бинарник уже установлен» на этой машине не сработает. На роутере — сработает.
AURORA_ARCH=aarch64 sh "$SCRIPT" --agent "$ROOT/fake-agent" --dir "$DIR" --hosts-fix > /dev/null
COUNT=$(grep -c 'controlplane.tailscale.com' "$ROOT/etc/hosts")
[ "$COUNT" = "1" ] || fail "строка продублирована: $COUNT"
ok "строка одна"

printf '\nВСЕ ПРОВЕРКИ ПРОЙДЕНЫ\n'
