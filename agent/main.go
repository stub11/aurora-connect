// Aurora Agent — ограниченный API для домашнего роутера.
// Этап Э1: только чтение. Слушает loopback, наружу не смотрит.
package main

import (
	"crypto/subtle"
	"encoding/json"
	"flag"
	"fmt"
	"io"
	"log"
	"net"
	"net/http"
	"os"
	"os/signal"
	"path/filepath"
	"regexp"
	"sort"
	"strconv"
	"strings"
	"sync"
	"syscall"
	"time"
)

const (
	schemaVersion = 1
	agentVersion  = "0.5.0"
)

// token пуст — авторизация выключена (только для loopback и отладки).
// Читается и меняется под замком: ротация токена меняет его на ходу.
var (
	tokenMu   sync.RWMutex
	token     string
	tokenPath string // файл токена; пусто — ротация недоступна
)

func currentToken() string {
	tokenMu.RLock()
	defer tokenMu.RUnlock()
	return token
}

func setToken(value string) {
	tokenMu.Lock()
	token = value
	tokenMu.Unlock()
}

func authorized(r *http.Request) bool {
	expected := currentToken()
	if expected == "" {
		return true
	}
	got := r.Header.Get("X-Aurora-Token")
	if got == "" {
		return false
	}
	return subtle.ConstantTimeCompare([]byte(got), []byte(expected)) == 1
}

// limiter — простой счётчик запросов в скользящем окне.
//
// Ограничение общее, а не по адресу клиента: агент слушает только loopback, и
// Funnel приводит все внешние запросы к 127.0.0.1. Различать клиентов не по чему,
// поэтому лимит защищает и от перебора токена, и от перегрузки роутера.
type limiter struct {
	mu     sync.Mutex
	window time.Duration
	limit  int
	hits   []time.Time
}

func newLimiter(limit int, window time.Duration) *limiter {
	return &limiter{window: window, limit: limit}
}

// allow сообщает, можно ли принять запрос, и сколько ждать при отказе.
func (l *limiter) allow(at time.Time) (bool, time.Duration) {
	if l == nil || l.limit <= 0 {
		return true, 0
	}
	l.mu.Lock()
	defer l.mu.Unlock()
	cutoff := at.Add(-l.window)
	kept := l.hits[:0]
	for _, hit := range l.hits {
		if hit.After(cutoff) {
			kept = append(kept, hit)
		}
	}
	l.hits = kept
	if len(l.hits) >= l.limit {
		wait := l.hits[0].Add(l.window).Sub(at)
		if wait < 0 {
			wait = 0
		}
		return false, wait
	}
	l.hits = append(l.hits, at)
	return true, 0
}

type envelope struct {
	SchemaVersion int    `json:"schema_version"`
	SampledAt     string `json:"sampled_at"`
	Data          any    `json:"data,omitempty"`
	// Meta — служебные числа замера, без которых клиент не может посчитать
	// проценты сам (например, суммарные тики CPU для списка процессов).
	Meta  any    `json:"meta,omitempty"`
	Error string `json:"error,omitempty"`
}

func now() string { return time.Now().UTC().Format(time.RFC3339) }

func writeJSON(w http.ResponseWriter, data any, err error) {
	writeJSONMeta(w, data, nil, err)
}

func writeJSONMeta(w http.ResponseWriter, data, meta any, err error) {
	w.Header().Set("Content-Type", "application/json; charset=utf-8")
	w.Header().Set("Cache-Control", "no-store")
	if err != nil {
		// Ошибка обработчика остаётся на роутере: после сбоя должно быть что читать.
		log.Printf("ошибка обработчика: %v", err)
		w.WriteHeader(http.StatusInternalServerError)
		_ = json.NewEncoder(w).Encode(envelope{SchemaVersion: schemaVersion, SampledAt: now(), Error: err.Error()})
		return
	}
	_ = json.NewEncoder(w).Encode(envelope{SchemaVersion: schemaVersion, SampledAt: now(), Data: data, Meta: meta})
}

func writeJSONError(w http.ResponseWriter, code int, message string) {
	w.Header().Set("Content-Type", "application/json; charset=utf-8")
	w.Header().Set("Cache-Control", "no-store")
	w.WriteHeader(code)
	_ = json.NewEncoder(w).Encode(envelope{SchemaVersion: schemaVersion, SampledAt: now(), Error: message})
}

// ---------- аудит действий ----------
// Кольцевой буфер в памяти: кто, что, когда — без содержимого запросов.
// Токены, тела запросов и адреса клиентов сюда не попадают.

type auditEntry struct {
	At     string `json:"at"`
	Action string `json:"action"`
	Result string `json:"result"`
	Detail string `json:"detail,omitempty"`
}

const auditCapacity = 200

var (
	auditMu      sync.Mutex
	auditEntries []auditEntry
)

func recordAudit(action, result, detail string) {
	auditMu.Lock()
	defer auditMu.Unlock()
	auditEntries = append(auditEntries, auditEntry{
		At: now(), Action: action, Result: result, Detail: detail,
	})
	if len(auditEntries) > auditCapacity {
		auditEntries = auditEntries[len(auditEntries)-auditCapacity:]
	}
}

// auditSnapshot отдаёт новейшие записи первыми.
func auditSnapshot() []auditEntry {
	auditMu.Lock()
	defer auditMu.Unlock()
	out := make([]auditEntry, len(auditEntries))
	for i, entry := range auditEntries {
		out[len(auditEntries)-1-i] = entry
	}
	return out
}

// safePath урезает путь до безопасного вида: без параметров запроса и без тела.
func safePath(raw string) string {
	path := raw
	if i := strings.IndexByte(path, '?'); i >= 0 {
		path = path[:i]
	}
	if len(path) > 64 {
		path = path[:64]
	}
	out := make([]rune, 0, len(path))
	for _, r := range path {
		if r >= 0x20 && r < 0x7f {
			out = append(out, r)
		}
	}
	return string(out)
}

