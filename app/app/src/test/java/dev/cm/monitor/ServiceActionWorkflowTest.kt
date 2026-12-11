package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ServiceActionWorkflowTest {
    @Test fun checklistIncludesVerificationAndRecovery() {
        for (action in ServiceActionPlan.Action.entries) {
            val checklist = ServiceActionWorkflow.create(action)
            assertEquals(7, checklist.steps.size)
            assertTrue(checklist.steps.contains(ServiceActionWorkflow.Step.SAVE_BASELINE))
            assertTrue(checklist.steps.contains(ServiceActionWorkflow.Step.VERIFY))
            assertTrue(checklist.steps.contains(ServiceActionWorkflow.Step.RECOVER))
            assertTrue(checklist.previewOnly)
        }
    }

    @Test fun reviewNeverEnablesExecution() {
        for (action in ServiceActionPlan.Action.entries) {
            val checklist = ServiceActionWorkflow.create(action)
            for (confirmation in ServiceActionWorkflow.Confirmation.entries) {
                assertFalse(checklist.canExecute(confirmation))
            }
        }
    }

    @Test fun rollbackAdvicePreservesOriginalState() {
        val plan = ServiceActionWorkflow.create(ServiceActionPlan.Action.RESTART)
        assertTrue(plan.rollbackAdvice(true).contains("исходного состояния"))
        assertTrue(plan.rollbackAdvice(false).contains("не запускайте"))
        assertTrue(plan.rollbackAdvice(null).contains("недопустим"))
    }
}
