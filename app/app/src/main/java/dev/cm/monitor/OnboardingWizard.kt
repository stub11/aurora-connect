package dev.cm.monitor

/**
 * Мастер первого запуска: три шага, которые ведут от «ничего не настроено»
 * до данных на экране.
 *
 * Логика шагов отделена от экрана: что можно нажать и что мешает перейти
 * дальше, проверяется обычными тестами.
 */
internal object OnboardingWizard {
    const val STEPS = 3

    fun title(index: Int): String = when (index) {
        0 -> "Агент на роутере"
        1 -> "Токен агента"
        else -> "Адрес и проверка"
    }

    fun hint(index: Int): String = when (index) {
        0 -> "Агент — маленькая программа на роутере, которая отдаёт данные " +
            "приложению. Если её ещё нет, поставьте её установщиком из архива сборки."
        1 -> "Токен — ключ доступа к вашему агенту. Приложение создаст его само " +
            "и покажет команду, которую нужно вставить на роутере."
        else -> "Остался адрес. Он выдаётся туннелем и начинается с https://. " +
            "Проверьте подключение — и данные появятся на экране."
    }

    fun progressLabel(index: Int): String = "Шаг ${index + 1} из $STEPS"

    fun next(index: Int): Int = (index + 1).coerceAtMost(STEPS - 1)

    fun previous(index: Int): Int = (index - 1).coerceAtLeast(0)

    /**
     * Что мешает перейти на следующий шаг; null — можно идти дальше.
     *
     * Проверки те же, что и в форме: короткий токен или открытый http не пройдут
     * ни здесь, ни при ручном вводе.
     */
    fun blocker(index: Int, url: String, token: String): String? = when (index) {
        0 -> null
        1 -> when {
            token.isBlank() -> "Сгенерируйте или вставьте токен агента"
            !AgentToken.isValid(token) ->
                "Токен должен быть от ${AgentToken.MIN_LENGTH} до " +
                    "${AgentToken.MAX_LENGTH} печатных символов без пробелов"
            else -> null
        }
        else -> AgentEndpointPolicy.validate(url)
    }

    /** Последний шаг: подключение возможно, только когда всё на месте. */
    fun canConnect(url: String, token: String): Boolean =
        blocker(1, url, token) == null && blocker(2, url, token) == null
}