// ---------- отзыв доступа ----------

var (
	accessMu      sync.RWMutex
	accessRevoked bool
)

func isAccessRevoked() bool {
	accessMu.RLock()
	defer accessMu.RUnlock()
	return accessRevoked
}

// handleAccessRevoke выключает API до перезапуска агента.
//
// Это не остановка туннеля: Funnel продолжает отвечать, но данные больше не
// отдаются. Вернуть доступ можно только перезапуском агента на роутере, то есть
// с доступом к устройству, а не по сети.
func handleAccessRevoke(w http.ResponseWriter, r *http.Request) {
	if r.Method != http.MethodPost {
		writeJSONError(w, http.StatusMethodNotAllowed, "только POST")
		return
	}
	accessMu.Lock()
	accessRevoked = true
	accessMu.Unlock()
	recordAudit("access_revoke", "ok", "")
	writeJSON(w, map[string]any{"revoked": true}, nil)
}

func handleAudit(w http.ResponseWriter, r *http.Request) {
	writeJSON(w, auditSnapshot(), nil)
}

func readTrim(path string) (string, error) {
	b, err := os.ReadFile(path)
	if err != nil {
		return "", err
	}
	return strings.TrimSpace(string(b)), nil
}

// ---------- /api/status ----------

type statusData struct {
	AgentVersion string  `json:"agent_version"`
	Hostname     string  `json:"hostname"`
	Kernel       string  `json:"kernel"`
	UptimeSec    float64 `json:"uptime_seconds"`
	Load1        float64 `json:"load1"`
	Load5        float64 `json:"load5"`
	Load15       float64 `json:"load15"`
}

func handleStatus(w http.ResponseWriter, r *http.Request) {
	var d statusData
	d.AgentVersion = agentVersion
	d.Hostname, _ = os.Hostname()
	if v, err := readTrim("/proc/version"); err == nil {
		d.Kernel = v
	}
	if v, err := readTrim("/proc/uptime"); err == nil {
		if f := strings.Fields(v); len(f) > 0 {
			d.UptimeSec, _ = strconv.ParseFloat(f[0], 64)
		}
	}
	if v, err := readTrim("/proc/loadavg"); err == nil {
		if f := strings.Fields(v); len(f) >= 3 {
			d.Load1, _ = strconv.ParseFloat(f[0], 64)
			d.Load5, _ = strconv.ParseFloat(f[1], 64)
			d.Load15, _ = strconv.ParseFloat(f[2], 64)
		}
	}
	writeJSON(w, d, nil)
}

// ---------- /api/metrics ----------

type metricsData struct {
	MemTotalKB     int64   `json:"mem_total_kb"`
	MemAvailableKB int64   `json:"mem_available_kb"`
	MemUsedKB      int64   `json:"mem_used_kb"`
	Load1          float64 `json:"load1"`
	Load5          float64 `json:"load5"`
	Load15         float64 `json:"load15"`
	TempC          float64 `json:"temp_c"`
	TempAvailable  bool    `json:"temp_available"`
}

func parseMeminfo() map[string]int64 {
	out := map[string]int64{}
	v, err := readTrim("/proc/meminfo")
	if err != nil {
		return out
	}
	for _, line := range strings.Split(v, "\n") {
		f := strings.Fields(line)
		if len(f) < 2 {
			continue
		}
		key := strings.TrimSuffix(f[0], ":")
		n, err := strconv.ParseInt(f[1], 10, 64)
		if err == nil {
			out[key] = n
		}
	}
	return out
}

func readTemp() (float64, bool) {
	zones, err := filepath.Glob("/sys/class/thermal/thermal_zone*/temp")
	if err != nil {
		return 0, false
	}
	sort.Strings(zones)
	for _, z := range zones {
		v, err := readTrim(z)
		if err != nil {
			continue
		}
		milli, err := strconv.ParseFloat(v, 64)
		if err != nil || milli <= 0 {
			continue
		}
		return milli / 1000.0, true
	}
	return 0, false
}

func handleMetrics(w http.ResponseWriter, r *http.Request) {
	var d metricsData
	m := parseMeminfo()
	d.MemTotalKB = m["MemTotal"]
	d.MemAvailableKB = m["MemAvailable"]
	if d.MemAvailableKB == 0 {
		d.MemAvailableKB = m["MemFree"]
	}
	if d.MemTotalKB > 0 {
		d.MemUsedKB = d.MemTotalKB - d.MemAvailableKB
	}
	if v, err := readTrim("/proc/loadavg"); err == nil {
		if f := strings.Fields(v); len(f) >= 3 {
			d.Load1, _ = strconv.ParseFloat(f[0], 64)
			d.Load5, _ = strconv.ParseFloat(f[1], 64)
			d.Load15, _ = strconv.ParseFloat(f[2], 64)
		}
	}
	d.TempC, d.TempAvailable = readTemp()
	writeJSON(w, d, nil)
}

// ---------- /api/network ----------

type ifaceData struct {
	Name      string   `json:"name"`
	Up        bool     `json:"up"`
	Loopback  bool     `json:"loopback"`
	MAC       string   `json:"mac"`
	Addresses []string `json:"addresses"`
}

type networkData struct {
	Interfaces     []ifaceData `json:"interfaces"`
	DefaultGateway string      `json:"default_gateway"`
	DefaultIface   string      `json:"default_interface"`
}

func hexToIPv4(s string) string {
	v, err := strconv.ParseUint(s, 16, 32)
	if err != nil {
		return ""
	}
	return net.IPv4(byte(v), byte(v>>8), byte(v>>16), byte(v>>24)).String()
}

