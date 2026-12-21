# Voktalk — Cascading Voice Engine Plan, Market Research & Zero-Cost Feature Roadmap

> **Document Purpose:**
> 1. Explain the exact technical root cause of the **connection lag and beep sound** when entering a Voktalk voice room.
> 2. Design a **Cascading Multi-Provider Voice Failover Architecture (`LiveKit → Agora → Jitsi`)** to maximize free monthly voice minutes with near-instant audio and zero single-point failure.
> 3. Present **market research on top social voice-room apps**, uncover real user pain points, and define a **100% free-of-cost (₹0 extra infra)** feature roadmap.
> 4. Specify the **In-Room Interactive Social Games Engine** (**Rapid Fire**, **Truth & Dare**, **Debatable Topics** — 100+ unique prompts each, daily rotation, compact closable/minimizable UI).

---

## Part 1: Why Audio Connection Lag & the Beep Sound Happen

### 1.1 Why You Hear a Beep Sound for a Few Seconds
The beep is **not a bug or a Jitsi server error** — it is an **intentional audio cue coded inside Voktalk**.

- **Exact Source:** `app/src/main/java/com/example/data/audio/VoiceAudioEngine.kt` (`resolveRoomConnectingToneMode`)
- **What happens:** The moment you enter a voice room, Voktalk sets `isAudioConnecting = true` and plays a synthesized `AudioTrack` pulse (`CallToneMode.CONNECTING`) continuously until Jitsi fires `CONFERENCE_JOINED`.
- **Fix (Immediate, ₹0):** Disable `CallToneMode.CONNECTING` in voice rooms and optionally play a single subtle 70 ms soft chime *after* voice actually connects.

### 1.2 Why There Is a 3–6 Second Connection Delay
| Step | What Happens Under the Hood | Typical Delay (India 4G/5G) |
| :--- | :--- | :---: |
| **1. Public Server Distance (`meet.ffmuc.net`)** | Default community server in `JitsiConfigStore.kt` is `https://meet.ffmuc.net` (hosted in **Munich, Germany**). India ↔ Germany RTT is **180–260 ms per packet**. | **1.5 – 3.0 s** |
| **2. Multi-Step Jitsi Signaling** | DNS + TLS → WebSocket/BOSH → Prosody XMPP MUC → Jicofo focus → JVB Colibri → ICE/DTLS/SRTP (~8–12 round trips). | **0.8 – 1.8 s** |
| **3. React Native SDK Bridge Overhead** | `org.jitsi.react:jitsi-meet-sdk` initializes a React Native JS runtime + `lib-jitsi-meet` inside `JitsiMeetView` on every join/switch. | **0.8 – 1.2 s** |
| **4. Indian Mobile CGNAT (Jio / Airtel / Vi)** | Strict Carrier-Grade NAT delays UDP/STUN hole-punching without a nearby India/Singapore TURN/JVB relay. | **0.5 – 1.5 s** |
| **5. Cold Token Endpoint (if enabled)** | Cold-starting Railway `/api/jitsi-token` adds an extra HTTPS round-trip when not pre-fetched. | **0.3 – 1.2 s** |
| **Total Perceived Join Lag** | **Beep plays throughout this entire window** | **~3.5 – 6.5 s** |

---

## Part 2: Cascading Voice Failover Plan (`LiveKit → Agora → Jitsi`)

### 2.1 Reality Check on Free Monthly Voice Minutes
Stacking providers in sequence is **100% technically possible and a smart cost-control strategy**, provided we know the real free-tier limits and engineer room-level synchronization properly:

| Priority | Provider | Real Free Monthly Quota | India Join Latency | Notes |
| :---: | :--- | :--- | :---: | :--- |
| **#1 Primary** | **LiveKit** | • **LiveKit Cloud Free Tier:** ~5,000 WebRTC mins/mo + 50 GB bandwidth<br>• **Self-Hosted LiveKit (Oracle Cloud Always-Free ARM — Mumbai/Hyderabad, 4 vCPU / 24 GB RAM):** **100,000+ mins/mo (Unlimited for ₹0!)** | **0.3 – 0.7 s** | Native Kotlin SDK (`livekit-android`), lowest battery, crisp audio. |
| **#2 Secondary** | **Agora Voice SDK** | **10,000 free audio mins/month** (resets every 1st of month) | **0.25 – 0.5 s** | Use **Audio-Only SDK** (`io.agora.rtc:voice-sdk`) — saves ~30 MB APK size vs full video SDK. |
| **#3 Optional Extra** *(if needed)* | **ZegoCloud Voice** | **10,000 free audio mins/month** | **0.3 – 0.6 s** | Optional if you want ~25,000+ cloud-hosted free minutes before Jitsi; otherwise skip to keep APK smaller. |
| **#4 Unlimited Safety Net** | **Jitsi (Self-Hosted Mumbai/SG or Community)** | **Unlimited mins/month (₹0)** | **1.2 – 2.2 s** *(self-hosted)* / **3.5–5s** *(community)* | Guaranteed fallback that never stops working when cloud quotas expire. |

