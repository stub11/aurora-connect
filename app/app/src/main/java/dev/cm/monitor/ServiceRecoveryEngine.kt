package dev.cm.monitor

/**
 * Isolated service state machine; transport is injected by mock-only tests.
 * Never retries an unknown SSH write: after a transport error the actual
 * service state may already have changed. No production router integration.
 */
internal object ServiceRecoveryEngine {
    data class State(val running: Boolean, val pid: Int?)
    enum class Status {
        SUCCESS, PRECHECK_FAILED, COMMAND_FAILED, VERIFY_FAILED,
        ROLLED_BACK, ROLLBACK_FAILED
    }
    data class Outcome(
        val status: Status,
        val before: State?,
        val after: State?,
        val events: List<String>
    )

    interface MockTransport {
        fun connected(): Boolean
        fun scriptAvailable(service: ServiceActionPlan.Service): Boolean
        fun read(service: ServiceActionPlan.Service): State?
        fun command(service: ServiceActionPlan.Service, action: ServiceActionPlan.Action): Boolean
    }

    /** Test fixture supports atomic expected-state matching at its own endpoint.
     * This cannot make arbitrary real router init scripts transactional.
     */
    interface ConditionalMockTransport : MockTransport {
        /** true=accepted, false=command failed, null=expected state was stale. */
        fun commandIfUnchanged(
            service: ServiceActionPlan.Service,
            action: ServiceActionPlan.Action,
            expected: State
        ): Boolean?
    }

    fun run(
        transport: MockTransport,
        service: ServiceActionPlan.Service,
        action: ServiceActionPlan.Action
    ): Outcome {
        val events = mutableListOf<String>()
        fun outcome(status: Status, before: State?, after: State?, detail: String): Outcome =
            Outcome(status, before, after, events + detail)

        val connected = runCatching { transport.connected() }
            .getOrElse { return outcome(Status.PRECHECK_FAILED, null, null, "SSH check unavailable") }
        if (!connected) return outcome(Status.PRECHECK_FAILED, null, null, "SSH unavailable")
        events += "SSH ready"

        val script = runCatching { transport.scriptAvailable(service) }
            .getOrElse { return outcome(Status.PRECHECK_FAILED, null, null, "Init script check failed") }
        if (!script) return outcome(Status.PRECHECK_FAILED, null, null, "Init script unavailable")
        events += "Init script ready"

        val baseline = runCatching { transport.read(service) }
            .getOrElse { return outcome(Status.PRECHECK_FAILED, null, null, "Baseline read failed") }
            ?: return outcome(Status.PRECHECK_FAILED, null, null, "Baseline unavailable")
        if ((baseline.running && baseline.pid == null) || (!baseline.running && baseline.pid != null)) {
            return outcome(Status.PRECHECK_FAILED, baseline, null, "Inconsistent baseline")
        }
        events += "Baseline saved"

        // A second read immediately before the write detects competing clients
        // changing the service since the initial snapshot. This is not atomic,
        // but it reduces stale writes. Never undo an externally changed state.
        val prewrite = runCatching { transport.read(service) }
            .getOrElse {
                return outcome(Status.PRECHECK_FAILED, baseline, null,
                    "Prewrite recheck unavailable; no command sent")
            }
            ?: return outcome(Status.PRECHECK_FAILED, baseline, null,
                "Prewrite recheck missing; no command sent")
        if (prewrite != baseline) {
            return outcome(Status.PRECHECK_FAILED, baseline, prewrite,
                "State changed before command; no command sent")
        }
        events += "Prewrite state confirmed"

        // A failed SSH command may have been applied remotely before transport failed.
        // Read once if possible, but never blindly retry or undo an unknown action.
        val issuedResult = runCatching {
            if (transport is ConditionalMockTransport)
                transport.commandIfUnchanged(service, action, baseline)
            else transport.command(service, action)
        }
        if (issuedResult.isSuccess && issuedResult.getOrNull() == null) {
            val changed = runCatching { transport.read(service) }.getOrNull()
            return outcome(Status.PRECHECK_FAILED, baseline, changed,
                "Atomic expected-state check rejected stale command")
        }
        val issued = issuedResult.getOrDefault(false) == true
        events += when {
            issuedResult.isFailure -> "Command delivery unknown"
            issued -> "Command accepted"
            else -> "Command failed"
        }

        val observedResult = runCatching { transport.read(service) }
        val observed = observedResult.getOrNull()
        if (observed == null) {
            return outcome(
                Status.VERIFY_FAILED, baseline, null,
                "Postcheck unavailable; state unknown; no automatic recovery"
            )
        }
        if ((observed.running && observed.pid == null) || (!observed.running && observed.pid != null)) {
            events += "Inconsistent postcheck state"
        }
        val verified = issued && when (action) {
            ServiceActionPlan.Action.START -> observed.running && observed.pid != null
            ServiceActionPlan.Action.STOP -> !observed.running && observed.pid == null
            ServiceActionPlan.Action.RESTART -> observed.running && observed.pid != null &&
                (!baseline.running || observed.pid != baseline.pid)
        }
        if (verified) return outcome(Status.SUCCESS, baseline, observed, "Postcheck passed")
        events += "Postcheck did not verify requested action"

        // A rejected command must never undo a competing client's change.
        // It is not evidence that this client owns the current state.
        if (!issued && issuedResult.isSuccess && observed != baseline) {
            return outcome(Status.VERIFY_FAILED, baseline, observed,
                "Command rejected; concurrent state change suspected; no automatic recovery")
        }

        if (observed == baseline) {
            return outcome(
                if (issued || issuedResult.isFailure) Status.VERIFY_FAILED else Status.COMMAND_FAILED,
                baseline, observed,
                if (issuedResult.isFailure) "Command acknowledgement unknown; baseline unchanged"
                else "Baseline unchanged"
            )
        }
        // Do not compensate a command with unknown delivery. Caller should
        // diagnose it instead; otherwise rollback can overwrite external changes.
        if (issuedResult.isFailure) {
            return outcome(Status.VERIFY_FAILED, baseline, observed,
                "Command delivery unknown; manual recovery required")
        }

        val undo = if (baseline.running) ServiceActionPlan.Action.START
                   else ServiceActionPlan.Action.STOP
        val reverted = runCatching { transport.command(service, undo) }
        if (reverted.isFailure) {
            return outcome(Status.ROLLBACK_FAILED, baseline, observed, "Recovery command unavailable")
        }
        val finalState = runCatching { transport.read(service) }.getOrNull()
        if (finalState == null) {
            return outcome(Status.ROLLBACK_FAILED, baseline, null,
                "Recovery postcheck unavailable; final state unknown")
        }
        val recovered = reverted.getOrDefault(false) &&
            finalState.running == baseline.running &&
            (!baseline.running && finalState.pid == null || baseline.running && finalState.pid != null)
        return outcome(
            if (recovered) Status.ROLLED_BACK else Status.ROLLBACK_FAILED,
            baseline, finalState,
            if (recovered) "Baseline restored" else "Recovery failed"
        )
    }
}