func defaultRoute() (gw, iface string) {
	v, err := readTrim("/proc/net/route")
	if err != nil {
		return "", ""
	}
	lines := strings.Split(v, "\n")
	for _, line := range lines[1:] {
		f := strings.Fields(line)
		if len(f) < 3 {
			continue
		}
		if f[1] != "00000000" {
			continue
		}
		g := hexToIPv4(f[2])
		if g == "" || g == "0.0.0.0" {
			continue
		}
		return g, f[0]
	}
	return "", ""
}

func handleNetwork(w http.ResponseWriter, r *http.Request) {
	ifaces, err := net.Interfaces()
	if err != nil {
		writeJSON(w, nil, err)
		return
	}
	out := make([]ifaceData, 0, len(ifaces))
	for _, i := range ifaces {
		d := ifaceData{Name: i.Name, Up: i.Flags&net.FlagUp != 0, Loopback: i.Flags&net.FlagLoopback != 0}
		if len(i.HardwareAddr) > 0 {
			d.MAC = i.HardwareAddr.String()
		}
		addrs, _ := i.Addrs()
		for _, a := range addrs {
			d.Addresses = append(d.Addresses, a.String())
		}
		out = append(out, d)
	}
	gw, ifc := defaultRoute()
	writeJSON(w, networkData{Interfaces: out, DefaultGateway: gw, DefaultIface: ifc}, nil)
}

// ---------- /api/clients ----------

type clientData struct {
	IP     string `json:"ip"`
	Device string `json:"device"`
	Flags  string `json:"flags"`
	// Name — имя устройства из аренды DHCP или /etc/hosts; пусто, если его нет.
	//
	// MAC-адрес намеренно не отдаётся: для списка «кто дома» он не нужен,
	// а это лишний идентификатор устройства (минимизация данных).
	Name string `json:"name,omitempty"`
}

// leaseNameFiles — текстовые файлы аренды, которые встречаются на Entware и OpenWrt.
// На Keenetic аренды лежат в бинарном конфиге NDM, поэтому имя может быть пустым:
// экран в этом случае честно пишет «имя неизвестно».
var leaseNameFiles = []string{
	"/tmp/dhcp.leases",
	"/var/lib/misc/dnsmasq.leases",
	"/opt/var/lib/misc/dnsmasq.leases",
	"/tmp/run/dhcp.leases",
}

// leaseNames собирает соответствие «IP → имя» из аренды и /etc/hosts.
func leaseNames() map[string]string {
	names := map[string]string{}
	for _, path := range leaseNameFiles {
		raw, err := readTrim(path)
		if err != nil {
			continue
		}
		for _, line := range strings.Split(raw, "\n") {
			f := strings.Fields(line)
			// Формат dnsmasq: <истекает> <mac> <ip> <имя> [clientid].
			if len(f) < 4 || f[3] == "*" {
				continue
			}
			if net.ParseIP(f[2]) == nil {
				continue
			}
			if _, seen := names[f[2]]; !seen {
				names[f[2]] = f[3]
			}
		}
	}
	if raw, err := readTrim("/etc/hosts"); err == nil {
		for _, line := range strings.Split(raw, "\n") {
			if i := strings.Index(line, "#"); i >= 0 {
				line = line[:i]
			}
			f := strings.Fields(line)
			if len(f) < 2 || net.ParseIP(f[0]) == nil {
				continue
			}
			if _, seen := names[f[0]]; !seen {
				names[f[0]] = f[1]
			}
		}
	}
	return names
}

func handleClients(w http.ResponseWriter, r *http.Request) {
	v, err := readTrim("/proc/net/arp")
	if err != nil {
		writeJSON(w, nil, err)
		return
	}
	names := leaseNames()
	out := []clientData{}
	lines := strings.Split(v, "\n")
	for _, line := range lines[1:] {
		f := strings.Fields(line)
		if len(f) < 4 {
			continue
		}
		if f[3] == "00:00:00:00:00:00" {
			continue
		}
		dev := ""
		if len(f) >= 6 {
			dev = f[5]
		}
		out = append(out, clientData{
			IP: f[0], Device: dev, Flags: f[2], Name: names[f[0]],
		})
	}
	sort.Slice(out, func(i, j int) bool { return out[i].IP < out[j].IP })
	writeJSON(w, out, nil)
}

// ---------- /api/services ----------

type serviceData struct {
	Name    string `json:"name"`
	Script  string `json:"script"`
	Enabled bool   `json:"enabled"`
	Running bool   `json:"running"`
	PIDs    []int  `json:"pids"`
}

func runningProcesses() map[string][]int {
	out := map[string][]int{}
	entries, err := os.ReadDir("/proc")
	if err != nil {
		return out
	}
	for _, e := range entries {
		if !e.IsDir() {
			continue
		}
		pid, err := strconv.Atoi(e.Name())
		if err != nil {
			continue
		}
		comm, err := readTrim("/proc/" + e.Name() + "/comm")
		if err != nil || comm == "" {
			continue
		}
		key := strings.ToLower(comm)
		out[key] = append(out[key], pid)
	}
	return out
}

func collectServices() ([]serviceData, error) {
	dir := "/opt/etc/init.d"
	entries, err := os.ReadDir(dir)
	if err != nil {
		return nil, err
	}
	procs := runningProcesses()
	out := []serviceData{}
	for _, e := range entries {
		name := e.Name()
		if !strings.HasPrefix(name, "S") || len(name) < 3 {
			continue
		}
		svc := strings.TrimLeft(name[1:], "0123456789")
		if svc == "" {
			continue
		}
		info, err := e.Info()
		if err != nil {
			continue
		}
		d := serviceData{
			Name:    svc,
			Script:  filepath.Join(dir, name),
			Enabled: info.Mode()&0o111 != 0,
			PIDs:    []int{},
		}
		low := strings.ToLower(svc)
		for comm, pids := range procs {
			if comm == low || strings.HasPrefix(comm, low) {
				d.PIDs = append(d.PIDs, pids...)
			}
		}
		sort.Ints(d.PIDs)
		d.Running = len(d.PIDs) > 0
		out = append(out, d)
	}
	sort.Slice(out, func(i, j int) bool { return out[i].Name < out[j].Name })
	return out, nil
}

