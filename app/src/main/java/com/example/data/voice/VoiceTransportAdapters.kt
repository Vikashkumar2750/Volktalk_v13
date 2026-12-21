package com.example.data.voice

import android.annotation.SuppressLint
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.jitsi.JitsiConferenceBridge
import com.example.data.jitsi.JitsiIceServer
import com.example.data.jitsi.JitsiSessionPhase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import org.json.JSONObject

/**
 * Wraps the existing [JitsiConferenceBridge] as the unlimited Layer-3 fallback adapter.
 */
class JitsiVoiceAdapter(
    private val jitsiBridge: JitsiConferenceBridge
) : VoiceTransportAdapter {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override val provider: VoiceProviderType = VoiceProviderType.JITSI

    override val state: StateFlow<VoiceSessionState> = jitsiBridge.state
        .map { js ->
            VoiceSessionState(
                provider = VoiceProviderType.JITSI,
                phase = when (js.phase) {
                    JitsiSessionPhase.IDLE -> VoiceSessionPhase.IDLE
                    JitsiSessionPhase.CONNECTING -> VoiceSessionPhase.CONNECTING
                    JitsiSessionPhase.CONNECTED -> VoiceSessionPhase.CONNECTED
                    JitsiSessionPhase.TERMINATED -> VoiceSessionPhase.IDLE
                    JitsiSessionPhase.ERROR -> VoiceSessionPhase.FAILED
                },
                channelId = js.roomName,
                isMuted = js.sdkAudioMuted,
                participantCount = js.participantCount,
                lastError = js.lastError
            )
        }
        .stateIn(scope, SharingStarted.Eagerly, VoiceSessionState(provider = VoiceProviderType.JITSI))

    override val remoteSpeakingUids: StateFlow<Set<String>> = jitsiBridge.remoteSpeakingUids

    override fun connect(
        credentials: VoiceMediaCredentials,
        displayName: String,
        startMuted: Boolean
    ) {
        jitsiBridge.joinAudioConference(
            serverUrl = credentials.serverUrl.ifBlank { "https://meet.ffmuc.net" },
            roomName = credentials.channelId,
            displayName = displayName,
            jwtToken = credentials.token,
            startMuted = startMuted,
            iceServers = credentials.iceServers.map {
                JitsiIceServer(it.urls, it.username, it.credential)
            }
        )
    }

    override fun setMuted(muted: Boolean) {
        jitsiBridge.syncAudioMuted(muted)
    }

    override fun setParticipantVolume(participantId: String, volume: Float) {
        jitsiBridge.setParticipantVolume(participantId, participantId, volume)
    }

    override fun disconnect() {
        jitsiBridge.leaveConference()
    }
}

/**
 * Zero-bloat WebRTC audio adapter for LiveKit & Agora using Android System WebView's
 * hardware-accelerated Chromium WebRTC stack (Opus, AEC, NS, AGC) — avoiding duplicate
 * `org.webrtc.*` / `libjingle_peerconnection_so.so` collisions with Jitsi SDK.
 */
