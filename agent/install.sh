#!/bin/sh
# Aurora Agent — установка на роутер с Entware или OpenWrt.
#
# Скрипт ничего не скачивает из интернета сам: бинарник агента вы кладёте рядом
# и передаёте путь. Проверка SHA-256 включается флагом --sha256.
#
# Всё, что ставится, живёт в одном каталоге (по умолчанию /opt/tmp/aurora):
# бинарник, файл токена, лог, pid. Автозапуск — отдельный скрипт в init.d.
#
# Примеры:
#   sh install.sh --dry-run
#   sh install.sh --agent ./aurora-agent --sha256 <хеш>
#   sh install.sh --agent ./aurora-agent --token-file ./agent.token
#   sh install.sh --status
#   sh install.sh --uninstall
#   sh install.sh --restore
#
# Коды возврата: 0 — успех, 1 — ошибка, 2 — неверные аргументы.

set -eu

PROG_NAME="aurora-agent"
DEFAULT_DIR="/opt/tmp/aurora"
DEFAULT_PORT="18080"
INIT_NAME="S99aurora-agent"

# AURORA_ROOT подменяет корень файловой системы: нужен для проверки скрипта на ПК.
ROOT="${AURORA_ROOT:-}"

log() { printf '%s\n' "$*"; }
die() { printf 'ОШИБКА: %s\n' "$*" >&2; exit 1; }
usage_error() { printf 'ОШИБКА: %s\n\n' "$*" >&2; usage >&2; exit 2; }

usage() {
	cat <<'EOF'
Aurora Agent: установка на роутер (Entware / OpenWrt)

  --agent <файл>          бинарник aurora-agent для этой архитектуры
  --sha256 <хеш>          ожидаемая контрольная сумма бинарника (рекомендуется)
  --dir <каталог>         каталог установки (по умолчанию /opt/tmp/aurora)
  --port <порт>           порт на 127.0.0.1 (по умолчанию 18080)
  --token <значение>      токен агента
  --token-file <файл>     взять токен из файла
  --with-tailscale        скачать tailscale для найденной архитектуры
  --tailscale-version <v> версия tailscale, например 1.78.1 (для --with-tailscale)
  --tailscale-sha256 <h>  контрольная сумма архива tailscale (обязательна)
  --tailscale-service     автозапуск tailscaled и Funnel вместе с агентом
  --hosts-fix             добавить в /etc/hosts адрес controlplane.tailscale.com
                          (лечит context deadline exceeded на роутерах с пустым IPv6)
  --allow-control         разрешить приложению менять настройки роутера:
                          DNS-серверы и перезагрузку (синоним --control-level full)
  --control-level <ур.>   readonly | safe | config | full (по умолчанию readonly):
                          config — DNS и DoH, full — плюс перезагрузка
  --dry-run               показать план и ничего не менять
  --status                показать состояние установки
  --uninstall             остановить и убрать автозапуск (данные остаются)
  --purge                 вместе с --uninstall: удалить каталог установки
  --restore               вернуть файлы из последней резервной копии
  --help                  эта справка

Если токен не задан и файла ещё нет, скрипт создаёт случайный токен и
показывает его один раз. Сохраните его: он нужен приложению.
EOF
}

# ---------- определение окружения ----------

detect_arch() {
	if [ -n "${AURORA_ARCH:-}" ]; then
		printf '%s' "$AURORA_ARCH"
		return 0
	fi
	machine="$(uname -m 2>/dev/null || echo unknown)"
	case "$machine" in
	aarch64 | arm64) printf 'aarch64' ;;
	armv7l | armv7 | armv6l | arm) printf 'armv7l' ;;
	mips64el) printf 'mips64le' ;;
	mips64) printf 'mips64' ;;
	mipsel) printf 'mipsel' ;;
	mips) printf 'mips' ;;
	x86_64 | amd64) printf 'x86_64' ;;
	i386 | i486 | i586 | i686) printf 'i386' ;;
	*) printf '%s' "$machine" ;;
	esac
}

detect_platform() {
	if [ -d "${ROOT}/opt/etc/init.d" ]; then
		printf 'entware'
	elif [ -d "${ROOT}/etc/init.d" ] && [ -d "${ROOT}/etc/rc.d" ]; then
		printf 'openwrt'
	elif [ -d "${ROOT}/etc/init.d" ]; then
		printf 'openwrt'
	else
		printf 'unknown'
	fi
}