> **Resulting Free Capacity:**
> - **Cloud-Only Stack (`LiveKit Cloud → Agora → ZegoCloud → Jitsi`):** **~25,000+ sub-second free mins/month** + **Unlimited Jitsi fallback**!
> - **Best Zero-Cost Stack (`Self-Hosted LiveKit on Oracle Mumbai → Agora 10k → Self-Hosted/Community Jitsi`):** **Virtually Unlimited sub-second voice minutes** with **3-layer zero-downtime failover** for **₹0/month**.

---

### 2.2 Critical Engineering Rules for Multi-Provider Failover

#### Rule 1: Room-Level Provider Lock (Prevent Split-Brain Rooms!)
A listener on **LiveKit** CANNOT hear a speaker on **Agora** or **Jitsi**. Therefore, **every participant in the same room MUST connect to the exact same provider**.

- Store active provider directly on the room document in Firestore:
  ```json
  rooms/{roomId}: {
    "voiceProvider": "LIVEKIT",        // "LIVEKIT" | "AGORA" | "JITSI"
    "voiceProviderEpoch": 1,           // Incremented if failover switches provider mid-room
    "voiceChannelId": "voktalk_VD630537"
  }
  ```
- When a user taps a room, the app reads `room.voiceProvider` and connects using that exact adapter.

#### Rule 2: Two-Layer Automatic Failover Logic

```text
[Room Created / First User Joins]
        │
        ▼
┌──────────────────────────────────────────────────────────┐
│ LAYER 1: Monthly Quota Router (Backend / Firestore)      │
│ Reads `system/voiceQuota/{YYYY-MM}`                      │
│  • If livekitUsedMins < 90% cap  → assign "LIVEKIT"      │
│  • Else if agoraUsedMins < 9,000 → assign "AGORA"        │
│  • Else                          → assign "JITSI"        │
└──────────────────────────────────────────────────────────┘
        │
        ▼
┌──────────────────────────────────────────────────────────┐
│ LAYER 2: Real-Time Health / Error Failover               │
│  • Token API returns HTTP 402/429/503 (quota/outage), OR │
│  • SDK fails to connect within 4.5 seconds, OR           │
│  • Provider emits quota-exhausted / auth-expired error   │
│                                                          │
│  → Host/Router atomically updates Firestore:             │
│    `voiceProvider = nextInChain(current)`                │
│    `voiceProviderEpoch += 1`                             │
│  → All listeners observe epoch change & seamlessly       │
│    reconnect together to the fallback provider!          │
└──────────────────────────────────────────────────────────┘
```

#### Rule 3: Unified `VoiceTransportAdapter` Interface (Clean Code, Zero UI Duplication)
Instead of scattering Jitsi/LiveKit/Agora logic across screens, wrap all three behind one Kotlin interface:
- `interface VoiceTransportAdapter`:
  - `val sessionState: StateFlow<VoiceSessionState>`
  - `suspend fun joinRoom(channelId: String, token: String, isSpeaker: Boolean)`
  - `fun setMicMuted(muted: Boolean)`
  - `fun setRemoteUserVolume(userId: String, volume01: Float)`
  - `fun leaveRoom()`
- Implementations:
  1. `LiveKitVoiceAdapter` (Primary)
  2. `AgoraVoiceAdapter` (Secondary — Audio-Only SDK)
  3. `JitsiVoiceAdapter` (Unlimited Fallback — wraps our existing `JitsiConferenceBridge`)
- **Token Security:** LiveKit API Secret and Agora App Certificate **NEVER go inside the Android APK**. All short-lived room tokens are minted by our existing Railway backend (`/api/voice-token`), which also tracks monthly usage minutes and returns `{ provider, token, serverUrl, appId }` in a single API call!