func handleServices(w http.ResponseWriter, r *http.Request) {
	out, err := collectServices()
	writeJSON(w, out, err)
}

// ---------- /api/services/{name}/detail ----------
// Детали одной службы: PID, время работы, память, тики CPU, автозапуск и хвост лога.
// Всё только чтение: ни запуска, ни остановки, ни записи в файлы службы.

type serviceDetailData struct {
	Name      string   `json:"name"`
	Script    string   `json:"script"`
	Enabled   bool     `json:"enabled"`
	Running   bool     `json:"running"`
	PIDs      []int    `json:"pids"`
	MainPID   int      `json:"main_pid"`
	RSSKB     int64    `json:"rss_kb"`
	CPUTicks  int64    `json:"cpu_ticks"`
	UptimeSec int64    `json:"uptime_seconds"`
	LogPath   string   `json:"log_path"`
	LogTail   []string `json:"log_tail"`
}

// userHZ — как ядро считает тики для /proc/<pid>/stat. На этих платформах 100.
const userHZ = 100

const (
	serviceLogMaxBytes = 8192
	serviceLogMaxLines = 40
)

var (
	serviceNamePattern = regexp.MustCompile(`^[A-Za-z0-9_.-]{1,32}$`)
	// Секреты в логах не должны попадать на телефон даже случайно.
	secretPattern = regexp.MustCompile(`(?i)(token|auth-key|password|passwd|secret|api[_-]?key)(\s*[=:]\s*)[^\s"']+`)
	ansiPattern   = regexp.MustCompile(`\x1b\[[0-9;]*[A-Za-z]`)
)

// closestName выбирает ближайшее имя из списка: сначала точное совпадение,
// потом самое короткое из начинающихся с запроса.
func closestName(names []string, query string) (string, bool) {
	low := strings.ToLower(query)
	for _, n := range names {
		if strings.EqualFold(n, query) {
			return n, true
		}
	}
	best := ""
	found := false
	for _, n := range names {
		candidate := strings.ToLower(n)
		if !strings.HasPrefix(candidate, low) {
			continue
		}
		if !found || len(candidate) < len(best) {
			best = candidate
			found = true
		}
	}
	if !found {
		return "", false
	}
	// Возвращаем исходное написание, а не приведённое к нижнему регистру.
	for _, n := range names {
		if strings.EqualFold(n, best) {
			return n, true
		}
	}
	return best, true
}

func findService(name string) (serviceData, bool) {
	list, err := collectServices()
	if err != nil {
		return serviceData{}, false
	}
	names := make([]string, 0, len(list))
	byName := make(map[string]serviceData, len(list))
	for _, s := range list {
		names = append(names, s.Name)
		byName[strings.ToLower(s.Name)] = s
	}
	// Приложение просит «doq», а скрипты на роутере могут называться и «doqd»,
	// и «doq-web». Берём ближайшее имя: самое короткое из подходящих, иначе
	// вместо демона можно получить веб-панель с пустым логом.
	chosen, ok := closestName(names, name)
	if !ok {
		return serviceData{}, false
	}
	return byName[strings.ToLower(chosen)], true
}

// processStats читает тики CPU, RSS и время старта процесса.
func processStats(pid int) (cpuTicks, rssKB, startTicks int64, ok bool) {
	base := "/proc/" + strconv.Itoa(pid)
	stat, err := readTrim(base + "/stat")
	if err != nil {
		return 0, 0, 0, false
	}
	close := strings.LastIndex(stat, ")")
	if close < 0 || close+2 >= len(stat) {
		return 0, 0, 0, false
	}
	fields := strings.Fields(stat[close+2:])
	// После comm: state(0) ... utime(11), stime(12), ... starttime(19).
	if len(fields) < 20 {
		return 0, 0, 0, false
	}
	utime, _ := strconv.ParseInt(fields[11], 10, 64)
	stime, _ := strconv.ParseInt(fields[12], 10, 64)
	start, _ := strconv.ParseInt(fields[19], 10, 64)
	if statm, err := readTrim(base + "/statm"); err == nil {
		if f := strings.Fields(statm); len(f) >= 2 {
			pages, _ := strconv.ParseInt(f[1], 10, 64)
			rssKB = pages * 4 // страницы по 4 КБ
		}
	}
	return utime + stime, rssKB, start, true
}

func serviceLogPath(name string) string {
	candidates := []string{
		"/opt/var/log/" + name + ".log",
		"/opt/var/log/" + name + "/" + name + ".log",
		"/var/log/" + name + ".log",
		// На Cudy демоны D2K пишут в свой каталог: d2kd.log, d2kc.log.
		"/opt/d2k/log/" + name + ".log",
		"/opt/d2k/log/" + name + "d.log",
	}
	for _, p := range candidates {
		if st, err := os.Stat(p); err == nil && st.Mode().IsRegular() {
			return p
		}
	}
	return ""
}

// logPathFromCmdline берёт путь к логу из аргументов самого процесса.
//
// Самый надёжный источник: демон сам объявляет, куда пишет (`--log /opt/d2k/log/d2kd.log`).
// Путь принимается только абсолютный, короткий и существующий — чтобы ответ
// не превратился в способ прочитать произвольный файл.
func logPathFromCmdline(pid int) string {
	if pid <= 0 {
		return ""
	}
	raw, err := os.ReadFile("/proc/" + strconv.Itoa(pid) + "/cmdline")
	if err != nil {
		return ""
	}
	args := strings.Split(string(raw), "\x00")
	for i, arg := range args {
		path := ""
		if arg == "--log" && i+1 < len(args) {
			path = args[i+1]
		} else if strings.HasPrefix(arg, "--log=") {
			path = strings.TrimPrefix(arg, "--log=")
		}
		if path == "" || len(path) > 200 || !strings.HasPrefix(path, "/") {
			continue
		}
		if st, err := os.Stat(path); err == nil && st.Mode().IsRegular() {
			return path
		}
	}
	return ""
}

