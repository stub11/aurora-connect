package dev.cm.monitor

/** A point-in-time reading of a local router. Counter values are cumulative. */
data class RouterSnapshot(
    val uptimeSeconds: Double,
    val memoryTotalKb: Long,
    val memoryAvailableKb: Long,
    val temperatureC: Double?,
    val loadAverage: String,
    val d2kRunning: Boolean,
    val doqRunning: Boolean,
    val cpuTotalTicks: Long,
    val cpuIdleTicks: Long,
    val networkRxBytes: Long,
    val networkTxBytes: Long,
    val storageTotalKb: Long,
    val storageAvailableKb: Long,
    /** Свободное место пришло от роутера; без него объём считать нельзя. */
    val storageAvailableKnown: Boolean = true,
    val raw: String,
    val d2kPid: Int? = null,
    val doqPid: Int? = null,
    val d2kInitPresent: Boolean? = null,
    val doqInitPresent: Boolean? = null,
    val memoryAvailableKnown: Boolean = true,
    val d2kServiceUptimeSeconds: Long? = null,
    val doqServiceUptimeSeconds: Long? = null,
    val d2kInitExecutable: Boolean? = null,
    val doqInitExecutable: Boolean? = null,
    val wanInterface: String? = null,
    val wanRxBytes: Long? = null,
    val wanTxBytes: Long? = null
) {
    val memoryUsedPercent: Double
        get() = if (memoryTotalKb <= 0) 0.0 else
            (100.0 * (memoryTotalKb - memoryAvailableKb) / memoryTotalKb).coerceIn(0.0, 100.0)
}

class RouterTelemetryException(val missingFields: List<String>) :
    IllegalArgumentException("SSH shell не вернул корректные поля Linux: " + missingFields.joinToString(", "))

object RouterSnapshotParser {
    fun parse(raw: String): RouterSnapshot {
        val entries = raw.lineSequence().mapNotNull { line ->
            val index = line.indexOf('=')
            if (index < 1) null else line.substring(0, index).trim() to
                line.substring(index + 1).trim()
        }.toList()
        val map = entries.toMap()
        val counts = entries.groupingBy { it.first }.eachCount()

        val uptime = map["UPTIME"]?.toDoubleOrNull()
        val memory = map["MEMTOTAL"]?.toLongOrNull()
        val cpu = map["CPU"]?.split(',', limit = 2)
        val cpuTotal = cpu?.getOrNull(0)?.toLongOrNull()
        val cpuIdle = cpu?.getOrNull(1)?.toLongOrNull()
        val missing = buildList {
            if (uptime == null || !uptime.isFinite() || uptime < 0 || counts["UPTIME"] != 1) add("UPTIME")
            if (memory == null || memory <= 0 || counts["MEMTOTAL"] != 1) add("MEMTOTAL")
            if (counts["CPU"] != 1 || cpuTotal == null || cpuTotal <= 0 ||
                cpuIdle == null || cpuIdle < 0 || cpuIdle > cpuTotal
            ) add("CPU")
        }
        if (missing.isNotEmpty()) throw RouterTelemetryException(missing)
        val safeUptime = requireNotNull(uptime)
        val safeMemory = requireNotNull(memory)
        val safeCpuTotal = requireNotNull(cpuTotal)
        val safeCpuIdle = requireNotNull(cpuIdle)
        val parsedAvailable = map["MEMAVAILABLE"]?.toLongOrNull()
        val availableKnown = parsedAvailable != null && parsedAvailable >= 0L
        val available = parsedAvailable?.takeIf { it >= 0L }?.coerceAtMost(safeMemory) ?: 0L
        val storage = map["STORAGE"]?.split(',', limit = 2)
        val storageTotal = storage?.getOrNull(0)?.toLongOrNull()?.coerceAtLeast(0) ?: 0L
        val storageFreeRaw = storage?.getOrNull(1)?.toLongOrNull()
        val storageFree = storageFreeRaw?.coerceIn(0L, storageTotal) ?: 0L
        val storageFreeKnown = storageFreeRaw != null && storageTotal > 0L
        val temperature = map["TEMP"]?.toDoubleOrNull()?.takeIf { it > 0 }
            ?.let { if (it >= 1000) it / 1000 else it }?.takeIf { it in -40.0..150.0 }

        return RouterSnapshot(
            uptimeSeconds = safeUptime,
            memoryTotalKb = safeMemory,
            memoryAvailableKb = available,
            memoryAvailableKnown = availableKnown,
            temperatureC = temperature,
            loadAverage = map["LOAD"].orEmpty(),
            d2kRunning = map["D2K"] == "1",
            doqRunning = map["DOQ"] == "1",
            cpuTotalTicks = safeCpuTotal,
            cpuIdleTicks = safeCpuIdle,
            networkRxBytes = map["NETRX"]?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
            networkTxBytes = map["NETTX"]?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
            storageTotalKb = storageTotal,
            storageAvailableKb = storageFree,
            storageAvailableKnown = storageFreeKnown,
            raw = raw,
            d2kPid = map["D2KPID"]?.trim()?.toIntOrNull()?.takeIf { it > 0 },
            doqPid = map["DOQPID"]?.trim()?.toIntOrNull()?.takeIf { it > 0 },
            d2kInitPresent = map["D2KINIT"]?.let { when (it) { "1" -> true; "0" -> false; else -> null } },
            doqInitPresent = map["DOQINIT"]?.let { when (it) { "1" -> true; "0" -> false; else -> null } },
            d2kServiceUptimeSeconds = map["D2KAGE"]?.toLongOrNull()?.takeIf {
                map["D2K"] == "1" && (map["D2KPID"]?.toIntOrNull() ?: 0) > 0 &&
                    it >= 0 && it <= safeUptime.toLong() + 1
            },
            doqServiceUptimeSeconds = map["DOQAGE"]?.toLongOrNull()?.takeIf {
                map["DOQ"] == "1" && (map["DOQPID"]?.toIntOrNull() ?: 0) > 0 &&
                    it >= 0 && it <= safeUptime.toLong() + 1
            },
            d2kInitExecutable = map["D2KINITX"]?.let { when (it) { "1" -> true; "0" -> false; else -> null } },
            doqInitExecutable = map["DOQINITX"]?.let { when (it) { "1" -> true; "0" -> false; else -> null } },
            wanInterface = map["WANIF"]?.takeIf { it.matches(Regex("[A-Za-z0-9_.-]{1,32}")) },
            wanRxBytes = map["WANRX"]?.toLongOrNull()?.takeIf { it >= 0 },
            wanTxBytes = map["WANTX"]?.toLongOrNull()?.takeIf { it >= 0 }
        )
    }
}
