package dev.cm.monitor

/**
 * Что доступно в сборке для тестеров.
 *
 * Сборка тестера не должна обращаться к инфраструктуре владельца: ни проверять
 * обновления в его репозитории, ни отправлять туда отчёты об ошибках. Тестер
 * работает в своём аккаунте Tailscale и со своим роутером.
 */
internal object TesterBuildPolicy {
    /** Автопроверка обновлений на старте ходит в репозиторий владельца. */
    fun autoCheckUpdates(testerBuild: Boolean): Boolean = !testerBuild

    /** Отчёты об ошибках уходят в приватный репозиторий владельца. */
    fun allowErrorReports(testerBuild: Boolean): Boolean = !testerBuild

    /** Раздел «Обновления CM» и настройки GitHub в сборке тестера скрыты. */
    fun showUpdateSection(testerBuild: Boolean): Boolean = !testerBuild

    /** Имя роутера не подставляется: у каждого тестера своё устройство. */
    fun defaultRouterName(): String = ""
}
