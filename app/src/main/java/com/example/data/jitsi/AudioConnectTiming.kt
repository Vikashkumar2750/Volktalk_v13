package com.example.data.jitsi

/**
 * Measures where the time goes between tapping a room and hearing it: getting a token, reaching
 * the voice server, and finishing the conference handshake.
 */
class AudioConnectTiming {

    data class Report(
        val roomName: String,
        val prepareMs: Long,
        val serverMs: Long,
        val handshakeMs: Long
    ) {
        val totalMs: Long get() = prepareMs + serverMs + handshakeMs

        fun summary(): String =
            "total ${totalMs}ms (token $prepareMs, reach server $serverMs, handshake $handshakeMs)"
    }

    private var roomName: String = ""
    private var startedAtMs: Long = UNSET
    private var joinSentAtMs: Long = UNSET
    private var handshakeAtMs: Long = UNSET

    /** Starts the clock. A repeat for the room already being timed keeps the first tap. */
    fun start(room: String, nowMs: Long) {
        if (startedAtMs != UNSET && room == roomName) return
        roomName = room
        startedAtMs = nowMs
        joinSentAtMs = UNSET
        handshakeAtMs = UNSET
    }

    /** Marks the join request. Retries keep the first one, so waiting on a retry is counted. */
    fun markJoinSent(room: String, nowMs: Long) {
        start(room, nowMs)
        if (joinSentAtMs == UNSET) joinSentAtMs = nowMs
    }

    fun markHandshake(nowMs: Long) {
        if (startedAtMs != UNSET && handshakeAtMs == UNSET) handshakeAtMs = nowMs
    }

    /** Stops the clock and returns the report, or null when nothing was being timed. */
    fun finish(nowMs: Long): Report? {
        if (startedAtMs == UNSET || joinSentAtMs == UNSET) return null
        val handshake = if (handshakeAtMs == UNSET) nowMs else handshakeAtMs
        val report = Report(
            roomName = roomName,
            prepareMs = joinSentAtMs - startedAtMs,
            serverMs = handshake - joinSentAtMs,
            handshakeMs = nowMs - handshake
        )
        cancel()
        return report
    }

    fun cancel() {
        startedAtMs = UNSET
        joinSentAtMs = UNSET
        handshakeAtMs = UNSET
    }

    private companion object {
        const val UNSET = -1L
    }
}