class WebRtcBridgeVoiceAdapter(
    override val provider: VoiceProviderType
) : VoiceTransportAdapter {
    private val _state = MutableStateFlow(VoiceSessionState(provider = provider))
    override val state: StateFlow<VoiceSessionState> = _state.asStateFlow()

    private val _remoteSpeakingUids = MutableStateFlow<Set<String>>(emptySet())
    override val remoteSpeakingUids: StateFlow<Set<String>> = _remoteSpeakingUids.asStateFlow()

    private val _pendingCredentials = MutableStateFlow<VoiceMediaCredentials?>(null)
    val pendingCredentials: StateFlow<VoiceMediaCredentials?> = _pendingCredentials.asStateFlow()

    @Volatile
    private var attachedWebView: WebView? = null
    @Volatile
    private var desiredMuted: Boolean = true
    @Volatile
    private var noiseCancellationEnabled: Boolean = true
    @Volatile
    private var farFieldVoiceBoostEnabled: Boolean = true

    internal fun attachWebView(webView: WebView?) {
        attachedWebView = webView
    }

    fun setAudioProcessing(
        noiseCancellation: Boolean,
        farFieldVoiceBoost: Boolean
    ) {
        noiseCancellationEnabled = noiseCancellation
        farFieldVoiceBoostEnabled = farFieldVoiceBoost
        attachedWebView?.post {
            attachedWebView?.evaluateJavascript(
                "window.voktalkSetAudioProcessing && window.voktalkSetAudioProcessing($noiseCancellation, $farFieldVoiceBoost);",
                null
            )
        }
    }

    override fun connect(
        credentials: VoiceMediaCredentials,
        displayName: String,
        startMuted: Boolean
    ) {
        desiredMuted = startMuted
        _pendingCredentials.value = credentials
        _state.value = VoiceSessionState(
            provider = provider,
            phase = VoiceSessionPhase.CONNECTING,
            channelId = credentials.channelId,
            isMuted = startMuted,
            participantCount = 1
        )
        val wv = attachedWebView ?: return
        dispatchConnectJs(wv, credentials, startMuted)
    }

    internal fun dispatchConnectJs(
        webView: WebView,
        credentials: VoiceMediaCredentials,
        startMuted: Boolean
    ) {
        val cfgJson = JSONObject().apply {
            put("provider", provider.wireValue)
            put("token", credentials.token)
            put("serverUrl", credentials.serverUrl)
            put("appId", credentials.appId)
            put("channelId", credentials.channelId)
            put("uid", credentials.participantNumericUid)
            put("identity", credentials.participantIdentity)
            put("startMuted", startMuted)
            put("noiseCancellation", noiseCancellationEnabled)
            put("farFieldVoiceBoost", farFieldVoiceBoostEnabled)
        }.toString()
        webView.post {
            webView.evaluateJavascript("window.voktalkConnect && window.voktalkConnect($cfgJson);", null)
        }
    }

    override fun setMuted(muted: Boolean) {
        desiredMuted = muted
        _state.value = _state.value.copy(isMuted = muted)
        attachedWebView?.post {
            attachedWebView?.evaluateJavascript("window.voktalkSetMuted && window.voktalkSetMuted($muted);", null)
        }
    }

    override fun setParticipantVolume(participantId: String, volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        val safeId = JSONObject.quote(participantId)
        attachedWebView?.post {
            attachedWebView?.evaluateJavascript(
                "window.voktalkSetVolume && window.voktalkSetVolume($safeId, $clamped);",
                null
            )
        }
    }

    override fun disconnect() {
        _pendingCredentials.value = null
        attachedWebView?.post {
            attachedWebView?.evaluateJavascript("window.voktalkDisconnect && window.voktalkDisconnect();", null)
        }
        _remoteSpeakingUids.value = emptySet()
        _state.value = VoiceSessionState(provider = provider, phase = VoiceSessionPhase.IDLE)
    }

    internal fun onBridgeConnected(participantCount: Int) {
        _state.value = _state.value.copy(
            phase = VoiceSessionPhase.CONNECTED,
            participantCount = participantCount.coerceAtLeast(1),
            lastError = null
        )
    }

    internal fun onBridgeError(message: String) {
        _state.value = _state.value.copy(
            phase = VoiceSessionPhase.FAILED,
            lastError = message.take(200)
        )
    }

    internal fun onBridgeSpeakingChanged(speakingIdsCsv: String) {
        _remoteSpeakingUids.value = speakingIdsCsv
            .split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .toSet()
    }
}

