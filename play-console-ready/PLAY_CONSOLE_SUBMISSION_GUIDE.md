# Voktalk — Google Play Console Complete Submission Guide

**App Name:** Voktalk  
**Developer:** Techaasvik  
**Support Emails:** `support@volktalk.com`, `support@techaasvik.com`  
**Target Package Name:** `com.voktalk.app`  
**Billing Library:** Google Play Billing `9.2.1` (meets Google Play's v8+ requirement)

> **Important:** AI Studio cannot log into your personal Google Play Console account directly. Everything in the app code is ready—just follow the exact copy-paste values below inside Play Console (takes ~10–15 minutes).

---

## Step 1: Upload First Signed Bundle (.aab)
Google Play Console unlocks the **In-app products** and **Subscriptions** pages only after you upload at least one release `.aab` to **Internal testing** (or Closed testing).
- Upload your signed release bundle (`.aab`) with version `1.0.1` (`versionCode = 2`).
- Note: For **personal** Play Developer accounts, Google requires **12+ opted-in testers for 14 continuous days** in Closed testing before applying for Production access.

---

## Step 2: Create In-app Products (`Monetize → Products → In-app products`)
Click **Create product** for each row (also saved in `play-console-ready/in_app_products.csv`):

| Product ID | Name | Description | Price (INR) | Type in App |
|---|---|---|---:|---|
| `coins_100` | 100 Coins | Starter pack for quick room gifts | ₹29 | Consumable |
| `coins_500` | 500 Coins | Popular pack · +50 bonus coins included | ₹99 | Consumable |
| `coins_1200` | 1,200 Coins | Best value · +200 bonus coins included | ₹199 | Consumable |
| `coins_3000` | 3,000 Coins | Creator pack · +600 bonus coins included | ₹449 | Consumable |
| `badge_verified_voice` | Verified Voice | Clean blue voice crest on your profile | ₹49 | Non-consumable |
| `badge_host_star` | Host Star | Show off your live room hosting status | ₹79 | Non-consumable |
| `badge_royal_crown` | Royal Crown | Signature gold crown badge | ₹129 | Non-consumable |
| `badge_supporter` | Early Supporter | Exclusive Voktalk community emblem | ₹99 | Non-consumable |
| `bundle_starter` | Starter Bundle | Coins + Verified Voice badge | ₹119 | Consumable |
| `bundle_creator` | Creator Bundle | 30-day Silver VIP perk + Coins + Host Star badge | ₹249 | Consumable |
| `bundle_legend` | Legend Bundle | 30-day Gold VIP perk + 3,000 Coins + Royal Crown | ₹549 | Consumable |

**For each product:** Enter Product ID → Name → Description → Set price → Save → **Activate**.

---

## Step 3: Create Subscriptions (`Monetize → Products → Subscriptions`)
Click **Create subscription** for each VIP tier (also saved in `play-console-ready/subscriptions_setup.csv`):

| Product ID | Base Plan ID | Name | Billing Period | Auto-Renew | Price (INR) |
|---|---|---|---|---|---:|
| `vip_silver_30` | `silver-monthly` | Silver VIP | 1 month | Auto-renewing | ₹149 |
| `vip_gold_30` | `gold-monthly` | Gold VIP | 1 month | Auto-renewing | ₹299 |
| `vip_diamond_90` | `diamond-quarterly` | Diamond VIP | 3 months | Auto-renewing | ₹699 |

**For each subscription:**
1. Create subscription with the exact **Product ID** and **Name**.
2. Click **Add base plan** → enter the Base Plan ID → choose **Auto-renewing** → set billing period → set **₹ price** (or auto-convert globally) → **Activate base plan**.
3. Go back and ensure the subscription status shows **Active**.

---

## Step 4: Host Privacy Policy & Account Deletion Pages
Upload these three ready-made files to any free HTTPS host (GitHub Pages, Firebase Hosting, Netlify, or `volktalk.com`):
- `play-console-ready/privacy-policy.html` → e.g. `https://volktalk.com/privacy-policy.html`
- `play-console-ready/account-deletion.html` → e.g. `https://volktalk.com/account-deletion.html`
- `play-console-ready/child-safety.html` → e.g. `https://volktalk.com/child-safety.html`

The same pages are in `public/`. `firebase deploy --only hosting` puts them online.

Paste them into:
- **Policy → App content → Privacy policy**
- **Policy → App content → Data safety → Delete account URL**
- **Policy → App content → Child safety standards → Standards URL**

---

## Step 5: App Content Declarations (`Policy → App content`)

### A. Ads
- **Does your app contain ads?** → Select **Yes, my app contains ads.**
  *(Even though test ads are blocked in release builds until AdMob approves your app, the Google Mobile Ads SDK is included in the APK, so Google requires declaring "Yes".)*

### B. Advertising ID
- **Does your app use Advertising ID?** → Select **Yes**.
- Check:
  - **Advertising or marketing**
  - **Analytics**
  - **Fraud prevention, security, and compliance**

### C. Data Safety Form (Copy-Paste Answers)
- **Does your app collect or share any required user data types?** → **Yes**
- **Is all user data encrypted in transit?** → **Yes**
- **Do you provide a way for users to request data deletion?** → **Yes** (paste your `account-deletion.html` URL)

Select these data types:

| Category | Data Type | Collected | Shared | Ephemeral | Required / Optional | Purpose |
|---|---|---|---|---|---|---|
| Personal info | Name | Yes | No | No | Required | App functionality, Account management |
| Personal info | Email address | Yes | No | No | Required | Account management, App functionality |
| Personal info | User IDs (Firebase UID) | Yes | No | No | Required | App functionality, Fraud prevention |
| Financial info | Purchase history | Yes | No | No | Optional | App functionality (Play Billing) |
| Messages | Other in-app messages (private chat and room chat, stored) | Yes | No | No | Optional | App functionality |
| Photos and videos | Photos (profile avatar / optional image) | Yes | No | No | Optional | App functionality |
| Audio | Voice or sound recordings (voice notes are stored; live voice is not) | Yes | No | No | Optional | App functionality |
| App activity | App interactions | Yes | Yes (AdMob when enabled) | No | Required | Analytics, App functionality, Advertising |
| Device or other IDs | Device or other IDs (`AD_ID`, and a hashed device ID used to stop banned accounts) | Yes | Yes (AdMob when enabled) | No | Required | Advertising, Analytics, Fraud prevention |

### D. Content Rating (IARC Questionnaire)
- **Email:** `support@volktalk.com`
- **Category:** **Social Networking, Forums, Blogs, and UGC**
- **User interaction / sharing:** **Yes** (users can chat, talk in live audio/video rooms, and follow/block/report others)
- **Digital purchases:** **Yes** (Coins, Badges, Bundles, VIP Subscriptions)
- **Violence / Sexual / Drugs / Gambling:** **No** (no simulated gambling or real-money cash payouts)
- **Users can talk to strangers:** **Yes** (random calls and public rooms)
- Expected rating: depends on the region. The rating is separate from the target age below.

### E. Age limit and child safety
Voktalk has random calls with strangers, so Google treats it as a random chat app.
- **Target audience and content:** choose **18 and over** only.
- **Restrict minor access:** turn it on, so Google Play does not offer the app to people it knows are under 18.
- **Child safety standards:** give the `child-safety.html` address, a contact email that someone reads, and confirm that people can report inside the app and that you follow child safety laws.
- **App access:** give the review team a test account, or say that "Continue as Guest" opens the whole app.

### F. Foreground Services (`Policy → App content → Foreground service permissions`)
Your `AndroidManifest.xml` declares these 3 types:

1. **`microphone`** (`VdaaVoiceCallService`)
   - *Use case:* Ongoing voice/video calling & live audio room microphone capture.
   - *Justification text (copy-paste):*  
     `Voktalk is a live social audio and video calling app. When a user joins a live voice room or answers/places a call, a persistent foreground service with notification keeps microphone audio active while the user switches apps or locks the screen. It starts only on explicit user action and stops immediately when leaving the room or ending the call.`
   - *30-second video to record:* Tap a live room/call → allow microphone → press Home button → pull down notification shade showing the active Voktalk call notification → return to app and tap Leave/End Call (notification disappears).

2. **`mediaPlayback`** (`VdaaVoiceCallService`)
   - *Use case:* Live voice/room audio playback while backgrounded.
   - *Justification text (copy-paste):*  
     `Plays incoming live audio from participants in an active Voktalk voice room or direct call so users can continue listening uninterrupted if they minimize the app or turn off the screen. An active notification allows returning or ending playback immediately.`
   - *Video:* Same video as `microphone` (clearly showing audio continuing when minimized + notification).

3. **`mediaProjection`** (`com.oney.WebRTCModule.MediaProjectionService`, bundled via Jitsi Meet SDK)
   - *Use case:* User-initiated screen sharing inside a Jitsi/WebRTC call (optional user consent via Android MediaProjection prompt).
   - *Justification text (copy-paste):*  
     `Provided by the integrated Jitsi Meet WebRTC SDK for optional screen sharing between friends in a one-to-one call. Only starts after the user explicitly accepts Android's system screen-capture consent dialog and stops immediately when sharing ends.`
   - *Video:* Friend call, tap Share, accept Android's prompt, show the friend's phone, then tap Stop. The app really offers this, so do not say it is inactive.

---

## Step 6: Later — Connecting AdMob After Play Store Launch
1. Create an account at [admob.google.com](https://admob.google.com) and add **Voktalk** by linking the live Play Store listing.
2. Host an `app-ads.txt` file at the root of your developer website domain.
3. Replace the placeholder AdMob App ID in `AndroidManifest.xml` and add your real Banner / Interstitial / Rewarded Ad Unit IDs.
4. Upload an updated `.aab` and set Remote Config `ads_enabled = true`.
