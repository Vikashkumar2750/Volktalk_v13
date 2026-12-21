# Master Implementation Guide: Google Play Store Launch, Jitsi Migration & AdMob Monetization

**App Profile:** Real-Time WebRTC Voice Calling & 10-Seat Audio Discussion Room App  
**Current Stack:** Firebase (Auth, Firestore/Database, Remote Config, Hosting) + Free `meet.jit.si` Server (Phase 1)  
**Target Production Stack:** Firebase + Self-Hosted Jitsi Meet Server on Hostinger KVM VPS (Phase 2)  
**Purpose:** Autonomous execution blueprint for an AI Coding Assistant to audit the codebase, build missing compliance/safety screens, configure Firebase Remote Config for zero-downtime server migration, and integrate UX-safe Google AdMob ads.

---

## 🤖 SECTION 0: Autonomous Execution Protocol for AI Coding Assistant

When given this file, execute the following steps in strict order without breaking existing WebRTC calling functionality:

1. **Codebase & Framework Discovery:**
   - Inspect `pubspec.yaml` (Flutter), `package.json` (React Native), or `build.gradle` / `build.gradle.kts` (Native Android Kotlin/Java) to determine the exact framework and dependencies.
   - Locate where Jitsi Meet SDK / WebRTC connections are initialized and identify hardcoded server URLs (e.g., `https://meet.jit.si`).
   - Identify existing Firebase packages (`firebase_core`, `firebase_auth`, `cloud_firestore`, etc.).
2. **Configuration & Server Abstraction:**
   - Add **Firebase Remote Config** to dynamically control `jitsi_server_url` and `is_self_hosted`.
   - Implement conditional Jitsi attribution UI based on `is_self_hosted`.
3. **Legal, Compliance & UGC Safety Screens:**
   - Create in-app screens for **Privacy Policy**, **Terms & Community Guidelines**, **Open Source Licenses**, and **Account Deletion**.
   - Create static HTML pages inside a `/public` (Firebase Hosting) folder for **Privacy Policy**, **Terms & Conditions**, **Account Deletion Request**, and **`app-ads.txt`**.
   - Implement **10-Seat Room Moderation** (Host Mute/Kick, Block User, Report User/Room).
4. **Android Manifest & Audio Lifecycle Hardening:**
   - Audit `AndroidManifest.xml` permissions and foreground service configuration.
5. **UX-Safe AdMob Integration:**
   - Integrate Google Mobile Ads SDK (`AdMob`) strictly in approved non-call screens with test Ad Unit IDs and frequency capping.
6. **Final Audit Report:**
   - Output a summary of all modified/created files and list any manual API keys/Ad Unit IDs the developer needs to paste before building the release `.aab`.

---

## 1. Mandatory Legal Pages & Hosting Matrix

To pass Google Play Store review and comply with AdMob and Apache 2.0 policies, implement all four items below:

| Page / Disclosure | Requirement Level | Where to Place It | Exact Content & Legal Requirements |
| :--- | :--- | :--- | :--- |
| **Privacy Policy** | **Mandatory** | 1. Hosted on a public HTTPS URL (Firebase Hosting: `https://<project>.web.app/privacy.html`)<br>2. Linked in **Play Console > App Content**<br>3. Accessible inside app (`Settings > Privacy Policy`) | Must explicitly disclose:<br>• **Microphone / Record Audio** permission for real-time WebRTC voice calls & 10-seat rooms.<br>• **Google AdMob SDK** data collection (Advertising ID, IP address, device info, interaction diagnostics).<br>• **Firebase** services (Authentication, Firestore user profiles/room metadata).<br>• **Audio Privacy:** Explicitly state that live voice audio is transmitted in real time and **is NOT recorded or stored** on servers. |
| **Open Source Licenses & Legal** | **Mandatory** | Inside the app (`Settings > About > Open Source Licenses`) | Must display:<br>• Full text of the **Apache License, Version 2.0**.<br>• Jitsi attribution notice: `Copyright 8x8, Inc. and the Jitsi community` (satisfies Apache 2.0 Section 4 attribution requirements).<br>• Licenses of other third-party SDKs used in the project. |
| **Terms & Conditions + Community Guidelines** | **Mandatory (for UGC Audio Rooms)** | 1. Public HTTPS URL (`https://<project>.web.app/terms.html`)<br>2. Accessible inside app (`Settings > Terms & Guidelines`) | Must cover:<br>• Strict prohibition of hate speech, harassment, bullying, sexually explicit audio, spam, and illegal activities in 10-seat rooms.<br>• Right to suspend/ban accounts violating guidelines.<br>• Disclaimer that voice quality depends on user network connectivity. |
| **Account & Data Deletion** | **Mandatory (since Firebase Auth/DB is used)** | 1. Inside the app (`Settings > Delete Account`)<br>2. Public web form/instructions (`https://<project>.web.app/delete-account.html`) linked in **Play Console > Data Safety** | • In-app button must re-authenticate the user and permanently delete their Firebase Auth account, Firestore user document, and uploaded profile data.<br>• Web page must explain how users can request deletion even after uninstalling the app. |

