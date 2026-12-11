package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ServiceActionPlanTest {
    @Test fun onlyKnownServicesAndActionsProduceConstantCommands() {
        assertEquals(
            "/opt/etc/init.d/S99d2k restart",
            ServiceActionPlan.preview(ServiceActionPlan.Service.D2K,
                ServiceActionPlan.Action.RESTART, true, 0, true).previewCommand
        )
        assertEquals(
            "/opt/etc/init.d/S56doqd stop",
            ServiceActionPlan.preview(ServiceActionPlan.Service.DOQ,
                ServiceActionPlan.Action.STOP, true, 0, true).previewCommand
        )
    }

    @Test fun evenPresentInitScriptsNeverEnableUnverifiedExecution() {
        for (service in ServiceActionPlan.Service.entries) {
            for (action in ServiceActionPlan.Action.entries) {
                for (init in listOf(true, false, null)) {
                    val plan = ServiceActionPlan.preview(service, action, true, 0, init)
                    assertFalse(plan.permitted)
                    assert(plan.reason.isNotBlank())
                    assert(plan.expectedResult.isNotBlank())
                }
            }
        }
    }

    @Test fun failedConnectionBlocksPlans() {
        val plan = ServiceActionPlan.preview(ServiceActionPlan.Service.DOQ,
            ServiceActionPlan.Action.START, true, 2, true)
        assertFalse(plan.permitted)
        assertEquals(
            "SSH-соединение нестабильно; управление заблокировано",
            plan.reason
        )
    }
}
