package dev.cm.monitor

/**
 * Shared navigation contract: a stable five-tab order for every screen.
 * Positions and touch sizes are kept independent from text scale.
 */
internal object BottomNavigationSpec {
    val labels = listOf("Главная", "Службы", "Монитор", "Бэкапы", "Инструм.")
    val compactLabels = listOf("Дом", "Служ.", "Граф.", "Копии", "Опции")
    const val MIN_TOUCH_HEIGHT_DP = 48
    const val REGULAR_HEIGHT_DP = 56
    const val COMPACT_HEIGHT_DP = 64

    fun label(index: Int, compact: Boolean): String =
        (if (compact) compactLabels else labels).getOrElse(index) { "" }

    fun tabHeightDp(compact: Boolean): Int =
        if (compact) COMPACT_HEIGHT_DP else REGULAR_HEIGHT_DP

    fun validIndex(index: Int): Boolean = index in labels.indices
}