init_dir_for() {
	case "$1" in
	entware) printf '%s/opt/etc/init.d' "$ROOT" ;;
	openwrt) printf '%s/etc/init.d' "$ROOT" ;;
	*) return 1 ;;
	esac
}

rc_dir_for() {
	printf '%s/etc/rc.d' "$ROOT"
}

sha256_of() {
	if command -v sha256sum >/dev/null 2>&1; then
		sha256sum "$1" | awk '{print $1}'
	elif command -v openssl >/dev/null 2>&1; then
		openssl dgst -sha256 "$1" | awk '{print $NF}'
	else
		return 1
	fi
}

random_token() {
	# 43 символа: те же 32 случайных байта, что приложение генерирует само.
	if command -v tr >/dev/null 2>&1 && [ -r /dev/urandom ]; then
		tr -dc 'A-Za-z0-9' < /dev/urandom | head -c 43
		printf '\n'
	else
		return 1
	fi
}

# ---------- состояние ----------

service_running() {
	pid_file="$1/agent.pid"
	[ -f "$pid_file" ] || return 1
	pid="$(cat "$pid_file" 2>/dev/null || echo '')"
	[ -n "$pid" ] || return 1
	kill -0 "$pid" 2>/dev/null
}

# ---------- резервная копия ----------

backup_dir_for() { printf '%s/backup/%s' "$1" "$2"; }

make_backup() {
	dir="$1"
	[ -d "$dir" ] || return 0
	stamp="$(date -u '+%Y%m%dT%H%M%SZ' 2>/dev/null || echo manual)"
	target="$(backup_dir_for "$dir" "$stamp")"
	mkdir -p "$target"
	for name in agent.token agent.pid agent.log aurora-agent; do
		if [ -f "$dir/$name" ]; then
			cp -p "$dir/$name" "$target/$name" 2>/dev/null || true
		fi
	done
	if [ -f "$dir/init.sh" ]; then
		cp -p "$dir/init.sh" "$target/init.sh" 2>/dev/null || true
	fi
	printf '%s' "$target"
}

latest_backup() {
	dir="$1"
	[ -d "$dir/backup" ] || return 1
	# Имена каталогов — метки времени UTC, поэтому сортировка строк совпадает
	# с сортировкой по времени.
	ls -1 "$dir/backup" 2>/dev/null | sort | tail -n 1
}

# ---------- init-скрипт ----------

write_init_script() {
	init_dir="$1"
	dir="$2"
	port="$3"
	control="$4"
	script="$init_dir/$INIT_NAME"
	mkdir -p "$init_dir"
	cat > "$script" <<EOF
#!/bin/sh
# Автозапуск Aurora Agent. Создан install.sh; правится только вместе с ним.
DIR="$dir"
BIN="\$DIR/aurora-agent"
TOKEN="\$DIR/agent.token"
PID="\$DIR/agent.pid"
LOG="\$DIR/agent.log"
PORT="$port"
CONTROL="$control"

start() {
	if [ -f "\$PID" ] && kill -0 "\$(cat "\$PID")" 2>/dev/null; then
		echo "aurora-agent уже запущен"
		return 0
	fi
	[ -x "\$BIN" ] || { echo "нет бинарника \$BIN"; return 1; }
	[ -r "\$TOKEN" ] || { echo "нет файла токена \$TOKEN"; return 1; }
	start-stop-daemon -S -b -m -p "\$PID" -x "\$BIN" -- \\
		-bind 127.0.0.1:"\$PORT" -token-file "\$TOKEN" -logfile "\$LOG" \$CONTROL
}

stop() {
	if [ -f "\$PID" ]; then
		start-stop-daemon -K -p "\$PID" -x "\$BIN" 2>/dev/null || true
		rm -f "\$PID"
	fi
}

status() {
	if [ -f "\$PID" ] && kill -0 "\$(cat "\$PID")" 2>/dev/null; then
		echo "работает, pid \$(cat "\$PID")"
		return 0
	fi
	echo "остановлен"
	return 1
}

case "\${1:-}" in
start) start ;;
stop) stop ;;
restart) stop; sleep 1; start ;;
status) status ;;
*) echo "использование: \$0 start|stop|restart|status"; exit 1 ;;
esac
EOF
	chmod 755 "$script"
	printf '%s' "$script"
}