// tailFile возвращает последние строки файла, не читая его целиком.
func tailFile(path string, maxBytes int64, maxLines int) []string {
	f, err := os.Open(path)
	if err != nil {
		return []string{}
	}
	defer f.Close()
	st, err := f.Stat()
	if err != nil {
		return []string{}
	}
	offset := st.Size() - maxBytes
	if offset < 0 {
		offset = 0
	}
	if _, err := f.Seek(offset, io.SeekStart); err != nil {
		return []string{}
	}
	raw, err := io.ReadAll(f)
	if err != nil {
		return []string{}
	}
	lines := strings.Split(string(raw), "\n")
	if offset > 0 && len(lines) > 0 {
		lines = lines[1:] // первая строка обрезана посередине
	}
	if len(lines) > maxLines {
		lines = lines[len(lines)-maxLines:]
	}
	out := make([]string, 0, len(lines))
	for _, line := range lines {
		clean := strings.TrimRight(ansiPattern.ReplaceAllString(line, ""), "\r")
		clean = strings.Map(func(r rune) rune {
			if r == '\t' || r >= 0x20 {
				return r
			}
			return -1
		}, clean)
		if strings.TrimSpace(clean) == "" {
			continue
		}
		out = append(out, secretPattern.ReplaceAllString(clean, "$1$2***"))
	}
	return out
}

func handleServiceDetail(w http.ResponseWriter, r *http.Request) {
	rest := strings.TrimPrefix(r.URL.Path, "/api/services/")
	name, action, found := strings.Cut(rest, "/")
	if !found || action != "detail" || !serviceNamePattern.MatchString(name) {
		writeJSONError(w, http.StatusNotFound, "not found")
		return
	}
	svc, ok := findService(name)
	if !ok {
		writeJSONError(w, http.StatusNotFound, "служба не найдена")
		return
	}
	d := serviceDetailData{
		Name:    svc.Name,
		Script:  svc.Script,
		Enabled: svc.Enabled,
		Running: svc.Running,
		PIDs:    svc.PIDs,
		LogTail: []string{},
	}
	if d.PIDs == nil {
		d.PIDs = []int{}
	}
	if len(d.PIDs) > 0 {
		d.MainPID = d.PIDs[0]
		if ticks, rss, start, ok := processStats(d.MainPID); ok {
			d.CPUTicks = ticks
			d.RSSKB = rss
			if v, err := readTrim("/proc/uptime"); err == nil {
				if f := strings.Fields(v); len(f) > 0 {
					uptime, _ := strconv.ParseFloat(f[0], 64)
					started := float64(start) / userHZ
					if age := uptime - started; age > 0 {
						d.UptimeSec = int64(age)
					}
				}
			}
		}
	}
	if d.LogPath = logPathFromCmdline(d.MainPID); d.LogPath == "" {
		d.LogPath = serviceLogPath(svc.Name)
	}
	if d.LogPath != "" {
		d.LogTail = tailFile(d.LogPath, serviceLogMaxBytes, serviceLogMaxLines)
	}
	total, _ := cpuTicks()
	writeJSONMeta(w, d, map[string]int64{"cpu_total_ticks": total}, nil)
}

// ---------- /api/telemetry ----------
// Один ответ со всем, что нужно приложению CM Aurora для его существующих экранов.

type telemetryData struct {
	UptimeSeconds      float64       `json:"uptime_seconds"`
	MemTotalKB         int64         `json:"mem_total_kb"`
	MemAvailableKB     int64         `json:"mem_available_kb"`
	TempC              *float64      `json:"temp_c"`
	Load               string        `json:"load"`
	CPUTotalTicks      int64         `json:"cpu_total_ticks"`
	CPUIDleTicks       int64         `json:"cpu_idle_ticks"`
	NetRxBytes         int64         `json:"net_rx_bytes"`
	NetTxBytes         int64         `json:"net_tx_bytes"`
	StorageTotalKB     int64         `json:"storage_total_kb"`
	StorageAvailableKB int64         `json:"storage_available_kb"`
	WanInterface       string        `json:"wan_interface"`
	WanRxBytes         int64         `json:"wan_rx_bytes"`
	WanTxBytes         int64         `json:"wan_tx_bytes"`
	Services           []serviceData `json:"services"`
}

func readInt64(path string) int64 {
	v, err := readTrim(path)
	if err != nil {
		return 0
	}
	n, err := strconv.ParseInt(v, 10, 64)
	if err != nil {
		return 0
	}
	return n
}

func cpuTicks() (total, idle int64) {
	v, err := readTrim("/proc/stat")
	if err != nil {
		return 0, 0
	}
	for _, line := range strings.Split(v, "\n") {
		if !strings.HasPrefix(line, "cpu ") {
			continue
		}
		fields := strings.Fields(line)
		if len(fields) < 5 {
			return 0, 0
		}
		for i, s := range fields[1:] {
			n, err := strconv.ParseInt(s, 10, 64)
			if err != nil {
				continue
			}
			total += n
			if i == 3 || i == 4 { // idle + iowait
				idle += n
			}
		}
		break
	}
	return total, idle
}

