package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.jitsi.JitsiConferenceBridge
import com.example.data.jitsi.JitsiMediaCredentials
import com.example.data.jitsi.JitsiRoomPreconnector
import com.example.data.jitsi.JitsiServerConfig
import com.example.data.jitsi.JitsiSessionPhase
import com.example.data.jitsi.JitsiTokenFetcher
import com.example.data.model.UserProfile
import com.example.data.model.VoiceRoom
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class JitsiTokenFetcherTest {

    @Before
    fun setUp() {
        JitsiTokenFetcher.clearCache()
        JitsiTokenFetcher.clockMs = { System.currentTimeMillis() }
    }

    @After
    fun tearDown() {
        JitsiTokenFetcher.clearCache()
        JitsiTokenFetcher.clockMs = { System.currentTimeMillis() }
    }

    @Test
    fun parseMediaCredentialsJson_extractsJwtServerUrlTtlAndTurnStunIceServers() {
        val fullPayload = """
            {
              "token": "eyJhbGciOiJIUzI1NiJ9.payload.sig",
              "serverUrl": "https://meet.voktalk.com",
              "ttlSeconds": 1800,
              "iceServers": [
                { "urls": "stun:turn.vdaatalk.com:3478" },
                {
                  "urls": [
                    "turn:turn.vdaatalk.com:3478?transport=udp",
                    "turns:turn.vdaatalk.com:5349?transport=tcp"
                  ],
                  "username": "1799999999:user_123",
                  "credential": "hmac_secret_value"
                }
              ]
            }
        """.trimIndent()

        val parsed = JitsiTokenFetcher.parseMediaCredentialsJson(fullPayload)
        assertEquals("eyJhbGciOiJIUzI1NiJ9.payload.sig", parsed.jwtToken)
        assertEquals("https://meet.voktalk.com", parsed.serverUrlOverride)
        assertEquals(1800L, parsed.ttlSeconds)
        assertEquals(2, parsed.iceServers.size)
        assertEquals(listOf("stun:turn.vdaatalk.com:3478"), parsed.iceServers[0].urls)
        assertEquals(
            listOf(
                "turn:turn.vdaatalk.com:3478?transport=udp",
                "turns:turn.vdaatalk.com:5349?transport=tcp"
            ),
            parsed.iceServers[1].urls
        )
        assertEquals("1799999999:user_123", parsed.iceServers[1].username)
        assertEquals("hmac_secret_value", parsed.iceServers[1].credential)

        val altPayload = """
            {
              "jwt": "alt.jwt.token",
              "publicUrl": "https://voice.example.org",
              "expiresIn": 900,
              "turn": {
                "url": "turn:turn.example.org:3478?transport=udp",
                "username": "ephem_u",
                "password": "ephem_password"
              }
            }
        """.trimIndent()
        val parsedAlt = JitsiTokenFetcher.parseMediaCredentialsJson(altPayload)
        assertEquals("alt.jwt.token", parsedAlt.jwtToken)
        assertEquals("https://voice.example.org", parsedAlt.serverUrlOverride)
        assertEquals(900L, parsedAlt.ttlSeconds)
        assertEquals(1, parsedAlt.iceServers.size)
        assertEquals("ephem_u", parsedAlt.iceServers[0].username)
        assertEquals("ephem_password", parsedAlt.iceServers[0].credential)
    }

    @Test
    fun prefetchCache_deduplicatesConcurrentRequestsCachesUntilExpiryAndHonorsForceRefresh() = runBlocking {
        var fakeNow = 10_000L
        JitsiTokenFetcher.clockMs = { fakeNow }

        val fetchCount = AtomicInteger(0)
        val gate = CompletableDeferred<Unit>()
        val endpoint = "https://tokens.vdaatalk.com/jitsi"
        val roomName = "vdaa-room-vd123456"
        val config = JitsiServerConfig(
            serverUrl = "https://meet.voktalk.com",
            tokenEndpointUrl = endpoint,
            isSelfHosted = true
        )

        // Two overlapping callers (tap pre-fetch + VoiceRoomViewModel mount) share ONE HTTP fetch
        val first = async {
            JitsiTokenFetcher.resolveWithCacheAndDeduplication(
                endpoint = endpoint,
                roomName = roomName,
                role = "listener",
                userId = "uid_1"
            ) {
                fetchCount.incrementAndGet()
                gate.await()
                JitsiMediaCredentials(
                    jwtToken = "jwt_v1",
                    serverUrlOverride = "https://meet.voktalk.com",
                    ttlSeconds = 300L
                )
            }
        }
        val second = async {
            JitsiTokenFetcher.resolveWithCacheAndDeduplication(
                endpoint = endpoint,
                roomName = roomName,
                role = "listener",
                userId = "uid_1"
            ) {
                fetchCount.incrementAndGet()
                JitsiMediaCredentials(jwtToken = "should_not_be_called")
            }
        }
        gate.complete(Unit)

        assertEquals("jwt_v1", first.await().getOrThrow().jwtToken)
        assertEquals("jwt_v1", second.await().getOrThrow().jwtToken)
        assertEquals(1, fetchCount.get())

        // Synchronous zero-suspend lookup returns cached credentials immediately
        val syncCached = JitsiTokenFetcher.getCachedMediaCredentials(
            config = config,
            roomName = roomName,
            role = "listener",
            userIdOverride = "uid_1"
        )
        assertNotNull(syncCached)
        assertEquals("jwt_v1", syncCached?.jwtToken)

        // Force refresh bypasses cache for manual reconnect
        val refreshed = JitsiTokenFetcher.resolveWithCacheAndDeduplication(
            endpoint = endpoint,
            roomName = roomName,
            role = "listener",
            userId = "uid_1",
            forceRefresh = true
        ) {
            fetchCount.incrementAndGet()
            JitsiMediaCredentials(jwtToken = "jwt_v2", ttlSeconds = 300L)
        }
        assertEquals("jwt_v2", refreshed.getOrThrow().jwtToken)
        assertEquals(2, fetchCount.get())

        // Advancing clock past TTL (300s - 60s safety margin = 240s) expires the cache entry
        fakeNow += 245_000L
        assertNull(
            JitsiTokenFetcher.getCachedMediaCredentials(
                config = config,
                roomName = roomName,
                role = "listener",
                userIdOverride = "uid_1"
            )
        )
    }

    @Test
    fun roomPreconnector_startsSilentSdkConnectionOnTapPromotesSeamlesslyAndSafelyAbortsUnclaimed() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val bridge = JitsiConferenceBridge(context)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val preconnector = JitsiRoomPreconnector(
            scope = scope,
            jitsiBridge = bridge,
            currentUserId = "u_listener",
            isSafetyAdmin = false
        )
        val room = VoiceRoom(
            id = "room_1",
            roomCode = "VD998877",
            title = "Chill Lounge",
            status = "active"
        )
        val profile = UserProfile(username = "Vdaa_9001", displayName = "Aarav", anonymousMode = false)
        val config = JitsiServerConfig()

        // 1. Tapping room immediately starts a silent SDK connection BEFORE UI navigation completes
        preconnector.prefetchAndConnectRoom(
            room = room,
            profile = profile,
            config = config,
            isStealthMode = false,
            canConnectBridgeNow = true
        )
        assertEquals(JitsiSessionPhase.CONNECTING, bridge.state.value.phase)
        assertEquals("vdaa-room-vd998877", bridge.state.value.roomName)
        assertTrue(bridge.state.value.isSilentPreconnect)
        assertEquals("Connecting audio...", bridge.state.value.statusDetail)
        assertTrue(bridge.state.value.sdkAudioMuted)

        // 2. Unclaimed abort (e.g., invalid code or user cancelled before entering) tears down cleanly
        preconnector.cancelPreconnect("VD998877")
        assertEquals(JitsiSessionPhase.IDLE, bridge.state.value.phase)
        assertFalse(bridge.state.value.isSilentPreconnect)

        // 3. Once claimed and promoted by VoiceRoomViewModel, cancelPreconnect never disrupts live room
        preconnector.prefetchAndConnectRoom(room, profile, config, canConnectBridgeNow = true)
        preconnector.markRoomClaimed("vdaa-room-vd998877")
        val promoted = bridge.promoteSilentPreconnect("vdaa-room-vd998877", muted = false)
        assertTrue(promoted)
        assertFalse(bridge.state.value.isSilentPreconnect)
        assertEquals(JitsiSessionPhase.CONNECTING, bridge.state.value.phase)

        preconnector.cancelPreconnect("vdaa-room-vd998877")
        assertEquals(JitsiSessionPhase.CONNECTING, bridge.state.value.phase)

        preconnector.dispose()
        bridge.dispose()
        scope.cancel()
    }
}
