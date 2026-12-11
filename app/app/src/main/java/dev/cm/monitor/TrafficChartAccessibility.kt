package dev.cm.monitor

/** Describes observed series only; missing points never become zero values. */
internal object TrafficChartAccessibility {
    data class Evidence(val values: Int, val missing: Int, val segments: Int)

    fun evidence(points: List<Double?>): Evidence {
        var values = 0
        var segments = 0
        var previousValid = false
        for (point in points) {
            val valid = point != null && point.isFinite() && point >= 0.0
            if (valid) {
                values++
                if (!previousValid) segments++
            }
            previousValid = valid
        }
        return Evidence(values, points.size - values, segments)
    }

    fun description(rx: List<Double?>, tx: List<Double?>): String {
        fun describe(name: String, points: List<Double?>): String {
            val e = evidence(points)
            return "$name: значений ${e.values}, пропусков ${e.missing}, непрерывных участков ${e.segments}."
        }
        return "График трафика. " + describe("Приём", rx) + " " + describe("Отдача", tx)
    }
}