#### Rule 4: APK Size Mitigation (Important!)
Bundling 3 native WebRTC engines (LiveKit + Agora + Jitsi) in a universal APK increases size (~95–130 MB). We keep downloads lean by:
1. Using **Agora Voice-Only SDK** (`voice-sdk`, not `full-sdk`) — saves ~30 MB.
2. Publishing as **Android App Bundle (`.aab`)** with ABI splits so Play Store only delivers `arm64-v8a` (~45% smaller user download).
3. Keeping **Remote Config kill-switches** (`enable_livekit`, `enable_agora`, `force_provider`) so you can immediately shift traffic in Firebase Console without pushing an APK update!

---

## Part 3: Market Research — Top Social Voice Room Apps (2025–2026)

### 3.1 Competitive Landscape Matrix

| App | Primary Market | Core Strengths | Biggest User Complaints |
| :--- | :--- | :--- | :--- |
| **ShareChat Audio** | India (Hindi & regional) | Huge regional reach; multi-seat rooms; gifting. | **Heavy coin-pushing**; rampant harassment/regional abuse; arbitrary host kicks; cluttered popup UI. |
| **FRND** | India (Tier-2/3) | Audio icebreaker games; female-safety branding. | **Paywalled talk-time** (free minutes run out fast); repetitive content; contact-privacy fear. |
| **Yalla** | MENA + South Asia | 10-seat layout; Ludo/Dominoes inside voice rooms. | **Extreme Pay-to-Win** VIP walls; noisy rooms; heavy battery & 4G data drain. |
| **Hello Yo / Hago / StarChat** | South Asia & SEA | Karaoke, party games, room levels. | **Bloated APK & lag**; constant recharge popups; opaque account bans. |
| **SoulChill / SUGO** | Global / India | Cozy vibe & personality tags. | Coin paywalls for basic interaction; rooms go silent/boring after novelty fades. |
| **Clubhouse / X Spaces** | Global / Urban India | Clean audio UX; Raise-Hand queue; debates. | **Zero casual entertainment** (no synced music or fun games); too formal for everyday hangout. |
| **Discord Voice** | Gamers / Youth | Instant audio, Push-to-Talk, Krisp noise filter, per-user volume. | **Too complex** for casual Indian mobile users; no public voice-room discovery feed. |

### 3.2 The 6 Major Market Gaps Voktalk Can Own
1. **Anti-Pay-to-Win:** All fun features (synced YouTube music, games, themes, mic frames) 100% free/earned via streaks — zero coin begging.
2. **Clean Hangout + Live Entertainment:** Synced YouTube lounge + daily rotating voice games inside one clean, non-spammy screen.
3. **Real Indian Environment Audio:** Hold-to-Speak (Push-to-Talk) + Anti-Fan Noise Suppression for shared rooms/fans/traffic.
4. **Fair Seats & Instant Self-Protection:** Raise-Hand waitlist + 1-tap Personal Ghost-Mute for trolls.
5. **Privacy-First Safe Space:** Incognito listener mode + ephemeral auto-wipe rooms for Tier-2/3 privacy comfort.
6. **Zero-Boredom Daily Freshness:** Rooms never go awkward/silent thanks to **300+ daily rotating voice games** built right in.

---

## Part 4: In-Room Interactive Social Games Engine (Detailed Plan)

### 4.1 Core Content Guarantee (₹0 Cost, Instant Offline Load)
All game content is bundled in a structured local JSON bank (`app/src/main/res/raw/room_games_bank.json`) — **₹0 API cost, zero loading spinners, 100% PG-13 / SafeSearch compliant** (zero vulgar, abusive, hate, or unsafe dares), written in lively **Hinglish + English** tailored to Indian voice rooms.

