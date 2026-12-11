package dev.cm.monitor

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsBackupTest {
    private val alerts = AlertSettings(
        temperature = false,
        temperatureLimitC = 71.5,
        serviceDown = true,
        connectionLost = false,
        quietHours = QuietHours(enabled = true, startHour = 22, endHour = 7),
        perHourLimit = 3
    )

    private val sshProfile = BackupRouterProfile(
        name = "Дом", mode = SavedRouter.MODE_SSH, host = "192.168.1.1",
        port = 2222, username = "admin", baseUrl = ""
    )

    private fun ok(text: String): SettingsBackupResult.Ok {
        val result = SettingsBackupCodec.decode(text)
        assertTrue("ожидался Ok, получено $result", result is SettingsBackupResult.Ok)
        return result as SettingsBackupResult.Ok
    }

    @Test
    fun roundTripRestoresSettingsWithoutLoss() {
        val source = SettingsBackup(
            router = sshProfile, refreshSeconds = 2, historyEnabled = true, alerts = alerts)
        val restored = ok(SettingsBackupCodec.encode(source)).backup

        assertEquals(sshProfile, restored.router)
        assertEquals(2, restored.refreshSeconds)
        assertTrue(restored.historyEnabled)
        assertEquals(alerts, restored.alerts)
    }

    @Test
    fun agentProfileRoundTripKeepsAddressButNoSecret() {
        val agent = BackupRouterProfile(
            name = "Агент", mode = SavedRouter.MODE_AGENT, host = "", port = 0,
            username = "", baseUrl = "https://router.example.ts.net"
        )
        val restored = ok(SettingsBackupCodec.encode(SettingsBackup(router = agent))).backup
        assertEquals(agent, restored.router)
    }

    @Test
    fun exportFromSavedRouterDropsPasswordAndToken() {
        val saved = SavedRouter(
            name = "Дом", host = "192.168.1.1", port = 22, username = "admin",
            password = "SuperSecretPass", mode = SavedRouter.MODE_AGENT,
            baseUrl = "https://router.example.ts.net", token = "TOKEN-VALUE-1234567890"
        )
        val profile = BackupRouterProfile.from(saved)
        assertEquals(SavedRouter.MODE_AGENT, profile.mode)
        assertEquals("https://router.example.ts.net", profile.baseUrl)

        val json = SettingsBackupCodec.encode(SettingsBackup(router = profile))
        val router = JSONObject(json).getJSONObject("router")
        assertEquals("https://router.example.ts.net", router.getString("baseUrl"))
        assertFalse("для агента адрес SSH не нужен", router.has("host"))
        assertFalse("пароль не должен попадать в файл", json.contains("SuperSecretPass"))
        assertFalse("токен не должен попадать в файл", json.contains("TOKEN-VALUE-1234567890"))
        assertFalse(json.contains("password"))
        assertFalse(json.contains("token"))
    }

    @Test
    fun sshExportKeepsOnlyNonSecretFields() {
        val saved = SavedRouter(
            name = "Дом", host = "192.168.1.1", port = 22, username = "admin",
            password = "SuperSecretPass"
        )
        val json = SettingsBackupCodec.encode(
            SettingsBackup(router = BackupRouterProfile.from(saved)))
        val router = JSONObject(json).getJSONObject("router")
        assertEquals("192.168.1.1", router.getString("host"))
        assertEquals("admin", router.getString("username"))
        assertEquals(22, router.getInt("port"))
        assertFalse(router.has("password"))
        assertFalse(router.has("token"))
    }

    @Test
    fun decodeRejectsForeignOrBrokenFiles() {
        assertTrue(SettingsBackupCodec.decode("") is SettingsBackupResult.Failed)
        assertTrue(SettingsBackupCodec.decode("   ") is SettingsBackupResult.Failed)
        assertTrue(SettingsBackupCodec.decode("не json") is SettingsBackupResult.Failed)
        assertTrue(SettingsBackupCodec.decode("{}") is SettingsBackupResult.Failed)
        assertTrue(SettingsBackupCodec.decode("""{"format":"other","version":1}""")
            is SettingsBackupResult.Failed)
    }

    @Test
    fun decodeRejectsFutureVersionWithReadableReason() {
        val result = SettingsBackupCodec.decode(
            """{"format":"${SettingsBackup.FORMAT}","version":99}""")
        val failed = result as SettingsBackupResult.Failed
        assertTrue(failed.reason.contains("новее") || failed.reason.contains("версия"))
    }

    @Test
    fun decodeIgnoresSecretsWrittenByHand() {
        val json = """
            {"format":"${SettingsBackup.FORMAT}","version":1,
             "router":{"name":"Дом","mode":"ssh","host":"192.168.1.1","port":22,
                       "username":"admin","password":"ПарольИзФайла","token":"ТокенИзФайла"}}
        """.trimIndent()
        val restored = ok(json)
        assertEquals("192.168.1.1", restored.backup.router?.host)
        assertEquals("admin", restored.backup.router?.username)
        // Секретов в профиле нет по построению, а их наличие в файле отмечено.
        assertTrue(restored.warnings.any { it.contains("проигнорированы") })
    }

    @Test
    fun decodeNormalizesOutOfRangeNumbers() {
        val json = """
            {"format":"${SettingsBackup.FORMAT}","version":1,"refreshSeconds":99,
             "alerts":{"perHourLimit":0,"temperatureLimitC":5,
                       "quietHours":{"enabled":true,"startHour":99,"endHour":-5}}}
        """.trimIndent()
        val restored = ok(json).backup
        assertEquals(5, restored.refreshSeconds)
        assertEquals(AlertSettings.MIN_LIMIT_C, restored.alerts.temperatureLimitC, 0.001)
        assertEquals(1, restored.alerts.perHourLimit)
        assertEquals(23, restored.alerts.quietHours.startHour)
        assertEquals(0, restored.alerts.quietHours.endHour)
    }

    @Test
    fun decodeDropsProfileItCannotTrust() {
        val insecureAgent = """
            {"format":"${SettingsBackup.FORMAT}","version":1,
             "router":{"name":"Агент","mode":"agent","baseUrl":"http://router.example.ts.net"}}
        """.trimIndent()
        val noAgent = ok(insecureAgent)
        assertNull(noAgent.backup.router)
        assertTrue(noAgent.warnings.any { it.contains("адрес агента") })

        val badPort = """
            {"format":"${SettingsBackup.FORMAT}","version":1,
             "router":{"name":"Дом","mode":"ssh","host":"192.168.1.1","port":0,"username":"admin"}}
        """.trimIndent()
        val noPort = ok(badPort)
        assertNull(noPort.backup.router)

        val noName = """
            {"format":"${SettingsBackup.FORMAT}","version":1,
             "router":{"name":"  ","mode":"ssh","host":"192.168.1.1","port":22}}
        """.trimIndent()
        assertNull(ok(noName).backup.router)
    }

    @Test
    fun defaultsAreSafeWhenFileHasNoOptionalSections() {
        val restored = ok("""{"format":"${SettingsBackup.FORMAT}","version":1}""").backup
        assertNull(restored.router)
        assertFalse(restored.historyEnabled)
        assertEquals(5, restored.refreshSeconds)
        assertEquals(AlertSettings(), restored.alerts)
    }

    @Test
    fun fileNameIsStableJson() {
        assertEquals("cm-aurora-settings.json", SettingsBackupCodec.fileName())
    }

    @Test
    fun oversizedFileIsRejectedBeforeParsing() {
        val huge = """{"format":"${SettingsBackup.FORMAT}","version":1,"pad":"${
            "a".repeat(SettingsBackup.MAX_FILE_BYTES)}"}"""
        val failed = SettingsBackupCodec.decode(huge) as SettingsBackupResult.Failed
        assertNotNull(failed.reason)
        assertTrue(failed.reason.contains("слишком"))
    }
}
