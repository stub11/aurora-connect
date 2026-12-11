package dev.cm.monitor

/**
 * Размеры и плотность списка процессов.
 *
 * Список живёт внутри прокручиваемой колонки, поэтому он не может быть
 * ленивым: строки рисуются целиком, а их число ограничивается сворачиванием.
 */
internal object ProcessScreenSpec {
    /** Узкий экран или крупный системный шрифт: PID и память уходят вниз. */
    fun compactRow(screenWidthDp: Int, fontScale: Float): Boolean =
        screenWidthDp < 380 || (fontScale.isFinite() && fontScale >= 1.3f)

    /** Сколько строк видно до нажатия «Показать все». */
    fun collapsedRows(compact: Boolean): Int = if (compact) 8 else 12

    /** Сколько строк показывать всего, если список развёрнут. */
    fun expandedRows(entries: Int, collapsed: Int): Int = entries.coerceAtLeast(collapsed)
}
