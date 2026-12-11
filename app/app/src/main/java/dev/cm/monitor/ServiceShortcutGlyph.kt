package dev.cm.monitor

/** Semantic meaning of service-page icons, independent of device telemetry. */
internal enum class ServiceShortcutGlyph(val contentLabel: String) {
    SSH("SSH-подключение"),
    BACKUP("Резервные копии"),
    JOURNAL("Журнал операций");
}
