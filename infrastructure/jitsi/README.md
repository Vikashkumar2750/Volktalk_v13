# Vdaa Talk Media Infrastructure (Jitsi Stack)

This directory wires the four Jitsi upstream repositories specified in the **Vdaa Talk by Techaavik** blueprint:

1. **`jitsi/docker-jitsi-meet`** (`infrastructure/jitsi/`):
   - Self-hosted Prosody XMPP + Jicofo + Jitsi Videobridge + Coturn deployment on an Ubuntu 24.04 VPS (`meet.vdaatalk.com`).
   - Firewall ports: `80/tcp` (ACME), `443/tcp` (HTTPS/WSS), `10000/udp` (JVB WebRTC media), `3478/udp` & `5349/tcp` (Coturn).
   - Enforces `ENABLE_AUTH=1`, `AUTH_TYPE=jwt`, `ENABLE_GUESTS=0`, `JWT_ALLOW_EMPTY=0`.
   - Includes `jwt-issuer.ts` implementing Blueprint §8.2 short-lived HS256 JWT issuance via `jose` (`SignJWT`).

2. **`jitsi/lib-jitsi-meet`** (`infrastructure/web-jitsi/vdaaJitsiClient.ts`):
   - Headless WebRTC conference adapter for the Next.js web client using `JitsiMeetJS.init()`, `JitsiConnection`, `JitsiConference`, remote `<audio>` track attachment, and audio-level listeners without Jitsi's default video UI.

3. **`jitsi/jitsi-meet` & `jitsi/jitsi-meet-react-native-sdk` (`org.jitsi.react:jitsi-meet-sdk`)**:
   - Native Android WebRTC bridge (`JitsiConferenceBridge`) embedded inside Vdaa Talk's custom 10-seat Compose Voice Room & Random 1-to-1 Call stage.
   - Defaults out-of-the-box to the open community WebRTC endpoint (`https://meet.ffmuc.net`) for immediate zero-login audio testing, and switches in one tap to your self-hosted `https://meet.vdaatalk.com` VPS + HS256 JWT token via Profile or Room Info.
   - Disables Jitsi video/prejoin/lobby/tile-view/invite/toolbox chrome (`audioOnly = true`, `videoMuted = true`) and binds microphone publishing (`BroadcastIntentHelper.buildSetAudioMutedIntent`) strictly to Vdaa Talk's backend-authoritative 10-seat & mic precedence rules (`platform_muted` > `announcement_locked` > `owner_muted`/`admin_muted` > `self_muted` > `allowed`).