# ---------- автозапуск tailscaled ----------

write_tailscaled_init() {
	init_dir="$1"
	dir="$2"
	port="$3"
	script="$init_dir/S98tailscaled-aurora"
	mkdir -p "$init_dir"
	cat > "$script" <<EOF
#!/bin/sh
# Автозапуск tailscaled и Funnel для Aurora Agent. Создан install.sh.
DIR="$dir"
PORT="$port"
PID="\$DIR/tsd.pid"
SOCK="\$DIR/ts.sock"

# Каталог распаковки содержит версию, поэтому бинарники ищем по маске.
find_bin() {
	ls "\$DIR"/tailscale*/"\$1" 2>/dev/null | head -n 1
}

start() {
	BIN=\$(find_bin tailscaled)
	CLI=\$(find_bin tailscale)
	if [ -z "\$BIN" ] || [ ! -x "\$BIN" ]; then
		echo "нет tailscaled в \$DIR"
		return 1
	fi
	if [ -f "\$PID" ] && kill -0 "\$(cat "\$PID")" 2>/dev/null; then
		echo "tailscaled уже запущен"
		return 0
	fi
	start-stop-daemon -S -b -m -p "\$PID" -x "\$BIN" -- \\
		--statedir="\$DIR/ts-var" --socket="\$SOCK" --tun=tailscale0
	# Сокет появляется не сразу: ждём, потом поднимаем Funnel.
	i=0
	while [ ! -S "\$SOCK" ] && [ \$i -lt 20 ]; do sleep 1; i=\$((i+1)); done
	if [ -n "\$CLI" ] && [ -x "\$CLI" ]; then
		"\$CLI" --socket="\$SOCK" funnel --bg "\$PORT" >/dev/null 2>&1 || true
	fi
}

stop() {
	BIN=\$(find_bin tailscaled)
	if [ -f "\$PID" ]; then
		start-stop-daemon -K -p "\$PID" -x "\$BIN" 2>/dev/null || true
		rm -f "\$PID"
	fi
}

status() {
	if [ -f "\$PID" ] && kill -0 "\$(cat "\$PID")" 2>/dev/null; then
		echo "работает, pid \$(cat "\$PID")"
		return 0
	fi
	echo "остановлен"
	return 1
}

case "\${1:-}" in
start) start ;;
stop) stop ;;
restart) stop; sleep 1; start ;;
status) status ;;
*) echo "использование: \$0 start|stop|restart|status"; exit 1 ;;
esac
EOF
	chmod 755 "$script"
	printf '%s' "$script"
}

# Обходной путь для роутеров, где резолвер отдаёт пустой IPv6: tailscaled
# упирается в него и падает с context deadline exceeded.
apply_hosts_fix() {
	hosts="${ROOT}/etc/hosts"
	[ -f "$hosts" ] || { log "нет /etc/hosts, пропускаю"; return 0; }
	if grep -q 'controlplane.tailscale.com' "$hosts" 2>/dev/null; then
		log "адрес controlplane в /etc/hosts уже есть"
		return 0
	fi
	cp -p "$hosts" "$hosts.bak.$(date -u '+%Y%m%dT%H%M%SZ' 2>/dev/null || echo manual)" 2>/dev/null || true
	printf '%s\n' '31.58.216.201 controlplane.tailscale.com' >> "$hosts"
	log "в /etc/hosts добавлен controlplane.tailscale.com (копия рядом)"
}

# ---------- разбор аргументов ----------

AGENT_SRC=""
AGENT_SHA=""
INSTALL_DIR="$DEFAULT_DIR"
PORT="$DEFAULT_PORT"
TOKEN_VALUE=""
TOKEN_FILE_SRC=""
WITH_TAILSCALE="0"
TAILSCALE_SHA=""
TAILSCALE_VERSION=""
TAILSCALE_SERVICE="0"
HOSTS_FIX="0"
# Управление роутером из приложения выключено по умолчанию: только чтение.
ALLOW_CONTROL="0"
CONTROL_LEVEL="readonly"
CONTROL_ARGS=""
# База для загрузки tailscale: подменяется в проверках на ПК.
TAILSCALE_BASE="${AURORA_TS_BASE:-https://pkgs.tailscale.com/stable}"
DRY_RUN="0"
MODE="install"