func netCounters() (rx, tx int64) {
	paths, err := filepath.Glob("/sys/class/net/*/statistics/rx_bytes")
	if err != nil {
		return 0, 0
	}
	for _, p := range paths {
		parts := strings.Split(p, "/")
		if len(parts) < 5 || parts[4] == "lo" {
			continue
		}
		rx += readInt64(p)
		tx += readInt64(strings.Replace(p, "rx_bytes", "tx_bytes", 1))
	}
	return rx, tx
}

// storageKB объявлена в statfs_linux.go: на не-Linux сборке она возвращает нули,
// чтобы агент можно было собрать и прогнать локально на ПК для проверки API.

func handleTelemetry(w http.ResponseWriter, r *http.Request) {
	var d telemetryData
	if v, err := readTrim("/proc/uptime"); err == nil {
		if f := strings.Fields(v); len(f) > 0 {
			d.UptimeSeconds, _ = strconv.ParseFloat(f[0], 64)
		}
	}
	mem := parseMeminfo()
	d.MemTotalKB = mem["MemTotal"]
	d.MemAvailableKB = mem["MemAvailable"]
	if d.MemAvailableKB == 0 {
		d.MemAvailableKB = mem["MemFree"]
	}
	if t, ok := readTemp(); ok {
		d.TempC = &t
	}
	if v, err := readTrim("/proc/loadavg"); err == nil {
		if f := strings.Fields(v); len(f) >= 3 {
			d.Load = strings.Join(f[:3], " ")
		}
	}
	d.CPUTotalTicks, d.CPUIDleTicks = cpuTicks()
	d.NetRxBytes, d.NetTxBytes = netCounters()
	d.StorageTotalKB, d.StorageAvailableKB = storageKB("/opt")
	gw, iface := defaultRoute()
	_ = gw
	if iface != "" {
		d.WanInterface = iface
		d.WanRxBytes = readInt64("/sys/class/net/" + iface + "/statistics/rx_bytes")
		d.WanTxBytes = readInt64("/sys/class/net/" + iface + "/statistics/tx_bytes")
	}
	services, err := collectServices()
	if err != nil {
		writeJSON(w, nil, err)
		return
	}
	d.Services = services
	writeJSON(w, d, nil)
}

// ---------- /api/processes ----------
// Один проход по /proc: без вызовов внешних утилит, без хранения истории.

type processData struct {
	PID      int    `json:"pid"`
	Name     string `json:"name"`
	CPUTicks int64  `json:"cpu_ticks"`
	RSSKB    int64  `json:"rss_kb"`
}

func collectProcesses(limit int) []processData {
	entries, err := os.ReadDir("/proc")
	if err != nil {
		return nil
	}
	out := make([]processData, 0, 64)
	for _, e := range entries {
		if !e.IsDir() {
			continue
		}
		pid, err := strconv.Atoi(e.Name())
		if err != nil {
			continue
		}
		base := "/proc/" + e.Name()
		stat, err := readTrim(base + "/stat")
		if err != nil {
			continue
		}
		// comm в скобках может содержать пробелы — берём хвост после последней ')'
		close := strings.LastIndex(stat, ")")
		if close < 0 || close+2 >= len(stat) {
			continue
		}
		name := ""
		if open := strings.Index(stat, "("); open >= 0 && open < close {
			name = stat[open+1 : close]
		}
		fields := strings.Fields(stat[close+2:])
		if len(fields) < 13 {
			continue
		}
		// utime (14) и stime (15) в /proc/pid/stat; здесь смещение 11 и 12
		utime, _ := strconv.ParseInt(fields[11], 10, 64)
		stime, _ := strconv.ParseInt(fields[12], 10, 64)
		rssPages := readInt64(base + "/statm")
		_ = rssPages
		var rssKB int64
		if statm, err := readTrim(base + "/statm"); err == nil {
			if f := strings.Fields(statm); len(f) >= 2 {
				pages, _ := strconv.ParseInt(f[1], 10, 64)
				rssKB = pages * 4 // страницы по 4 КБ на этом ядре
			}
		}
		if name == "" {
			continue
		}
		out = append(out, processData{PID: pid, Name: name, CPUTicks: utime + stime, RSSKB: rssKB})
	}
	sort.Slice(out, func(i, j int) bool { return out[i].CPUTicks > out[j].CPUTicks })
	if limit > 0 && len(out) > limit {
		out = out[:limit]
	}
	return out
}

func handleProcesses(w http.ResponseWriter, r *http.Request) {
	// По умолчанию отдаём весь список: приложению нужны все процессы, чтобы
	// честно посчитать долю CPU по разнице двух замеров, как это делает top.
	limit := 200
	if v := r.URL.Query().Get("limit"); v != "" {
		if n, err := strconv.Atoi(v); err == nil && n > 0 && n <= 500 {
			limit = n
		}
	}
	total, _ := cpuTicks()
	list := collectProcesses(limit)
	if list == nil {
		// Пустой массив, а не null: клиент должен видеть «процессов нет»,
		// а не разбирать отсутствующее поле.
		list = []processData{}
	}
	writeJSONMeta(w, list, map[string]int64{"cpu_total_ticks": total}, nil)
}

// ---------- ротация токена ----------
// Одна операция из приложения: новый токен записывается в файл агента и сразу
// начинает действовать. Старый токен перестаёт работать в тот же момент.

type rotateRequest struct {
	NewToken string `json:"new_token"`
}

// validToken проверяет форму нового токена: длина и только печатные ASCII.
// Слишком короткий токен обесценивает всю схему, а перевод строки сломал бы файл.
func validToken(value string) bool {
	if len(value) < 24 || len(value) > 200 {
		return false
	}
	for _, r := range value {
		if r < 0x21 || r > 0x7e {
			return false
		}
	}
	return true
}

