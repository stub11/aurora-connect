package dev.cm.monitor

import net.schmizz.sshj.SSHClient
import net.schmizz.sshj.transport.verification.PromiscuousVerifier
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

/**
 * Real SSH transport against the isolated local fixture on 127.0.0.1:2223.
 * Opt-in only (CM_MOCK_SSH=1). No production SSH code, credentials or router access.
 * Never point this fixture at a network host; bypassed host key applies to loopback ONLY.
 */
class ServiceRecoverySshIntegrationTest {
    private lateinit var transport: SshFixtureTransport

    @Before fun before() {
        assumeTrue("Requires dedicated local mock SSH fixture", System.getenv("CM_MOCK_SSH") == "1")
        transport = SshFixtureTransport()
        assertEquals("OK RESET" to 0, transport.exec("CM_RESET"))
    }

    @After fun after() {
        if (::transport.isInitialized) {
            runCatching { transport.exec("CM_RESET") }
            transport.close()
        }
    }

    @Test fun restartsD2kWithVerifiedPid() {
        val result = ServiceRecoveryEngine.run(
            transport, ServiceActionPlan.Service.D2K, ServiceActionPlan.Action.RESTART
        )
        assertEquals(ServiceRecoveryEngine.Status.SUCCESS, result.status)
        assertEquals(4200, result.before?.pid)
        assertEquals(5001, result.after?.pid)
    }

    @Test fun stopsDoqWithoutChangingD2k() {
        val result = ServiceRecoveryEngine.run(
            transport, ServiceActionPlan.Service.DOQ, ServiceActionPlan.Action.STOP
        )
        assertEquals(ServiceRecoveryEngine.Status.SUCCESS, result.status)
        assertEquals(ServiceRecoveryEngine.State(false, null), result.after)
        assertEquals(ServiceRecoveryEngine.State(true, 4200),
            transport.read(ServiceActionPlan.Service.D2K))
    }

    @Test fun rejectsFailedActionWithoutMisreportingSuccess() {
        transport.nextFault = "FAIL"
        val result = ServiceRecoveryEngine.run(
            transport, ServiceActionPlan.Service.D2K, ServiceActionPlan.Action.RESTART
        )
        assertEquals(ServiceRecoveryEngine.Status.COMMAND_FAILED, result.status)
        assertEquals(result.before, result.after)
    }

    @Test fun malformedPostcheckTriggersRollback() {
        transport.nextFault = "BAD_PID"
        val result = ServiceRecoveryEngine.run(
            transport, ServiceActionPlan.Service.D2K, ServiceActionPlan.Action.RESTART
        )
        assertEquals(ServiceRecoveryEngine.Status.ROLLED_BACK, result.status)
        assertEquals(true, result.after?.running)
        assertTrue(result.after?.pid != null)
        assertTrue(result.events.contains("Baseline restored"))
    }

    @Test fun competingIndependentSshClientChangesPidBeforeWrite() {
        var secondClientExecuted = false
        transport.onSecondRead = {
            SshFixtureTransport().use { second ->
                assertEquals("OK action" to 0, second.exec("CM_ACTION D2K restart"))
                secondClientExecuted = true
            }
        }
        val result = ServiceRecoveryEngine.run(
            transport, ServiceActionPlan.Service.D2K, ServiceActionPlan.Action.RESTART
        )
        assertTrue("A second independent SSH connection must act", secondClientExecuted)
        assertEquals(ServiceRecoveryEngine.Status.PRECHECK_FAILED, result.status)
        assertEquals(4200, result.before?.pid)
        assertEquals(5001, result.after?.pid)
        assertTrue(result.events.last().contains("State changed before command"))
        assertEquals("STATE D2K 1 5001" to 0, transport.exec("CM_READ D2K"))
    }

    @Test fun competingClientAfterFinalReadCannotOvertakeAtomicAction() {
        var competing = false
        transport.onConditionalWrite = {
            SshFixtureTransport().use { other ->
                assertEquals("OK action" to 0, other.exec("CM_ACTION D2K restart"))
                competing = true
            }
        }
        val result = ServiceRecoveryEngine.run(
            transport, ServiceActionPlan.Service.D2K, ServiceActionPlan.Action.RESTART
        )
        assertTrue(competing)
        assertEquals(ServiceRecoveryEngine.Status.PRECHECK_FAILED, result.status)
        assertEquals(4200, result.before?.pid)
        assertEquals(5001, result.after?.pid)
        assertTrue(result.events.last().contains("Atomic expected-state check rejected"))
        assertEquals("STATE D2K 1 5001" to 0, transport.exec("CM_READ D2K"))
    }

