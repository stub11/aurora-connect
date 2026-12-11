package dev.cm.monitor

/** User-facing local validation before starting a potentially slow SSH connection. */
internal object ConnectionFormValidation {
    fun hostError(host: String): String? {
        val parts = host.trim().split(".")
        val octets = parts.map { part ->
            if (part.isEmpty() || part.length > 3 || part.any { !it.isDigit() }) null
            else part.toIntOrNull()
        }
        if (octets.size != 4 || octets.any { it == null || it !in 0..255 }) {
            return "Введите IPv4 домашнего роутера, например 192.168.1.1"
        }
        val a = octets[0]!!
        val b = octets[1]!!
        if (!(a == 10 || (a == 172 && b in 16..31) || (a == 192 && b == 168))) {
            return "Подключение разрешено только к адресу домашней сети"
        }
        return null
    }

    fun portError(port: String): String? {
        val parsed = port.trim().toIntOrNull()
        return if (parsed == null || parsed !in 1..65535) "Укажите SSH-порт от 1 до 65535" else null
    }

    fun userError(username: String): String? =
        if (username.isBlank()) "Введите имя пользователя SSH" else null

    fun firstError(host: String, port: String, user: String): String? =
        hostError(host) ?: portError(port) ?: userError(user)
}