---

## 2. Jitsi Server Rules & Two-Phase Migration Architecture

### Phase 1 (Current): Free Public Server (`meet.jit.si`)
- **25 Monthly Active End Points Limit:** Under `meet.jit.si` Terms of Service, third-party/commercial apps are strictly limited to **25 unique devices/users per month**. Exceeding this limit can cause connection blocks or call drops.
- **Play Store Strategy for Phase 1:** Publish the initial build to Google Play **Internal Testing** or **Closed Testing** (under 25 testers) while validating features and Play Store approval. Promote to **Production** once migrated to Hostinger VPS.
- **Mandatory Attribution in Phase 1:** When using `meet.jit.si`, Jitsi requires visible attribution (`"Powered by Jitsi"`) for at least **15 seconds**.

### Phase 2 (Future): Self-Hosted Jitsi on Hostinger KVM VPS
- **Infrastructure Note:** Deploy Jitsi Meet on a **Hostinger KVM VPS** (Ubuntu 22.04 or 24.04 LTS, minimum 2 vCPU / 4 GB RAM for smooth multi-room audio routing). Do **not** deploy Jitsi on Railway or standard PaaS platforms because WebRTC media requires direct **UDP Port 10000** (`JVB`) and TCP `443`/`4443`.
- **White-Labeling in Phase 2:** Once `is_self_hosted` is flipped to `true`, Jitsi is 100% Apache 2.0 open-source with **zero user limits** and **no mandatory Jitsi branding** on the call screen.

### Implementation Tasks for AI:
- [ ] **Setup Firebase Remote Config Defaults & Fetch:**
  - Define default parameters in code:
    - `jitsi_server_url`: `"https://meet.jit.si"`
    - `is_self_hosted`: `false`
    - `ads_enabled`: `true`
  - Fetch and activate Remote Config values on app startup (with a sensible cache expiration like `1 hour` in production and `0` in debug mode).
- [ ] **Dynamic Jitsi Option Builder:**
  - Pass `jitsi_server_url` dynamically into `JitsiMeetConferenceOptions` / SDK config instead of a hardcoded string.
  - Ensure audio-only defaults are enforced (`audioOnly: true`, `videoMuted: true`, `startWithVideoMuted: true`) to save bandwidth and prevent accidental camera activation.
- [ ] **Conditional Branding Widget:**
  - Build a clean UI badge: `"Powered by Jitsi"`.
  - Render this badge on the Room/Call connecting screen (visible for ≥15 seconds) **ONLY when `is_self_hosted == false`**. When `is_self_hosted == true`, hide it completely.
- [ ] **Trademark & Impersonation Guardrail:**
  - Ensure the word `"Jitsi"` does **not** appear in the app's Play Store title, launcher name, package ID, or app icon.

---

## 3. 10-Seat Discussion Room UGC Safety & Android Manifest Checklist