| Game Mode | Minimum Bank Size | Categories Inside the 100+ Bank | Voice-Room Play Style |
| :--- | :---: | :--- | :--- |
| **⚡ Rapid Fire Round** | **120+ unique questions** *(min 100)* | This-or-That (Chai vs Coffee, Mountains vs Beaches), Bollywood & Music Picks, Quick Personal Quirks, Cricket & Pop Culture, Funny Hypotheticals | Pick a seated speaker (or **Spin Seat**), pick **30s / 60s timer**. Questions fire back-to-back; Host taps **Answered (+1)** or **Skip**. Shows live score summary at 0s! |
| **🎯 Truth & Dare (Voice-Safe)** | **120+ unique prompts** *(60+ Truths, 60+ Voice Dares)* | **Truths:** Funny regrets, crushes/school stories, unpopular opinions, embarrassing moments.<br>**Voice Dares (100% audio-doable!):** Sing 2 lines of a sad song happily, mimic a Bollywood villain, commentate like a cricket announcer, speak in pure Shuddh Hindi for 30s, compliment Seat #3 poetically. | **Spin the Mic** selects a seated speaker → Player/Host chooses **TRUTH**, **DARE**, or **SURPRISE** → Card reveals synced to everyone → Listeners spam laugh/fire reactions! |
| **🎙️ Debatable Topics** | **120+ unique topics** *(min 100)* | Relationships & Lifestyle (*Love vs Arranged*), Tech & Work (*WFH vs Office*, *AI Jobs*), Desi Culture (*90s Songs vs New Songs*, *Joint vs Nuclear Family*), Cricket & Cinema (*Kohli vs Rohit*, *Theatre vs OTT*), Fun Food Wars (*Veg Biryani vs Pulao*, *Momos vs Samosa*) | Shows a crisp 2-side topic + **Live Interactive Vote Bar (`Side A %` vs `Side B %`)** where EVERY listener & speaker taps to vote + optional **60s Speaker Turn Timer** so everyone gets a fair turn! |

---

### 4.2 Daily Rotation & Zero-Repetition Engine
So users **never see the same prompts two days in a row** and never get bored:

