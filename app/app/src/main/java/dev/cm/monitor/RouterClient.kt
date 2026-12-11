package dev.cm.monitor

import android.content.Context
import net.schmizz.sshj.SSHClient
import net.schmizz.sshj.transport.verification.HostKeyVerifier
import org.bouncycastle.jce.provider.BouncyCastleProvider
import java.security.KeyPairGenerator
import java.security.Security
import java.security.MessageDigest
import java.security.PublicKey
import java.util.Base64
import java.util.concurrent.TimeUnit
import java.util.concurrent.Executors
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicReference

class UntrustedHostKey(val fingerprint: String) : Exception("Требуется подтверждение ключа SSH")
class ChangedHostKey : Exception("Ключ роутера изменился. Подключение заблокировано.")
class SshShellTimeout(val stage: String, val frameStarted: Boolean = false) : Exception("SSH shell: превышено время ожидания ($stage)")

class RouterClient(private val context: Context) {
    companion object {
        // Android's built-in provider named BC can lack X25519.
        // SSHJ resolves BC by name; install the bundled full provider first.
        @Synchronized
        private fun prepareSshCrypto() {
            val current = Security.getProvider("BC")
            if (current != null &&
                runCatching { KeyPairGenerator.getInstance("X25519", current) }.isSuccess
            ) return

            Security.removeProvider("BC")
            val position = Security.insertProviderAt(BouncyCastleProvider(), 1)
            check(position > 0) { "Не удалось включить криптопровайдер SSH" }
            KeyPairGenerator.getInstance("X25519", "BC")
        }
    }
    private val store = context.getSharedPreferences("ssh_pins", Context.MODE_PRIVATE)
    // Intentionally constant: never concatenate user-supplied strings into shell commands.
    private val readOnlyCommand = """
        cm_service_age() {
            p="$1"
            case "${'$'}p" in ''|*[!0-9]*) printf '?'; return;; esac
            [ -r "/proc/${'$'}p/stat" ] || { printf '?'; return; }
            hz="$(getconf CLK_TCK 2>/dev/null)"
            case "${'$'}hz" in ''|*[!0-9]*|0) printf '?'; return;; esac
            # /proc/PID/stat field 22 is starttime. Remove comm in parentheses
            # first (it may contain spaces), then select field 20.
            start="$(sed 's/^.*) //' "/proc/${'$'}p/stat" 2>/dev/null | awk '{print $20}')"
            up="$(cut -d ' ' -f 1 /proc/uptime)"
            awk -v up="${'$'}up" -v start="${'$'}start" -v hz="${'$'}hz" 'BEGIN {
                if (up !~ /^[0-9]+([.][0-9]+)?$/ ||
                    start !~ /^[0-9]+$/ || hz !~ /^[0-9]+$/ || hz == 0) {
                    printf "?"; exit
                }
                age = up - start / hz
                if (age < 0 || age > up) printf "?"
                else printf "%.0f", int(age)
            }'
        }
        printf '\nUPTIME='; cut -d ' ' -f 1 /proc/uptime
        printf '\nMEMTOTAL='; awk '/^MemTotal:/{print $2}' /proc/meminfo
        printf '\nMEMAVAILABLE='; awk '/^MemAvailable:/{print $2}' /proc/meminfo
        printf '\nTEMP='; cat /sys/class/thermal/thermal_zone0/temp 2>/dev/null || echo 0
        printf '\nLOAD='; cut -d ' ' -f 1-3 /proc/loadavg
        printf '\nD2K='; if pidof d2kd >/dev/null 2>&1; then echo 1; else echo 0; fi
        printf '\nDOQ='; if pidof doqd >/dev/null 2>&1; then echo 1; else echo 0; fi
        printf '\nD2KPID='; pidof d2kd 2>/dev/null | awk '{print $1}'
        printf '\nDOQPID='; pidof doqd 2>/dev/null | awk '{print $1}'
        printf '\nD2KINIT='; if [ -f /opt/etc/init.d/S99d2k ]; then echo 1; else echo 0; fi
        printf '\nDOQINIT='; if [ -f /opt/etc/init.d/S56doqd ]; then echo 1; else echo 0; fi
        printf '\nD2KAGE='; cm_service_age "$(pidof d2kd 2>/dev/null | awk '{print $1}')"; printf '\n'
        printf '\nDOQAGE='; cm_service_age "$(pidof doqd 2>/dev/null | awk '{print $1}')"; printf '\n'
        printf '\nD2KINITX='; if [ -x /opt/etc/init.d/S99d2k ]; then echo 1; else echo 0; fi
        printf '\nDOQINITX='; if [ -x /opt/etc/init.d/S56doqd ]; then echo 1; else echo 0; fi
        printf '\nCPU='; awk 'NR==1 {idle=$5+$6; total=0; for(i=2;i<=NF;i++)total+=${'$'}i; printf "%.0f,%.0f\n", total, idle}' /proc/stat
        printf '\nNETRX='; awk 'NR>2 && $1 !~ /^lo:/ {gsub(/:/, "", $1); total += $2} END {printf "%.0f\n", total+0}' /proc/net/dev
        printf '\nNETTX='; awk 'NR>2 && $1 !~ /^lo:/ {gsub(/:/, "", $1); total += $10} END {printf "%.0f\n", total+0}' /proc/net/dev
        # Read only the default-route device. Summing all Linux interfaces
        # double-counts packets across VLAN, bridge and physical uplinks.
        cm_wan="$(awk 'NR>1 && $2=="00000000" && $1!="lo" &&
            $1 ~ /^[A-Za-z0-9_.-]+$/ && length($1)<=32 &&
            $7 ~ /^[0-9]+$/ {
            flags=tolower($4)
            # RTF_UP is bit 0 of the hexadecimal Flags column.
            # The final hex digit is odd exactly when the route is up.
            if (substr(flags, length(flags), 1) !~ /^[13579bdf]$/) next
            metric=$7+0
            if (!found || metric < best) {
                dev=$1; best=metric; found=1; ambiguous=0
            } else if (metric == best && $1 != dev) {
                ambiguous=1
            }
        } END { if (found && !ambiguous) print dev }' /proc/net/route 2>/dev/null)"
        printf '\nWANIF=%s\n' "${'$'}cm_wan"
        printf 'WANRX='; awk -v iface="${'$'}cm_wan" 'NR>2 {
            name=$1; sub(/:$/, "", name)
            if (iface != "" && name == iface) { printf "%.0f", $2; found=1; exit }
        } END { if (!found) printf "?" }' /proc/net/dev; printf '\n'
        printf 'WANTX='; awk -v iface="${'$'}cm_wan" 'NR>2 {
            name=$1; sub(/:$/, "", name)
            if (iface != "" && name == iface) { printf "%.0f", $10; found=1; exit }
        } END { if (!found) printf "?" }' /proc/net/dev; printf '\n'
        printf '\nSTORAGE='; df -k /opt 2>/dev/null | awk 'NR==2 {print $2","$4}'
    """.trimIndent()