while [ $# -gt 0 ]; do
	case "$1" in
	--agent) [ $# -ge 2 ] || usage_error "после --agent нужен путь"; AGENT_SRC="$2"; shift 2 ;;
	--sha256) [ $# -ge 2 ] || usage_error "после --sha256 нужен хеш"; AGENT_SHA="$2"; shift 2 ;;
	--dir) [ $# -ge 2 ] || usage_error "после --dir нужен путь"; INSTALL_DIR="$2"; shift 2 ;;
	--port) [ $# -ge 2 ] || usage_error "после --port нужен номер"; PORT="$2"; shift 2 ;;
	--token) [ $# -ge 2 ] || usage_error "после --token нужен токен"; TOKEN_VALUE="$2"; shift 2 ;;
	--token-file) [ $# -ge 2 ] || usage_error "после --token-file нужен путь"; TOKEN_FILE_SRC="$2"; shift 2 ;;
	--with-tailscale) WITH_TAILSCALE="1"; shift ;;
	--tailscale-version) [ $# -ge 2 ] || usage_error "нужна версия"; TAILSCALE_VERSION="$2"; shift 2 ;;
	--tailscale-sha256) [ $# -ge 2 ] || usage_error "нужен хеш архива"; TAILSCALE_SHA="$2"; shift 2 ;;
	--tailscale-service) TAILSCALE_SERVICE="1"; shift ;;
	--hosts-fix) HOSTS_FIX="1"; shift ;;
	--dry-run) DRY_RUN="1"; shift ;;
	--status) MODE="status"; shift ;;
	--uninstall) MODE="uninstall"; shift ;;
	--purge) MODE="purge"; shift ;;
	--allow-control) ALLOW_CONTROL="1"; CONTROL_LEVEL="full"; shift ;;
	--control-level)
		[ $# -ge 2 ] || usage_error "после --control-level нужен уровень"
		CONTROL_LEVEL="$2"; shift 2 ;;
	--restore) MODE="restore"; shift ;;
	--help | -h) usage; exit 0 ;;
	*) usage_error "неизвестный аргумент: $1" ;;
	esac
done

ARCH="$(detect_arch)"
PLATFORM="$(detect_platform)"
if [ "$ALLOW_CONTROL" = "1" ]; then
	CONTROL_LEVEL="full"
fi
case "$CONTROL_LEVEL" in
readonly | safe | config | full) ;;
*) usage_error "неизвестный уровень управления: $CONTROL_LEVEL (readonly|safe|config|full)" ;;
esac
CONTROL_ARGS="-control-level $CONTROL_LEVEL"

case "$MODE" in
status)
	log "архитектура : $ARCH"
	log "платформа   : $PLATFORM"
	log "каталог     : $INSTALL_DIR"
	if [ -x "$INSTALL_DIR/aurora-agent" ]; then
		log "бинарник    : есть"
	else
		log "бинарник    : нет"
	fi
	if [ -r "$INSTALL_DIR/agent.token" ]; then
		log "токен       : есть (значение не показывается)"
	else
		log "токен       : нет"
	fi
	if service_running "$INSTALL_DIR"; then
		log "состояние   : работает, pid $(cat "$INSTALL_DIR/agent.pid")"
	else
		log "состояние   : остановлен"
	fi
	exit 0
	;;
restore)
	[ -d "$INSTALL_DIR" ] || die "каталог установки не найден: $INSTALL_DIR"
	stamp="$(latest_backup "$INSTALL_DIR" || true)"
	[ -n "$stamp" ] || die "резервных копий нет"
	source_dir="$(backup_dir_for "$INSTALL_DIR" "$stamp")"
	log "восстанавливаем из $source_dir"
	for name in agent.token agent.log aurora-agent; do
		if [ -f "$source_dir/$name" ]; then
			cp -p "$source_dir/$name" "$INSTALL_DIR/$name"
			log "  вернули $name"
		fi
	done
	log "Готово. Перезапустите службу, если она запущена."
	exit 0
	;;