// writeTokenFile пишет токен атомарно: сначала временный файл с правами 600,
// потом переименование. Агент не останется с полузаписанным токеном.
func writeTokenFile(path, value string) error {
	dir := filepath.Dir(path)
	temp, err := os.CreateTemp(dir, ".agent-token-*")
	if err != nil {
		return err
	}
	name := temp.Name()
	defer os.Remove(name)
	if _, err := temp.WriteString(value + "\n"); err != nil {
		temp.Close()
		return err
	}
	if err := temp.Sync(); err != nil {
		temp.Close()
		return err
	}
	if err := temp.Close(); err != nil {
		return err
	}
	if err := os.Chmod(name, 0o600); err != nil {
		return err
	}
	return os.Rename(name, path)
}

func handleRotateToken(w http.ResponseWriter, r *http.Request) {
	if r.Method != http.MethodPost {
		writeJSONError(w, http.StatusMethodNotAllowed, "только POST")
		return
	}
	if tokenPath == "" {
		writeJSONError(w, http.StatusBadRequest, "агент запущен без файла токена")
		return
	}
	var req rotateRequest
	if err := json.NewDecoder(io.LimitReader(r.Body, 4096)).Decode(&req); err != nil {
		writeJSONError(w, http.StatusBadRequest, "тело запроса не JSON")
		return
	}
	if !validToken(req.NewToken) {
		writeJSONError(w, http.StatusBadRequest,
			"токен должен быть от 24 до 200 печатных символов без пробелов")
		return
	}
	tokenMu.Lock()
	defer tokenMu.Unlock()
	if err := writeTokenFile(tokenPath, req.NewToken); err != nil {
		writeJSONError(w, http.StatusInternalServerError, "не удалось записать файл токена")
		return
	}
	token = req.NewToken
	// Сам токен в ответ не попадает: только факт и длина.
	writeJSON(w, map[string]any{"rotated": true, "length": len(req.NewToken)}, nil)
}

// gate — общая проверка перед любым запросом: отзыв доступа, токен, лимиты.
//
// Вынесено из main, чтобы правила проверялись тестами, а не только на устройстве.
func gate(next http.Handler, requests, authFailures *limiter) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		nowAt := time.Now()
		if !authorized(r) {
			// Перебор токена упирается в отдельный лимит неудач.
			if ok, wait := authFailures.allow(nowAt); !ok {
				recordAudit("rate_limit", "denied", "auth")
				w.Header().Set("Retry-After", strconv.Itoa(int(wait.Seconds())+1))
				writeJSONError(w, http.StatusTooManyRequests, "слишком много попыток входа")
				return
			}
			recordAudit("auth_fail", "denied", safePath(r.URL.Path))
			w.Header().Set("Content-Type", "application/json; charset=utf-8")
			w.WriteHeader(http.StatusUnauthorized)
			_, _ = w.Write([]byte(`{"error":"unauthorized"}`))
			return
		}
		// Отозванный доступ действует до перезапуска агента: по сети его не вернуть.
		if isAccessRevoked() {
			writeJSONError(w, http.StatusForbidden, "доступ отозван до перезапуска агента")
			return
		}
		// Общий лимит защищает роутер от нагрузки, в том числе от приложения,
		// которое опрашивает слишком часто.
		if ok, wait := requests.allow(nowAt); !ok {
			recordAudit("rate_limit", "denied", safePath(r.URL.Path))
			w.Header().Set("Retry-After", strconv.Itoa(int(wait.Seconds())+1))
			writeJSONError(w, http.StatusTooManyRequests, "превышен лимит запросов")
			return
		}
		next.ServeHTTP(w, r)
	})
}

// ---------- журнал с ротацией ----------
// Файл лога не должен расти бесконечно: при достижении предела он сдвигается
// в .1, .1 в .2 и так далее. Старые копии за пределами -log-backups удаляются.

type rotatingLog struct {
	mu      sync.Mutex
	path    string
	maxSize int64
	backups int
	file    *os.File
	size    int64
}

func openRotatingLog(path string, maxSize int64, backups int) (*rotatingLog, error) {
	r := &rotatingLog{path: path, maxSize: maxSize, backups: backups}
	if err := r.reopen(); err != nil {
		return nil, err
	}
	return r, nil
}

func (r *rotatingLog) reopen() error {
	f, err := os.OpenFile(r.path, os.O_CREATE|os.O_APPEND|os.O_WRONLY, 0o600)
	if err != nil {
		return err
	}
	info, err := f.Stat()
	if err != nil {
		f.Close()
		return err
	}
	r.file = f
	r.size = info.Size()
	return nil
}

func (r *rotatingLog) Write(p []byte) (int, error) {
	r.mu.Lock()
	defer r.mu.Unlock()
	if r.file == nil {
		return 0, io.ErrClosedPipe
	}
	if r.maxSize > 0 && r.size+int64(len(p)) > r.maxSize {
		r.rotate()
	}
	n, err := r.file.Write(p)
	r.size += int64(n)
	return n, err
}

// rotate вызывается под замком: сдвигает файлы и начинает новый.
func (r *rotatingLog) rotate() {
	if r.file != nil {
		r.file.Close()
		r.file = nil
	}
	if r.backups > 0 {
		oldest := fmt.Sprintf("%s.%d", r.path, r.backups)
		os.Remove(oldest)
		for i := r.backups - 1; i >= 1; i-- {
			os.Rename(fmt.Sprintf("%s.%d", r.path, i), fmt.Sprintf("%s.%d", r.path, i+1))
		}
		os.Rename(r.path, r.path+".1")
	} else {
		os.Remove(r.path)
	}
	if err := r.reopen(); err != nil {
		r.file = nil
	}
}

func (r *rotatingLog) Close() {
	r.mu.Lock()
	defer r.mu.Unlock()
	if r.file != nil {
		r.file.Close()
		r.file = nil
	}
}

// ---------- /api/logs ----------

// logFilePath заполняется в main: пусто — агент запущен без файла лога.
var logFilePath string