    @Test fun invalidExpectedPidNeverMutatesMockState() {
        assertEquals("ERR stale state" to 3,
            transport.exec("CM_ACTION_IF D2K restart 1 99999"))
        assertEquals("STATE D2K 1 4200" to 0, transport.exec("CM_READ D2K"))
    }

    @Test fun stalledSshCommandReturnsTimeoutInsteadOfWaitingForStreamEof() {
        val started = System.nanoTime()
        var threwTimeout = false
        try {
            transport.exec("CM_WAIT")
        } catch (e: java.net.SocketTimeoutException) {
            threwTimeout = true
        }
        assertTrue("SSH channel must be bounded", threwTimeout)
        val durationMillis = java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(
            System.nanoTime() - started
        )
        assertTrue("Bounded to under 5 seconds, got $durationMillis ms", durationMillis < 5000)
    }

    private class SshFixtureTransport : ServiceRecoveryEngine.ConditionalMockTransport, AutoCloseable {
        private val ssh = SSHClient()
        var nextFault: String? = null
        var onSecondRead: (() -> Unit)? = null
        var onConditionalWrite: (() -> Unit)? = null
        private var reads = 0

        init {
            ssh.addHostKeyVerifier(PromiscuousVerifier()) // LOCAL TEST FIXTURE ONLY.
            ssh.connectTimeout = 3000
            ssh.connect("127.0.0.1", 2223) // Constant; cannot target a router.
            ssh.authPassword("tester", "cmtest")
        }

        override fun close() {
            runCatching { ssh.disconnect() }
            runCatching { ssh.close() }
        }

        fun exec(command: String): Pair<String, Int> {
            ssh.startSession().use { session ->
                session.exec(command).use { operation ->
                    try {
                        operation.join(3000, java.util.concurrent.TimeUnit.MILLISECONDS)
                    } catch (e: net.schmizz.sshj.connection.ConnectionException) {
                        if (e.cause is java.util.concurrent.TimeoutException) {
                            throw java.net.SocketTimeoutException("Mock SSH exec exceeded 3 seconds")
                        }
                        throw e
                    }
                    val code = operation.exitStatus ?: throw java.net.SocketTimeoutException(
                        "Mock SSH exec did not finish within 3 seconds"
                    )
                    val text = operation.inputStream.bufferedReader().readText().trim()
                    return text to code
                }
            }
        }

        override fun connected() = ssh.isConnected && ssh.isAuthenticated

        override fun scriptAvailable(service: ServiceActionPlan.Service): Boolean {
            val name = service.name
            return exec("CM_SCRIPT $name") == ("SCRIPT $name 1" to 0)
        }

        override fun read(service: ServiceActionPlan.Service): ServiceRecoveryEngine.State? {
            reads++
            if (reads == 2) onSecondRead?.invoke()
            val name = service.name
            val (response, code) = exec("CM_READ $name")
            if (code != 0) return null
            val parts = response.split(' ')
            if (parts.size != 4 || parts[0] != "STATE" || parts[1] != name) return null
            val running = when (parts[2]) {
                "1" -> true
                "0" -> false
                else -> return null
            }
            val pid = if (parts[3] == "-") null else parts[3].toIntOrNull() ?: return null
            return ServiceRecoveryEngine.State(running, pid)
        }

        override fun commandIfUnchanged(
            service: ServiceActionPlan.Service,
            action: ServiceActionPlan.Action,
            expected: ServiceRecoveryEngine.State
        ): Boolean? {
            onConditionalWrite?.invoke()
            val fault = nextFault
            nextFault = null
            val protocol = "CM_ACTION_IF ${service.name} ${action.argument} " +
                "${if (expected.running) 1 else 0} ${expected.pid ?: "-"}" +
                if (fault == null) "" else " $fault"
            val (_, code) = exec(protocol)
            return if (code == 3) null else code == 0
        }

        override fun command(
            service: ServiceActionPlan.Service,
            action: ServiceActionPlan.Action
        ): Boolean {
            val flag = nextFault
            nextFault = null
            val protocol = "CM_ACTION ${service.name} ${action.argument}" +
                if (flag == null) "" else " $flag"
            val (_, code) = exec(protocol)
            return code == 0
        }
    }
}
