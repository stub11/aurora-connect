package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingWizardTest {

    private val token = "AbCdEfGhIjKlMnOpQrStUvWxYz0123456789_-abcd"
    private val url = "https://router.example.ts.net"

    @Test
    fun threeStepsWithTitles() {
        assertEquals(3, OnboardingWizard.STEPS)
        assertEquals("Агент на роутере", OnboardingWizard.title(0))
        assertEquals("Токен агента", OnboardingWizard.title(1))
        assertEquals("Адрес и проверка", OnboardingWizard.title(2))
    }

    @Test
    fun progressLabelCountsFromOne() {
        assertEquals("Шаг 1 из 3", OnboardingWizard.progressLabel(0))
        assertEquals("Шаг 3 из 3", OnboardingWizard.progressLabel(2))
    }

    @Test
    fun navigationStaysInsideBounds() {
        assertEquals(1, OnboardingWizard.next(0))
        assertEquals(2, OnboardingWizard.next(2))
        assertEquals(0, OnboardingWizard.previous(0))
        assertEquals(1, OnboardingWizard.previous(2))
    }

    @Test
    fun firstStepNeverBlocks() {
        assertNull(OnboardingWizard.blocker(0, "", ""))
    }

    @Test
    fun secondStepNeedsAValidToken() {
        assertEquals("Сгенерируйте или вставьте токен агента",
            OnboardingWizard.blocker(1, url, ""))
        assertTrue(OnboardingWizard.blocker(1, url, "короткий")!!.contains("от 24 до 200"))
        assertNull(OnboardingWizard.blocker(1, url, token))
    }

    @Test
    fun lastStepNeedsHttpsAddress() {
        assertEquals("Введите адрес агента", OnboardingWizard.blocker(2, "", token))
        assertEquals(
            "Агент доступен только по https:// — открытый http приложение не разрешает",
            OnboardingWizard.blocker(2, "http://example.com", token))
        assertNull(OnboardingWizard.blocker(2, url, token))
    }

    @Test
    fun connectNeedsBothTokenAndAddress() {
        assertTrue(OnboardingWizard.canConnect(url, token))
        assertFalse(OnboardingWizard.canConnect("", token))
        assertFalse(OnboardingWizard.canConnect(url, ""))
        assertFalse(OnboardingWizard.canConnect("http://example.com", token))
        assertFalse(OnboardingWizard.canConnect(url, "короткий"))
    }

    @Test
    fun hintsAreNotEmptyForEveryStep() {
        for (index in 0 until OnboardingWizard.STEPS) {
            assertTrue(OnboardingWizard.hint(index).length > 20)
        }
    }
}