Because your app allows up to **10 users to sit and speak in live rooms**, Google Play enforces strict **User-Generated Content (UGC)** policies. Apps lacking moderation tools get rejected under Play Store's *User-Generated Content Policy*.

### A. Required 10-Seat Room Moderation Features
- [ ] **Host Room Controls (Seat Management):**
  - The room creator/host must have tap-to-open controls on every occupied seat (Seats 1–10) to:
    - **Mute Participant** (remotely mute a noisy/disruptive speaker).
    - **Remove / Kick from Room** (evict a user from the seat/room and prevent immediate rejoin).
    - **Lock / Unlock Seat** (optional host control over who can take a seat).
- [ ] **Block User System:**
  - Any user can tap on another participant's avatar/profile and select **"Block User"**.
  - Store blocked user IDs in Firestore (`users/{uid}/blockedUsers/{targetUid}`). Hide blocked users' rooms and prevent direct calls from blocked users.
- [ ] **Report User / Report Room System:**
  - Add a **"Report"** button inside both the Room menu and the Participant bottom sheet.
  - Provide quick reason chips: *Abusive Language / Harassment*, *Hate Speech*, *Spam / Scam*, *Inappropriate Content*, *Other*.
  - Submit reports to a Firestore collection `reports/{reportId}` containing `reporterId`, `reportedUserId`, `roomId`, `reason`, `timestamp`, and `status: "pending"`.

### B. Android Manifest & Background Audio Lifecycle (`AndroidManifest.xml`)
- [ ] **Strict Permission Minimization:**
  - Keep **only** required permissions:
    - `android.permission.INTERNET`
    - `android.permission.ACCESS_NETWORK_STATE`
    - `android.permission.RECORD_AUDIO`
    - `android.permission.MODIFY_AUDIO_SETTINGS`
    - `android.permission.BLUETOOTH` & `android.permission.BLUETOOTH_CONNECT` (for Bluetooth headsets/earbuds)
    - `android.permission.FOREGROUND_SERVICE` & `android.permission.FOREGROUND_SERVICE_MICROPHONE`
    - `com.google.android.gms.permission.AD_ID`
  - **Remove** unused sensitive permissions (`CAMERA`, `READ_CONTACTS`, `ACCESS_FINE_LOCATION`, `READ_EXTERNAL_STORAGE`) so Play Console doesn't demand sensitive permission declarations.
- [ ] **Foreground Service for Uninterrupted Calls:**
  - Configure a foreground service with `android:foregroundServiceType="microphone"` so Android OS does not kill the WebRTC audio socket when the user minimizes the app or locks their screen during a 10-seat discussion.
  - Ensure the foreground notification and microphone stream terminate **immediately** when the user taps "Leave Room" or "End Call".
- [ ] **Build & Target SDK Standards:**
  - Set `targetSdkVersion` to **34 or 35** (per current Google Play requirements).
  - Verify ProGuard/R8 keep rules for Jitsi SDK, WebRTC (`org.webrtc.**`), Firebase, and Google Mobile Ads so release `.aab` builds do not crash.

---

## 4. Google AdMob Placement & UX Protection Guide

Google Play and AdMob automatically suspend accounts for **accidental click layouts**, **ads interrupting active calls**, or **ads obstructing navigation**. Follow this exact blueprint:

### ✅ APPROVED AD PLACEMENTS (Safe & High Retention)

1. **Home / Room Discovery Lobby Screen:**
   - **Anchored Adaptive Banner:** Place at the bottom of the Home/Lobby screen. Maintain at least `12dp–16dp` vertical separation from the Bottom Navigation Bar or `"Create Room"` Floating Action Button.
   - **In-Feed Native Ads:** Inside the scrollable list of active 10-seat discussion rooms, render a `NativeAd` card after every **4 to 5 room cards**. Style it cleanly to match the room cards with a clear, high-contrast `"Ad"` badge.