1. **Daily Deterministic IST Rotation:**
   - Every day at `12:00 AM IST`, compute `daySeed = hash(gameType, istDateYYYYMMDD)`.
   - Shuffle the 120+ prompt bank deterministically using `Random(daySeed)` and slice today's fresh **"Daily Featured Queue"** (first 25 prompts shown with a subtle `Today's Fresh Deck` badge, seamlessly continuing through all 120+ if a room plays longer).
2. **14-Day Anti-Repeat History:**
   - Store recently played prompt IDs in local `DataStore` (rolling window of last 14 days / 80 prompts per game) AND track `usedPromptIds` inside the active room session.
   - The selector filters out any prompt already played in the last 14 days until the full 120+ bank has cycled — guaranteeing fresh, non-repeating variety week after week.
3. **Room-Wide Real-Time Sync (Lightweight Firestore Schema):**
   One compact field on the room document (`rooms/{roomId}.activeGame`) syncs the exact card, timer, player, and votes for every user in <100 ms:
   ```json
   "activeGame": {
     "gameId": "game_1733890000",
     "type": "RAPID_FIRE" | "TRUTH_DARE" | "DEBATE",
     "subMode": "TRUTH" | "DARE" | "STANDARD",
     "promptId": "rf_042",
     "promptText": "Chai ya Coffee — aur bina soche reason batao!",
     "optionA": "Chai",           // Used in DEBATE
     "optionB": "Coffee",         // Used in DEBATE
     "targetSeatIndex": 2,        // Selected seated speaker (1..10)
     "targetUserName": "Rohan",
     "roundNumber": 4,
     "scoreCount": 3,             // Rapid Fire answered count
     "timerDurationSec": 30,
     "timerEndsAtMs": 1733890030000,
     "startedByUid": "host_uid",
     "usedPromptIds": ["rf_019", "rf_088", "rf_042"]
   }
   ```
   *(For Debate live voting: lightweight subcollection or map `debateVotes/{uid} = "A" | "B"` so users can change votes once without conflicting writes!)*

---

### 4.3 Clean, Compact & Closable UI/UX Design (Zero Screen Crowding!)

We must strictly protect the spacious **Live Chat + 10-Seat layout** we already optimized. Here is exactly how the Game UI works cleanly in every state:

#### State 1: Idle (No Game Active) — Zero Extra Clutter
- Add just **one clean pill/icon `🎲 Games`** in the existing Quick Action Bar (next to Share / Inbox).
- No extra rows or banners appear until a game is launched.

#### State 2: Game Picker Bottom Sheet (Host / Seat #1 / Admin)
Tapping `🎲 Games` opens a clean Material 3 modal bottom sheet (60% height, swipe down to close):
```text
┌───────────────────────────────────────────────────┐
│  🎲 Room Games              Fresh Daily Deck   ✕  │
├───────────────────────────────────────────────────┤
│  ┌─────────────────────────────────────────────┐  │
│  │ ⚡ Rapid Fire Round             120+ Prompts │  │
│  │ Fast 30s/60s Q&A with live score & timer  ▶ │  │
│  └─────────────────────────────────────────────┘  │
│  ┌─────────────────────────────────────────────┐  │
│  │ 🎯 Truth & Dare (Voice Safe)    120+ Prompts │  │
│  │ Spin the Mic • Fun voice dares & truths   ▶ │  │
│  └─────────────────────────────────────────────┘  │
│  ┌─────────────────────────────────────────────┐  │
│  │ 🎙️ Debatable Topics             120+ Topics  │  │
│  │ Hot Desi & global topics + live 2-way vote ▶ │  │
│  └─────────────────────────────────────────────┘  │
│  Target: [ 🎲 Spin Random Seat ]  Timer: [30s][60s]│
└───────────────────────────────────────────────────┘
```

#### State 3: Active Game Card on Screen (Compact ~132dp Stage Card)
Once selected, the game appears neatly in the **Stage Slot right above the 10 seats** — compact enough that **all 10 seats AND live chat stay clearly visible**!

- **Case A — YouTube is NOT playing:** Game Card sits cleanly in the Stage Slot (~132–148dp height).
- **Case B — YouTube IS playing simultaneously:** YouTube automatically **auto-collapses to a slim 44dp Mini Music Strip** (`🎵 Arijit Lofi • ⏸ • 🔊`) right above the **118dp Game Card**, so rooms can play Truth & Dare or Debate with soft background music while keeping chat open!

```text
┌───────────────────────────────────────────────────┐  ← Subtle 1px accent border
│ ⚡ RAPID FIRE  •  🎤 Seat 2: Rohan  •  ⏱ 24s  ⌄ ✕ │  ← Top bar: Minimize (⌄) & Close (✕)
├───────────────────────────────────────────────────┤
│   "Agar kal 1 crore milein, sabse pehli           │  ← Crisp 15sp SemiBold prompt
│    cheez kya kharidoge?"                          │     (2–3 lines max)
├───────────────────────────────────────────────────┤
│  Score: 4   [ ⏭ Skip ]  [ ✓ Answered +1 ] [🎲Next]│  ← Host controls (Listeners see live score)
└───────────────────────────────────────────────────┘
```

*(For **Debatable Topics**, the bottom row becomes an interactive 2-side live vote bar that every listener can tap:)*
```text
┌───────────────────────────────────────────────────┐
│ 🎙️ DEBATE  •  Daily Topic #14  •  ⏱ 48s      ⌄ ✕ │
├───────────────────────────────────────────────────┤
│   "90s Bollywood Music vs Today's Music —         │
│    Kaunsa era asli GOAT hai?"                     │
├───────────────────────────────────────────────────┤
│  [ 90s Music • 68% (14) ] [ Today's • 32% (6) ]  │  ← 1-tap live animated vote bar
└───────────────────────────────────────────────────┘
```

#### State 4: Easy Close & Personal Minimize Controls
1. **Host / Admin `✕` Close Button:** Immediately ends the game for the whole room (`activeGame = null`), with a subtle chat log (`"⚡ Rapid Fire ended — Rohan scored 8 in 30s!"`), restoring 100% of screen height.
2. **Any User `⌄` Minimize Button:** Any listener (or host) who wants maximum chat space can tap `⌄` to collapse the card locally into a sleek **34dp sticky pill**:
   ```text
   [ ⚡ Rapid Fire • Seat 2: Rohan • ⏱ 18s • Tap to Expand ⌃ ]
   ```
   Tapping the pill expands it back instantly — without interrupting anyone else in the room!

#### Governance Rule (Consistent with Voktalk's Seat #1 Design)
- **Start / Next / Spin / End Game (`✕`):** Controlled by **Seat #1 Host or Room Owner/Admin** (so trolls cannot spam or close games).
- **Truth vs Dare Choice:** Either the **Selected Target Speaker** or the **Host** can tap Truth / Dare.
- **Debate Voting & Minimize (`⌄`):** Available to **every listener & speaker** in the room.

---

## Part 5: Other Zero-Cost (₹0) Gap-Filling Features

| Pillar | Feature | Gap Solved | Cost | UI Placement |
| :--- | :--- | :--- | :---: | :--- |
| **Audio Hygiene** | **Silent Room Join** (remove connecting beep) + eager preconnect | Fixes #1 annoyance on room entry | ₹0 | Automatic |
| **Audio Hygiene** | **Hold-to-Speak (Push-to-Talk)** + **Anti-Fan Voice Clarity** (`NoiseSuppressor` + `AcousticEchoCanceler`) | Solves noisy Indian rooms (fans/traffic/family) | ₹0 | Audio Sheet + Mic Hold |
| **Data & Space** | **Collapsible YouTube Mini-Bar** (`Video ↔ 44dp Bar`) | Saves 4G daily data & gives +110dp extra chat space | ₹0 | 1-tap icon on YouTube header |
| **Music Engagement** | **Collaborative YouTube Song Queue + Upvotes** | Listeners suggest & upvote songs → Seat #1 Host 1-tap approves → auto-play next | ₹0 | `Queue` tab inside YouTube picker |
| **Fairness & Safety** | **Raise Hand / Seat Waitlist Queue** + **Personal Ghost-Mute** | Stops seat begging & lets users mute/hide trolls locally in 1 tap | ₹0 | Listener icon + seat/chat long-press |
| **Privacy** | **Incognito Listener Mode**, **Auto-Wipe Chat Rooms**, **Direct Call DND** | Addresses Tier-2/3 privacy & unwanted call interruptions | ₹0 | Profile & Room Settings |
| **Daily Habit** | **Scheduled Room Reminders** (local Android `WorkManager`) + **Streak-Unlocked Free Themes/Frames** | Daily retention with zero paid push servers & zero pay-to-win | ₹0 | Home upcoming strip & Profile |

---

## Part 6: Updated Phased Execution Roadmap

### Phase 1: Instant Audio Feel & Room Space Polish *(1–2 Sessions, ₹0)*
1. **Remove Room Connecting Beep** (`VoiceAudioEngine.kt`) + subtle 70ms post-connect chime + eager preconnect on room card tap.
2. **YouTube Mini-Bar Collapse (`Video ↔ 44dp Bar`)** — saves 4G data and unlocks clean coexistence with Room Games.
3. **Hold-to-Speak (Push-to-Talk)** + **Anti-Fan Voice Clarity Toggle** + **Personal Ghost-Mute**.

### Phase 2: In-Room Interactive Games Engine *(1–2 Sessions, ₹0)*
4. **360+ Curated Hinglish/English Prompt Bank** (`room_games_bank.json`: 120+ Rapid Fire, 120+ Voice-Safe Truth & Dare, 120+ Debatable Topics).
5. **Daily IST Rotation + 14-Day Anti-Repeat Engine** + real-time Firestore `activeGame` sync.
6. **Clean Games Bottom Sheet + Compact Closable/Minimizable Stage Card** (with Spin-the-Mic, live Rapid Fire countdown/score, and interactive Debate 2-side voting bar, auto-collapsing YouTube cleanly when active).

### Phase 3: Music Queue, Fairness & Privacy *(2 Sessions, ₹0)*
7. **Collaborative YouTube Song Request Queue + Upvotes** (Seat #1 Host approval + auto-play next).
8. **Raise Hand Seat Waitlist Queue** + **Incognito Listener Mode** + **Auto-Wipe Chat** + **Local `WorkManager` Room Reminders**.

### Phase 4: Cascading Sub-Second Voice Failover (`LiveKit → Agora → Jitsi`) *(2–3 Sessions, ₹0)*
9. Refactor voice layer behind unified **`VoiceTransportAdapter`** interface + room-level `voiceProvider` & `voiceProviderEpoch` in Firestore.
10. Upgrade Railway `/api/voice-token` with **Monthly Quota Router** (minting LiveKit, Agora Voice, and Jitsi tokens securely server-side + automatic usage tracking).
11. Integrate **`LiveKitVoiceAdapter`** (Primary — 0.3–0.7s join; self-host on Oracle Always-Free Mumbai/Hyderabad for unlimited mins or use LiveKit Cloud free tier) → **`AgoraVoiceAdapter`** (Secondary — 10,000 free mins/mo audio-only SDK) → **`JitsiVoiceAdapter`** (Unlimited fallback) with automatic 4.5s health/quota failover.
12. Configure `.aab` ABI splits + Firebase Remote Config provider kill-switches.