    fun approve(host: String, port: Int, fingerprint: String) {
        store.edit().putString("$host:$port", fingerprint).apply()
    }

    /** Forget the host-key pin when its saved router profile is explicitly deleted. */
    fun forgetHost(host: String, port: Int) {
        store.edit().remove("$host:$port").commit()
    }
    private fun privateIpv4(host: String): Boolean {
        val parts = host.split(".").mapNotNull { it.toIntOrNull() }
        if (parts.size != 4 || parts.any { it !in 0..255 }) return false
        return parts[0] == 10 || (parts[0] == 172 && parts[1] in 16..31) ||
            (parts[0] == 192 && parts[1] == 168)
    }
    // KeeneticOS exposes "exec sh" as a CLI command. On some firmware builds,
    // an SSH exec channel forwards stdin to the resulting Linux shell.
    // Probe it first; keep interactive PTY as a separate fallback.
    private fun fetchViaExec(ssh: SSHClient): RouterSnapshot {
        ssh.startSession().use { session ->
            val cmd = session.exec("exec sh")
            cmd.use {
                val frameReader = SshTelemetryReader(cmd.inputStream.bufferedReader())
                val executor = Executors.newSingleThreadExecutor { runnable ->
                    Thread(runnable, "cm-ssh-exec").apply { isDaemon = true }
                }
                try {
                    val future = executor.submit<String> {
                        val script = listOf(
                            "printf '\\nCM_EXEC_BEGIN_4F21\\n'",
                            readOnlyCommand,
                            "printf '\\nCM_EXEC_END_4F21\\n'",
                            "exit"
                        ).joinToString("\n", postfix = "\n")
                        cmd.outputStream.write(script.toByteArray(Charsets.UTF_8))
                        cmd.outputStream.flush()
                        return@submit frameReader
                            .readFrame("CM_EXEC_BEGIN_4F21", "CM_EXEC_END_4F21")
                    }
                    val raw = SshReadDeadline.await(future, 8_000, { "SSH_EXEC_MODE" },
                        { frameReader.frameStarted }) { cmd.close() }
                    return RouterSnapshotParser.parse(raw)
                } finally {
                    SshReadDeadline.shutdown(executor)
                }
            }
        }
    }

    // Retain one authenticated SSH transport; open a fresh channel for each
    // telemetry sample. All operations are serialized and the transport is
    // never stored together with passwords or committed to GitHub.
    private var cachedTransport: SSHClient? = null
    private var cachedEndpoint: String? = null
    private var cachedMode: String? = null // "exec" or "pty"

    @Synchronized
    fun close() {
        val old = cachedTransport
        cachedTransport = null
        cachedEndpoint = null
        cachedMode = null
        runCatching { old?.disconnect() }
        runCatching { old?.close() }
    }

