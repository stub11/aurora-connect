package dev.cm.monitor

/**
 * Action preview only. No command from this class is executed.
 * All known service identifiers and actions are fixed enums, never user text.
 */
internal object ServiceActionPlan {
    enum class Service(val title: String, val processName: String, val script: String) {
        D2K("D2K", "d2kd", "/opt/etc/init.d/S99d2k"),
        DOQ("DoQ", "doqd", "/opt/etc/init.d/S56doqd")
    }

    enum class Action(val title: String, val argument: String) {
        START("Запуск", "start"),
        STOP("Остановка", "stop"),
        RESTART("Перезапуск", "restart")
    }

    data class Preview(
        val service: Service,
        val action: Action,
        val previewCommand: String,
        val permitted: Boolean,
        val reason: String,
        val expectedResult: String
    )

    fun preview(
        service: Service,
        action: Action,
        hasSnapshot: Boolean,
        failures: Int,
        initFound: Boolean?
    ): Preview {
        val state = ServiceControlReadiness.evaluate(
            connected = hasSnapshot,
            stale = failures > 0,
            initPresent = initFound
        )
        return Preview(
            service = service,
            action = action,
            previewCommand = "${service.script} ${action.argument}",
            permitted = ServiceControlReadiness.executionEnabled(state),
            reason = ServiceControlReadiness.description(state),
            expectedResult = when (action) {
                Action.START -> "Служба запускается; затем требуется повторная проверка PID"
                Action.STOP -> "Служба останавливается; затем проверяется отсутствие PID"
                Action.RESTART -> "Служба перезапускается; затем проверяется новое состояние"
            }
        )
    }
}