func handleLogs(w http.ResponseWriter, r *http.Request) {
	if logFilePath == "" {
		writeJSONError(w, http.StatusBadRequest, "агент запущен без файла лога")
		return
	}
	lines := 60
	if v := r.URL.Query().Get("lines"); v != "" {
		if n, err := strconv.Atoi(v); err == nil && n > 0 && n <= 200 {
			lines = n
		}
	}
	tail := tailFile(logFilePath, 16384, lines)
	if tail == nil {
		tail = []string{}
	}
	writeJSON(w, tail, nil)
}

// ---------- запуск ----------

func main() {
	bind := flag.String("bind", "127.0.0.1:18080", "адрес прослушивания")
	logfile := flag.String("logfile", "", "файл лога (пусто — stderr)")
	tokenFile := flag.String("token-file", "", "файл с токеном (пусто — без авторизации)")
	rateLimit := flag.Int("rate-limit", 120, "запросов в минуту со всех клиентов (0 — без лимита)")
	authLimit := flag.Int("auth-limit", 10, "неудачных попыток входа в минуту (0 — без лимита)")
	logMaxKB := flag.Int("log-max-kb", 256, "предел файла лога в КБ до ротации (0 — без ротации)")
	logBackups := flag.Int("log-backups", 2, "сколько копий лога хранить при ротации")
	// Управление роутером выключено по умолчанию: агент остаётся только для
	// чтения, пока владелец явно не поднимет уровень доступа.
	controlLevelFlag := flag.String("control-level", "readonly",
		"уровень управления: readonly|safe|config|full")
	allowControl := flag.Bool("allow-control", false,
		"устаревший синоним -control-level full")
	flag.Parse()
	level, levelErr := parseControlLevel(*controlLevelFlag)
	if levelErr != nil {
		log.Fatalf("%v", levelErr)
	}
	if *allowControl && level < levelFull {
		level = levelFull
	}
	controlLevel.Store(int32(level))

	if *tokenFile != "" {
		raw, err := os.ReadFile(*tokenFile)
		if err != nil {
			log.Fatalf("токен не прочитан: %v", err)
		}
		value := strings.TrimSpace(string(raw))
		if value == "" {
			log.Fatalf("файл токена пуст")
		}
		// Токен передаётся заголовком, а в заголовке допустим только печатный
		// ASCII. Пробел или не-ASCII символ сделали бы агент недоступным, и
		// узнать об этом было бы нечем.
		for _, r := range value {
			if r < 0x21 || r > 0x7e {
				log.Fatalf("токен содержит недопустимый символ (пробел, перевод строки " +
					"или не-ASCII): такой токен нельзя передать заголовком")
			}
		}
		if !validToken(value) {
			// Короткий токен не запрещаем: так уже настроены работающие агенты.
			log.Printf("внимание: длина токена %d, рекомендуется 24-200 символов", len(value))
		}
		setToken(value)
		tokenPath = *tokenFile
	}

	requests := newLimiter(*rateLimit, time.Minute)
	authFailures := newLimiter(*authLimit, time.Minute)

	if *logfile != "" {
		rotated, err := openRotatingLog(*logfile, int64(*logMaxKB)*1024, *logBackups)
		if err != nil {
			log.Fatalf("лог не открыт: %v", err)
		}
		log.SetOutput(rotated)
		logFilePath = *logfile
	}

	mux := http.NewServeMux()
	mux.HandleFunc("/api/status", handleStatus)
	mux.HandleFunc("/api/metrics", handleMetrics)
	mux.HandleFunc("/api/network", handleNetwork)
	mux.HandleFunc("/api/clients", handleClients)
	mux.HandleFunc("/api/services", handleServices)
	mux.HandleFunc("/api/services/", handleServiceDetail)
	mux.HandleFunc("/api/telemetry", handleTelemetry)
	mux.HandleFunc("/api/processes", handleProcesses)
	mux.HandleFunc("/api/token/rotate", handleRotateToken)
	mux.HandleFunc("/api/audit", handleAudit)
	mux.HandleFunc("/api/logs", handleLogs)
	mux.HandleFunc("/api/access/revoke", handleAccessRevoke)
	// Возможности агента: приложение строит интерфейс по этому ответу.
	mux.HandleFunc("/api/capabilities", handleCapabilities)
	// Управление роутером: требует уровня -control-level и подтверждения в запросе.
	mux.HandleFunc("/api/dns", handleDns)
	mux.HandleFunc("/api/dns/servers", handleDnsServers)
	mux.HandleFunc("/api/dns/servers/delete", handleDnsServersDelete)
	mux.HandleFunc("/api/dns/doh", handleDoh)
	mux.HandleFunc("/api/router/reboot", handleRouterReboot)
	mux.HandleFunc("/", func(w http.ResponseWriter, r *http.Request) {
		w.Header().Set("Content-Type", "application/json; charset=utf-8")
		w.WriteHeader(http.StatusNotFound)
		_, _ = w.Write([]byte(`{"error":"not found"}`))
	})

	srv := &http.Server{
		Addr:              *bind,
		Handler:           gate(mux, requests, authFailures),
		ReadHeaderTimeout: 5 * time.Second,
		ReadTimeout:       15 * time.Second,
		WriteTimeout:      30 * time.Second,
	}

	sig := make(chan os.Signal, 1)
	signal.Notify(sig, syscall.SIGTERM, syscall.SIGINT)
	go func() {
		<-sig
		_ = srv.Close()
	}()

	log.Printf("aurora-agent %s слушает %s", agentVersion, *bind)
	log.Printf("уровень управления: %s (readonly|safe|config|full)", levelName(level))
	if level == levelReadonly {
		log.Printf("управление роутером выключено: агент только читает")
	}
	if err := srv.ListenAndServe(); err != nil && err != http.ErrServerClosed {
		log.Fatalf("остановлен: %v", err)
	}
}