uninstall | purge)
	init_dir="$(init_dir_for "$PLATFORM" || true)"
	if [ -n "${init_dir:-}" ] && [ -f "$init_dir/$INIT_NAME" ]; then
		"$init_dir/$INIT_NAME" stop 2>/dev/null || true
		rm -f "$init_dir/$INIT_NAME"
		log "убран автозапуск: $init_dir/$INIT_NAME"
	fi
	rc_link="$(rc_dir_for)/$INIT_NAME"
	[ -L "$rc_link" ] && rm -f "$rc_link" && log "убрана ссылка: $rc_link"
	if [ -f "$INSTALL_DIR/agent.pid" ]; then
		pid="$(cat "$INSTALL_DIR/agent.pid" 2>/dev/null || echo '')"
		if [ -n "$pid" ]; then
			kill "$pid" 2>/dev/null || true
		fi
		rm -f "$INSTALL_DIR/agent.pid"
	fi
	if [ "$MODE" = "purge" ]; then
		rm -rf "$INSTALL_DIR"
		log "каталог удалён: $INSTALL_DIR"
	else
		log "данные оставлены: $INSTALL_DIR (удалить: --uninstall --purge)"
	fi
	exit 0
	;;
install) ;;
esac

# ---------- установка ----------

log "архитектура : $ARCH"
log "платформа   : $PLATFORM"
log "каталог     : $INSTALL_DIR"

[ "$PLATFORM" != "unknown" ] || die "не найден ни /opt/etc/init.d (Entware), ни /etc/init.d (OpenWrt)"

INIT_DIR="$(init_dir_for "$PLATFORM")"

if [ -z "$AGENT_SRC" ] && [ ! -x "$INSTALL_DIR/aurora-agent" ]; then
	die "укажите бинарник: --agent <файл>"
fi
if [ -n "$AGENT_SRC" ] && [ ! -f "$AGENT_SRC" ]; then
	die "файл не найден: $AGENT_SRC"
fi

if [ "$DRY_RUN" = "1" ]; then
	log ""
	log "План (ничего не меняется):"
	log "  1. каталог      $INSTALL_DIR"
	if [ -n "$AGENT_SRC" ]; then
		log "  2. бинарник     $AGENT_SRC -> $INSTALL_DIR/aurora-agent"
	else
		log "  2. бинарник     остаётся прежний"
	fi
	[ -n "$AGENT_SHA" ] && log "     SHA-256      будет проверен"
	log "  3. токен        $INSTALL_DIR/agent.token (права 600)"
	log "  4. автозапуск   $INIT_DIR/$INIT_NAME"
	log "  5. порт         127.0.0.1:$PORT"
	[ "$WITH_TAILSCALE" = "1" ] && log "  6. tailscale    загрузка для $ARCH"
	[ "$TAILSCALE_SERVICE" = "1" ] && log "  7. tailscaled   автозапуск и Funnel на порт $PORT"
	[ "$HOSTS_FIX" = "1" ] && log "  8. /etc/hosts   адрес controlplane.tailscale.com"
	exit 0
fi

# Резервная копия до любых изменений.
backup_target="$(make_backup "$INSTALL_DIR")"
[ -n "$backup_target" ] && log "резервная копия: $backup_target"

mkdir -p "$INSTALL_DIR"
chmod 700 "$INSTALL_DIR" 2>/dev/null || true

if [ -n "$AGENT_SRC" ]; then
	if [ -n "$AGENT_SHA" ]; then
		actual="$(sha256_of "$AGENT_SRC" || true)"
		[ -n "$actual" ] || die "нет sha256sum или openssl: проверка суммы невозможна"
		if [ "$actual" != "$AGENT_SHA" ]; then
			die "контрольная сумма не совпадает: ожидали $AGENT_SHA, получили $actual"
		fi
		log "SHA-256 совпадает"
	else
		log "внимание: сумма не проверена (--sha256 не задан)"
	fi
	cp -f "$AGENT_SRC" "$INSTALL_DIR/aurora-agent"
	chmod 755 "$INSTALL_DIR/aurora-agent"
	log "бинарник установлен: $INSTALL_DIR/aurora-agent"
fi

TOKEN_CREATED="0"
if [ -n "$TOKEN_VALUE" ]; then
	printf '%s\n' "$TOKEN_VALUE" > "$INSTALL_DIR/agent.token"
	log "токен записан из аргумента"
elif [ -n "$TOKEN_FILE_SRC" ]; then
	[ -f "$TOKEN_FILE_SRC" ] || die "файл токена не найден: $TOKEN_FILE_SRC"
	cp -f "$TOKEN_FILE_SRC" "$INSTALL_DIR/agent.token"
	log "токен скопирован из файла"
