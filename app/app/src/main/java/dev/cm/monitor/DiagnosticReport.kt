package dev.cm.monitor

/**
 * Текст отчёта об ошибке — ровно то, что уходит на GitHub.
 *
 * Отчёт собирается только из белого списка: код ошибки, версия приложения,
 * версия Android, этап и (для разбора SSH-телеметрии) список отсутствующих
 * полей. Адреса роутера, имени пользователя, пароля, токена, текста ошибки и
 * строк журнала здесь нет — это проверяется тестом `DiagnosticReportTest`,
 * а экран настроек показывает тот же шаблон пользователю до включения отправки.
 *
 * Отправка выключена по умолчанию: включить её можно только вручную и только
 * при сохранённом токене, поэтому молча ничего не уходит.
 */
internal object DiagnosticReport {
    const val STAGE_TELEMETRY = "Linux telemetry parsing"
    const val STAGE_CONNECTION = "SSH connection/authentication"
    const val NO_MISSING_FIELDS = "not applicable"

    /** Разрешённые к отправке названия отсутствующих полей. */
    val ALLOWED_MISSING_FIELDS = setOf("UPTIME", "MEMTOTAL", "CPU")

    fun title(code: String): String = "[CM auto-diagnostic] $code"

    fun stageOf(error: Throwable): String =
        if (error is RouterTelemetryException) STAGE_TELEMETRY else STAGE_CONNECTION

    /** Только белый список полей; всё остальное отбрасывается. */
    fun missingFieldsText(error: Throwable): String {
        val missing = (error as? RouterTelemetryException)?.missingFields
            ?.filter { it in ALLOWED_MISSING_FIELDS }
            ?.joinToString(", ")
            ?.ifBlank { "none" }
        return missing ?: NO_MISSING_FIELDS
    }

    fun body(
        code: String,
        appVersion: String,
        sdkInt: Int?,
        stage: String,
        missingFields: String
    ): String {
        val android = sdkInt?.toString() ?: "<версия Android>"
        return """
            Automatically submitted from CM Android (private repository).

            - Error code: `$code`
            - App version: `$appVersion`
            - Android API: `$android`
            - Stage: `$stage`
            - Missing fields (allowlisted): `$missingFields`
            - No credentials, IPs or raw logs included.
        """.trimIndent()
    }

    /** Шаблон для экрана: те же поля и подписи, но без реальных значений. */
    fun preview(): String = body(
        code = "<код ошибки>",
        appVersion = "<версия приложения>",
        sdkInt = null,
        stage = "<этап>",
        missingFields = "<поля или not applicable>"
    )
}
