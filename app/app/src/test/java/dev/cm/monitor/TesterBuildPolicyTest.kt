package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TesterBuildPolicyTest {

    @Test
    fun ownerBuildKeepsItsChannel() {
        assertTrue(TesterBuildPolicy.autoCheckUpdates(testerBuild = false))
        assertTrue(TesterBuildPolicy.allowErrorReports(testerBuild = false))
        assertTrue(TesterBuildPolicy.showUpdateSection(testerBuild = false))
    }

    @Test
    fun testerBuildHasNoOwnerChannel() {
        // Сборка тестера не обращается к репозиторию владельца ни за обновлениями,
        // ни с отчётами об ошибках.
        assertFalse(TesterBuildPolicy.autoCheckUpdates(testerBuild = true))
        assertFalse(TesterBuildPolicy.allowErrorReports(testerBuild = true))
        assertFalse(TesterBuildPolicy.showUpdateSection(testerBuild = true))
    }

    @Test
    fun noRouterNameIsPrefilled() {
        // Имя роутера владельца не подставляется: у тестера своё устройство.
        assertEquals("", TesterBuildPolicy.defaultRouterName())
    }
}