2. **Post-Call / Post-Room Summary Screen (Interstitial Ad):**
   - When a user taps `"Leave Room"` or `"End Call"`, navigate to a dedicated **`CallEndedSummaryScreen`** (showing call duration, room topic, and a `"Back to Lobby"` button).
   - Display a preloaded **Interstitial Ad** upon entering this summary screen.
   - **Mandatory Frequency Cap:** Implement a local cooldown timer so **no more than 1 Interstitial Ad is shown every 3 minutes (180 seconds)** (and skip the interstitial if the call lasted less than 20 seconds).
3. **Optional Rewarded Video Ads (High eCPM, Zero UX Friction):**
   - Add voluntary `"Watch Ad to Unlock"` options such as:
     - Boosting a user's 10-seat room to the top of the lobby for 15 minutes.
     - Unlocking special animated seat borders or custom sound reactions inside rooms.

### ❌ STRICTLY FORBIDDEN AD PLACEMENTS (Policy Violations)

1. **NEVER inside an Active 1-on-1 Call or Active 10-Seat Room Screen:**
   - Zero banners, zero native ads, and zero popups while inside a room. Users frequently tap **Mic Mute/Unmute**, **Speaker**, **Seat**, and **Leave** buttons—placing any ad here causes accidental clicks and immediate AdMob policy violations.
2. **NEVER on Incoming Call Screen or App Cold Start:**
   - Do not show App Open Ads or Interstitials when launching the app or answering an incoming call notification.
3. **NEVER on Hardware/System Back-Button Press:**
   - Do not intercept the Android back button to pop up a surprise interstitial ad.

### 🛠️ Technical AdMob Implementation Checklist
- [ ] Initialize `MobileAds.initialize()` asynchronously once on app launch.
- [ ] Create a centralized `AdManager` service class that handles:
  - Test vs. Production Ad Unit ID switching (`kDebugMode` / `BuildConfig.DEBUG` automatically uses Google's official test IDs).
  - Interstitial ad preloading (`loadInterstitial()`) and frequency-cap timestamp tracking (`lastInterstitialShownAt`).
  - Safe disposal (`ad.dispose()`) when screens unmount to prevent memory leaks.
- [ ] Create `public/app-ads.txt` for Firebase Hosting containing:
  ```text
  google.com, pub-XXXXXXXXXXXXXXXX, DIRECT, f08c47fec0942fa0
  ```
  *(Replace `pub-XXXXXXXXXXXXXXXX` with your actual AdMob Publisher ID once created).*

---

## 5. Google Play Console Pre-Submission Checklist

Before clicking **"Send for Review"** in Google Play Console, verify every item below:

- [ ] **Store Listing Branding:**
  - App Title, Short Description, Full Description, and App Icon contain **zero** references to `"Jitsi"` or competitor trademarks.
- [ ] **Privacy Policy & Account Deletion URLs:**
  - Public HTTPS URLs (`privacy.html` and `delete-account.html`) are deployed on Firebase Hosting and entered in **Play Console > App Content**.
- [ ] **Data Safety Form Declarations:**
  - **Audio files / Voice:** Collected & Processed -> *App functionality* -> Encrypted in transit -> *Not shared with third parties* -> *Not stored permanently*.
  - **Device or other IDs (Advertising ID):** Collected & Shared -> *Advertising or marketing (Google AdMob)* -> Encrypted in transit.
  - **User IDs / Name / Email (if using Firebase Auth):** Collected -> *App functionality, Account management* -> Encrypted in transit.
- [ ] **IARC Content Rating Questionnaire:**
  - Answer **"Yes"** to interactive user-to-user voice communication / sharing content with other users.
- [ ] **App Access Instructions for Google Reviewer:**
  - In **Play Console > App Content > App Access**, provide working test login credentials (or guest login instructions) and step-by-step notes explaining how the reviewer can create/join a 10-seat room, test microphone audio, and view the Report/Block controls.
- [ ] **Internal/Closed Testing Validation:**
  - Test the signed `.aab` release build on at least 2 physical Android devices simultaneously in a 10-seat room to verify WebRTC audio routing, background foreground service stability, host mute/kick, and AdMob test ad rendering.
