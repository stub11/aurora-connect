package dev.cm.monitor

import org.junit.Assert.*
import org.junit.Test

class ConnectionFormValidationTest {
    @Test fun acceptsHomeNetworks() {
        for (ip in listOf("192.168.1.1", "10.0.2.2", "172.16.0.1", "172.31.255.254")) {
            assertNull(ip, ConnectionFormValidation.hostError(ip))
        }
    }
    @Test fun rejectsPublicInvalidOrAmbiguousIpv4() {
        for (ip in listOf("", "example.com", "8.8.8.8", "172.32.0.1",
            "192.168.999.1", "192.168.1", "192.168.1.1:22", "192.168.-1.1")) {
            assertNotNull(ip, ConnectionFormValidation.hostError(ip))
        }
    }
    @Test fun checksPortBounds() {
        for (port in listOf("", "0", "65536", "abc", "22.5")) {
            assertNotNull(port, ConnectionFormValidation.portError(port))
        }
        for (port in listOf("22", "2222", "65535")) {
            assertNull(port, ConnectionFormValidation.portError(port))
        }
    }
    @Test fun usernameRequiredAndErrorOrderPredictable() {
        assertNotNull(ConnectionFormValidation.userError(" "))
        assertNull(ConnectionFormValidation.userError("root"))
        assertEquals(ConnectionFormValidation.hostError("8.8.8.8"),
            ConnectionFormValidation.firstError("8.8.8.8", "0", ""))
        assertEquals(ConnectionFormValidation.portError("0"),
            ConnectionFormValidation.firstError("192.168.1.1", "0", ""))
        assertEquals(ConnectionFormValidation.userError(""),
            ConnectionFormValidation.firstError("192.168.1.1", "22", ""))
    }
}