/**
 * Hidden 1dp Chromium WebRTC audio host mounted ONLY when a room's active provider is
 * [VoiceProviderType.LIVEKIT] or [VoiceProviderType.AGORA].
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebRtcProviderAudioHost(
    adapter: WebRtcBridgeVoiceAdapter,
    credentials: VoiceMediaCredentials,
    startMuted: Boolean,
    noiseCancellationEnabled: Boolean = true,
    farFieldVoiceBoostEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val html = buildAudioBridgeHtml(adapter.provider)
    val baseOrigin = when (adapter.provider) {
        VoiceProviderType.LIVEKIT -> "https://livekit.voktalk.local/"
        VoiceProviderType.AGORA -> "https://agora.voktalk.local/"
        VoiceProviderType.JITSI -> "https://jitsi.voktalk.local/"
    }

    DisposableEffect(adapter) {
        adapter.setAudioProcessing(noiseCancellationEnabled, farFieldVoiceBoostEnabled)
        onDispose {
            adapter.disconnect()
            adapter.attachWebView(null)
        }
    }

    LaunchedEffect(adapter, noiseCancellationEnabled, farFieldVoiceBoostEnabled) {
        adapter.setAudioProcessing(noiseCancellationEnabled, farFieldVoiceBoostEnabled)
    }

    AndroidView(
        modifier = modifier.size(1.dp),
        factory = { ctx ->
            WebView(ctx).apply {
                visibility = View.INVISIBLE
                settings.javaScriptEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.domStorageEnabled = true
                settings.cacheMode = WebSettings.LOAD_DEFAULT
                addJavascriptInterface(
                    object {
                        @JavascriptInterface
                        fun onConnected(count: Int) {
                            adapter.onBridgeConnected(count)
                        }

                        @JavascriptInterface
                        fun onError(msg: String) {
                            adapter.onBridgeError(msg)
                        }

                        @JavascriptInterface
                        fun onSpeaking(csv: String) {
                            adapter.onBridgeSpeakingChanged(csv)
                        }
                    },
                    "VoktalkNative"
                )
                webChromeClient = object : WebChromeClient() {
                    override fun onPermissionRequest(request: PermissionRequest?) {
                        val audioResources = request?.resources?.filter {
                            it == PermissionRequest.RESOURCE_AUDIO_CAPTURE
                        }?.toTypedArray()
                        if (!audioResources.isNullOrEmpty()) {
                            request.grant(audioResources)
                        } else {
                            request?.deny()
                        }
                    }
                }
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        if (view != null) {
                            adapter.attachWebView(view)
                            adapter.setAudioProcessing(noiseCancellationEnabled, farFieldVoiceBoostEnabled)
                            adapter.dispatchConnectJs(view, credentials, startMuted)
                        }
                    }
                }
                loadDataWithBaseURL(baseOrigin, html, "text/html", "UTF-8", null)
            }
        }
    )

    LaunchedEffect(credentials.token, credentials.channelId, startMuted) {
        adapter.setMuted(startMuted)
    }
}

private fun buildAudioBridgeHtml(provider: VoiceProviderType): String {
    val sdkScriptTag = when (provider) {
        VoiceProviderType.LIVEKIT ->
            "<script src=\"https://cdn.jsdelivr.net/npm/livekit-client@2/dist/livekit-client.umd.min.js\"></script>"
        VoiceProviderType.AGORA ->
            "<script src=\"https://download.agora.io/sdk/release/AgoraRTC_N-4.22.0.js\"></script>"
        VoiceProviderType.JITSI -> ""
    }
    return """
        <!doctype html>
        <html>
        <head><meta charset="utf-8">$sdkScriptTag</head>
        <body>
        <script>
        (function() {
          let lkRoom = null;
          let lkCustomTrack = null;
          let agoraClient = null;
          let agoraMicTrack = null;
          let dspCtx = null;
          let dspRawStream = null;
          let dspHpfNode = null;
          let dspPresenceNode = null;
          let dspCompNode = null;
          let dspGainNode = null;
          let currentNc = true;
          let currentBoost = true;
          const remoteTracks = new Map();
          const desiredVolumes = new Map();

          function applyDspParameters() {
            if (!dspCtx) return;
            try {
              if (dspHpfNode) {
                dspHpfNode.frequency.value = currentNc ? 115 : 20;
              }
              if (dspPresenceNode) {
                dspPresenceNode.gain.value = currentBoost ? 3.5 : 0.0;
              }
              if (dspCompNode) {
                dspCompNode.ratio.value = currentBoost ? 4.5 : 1.0;
              }
              if (dspGainNode) {
                dspGainNode.gain.value = currentBoost ? 1.85 : 1.0;
              }
            } catch (_) {}
          }

          function teardownDsp() {
            try { if (dspRawStream) dspRawStream.getTracks().forEach(t => t.stop()); } catch (_) {}
            dspRawStream = null;
            try { if (dspCtx) dspCtx.close(); } catch (_) {}
            dspCtx = null;
            dspHpfNode = null;
            dspPresenceNode = null;
            dspCompNode = null;
            dspGainNode = null;
          }

          async function createDspMediaStreamTrack(ncEnabled, boostEnabled) {
            currentNc = !!ncEnabled;
            currentBoost = !!boostEnabled;
            const rawStream = await navigator.mediaDevices.getUserMedia({
              audio: {
                echoCancellation: true,
                noiseSuppression: currentNc,
                autoGainControl: currentBoost,
                channelCount: 1
              }
            });
            const AudioCtx = window.AudioContext || window.webkitAudioContext;
            if (!AudioCtx) {
              dspRawStream = rawStream;
              return rawStream.getAudioTracks()[0];
            }
            teardownDsp();
            dspRawStream = rawStream;
            dspCtx = new AudioCtx();
            const src = dspCtx.createMediaStreamSource(rawStream);
            dspHpfNode = dspCtx.createBiquadFilter();
            dspHpfNode.type = 'highpass';
            dspHpfNode.Q.value = 0.707;
            dspPresenceNode = dspCtx.createBiquadFilter();
            dspPresenceNode.type = 'peaking';
            dspPresenceNode.frequency.value = 2600;
            dspPresenceNode.Q.value = 1.1;
            dspCompNode = dspCtx.createDynamicsCompressor();
            dspCompNode.threshold.value = -30;
            dspCompNode.knee.value = 18;
            dspCompNode.attack.value = 0.004;
            dspCompNode.release.value = 0.14;
            dspGainNode = dspCtx.createGain();
            applyDspParameters();
            const dest = dspCtx.createMediaStreamDestination();
            src.connect(dspHpfNode);
            dspHpfNode.connect(dspPresenceNode);
            dspPresenceNode.connect(dspCompNode);
            dspCompNode.connect(dspGainNode);
            dspGainNode.connect(dest);
            return dest.stream.getAudioTracks()[0];
          }

          function applyTargetVolume(target, vol) {
            if (!target) return;
            const clamped = Math.max(0, Math.min(1, Number(vol)));
            if (typeof target.setVolume === 'function') {
              target.setVolume(Math.round(clamped * 100));
            } else if ('volume' in target) {
              target.volume = clamped;
              target.muted = clamped <= 0.001;
            }
          }

          window.voktalkSetAudioProcessing = function(nc, boost) {
            currentNc = !!nc;
            currentBoost = !!boost;
            applyDspParameters();
          };

          window.voktalkConnect = async function(cfg) {
            try {
              currentNc = cfg.noiseCancellation !== false;
              currentBoost = cfg.farFieldVoiceBoost !== false;
              if (cfg.provider === 'LIVEKIT') {
                if (!window.LivekitClient) throw new Error('LiveKit WebRTC SDK unavailable');
                lkRoom = new window.LivekitClient.Room({
                  adaptiveStream: false,
                  dynacast: false,
                  audioCaptureDefaults: {
                    echoCancellation: true,
                    noiseSuppression: currentNc,
                    autoGainControl: currentBoost
                  }
                });
                lkRoom.on(window.LivekitClient.RoomEvent.TrackSubscribed, (track, pub, participant) => {
                  if (track.kind === 'audio') {
                    const pid = String(participant.identity);
                    const el = track.attach();
                    el.autoplay = true;
                    document.body.appendChild(el);
                    remoteTracks.set(pid, el);
                    if (desiredVolumes.has(pid)) {
                      applyTargetVolume(el, desiredVolumes.get(pid));
                    }
                  }
                });
                lkRoom.on(window.LivekitClient.RoomEvent.ActiveSpeakersChanged, (speakers) => {
                  const ids = (speakers || []).map(s => s.identity).join(',');
                  window.VoktalkNative && window.VoktalkNative.onSpeaking(ids);
                });
                await lkRoom.connect(cfg.serverUrl, cfg.token);
                try {
                  const processedTrack = await createDspMediaStreamTrack(currentNc, currentBoost);
                  processedTrack.enabled = !cfg.startMuted;
                  lkCustomTrack = new window.LivekitClient.LocalAudioTrack(processedTrack);
                  await lkRoom.localParticipant.publishTrack(lkCustomTrack);
                } catch (_) {
                  await lkRoom.localParticipant.setMicrophoneEnabled(!cfg.startMuted);
                }
                window.VoktalkNative && window.VoktalkNative.onConnected((lkRoom.remoteParticipants.size || 0) + 1);
              } else if (cfg.provider === 'AGORA') {
                if (!window.AgoraRTC) throw new Error('Agora WebRTC SDK unavailable');
                agoraClient = window.AgoraRTC.createClient({ mode: 'rtc', codec: 'vp8' });
                agoraClient.on('user-published', async (user, mediaType) => {
                  await agoraClient.subscribe(user, mediaType);
                  if (mediaType === 'audio' && user.audioTrack) {
                    const auid = String(user.uid);
                    user.audioTrack.play();
                    remoteTracks.set(auid, user.audioTrack);
                    if (desiredVolumes.has(auid)) {
                      applyTargetVolume(user.audioTrack, desiredVolumes.get(auid));
                    }
                  }
                });
                await agoraClient.join(cfg.appId, cfg.channelId, cfg.token || null, cfg.uid || null);
                try {
                  const processedTrack = await createDspMediaStreamTrack(currentNc, currentBoost);
                  agoraMicTrack = window.AgoraRTC.createCustomAudioTrack({ mediaStreamTrack: processedTrack });
                } catch (_) {
                  agoraMicTrack = await window.AgoraRTC.createMicrophoneAudioTrack({
                    AEC: true, ANS: currentNc, AGC: currentBoost
                  });
                }
                await agoraMicTrack.setEnabled(!cfg.startMuted);
                await agoraClient.publish([agoraMicTrack]);
                window.VoktalkNative && window.VoktalkNative.onConnected((agoraClient.remoteUsers.length || 0) + 1);
              }
            } catch (err) {
              window.VoktalkNative && window.VoktalkNative.onError(String(err && err.message ? err.message : err));
            }
          };

          window.voktalkSetMuted = async function(muted) {
            try {
              if (lkCustomTrack && lkCustomTrack.mediaStreamTrack) {
                lkCustomTrack.mediaStreamTrack.enabled = !muted;
              }
              if (lkRoom && lkRoom.localParticipant && !lkCustomTrack) {
                await lkRoom.localParticipant.setMicrophoneEnabled(!muted);
              }
              if (agoraMicTrack) {
                await agoraMicTrack.setEnabled(!muted);
              }
            } catch (_) {}
          };

          window.voktalkSetVolume = function(id, vol) {
            const key = String(id);
            const clamped = Math.max(0, Math.min(1, Number(vol)));
            desiredVolumes.set(key, clamped);
            applyTargetVolume(remoteTracks.get(key), clamped);
          };

          window.voktalkDisconnect = async function() {
            try { if (lkCustomTrack) { lkCustomTrack.stop(); lkCustomTrack = null; } } catch (_) {}
            try { if (lkRoom) { await lkRoom.disconnect(); lkRoom = null; } } catch (_) {}
            try { if (agoraMicTrack) { agoraMicTrack.close(); agoraMicTrack = null; } } catch (_) {}
            try { if (agoraClient) { await agoraClient.leave(); agoraClient = null; } } catch (_) {}
            teardownDsp();
            remoteTracks.clear();
            desiredVolumes.clear();
          };
        })();
        </script>
        </body>
        </html>
    """.trimIndent()
}