    private fun fetchViaPty(ssh: SSHClient): RouterSnapshot {
            ssh.startSession().use { session ->
                // KeeneticOS SSH initially opens its own CLI, not a POSIX shell.
                // The same "exec sh" command confirmed manually by the owner
                // enters the Linux BusyBox shell. This is read-only telemetry.
                session.allocateDefaultPTY()
                session.startShell().use { shell ->
                    val markerStart = "CM_SNAPSHOT_BEGIN_72F2"
                    val markerEnd = "CM_SNAPSHOT_END_72F2"
                    val readyMarker = "CM_LINUX_READY_72F2"
                    val reader = SshTelemetryReader(shell.inputStream.bufferedReader())
                    val step = AtomicReference("WAIT_LINUX_SHELL")
                    val taskExecutor = Executors.newSingleThreadExecutor { r ->
                        Thread(r, "cm-ssh-reader").apply { isDaemon = true }
                    }
                    try {
                        val work = taskExecutor.submit<String> {
                            val writer = shell.outputStream
                            fun send(line: String) {
                                writer.write((line + "\r").toByteArray(Charsets.UTF_8))
                                writer.flush()
                            }
                            // KeeneticOS can discard a paste sent during its CLI -> sh transition.
                            // Wait for a unique Linux-only marker before sending telemetry.
                            send("exec sh")
                            Thread.sleep(700)
                            send("printf '\\n$readyMarker\\n'")
                            var ready = false
                            while (!ready) {
                                val line = reader.readLine() ?: throw SshTelemetryFrameException(
                                    SshTelemetryFrameException.Reason.INCOMPLETE, reader.frameStarted)
                                val clean = line.replace("\r", "").trim()
                                if (clean.endsWith(readyMarker) && !clean.contains("printf")) ready = true
                            }
                            send("printf '\\n$markerStart\\n'")
                            // Each shell command must be a separate PTY input line.
                            // Do not paste one long command into the KeeneticOS CLI.
                            step.set("READ_LINUX_TELEMETRY")
                            readOnlyCommand.lineSequence().forEach { command ->
                                send(command)
                                Thread.sleep(20)
                            }
                            send("printf '\\n$markerEnd\\n'")
                            return@submit reader.readFrame(markerStart, markerEnd, allowPromptPrefix = true)
                        }
                        val output = SshReadDeadline.await(work, 22_000, { step.get() },
                            { reader.frameStarted }) { shell.close() }
                        return RouterSnapshotParser.parse(output)
                    } finally {
                        SshReadDeadline.shutdown(taskExecutor)
                    }
                }
            }
    }

    private fun openConnection(host: String, port: Int, username: String, password: String): SSHClient {
        val pinned = store.getString("$host:$port", null)
        var untrustedFingerprint: String? = null
        var changedKey = false
        val ssh = SSHClient()
        try {
            ssh.addHostKeyVerifier(object : HostKeyVerifier {
                override fun findExistingAlgorithms(hostname: String, port: Int): List<String> = emptyList()
                override fun verify(hostname: String, port: Int, key: PublicKey): Boolean {
                    val digest = MessageDigest.getInstance("SHA-256").digest(key.encoded)
                    val fingerprint = Base64.getEncoder().withoutPadding().encodeToString(digest)
                    if (pinned == null) {
                        untrustedFingerprint = fingerprint
                        return false
                    }
                    if (pinned != fingerprint) {
                        changedKey = true
                        return false
                    }
                    return true
                }
            })
            ssh.connectTimeout = 5000
            ssh.connect(host, port)
            ssh.authPassword(username, password)
            return ssh
        } catch (e: Exception) {
            runCatching { ssh.disconnect() }
            runCatching { ssh.close() }
            if (changedKey) throw ChangedHostKey()
            untrustedFingerprint?.let { throw UntrustedHostKey(it) }
            throw e
        }
    }

    // Reuse transport after a successful sample, reconnect only if the session
    // or channel becomes unusable. No overlapping requests are permitted.
    @Synchronized
    fun fetch(host: String, port: Int, username: String, password: String): RouterSnapshot {
        require(privateIpv4(host)) { "Укажи локальный IPv4 роутера" }
        require(port in 1..65535) { "Некорректный порт SSH" }
        require(username.isNotBlank()) { "Укажи имя пользователя" }
        val endpoint = "$host:$port:$username"
        if (cachedEndpoint != endpoint) close()
        prepareSshCrypto()
        for (attempt in 0..1) {
            val ssh = cachedTransport ?: openConnection(host, port, username, password).also {
                cachedTransport = it
                cachedEndpoint = endpoint
            }
            try {
                val mode = cachedMode
                if (mode == "exec") return fetchViaExec(ssh)
                if (mode == "pty") return fetchViaPty(ssh)
                // Probe only on a newly established transport. The mode that
                // works is reused on subsequent polls to avoid 8s failed probes.
                val execResult = runCatching { fetchViaExec(ssh) }
                if (execResult.isSuccess) {
                    cachedMode = "exec"
                    return execResult.getOrThrow()
                }
                // A framed response reached the parser: exec works; another mode
                // cannot repair malformed telemetry and would hide the actual error.
                execResult.exceptionOrNull()?.let { if (it is InterruptedException || it is RouterTelemetryException || SshTelemetryReader.failedAfterStart(it)) throw it }
                val result = fetchViaPty(ssh)
                cachedMode = "pty"
                return result
            } catch (e: Exception) {
                close()
                if (e is InterruptedException || Thread.currentThread().isInterrupted || attempt == 1) throw e
            }
        }
        error("SSH connection unavailable")
    }
}
