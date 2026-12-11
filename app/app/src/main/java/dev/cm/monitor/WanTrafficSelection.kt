package dev.cm.monitor

/**
 * Selects the actual default-route WAN device, rather than summing bridge,
 * VLAN and uplink byte counters (which can double-count the same packets).
 * An interface change needs a new baseline sample before rate is calculated.
 * Independently implemented for Keenetic Ported; no OpenWrt UCI/ubus needed.
 */
internal object WanTrafficSelection {
    data class Counters(val interfaceName: String, val rxBytes: Long, val txBytes: Long)

    private val validName = Regex("[A-Za-z0-9_.-]{1,32}")

    fun from(snapshot: RouterSnapshot): Counters? {
        val name = snapshot.wanInterface ?: return null
        val rx = snapshot.wanRxBytes ?: return null
        val tx = snapshot.wanTxBytes ?: return null
        return if (validName.matches(name) && rx >= 0 && tx >= 0)
            Counters(name, rx, tx) else null
    }

    fun rateBeforeAfter(
        previous: RouterSnapshot,
        next: RouterSnapshot,
        elapsedMs: Long
    ): Pair<Double, Double>? {
        val old = from(previous) ?: return null
        val now = from(next) ?: return null
        if (old.interfaceName != now.interfaceName) return null
        // Identical interface names can reappear after router reboot.
        // Never calculate a rate across different boot lifetimes.
        if (!previous.uptimeSeconds.isFinite() || !next.uptimeSeconds.isFinite() ||
            next.uptimeSeconds < previous.uptimeSeconds) return null
        val rx = TelemetryMath.bitsPerSecond(old.rxBytes, now.rxBytes, elapsedMs)
            ?: return null
        val tx = TelemetryMath.bitsPerSecond(old.txBytes, now.txBytes, elapsedMs)
            ?: return null
        return rx to tx
    }
}
