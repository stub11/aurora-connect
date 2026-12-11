package dev.cm.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ServiceRecoveryEngineTest {
    private val service = ServiceActionPlan.Service.D2K
    private val on = ServiceRecoveryEngine.State(true, 123)
    private val off = ServiceRecoveryEngine.State(false, null)

    private class Server(
        var state: ServiceRecoveryEngine.State,
        var online: Boolean = true,
        var script: Boolean = true,
        var failCommands: Boolean = false,
        var noChangeOnRestart: Boolean = false,
        var recoveryFails: Boolean = false
    ) : ServiceRecoveryEngine.MockTransport {
        var operations = 0
        override fun connected() = online
        override fun scriptAvailable(service: ServiceActionPlan.Service) = script
        override fun read(service: ServiceActionPlan.Service) = state
        override fun command(service: ServiceActionPlan.Service, action: ServiceActionPlan.Action): Boolean {
            operations++
            if (failCommands || (recoveryFails && operations > 1)) return false
            state = when (action) {
                ServiceActionPlan.Action.START -> ServiceRecoveryEngine.State(true, 456)
                ServiceActionPlan.Action.STOP -> ServiceRecoveryEngine.State(false, null)
                ServiceActionPlan.Action.RESTART -> if (noChangeOnRestart) state else ServiceRecoveryEngine.State(true, 789)
            }
            return true
        }
    }

    @Test fun postcheckTimeoutDoesNotTriggerUnsafeUndo() {
        val server = object : ServiceRecoveryEngine.MockTransport {
            var reads = 0
            var commands = 0
            override fun connected() = true
            override fun scriptAvailable(service: ServiceActionPlan.Service) = true
            override fun read(service: ServiceActionPlan.Service): ServiceRecoveryEngine.State? {
                reads++
                if (reads > 2) throw java.io.IOException("SSH timed out")
                return on
            }
            override fun command(service: ServiceActionPlan.Service, action: ServiceActionPlan.Action): Boolean {
                commands++
                return true
            }
        }
        val result = ServiceRecoveryEngine.run(server, service, ServiceActionPlan.Action.RESTART)
        assertEquals(ServiceRecoveryEngine.Status.VERIFY_FAILED, result.status)
        assertEquals(null, result.after)
        assertEquals(1, server.commands)
        assertTrue(result.events.last().contains("no automatic recovery"))
    }

    @Test fun commandDroppedButStateUnknownIsNeverRetried() {
        val server = object : ServiceRecoveryEngine.MockTransport {
            var commands = 0
            override fun connected() = true
            override fun scriptAvailable(service: ServiceActionPlan.Service) = true
            override fun read(service: ServiceActionPlan.Service) = on
            override fun command(service: ServiceActionPlan.Service, action: ServiceActionPlan.Action): Boolean {
                commands++
                throw java.io.IOException("Connection reset")
            }
        }
        val result = ServiceRecoveryEngine.run(server, service, ServiceActionPlan.Action.RESTART)
        assertEquals(ServiceRecoveryEngine.Status.VERIFY_FAILED, result.status)
        assertEquals(1, server.commands)
    }

    @Test fun commandTimeoutWithChangedStateRequiresManualRecovery() {
        val server = object : ServiceRecoveryEngine.MockTransport {
            var commands = 0
            var current = on
            override fun connected() = true
            override fun scriptAvailable(service: ServiceActionPlan.Service) = true
            override fun read(service: ServiceActionPlan.Service) = current
            override fun command(service: ServiceActionPlan.Service, action: ServiceActionPlan.Action): Boolean {
                commands++
                current = ServiceRecoveryEngine.State(true, 789)
                throw java.io.IOException("Ack lost")
            }
        }
        val result = ServiceRecoveryEngine.run(server, service, ServiceActionPlan.Action.RESTART)
        assertEquals(ServiceRecoveryEngine.Status.VERIFY_FAILED, result.status)
        assertEquals(1, server.commands)
        assertTrue(result.events.last().contains("manual recovery"))
    }

    @Test fun rollbackTimeoutIsReportedRatherThanThrown() {
        val server = object : ServiceRecoveryEngine.MockTransport {
            var current = off
            var commands = 0
            override fun connected() = true
            override fun scriptAvailable(service: ServiceActionPlan.Service) = true
            override fun read(service: ServiceActionPlan.Service) = current
            override fun command(service: ServiceActionPlan.Service, action: ServiceActionPlan.Action): Boolean {
                commands++
                if (commands == 2) throw java.io.IOException("Rollback lost")
                current = ServiceRecoveryEngine.State(true, null)
                return true
            }
        }
        val result = ServiceRecoveryEngine.run(server, service, ServiceActionPlan.Action.START)
        assertEquals(ServiceRecoveryEngine.Status.ROLLBACK_FAILED, result.status)
        assertEquals(2, server.commands)
    }

    @Test fun anotherClientChangesPidBeforeWrite() {
        val server = object : ServiceRecoveryEngine.MockTransport {
            var reads = 0
            var commands = 0
            override fun connected() = true
            override fun scriptAvailable(service: ServiceActionPlan.Service) = true
            override fun read(service: ServiceActionPlan.Service): ServiceRecoveryEngine.State {
                reads++
                return if (reads == 1) on else ServiceRecoveryEngine.State(true, 991)
            }
            override fun command(service: ServiceActionPlan.Service, action: ServiceActionPlan.Action): Boolean {
                commands++
                return true
            }
        }
        val result = ServiceRecoveryEngine.run(server, service, ServiceActionPlan.Action.RESTART)
        assertEquals(ServiceRecoveryEngine.Status.PRECHECK_FAILED, result.status)
        assertEquals(0, server.commands)
        assertEquals(991, result.after?.pid)
        assertTrue(result.events.last().contains("State changed before command"))
    }

    @Test fun anotherClientStopsServiceBeforeWrite() {
        val server = object : ServiceRecoveryEngine.MockTransport {
            var reads = 0
            var commands = 0
            override fun connected() = true
            override fun scriptAvailable(service: ServiceActionPlan.Service) = true
            override fun read(service: ServiceActionPlan.Service): ServiceRecoveryEngine.State {
                reads++
                return if (reads == 1) on else off
            }
            override fun command(service: ServiceActionPlan.Service, action: ServiceActionPlan.Action): Boolean {
                commands++
                return true
            }
        }
        val result = ServiceRecoveryEngine.run(server, service, ServiceActionPlan.Action.STOP)
        assertEquals(ServiceRecoveryEngine.Status.PRECHECK_FAILED, result.status)
        assertEquals(0, server.commands)
        assertEquals(off, result.after)
    }

    @Test fun prewriteTimeoutNeverIssuesCommand() {
        val server = object : ServiceRecoveryEngine.MockTransport {
            var reads = 0
            var commands = 0
            override fun connected() = true
            override fun scriptAvailable(service: ServiceActionPlan.Service) = true
            override fun read(service: ServiceActionPlan.Service): ServiceRecoveryEngine.State {
                if (++reads > 1) throw java.io.IOException("prewrite timeout")
                return on
            }
            override fun command(service: ServiceActionPlan.Service, action: ServiceActionPlan.Action): Boolean {
                commands++
                return true
            }
        }
        val result = ServiceRecoveryEngine.run(server, service, ServiceActionPlan.Action.RESTART)
        assertEquals(ServiceRecoveryEngine.Status.PRECHECK_FAILED, result.status)
        assertEquals(0, server.commands)
    }

    @Test fun slowMockReadsDoNotCauseDuplicateWrites() {
        val server = object : ServiceRecoveryEngine.MockTransport {
            var reads = 0
            var writes = 0
            override fun connected() = true
            override fun scriptAvailable(service: ServiceActionPlan.Service) = true
            override fun read(service: ServiceActionPlan.Service): ServiceRecoveryEngine.State {
                Thread.sleep(40)
                return if (++reads < 3) on else ServiceRecoveryEngine.State(true, 992)
            }
            override fun command(service: ServiceActionPlan.Service, action: ServiceActionPlan.Action): Boolean {
                writes++
                Thread.sleep(40)
                return true
            }
        }
        val result = ServiceRecoveryEngine.run(server, service, ServiceActionPlan.Action.RESTART)
        assertEquals(ServiceRecoveryEngine.Status.SUCCESS, result.status)
        assertEquals(1, server.writes)
        assertEquals(992, result.after?.pid)
    }

    @Test fun rejectedActionMustNotUndoOtherClientsChange() {
        val server = object : ServiceRecoveryEngine.MockTransport {
            var current = on
            var calls = 0
            override fun connected() = true
            override fun scriptAvailable(service: ServiceActionPlan.Service) = true
            override fun read(service: ServiceActionPlan.Service) = current
            override fun command(service: ServiceActionPlan.Service, action: ServiceActionPlan.Action): Boolean {
                calls++
                current = ServiceRecoveryEngine.State(false, null)
                return false
            }
        }
        val result = ServiceRecoveryEngine.run(server, service, ServiceActionPlan.Action.RESTART)
        assertEquals(ServiceRecoveryEngine.Status.VERIFY_FAILED, result.status)
        assertEquals(1, server.calls)
        assertEquals(off, result.after)
        assertTrue(result.events.last().contains("no automatic recovery"))
    }

    @Test fun startsAndVerifies() {
        val server = Server(off)
        val result = ServiceRecoveryEngine.run(server, service, ServiceActionPlan.Action.START)
        assertEquals(ServiceRecoveryEngine.Status.SUCCESS, result.status)
        assertEquals(true, result.after?.running)
        assertEquals(1, server.operations)
    }

    @Test fun stopsAndVerifies() {
        val result = ServiceRecoveryEngine.run(Server(on), service, ServiceActionPlan.Action.STOP)
        assertEquals(ServiceRecoveryEngine.Status.SUCCESS, result.status)
        assertEquals(off, result.after)
    }

    @Test fun missingScriptNeverExecutes() {
        val server = Server(on, script = false)
        assertEquals(ServiceRecoveryEngine.Status.PRECHECK_FAILED,
            ServiceRecoveryEngine.run(server, service, ServiceActionPlan.Action.RESTART).status)
        assertEquals(0, server.operations)
    }

    @Test fun failedCommandWithUnchangedStateReported() {
        val server = Server(off, failCommands = true)
        assertEquals(ServiceRecoveryEngine.Status.COMMAND_FAILED,
            ServiceRecoveryEngine.run(server, service, ServiceActionPlan.Action.START).status)
        assertEquals(1, server.operations)
    }

    @Test fun failedPostcheckRollsBackToStopped() {
        val server = Server(off, noChangeOnRestart = true)
        // restarting a stopped service without a running PID requires recovery;
        // original stopped state is already intact, so no extra action is needed.
        val result = ServiceRecoveryEngine.run(server, service, ServiceActionPlan.Action.RESTART)
        assertEquals(ServiceRecoveryEngine.Status.VERIFY_FAILED, result.status)
        assertEquals(1, server.operations)
    }

    @Test fun unchangedPidAfterRestartDoesNotCountAsVerified() {
        val server = Server(on, noChangeOnRestart = true)
        val result = ServiceRecoveryEngine.run(server, service, ServiceActionPlan.Action.RESTART)
        assertEquals(ServiceRecoveryEngine.Status.VERIFY_FAILED, result.status)
        assertEquals(1, server.operations)
    }

    @Test fun restartWithNewPidIsVerified() {
        val server = Server(on)
        val result = ServiceRecoveryEngine.run(server, service, ServiceActionPlan.Action.RESTART)
        assertEquals(ServiceRecoveryEngine.Status.SUCCESS, result.status)
        assertEquals(789, result.after?.pid)
    }

    @Test fun disconnectedNeverExecutes() {
        val server = Server(on, online = false)
        assertEquals(ServiceRecoveryEngine.Status.PRECHECK_FAILED,
            ServiceRecoveryEngine.run(server, service, ServiceActionPlan.Action.RESTART).status)
        assertEquals(0, server.operations)
    }

    @Test fun inconsistentBaselineNeverExecutes() {
        val server = Server(ServiceRecoveryEngine.State(true, null))
        assertEquals(ServiceRecoveryEngine.Status.PRECHECK_FAILED,
            ServiceRecoveryEngine.run(server, service, ServiceActionPlan.Action.START).status)
        assertEquals(0, server.operations)
    }

    @Test fun recoveryAfterUnexpectedState() {
        val server = object : ServiceRecoveryEngine.MockTransport {
            var state = off
            var commands = 0
            override fun connected() = true
            override fun scriptAvailable(service: ServiceActionPlan.Service) = true
            override fun read(service: ServiceActionPlan.Service) = state
            override fun command(service: ServiceActionPlan.Service, action: ServiceActionPlan.Action): Boolean {
                commands++
                state = if (commands == 1) ServiceRecoveryEngine.State(true, null) else off
                return true
            }
        }
        val result = ServiceRecoveryEngine.run(server, service, ServiceActionPlan.Action.START)
        assertEquals(ServiceRecoveryEngine.Status.ROLLED_BACK, result.status)
        assertEquals(off, result.after)
        assertTrue(result.events.contains("Baseline restored"))
    }

    @Test fun failedRecoveryClearlyReported() {
        val server = object : ServiceRecoveryEngine.MockTransport {
            var state = off
            var commands = 0
            override fun connected() = true
            override fun scriptAvailable(service: ServiceActionPlan.Service) = true
            override fun read(service: ServiceActionPlan.Service) = state
            override fun command(service: ServiceActionPlan.Service, action: ServiceActionPlan.Action): Boolean {
                commands++
                if (commands == 1) state = ServiceRecoveryEngine.State(true, null)
                return commands == 1
            }
        }
        assertEquals(ServiceRecoveryEngine.Status.ROLLBACK_FAILED,
            ServiceRecoveryEngine.run(server, service, ServiceActionPlan.Action.START).status)
    }
}