elif [ -f "$INSTALL_DIR/agent.token" ]; then
	log "токен уже есть, оставлен прежний"
else
	new_token="$(random_token || true)"
	[ -n "$new_token" ] || die "не удалось создать токен: задайте --token"
	printf '%s\n' "$new_token" > "$INSTALL_DIR/agent.token"
	TOKEN_CREATED="1"
fi
chmod 600 "$INSTALL_DIR/agent.token"

init_script="$(write_init_script "$INIT_DIR" "$INSTALL_DIR" "$PORT" "$CONTROL_ARGS")"
log "автозапуск: $init_script"

if [ "$PLATFORM" = "openwrt" ]; then
	rc_dir="$(rc_dir_for)"
	mkdir -p "$rc_dir"
	ln -sf "../init.d/$INIT_NAME" "$rc_dir/$INIT_NAME" 2>/dev/null || true
	log "ссылка автозапуска: $rc_dir/$INIT_NAME"
fi

if [ "$TAILSCALE_SERVICE" = "1" ]; then
	ts_script="$(write_tailscaled_init "$INIT_DIR" "$INSTALL_DIR" "$PORT")"
	log "автозапуск tailscaled: $ts_script"
	if [ "$PLATFORM" = "openwrt" ]; then
		rc_dir="$(rc_dir_for)"
		ln -sf "../init.d/S98tailscaled-aurora" "$rc_dir/S98tailscaled-aurora" 2>/dev/null || true
	fi
fi

if [ "$HOSTS_FIX" = "1" ]; then
	apply_hosts_fix
fi

if [ "$WITH_TAILSCALE" = "1" ]; then
	[ -n "$TAILSCALE_SHA" ] || die "для --with-tailscale нужен --tailscale-sha256"
	[ -n "$TAILSCALE_VERSION" ] || die "для --with-tailscale нужен --tailscale-version"
	case "$ARCH" in
	aarch64) ts_arch="arm64" ;;
	armv7l) ts_arch="arm" ;;
	mipsel) ts_arch="mipsle" ;;
	mips) ts_arch="mips" ;;
	x86_64) ts_arch="amd64" ;;
	i386) ts_arch="386" ;;
	*) die "нет сборки tailscale для $ARCH" ;;
	esac
	pkg="tailscale_${TAILSCALE_VERSION}_${ts_arch}.tgz"
	url="$TAILSCALE_BASE/$pkg"
	fetch_dir="$INSTALL_DIR/tmp"
	mkdir -p "$fetch_dir"
	archive="$fetch_dir/$pkg"
	log "загрузка tailscale: $url"
	if command -v curl >/dev/null 2>&1; then
		curl -fL --max-time 300 -o "$archive" "$url" || die "не удалось скачать $url"
	elif command -v wget >/dev/null 2>&1; then
		wget -O "$archive" "$url" || die "не удалось скачать $url"
	else
		die "нет ни curl, ни wget: скачайте tailscale вручную"
	fi
	actual="$(sha256_of "$archive" || true)"
	[ -n "$actual" ] || die "нет sha256sum или openssl: проверить архив нельзя"
	if [ "$actual" != "$TAILSCALE_SHA" ]; then
		rm -f "$archive"
		die "сумма архива не совпадает: ожидали $TAILSCALE_SHA, получили $actual"
	fi
	log "SHA-256 архива совпадает"
	mkdir -p "$INSTALL_DIR/tailscale"
	if ! tar xzf "$archive" -C "$INSTALL_DIR/tailscale"; then
		die "не удалось распаковать $archive"
	fi
	rm -f "$archive"
	log "tailscale распакован в $INSTALL_DIR/tailscale"
	log "дальше: запустите tailscaled с --statedir и привяжите ключ (USER_GUIDE_RU.md, шаг 2)"
fi

log ""
log "Готово."
if [ "$TOKEN_CREATED" = "1" ]; then
	log "НОВЫЙ ТОКЕН (сохраните, второй раз не покажется):"
	log "  $(cat "$INSTALL_DIR/agent.token")"
	log ""
fi
log "Запуск:      $init_script start"
log "Проверка:    $init_script status"
log "Адрес:       127.0.0.1:$PORT (наружу только через Funnel)"
log "Дальше:      funnel --bg $PORT, затем адрес и токен в приложение"
exit 0
