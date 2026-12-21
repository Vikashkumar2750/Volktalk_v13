# Voktalk — Complete Self-Hosting, Cloud Deployment & Play Store Guide

This guide covers **what needs to be hosted**, **whether you can run it on your local PC or need a VPS**, and step-by-step instructions for deploying **Voktalk** (`com.aistudio.vdaatalk.cnqthi`).

---

## 0. Quick Answer: Will This Run Locally on My PC, or Do I Need to Buy a Hosting VPS?

### Short Verdict
- **For Development & Local Testing (Same Wi-Fi):** **YES — ₹0 on your PC/laptop.** You can run the Token API (`infrastructure/token-service`), Firebase Firestore Emulator, and even a local LiveKit/Jitsi server on your Windows/Mac/Linux machine.
- **For Public Production Users (Play Store / Mobile Data):** **NO, do NOT host production on a home PC** — use either a **₹0 Forever Free Cloud VM (Oracle Cloud Always-Free Mumbai/Hyderabad)** OR a **$5–$12/month paid VPS**.

### Why a Home PC Fails for Public Voice Calls (Even With Fast Wi-Fi)
1. **CGNAT & Blocked Ports:** Indian home ISPs (JioFiber, Airtel Xstream, ACT, Excitel) place home routers behind Carrier-Grade NAT (CGNAT). Your PC has no real public IPv4, so outside Android phones on 4G/5G cannot reach UDP voice ports (`10000/udp`, `7882/udp`, `3478/udp`).
2. **Dynamic IP & SSL:** Residential IPs change on router reboot, breaking DNS `A` records and Let's Encrypt HTTPS certificates.
3. **Uptime & Upload Speed:** If your PC sleeps, reboots for Windows Update, or loses power, every live voice room disconnects immediately.

### Three Hosting Tiers Compared (Pick What Fits Your Stage)

| Stage | Where to Host | Monthly Cost | Best For |
|---|---|---|---|
| **Tier 0: Local PC (Dev Only)** | Your PC (`node server.mjs`, Firebase Emulator, Docker Desktop) | **₹0** | Coding, debugging, testing on Android Emulator or phones on the **same Wi-Fi** |
| **Tier 1: ₹0 Free Cloud Production** | **Oracle Cloud Always-Free ARM VM** (`Mumbai ap-mumbai-1` or `Hyderabad ap-hyderabad-1`: **4 OCPUs, 24 GB RAM, 10 TB egress/mo free forever**) + **Firebase** + **Vercel** + **Railway/Render** *(or built-in `meet.ffmuc.net` while starting)* | **₹0 / month** | Real public Android launch for 0–1,000+ concurrent voice users without buying a paid VPS! |
| **Tier 2: Paid VPS (Easiest Setup)** | **Hostinger KVM 2 Mumbai**, **DigitalOcean Bengaluru (`BLR1`)**, **Vultr Mumbai**, or **Hetzner Singapore** (2–4 vCPU, 4–8 GB RAM) | **₹500–₹1,500 / mo** (~$6–$18) | 3-minute setup, predictable billing, zero Oracle account verification friction |

---

## 0.1 What Exactly Needs to Be Hosted? (Complete Component Inventory)

| Component | Source in Repo | Needs Hosting? | Where to Host (Cheapest Production Path) | Runs Locally on PC? |
|---|---|---|---|---|
| **1. Android App (`.aab` / `.apk`)** | `app/` | Built once → Play Store | **Google Play Store** (one-time $25 Google dev fee) | Yes (Android Studio / Gradle) |
| **2. In-Room Social Games (360+ Prompts)** | `app/src/main/res/raw/room_games_bank.json`, `RoomGamesEngine.kt` | **NO extra server (₹0!)** | Bundled inside the APK + live sync via existing Firestore room doc | Yes (100% on-device + Firestore) |
| **3. Primary Realtime Database & Auth** | `firestore.rules`, `firebase.json` | Managed Cloud (Free tier) | **Firebase Cloud Firestore & Google Sign-In** (already provisioned on `gen-lang-client-0277909087`) | Yes (Firebase Local Emulator) |
| **4. Backend Token API & Play Store Legal Pages** | `infrastructure/token-service/` (`/railway.json`) | Lightweight Node 22 HTTPS API | **Railway** (or **Render** / **Oracle Free VM**). Serves `/api/jitsi-token`, CoTURN ICE creds, `/privacy`, `/terms`, `/delete-account`, `/app-ads.txt` | **Yes!** `cd infrastructure/token-service && npm start` |
| **5. BIG BOSS Super Admin Web Console** | `infrastructure/token-service/public/admin.html` | Static + Serverless HTTPS | **Vercel Hobby (₹0 free forever)** | **Yes!** Served locally at `http://localhost:8787/admin` when `ENABLE_ADMIN_UI=true` |
| **6. Voice Media Server (WebRTC SFU + CoTURN)** | `infrastructure/jitsi/` (or LiveKit Docker below) | **Optional at launch; Required for `<250ms` scale** | **Start at ₹0** with default `https://meet.ffmuc.net` → Upgrade to **Oracle Always-Free VM (₹0)** or **$6/mo Mumbai VPS** (Jitsi or LiveKit) | LAN/Wi-Fi testing only (Docker Desktop) |
| **7. Companion SQL Analytics DB** | `infrastructure/supabase/schema.sql` | **Optional** | **Supabase Free Tier (₹0)** (Mumbai `ap-south-1`) | Optional (Supabase CLI) |

> **Zero-Cost Starting Tip:** You do **NOT** have to buy a VPS on Day 1! Launch with **Firebase + Vercel (₹0) + Railway (or Render ₹0) + built-in `meet.ffmuc.net` (₹0)**. When you grow past ~30–50 active users and want `<250ms` instant Indian voice quality, spin up an **Oracle Cloud Always-Free Mumbai/Hyderabad VM (₹0)** or a **₹500/mo Mumbai VPS** and flip Firebase Remote Config with **zero APK rebuild**.

---

## 0.2 Running Locally on Your PC (5-Minute Dev Setup — ₹0)

Use this when developing or testing on your own PC + Android phone on the same Wi-Fi:

```bash
# 1. Start the Backend Token API + Legal Pages locally on http://localhost:8787
cd infrastructure/token-service
cp .env.example .env
# Edit .env with your FIREBASE_PROJECT_ID=gen-lang-client-0277909087 and optional ENABLE_ADMIN_UI=true
node server.mjs

# 2. (Optional) Run Firestore Security Rules tests locally on your PC
cd ../..
npx firebase-tools emulators:exec --only firestore "FIRESTORE_EMULATOR_HOST=127.0.0.1:8085 node --test firestore.test.js"

# 3. (Optional) Run a local LiveKit WebRTC server on your PC (Docker Desktop required)
docker run --rm -p 7880:7880 -p 7881:7881 -p 7882:7882/udp \
  livekit/livekit-server --dev --bind 0.0.0.0
```

> To let an Android phone on your **same Wi-Fi** talk to your PC's local Token API (`port 8787`), find your PC's LAN IP (`ipconfig` on Windows / `ifconfig` on Mac/Linux, e.g. `192.168.1.42`) and use `http://192.168.1.42:8787/api/jitsi-token` for dev testing only (production always uses HTTPS).

---

## Table of Contents

0. [Will This Run Locally on PC or Need a VPS? + What to Host](#0-quick-answer-will-this-run-locally-on-my-pc-or-do-i-need-to-buy-a-hosting-vps)
1. [Step 1 — Push Repository to GitHub](#1-step-1--push-repository-to-github)
2. [Step 2 — Automatic Deployment to Railway (Zero Manual Build Config)](#2-step-2--automatic-deployment-to-railway)
3. [Step 3 — Deploy BIG BOSS Super Admin Dashboard to Vercel](#3-step-3--deploy-big-boss-super-admin-dashboard-to-vercel)
4. [Step 4 — Database Setup: Firebase Firestore & Supabase Postgres](#4-step-4--database-setup-firebase-firestore--supabase-postgres)
5. [Step 5 — Self-Hosted Voice Media Server: Jitsi VPS & LiveKit Server (Free Oracle VM or Paid VPS)](#5-step-5--self-hosted-instant-connect-jitsi-setup-complete-step-by-step)
6. [Step 6 — Connect Android App Automatically via Firebase Remote Config](#6-step-6--connect-android-app-via-firebase-remote-config-zero-apk-rebuild)
7. [Step 7 — Google AdMob Production Setup](#7-step-7--google-admob-production-setup)
8. [Step 8 — Google Play Store Signed `.aab` & Launch Checklist](#8-step-8--google-play-store-signed-aab--launch-checklist)

---

## 1. Step 1 — Push Repository to GitHub

`.gitignore` is already configured to keep secrets, keystores (`*.jks`, `*.keystore`, `debug.keystore`), `.env` files, and build caches out of Git.

```bash
git init
git add .
git commit -m "chore: prepare Voktalk for Railway, Vercel, and Firebase/Supabase deployment"
git branch -M main
git remote add origin https://github.com/<YOUR_USERNAME>/<YOUR_REPO>.git
git push -u origin main
```

> **Tip:** Make your GitHub repository **Private** (both Railway and Vercel connect seamlessly to private GitHub repos).

---

## 2. Step 2 — Automatic Deployment to Railway

This repository is **100% Railway-ready out of the box**:
- Root `/railway.json` tells Railway to build `infrastructure/token-service/Dockerfile` automatically—**no manual Root Directory or Start Command needed**!
- Root `/.dockerignore` excludes `app/`, Gradle, and Android build files so Railway builds a tiny Node 22 Alpine container in **~5–10 seconds**.
- `watchPatterns` in `/railway.json` ensures Android-only commits do not trigger unnecessary Railway redeploys.
- Zero external npm packages are required (pure Node 22 WebCrypto + HTTP), so builds never break on registry timeouts.

### 2.1 One-Click Railway Import
1. Open **[railway.app](https://railway.app)** → **New Project** → **Deploy from GitHub repo**.
2. Select your `<YOUR_REPO>` repository.
3. Railway automatically detects `/railway.json` and starts building `infrastructure/token-service/Dockerfile` with `/health` healthchecks enabled.

### 2.2 Set Railway Environment Variables (Ready-to-Import Raw Editor Block)
In Railway → your service → **Variables → Raw Editor**, paste the block below (also saved in `infrastructure/token-service/.env.railway.example`):

```env
FIREBASE_PROJECT_ID=gen-lang-client-0277909087
FIRESTORE_DATABASE_ID=ai-studio-android-vdaatalk-38dfaae0-a48d-4056-ab89-36d693c8ef1d
SAFETY_ADMIN_EMAILS=smuserd3@gmail.com,smuserd31@gmail.com
ALLOWED_ORIGINS=https://valktalkv8.vercel.app
JITSI_JWT_APP_ID=vdaa_talk
JITSI_DOMAIN=meet.voktalk.com
JITSI_JWT_SECRET=
```

| Variable | Required | Value / Notes |
|---|---|---|
| `FIREBASE_PROJECT_ID` | **Yes** | `gen-lang-client-0277909087` (or your own Firebase Project ID) |
| `FIRESTORE_DATABASE_ID` | **Yes** | `ai-studio-android-vdaatalk-38dfaae0-a48d-4056-ab89-36d693c8ef1d` |
| `SAFETY_ADMIN_EMAILS` | **Yes** | `smuserd3@gmail.com,smuserd31@gmail.com` (verified BIG BOSS Google accounts — kept strictly server-side, never shown on public frontend) |
| `ALLOWED_ORIGINS` | **Yes (for Vercel)** | Comma-separated Vercel URLs, e.g. `https://valktalkv8.vercel.app` (no trailing slash) |
| `JITSI_JWT_APP_ID` | **When VPS is ready** | `vdaa_talk` (must match Jitsi VPS `JWT_APP_ID`) |
| `JITSI_JWT_SECRET` | **When VPS is ready** | 64-char random hex secret (`openssl rand -hex 32`) — must match Jitsi VPS `JWT_APP_SECRET` |
| `JITSI_DOMAIN` | **When VPS is ready** | `meet.yourdomain.com` (hostname only, without `https://`) |
| `TURN_HOST` | Optional | `turn.yourdomain.com` (enables automatic ephemeral CoTURN ICE credentials in `/api/jitsi-token`) |
| `TURN_CREDENTIALS` | Optional | Same static auth secret configured on your CoTURN server |
| `SUPABASE_URL` | Optional | `https://<PROJECT_REF>.supabase.co` (enables Postgres audit & call telemetry mirror) |
| `SUPABASE_SERVICE_ROLE_KEY` | Optional | Supabase **service_role** key (stays strictly server-side on Railway, never exposed to browsers) |
| `LIVEKIT_URL` | Optional (Phase 4) | `wss://livekit.yourdomain.com` or LiveKit Cloud WSS URL (primary SFU tier in `/api/voice-token`) |
| `LIVEKIT_API_KEY` | Optional (Phase 4) | LiveKit API key for server-side HS256 token signing |
| `LIVEKIT_API_SECRET` | Optional (Phase 4) | LiveKit API secret (strictly server-side on Railway) |
| `LIVEKIT_MONTHLY_QUOTA_MINS` | Optional (Phase 4) | Monthly participant-minute cap before auto-rolling to Agora at 90% (default `5000`) |
| `AGORA_APP_ID` | Optional (Phase 4) | Agora App ID for secondary failover tier (`10,000` free mins/mo) |
| `AGORA_APP_CERTIFICATE` | Optional (Phase 4) | Agora App Certificate for AccessToken2 (`007`) signing |
| `AGORA_MONTHLY_QUOTA_MINS` | Optional (Phase 4) | Monthly Agora cap before auto-rolling to Jitsi at 90% (default `10000`) |

### 2.3 Generate Public HTTPS Domain & Region Settings
1. Go to Railway → your service → **Settings → Networking → Public Networking → Generate Domain**.
   - Example live HTTPS URL: `https://valktalkv8-production.up.railway.app` (or bind your custom domain like `https://api.yourdomain.com`).
2. Under **Settings → Deploy**:
   - **Region**: Select **Singapore (`asia-southeast1`)** for lowest India/Asia latency.
   - **Serverless / App Sleeping**: Keep **OFF** (Always-On) so Jitsi JWT token calls never stall on cold starts.

### 2.4 Verify Live Railway Endpoints
Railway runs strictly as your **Backend API + Legal Pages** server (the Super Admin HTML UI is disabled on Railway by default and hosted exclusively on Vercel; public endpoints never expose internal project IDs, admin emails, or secret status):

```bash
# 1. Root API Status
curl https://<YOUR_RAILWAY_DOMAIN>/
# Expected JSON: {"ok":true,"service":"voktalk-backend-api","status":"healthy"}

# 2. Service Healthcheck
curl https://<YOUR_RAILWAY_DOMAIN>/health
# Expected JSON: {"ok":true,"status":"healthy"}
```
*(Detailed service diagnostics — `jitsiJwtConfigured`, `turnConfigured`, `supabaseConfigured`, and uptime — are returned only via authenticated Super Admin `GET /api/admin/telemetry` inside your Vercel console.)*

Your Railway service also automatically serves Google Play Store required pages:
- `https://<YOUR_RAILWAY_DOMAIN>/privacy` — Privacy Policy
- `https://<YOUR_RAILWAY_DOMAIN>/terms` — Terms of Service
- `https://<YOUR_RAILWAY_DOMAIN>/delete-account` — Account Deletion Page
- `https://<YOUR_RAILWAY_DOMAIN>/app-ads.txt` — Google AdMob `app-ads.txt`

> **Alternative:** If you prefer deploying only the subfolder on Railway, set **Settings → Root Directory = `infrastructure/token-service`** — `infrastructure/token-service/railway.json` handles Nixpacks deployment automatically too.

---

## 3. Step 3 — Deploy BIG BOSS Super Admin Dashboard to Vercel

Your **BIG BOSS Super Admin Dashboard** lives in `infrastructure/token-service/public/admin.html` with Vercel Serverless APIs (`api/admin-config.mjs`, `api/health.mjs`, `api/jitsi-token.mjs`) and `infrastructure/token-service/vercel.json`.

### 3.1 Import Same GitHub Repo Into Vercel
1. Open **[vercel.com](https://vercel.com)** → **Add New → Project** → select your `<YOUR_REPO>` GitHub repository.
2. **CRITICAL:** Click **Root Directory → Edit** and select:
   ```
   infrastructure/token-service
   ```
3. **Framework Preset:** Leave as **Other** (zero build step needed).
4. **Import Environment Variables** (Vercel Project → Settings → Environment Variables → **Import `.env`**; also saved in `infrastructure/token-service/.env.vercel.example` — Vercel requires **zero backend secrets**):

```env
FIREBASE_PROJECT_ID=gen-lang-client-0277909087
FIRESTORE_DATABASE_ID=ai-studio-android-vdaatalk-38dfaae0-a48d-4056-ab89-36d693c8ef1d
SAFETY_ADMIN_EMAILS=smuserd3@gmail.com,smuserd31@gmail.com
RAILWAY_API_URL=https://valktalkv8-production.up.railway.app
```

| Vercel Variable | Required | Value |
|---|---|---|
| `RAILWAY_API_URL` | **Yes** | `https://valktalkv8-production.up.railway.app` (your Railway HTTPS URL, no trailing slash) |
| `FIREBASE_PROJECT_ID` | **Yes** | `gen-lang-client-0277909087` |
| `FIRESTORE_DATABASE_ID` | **Yes** | `ai-studio-android-vdaatalk-38dfaae0-a48d-4056-ab89-36d693c8ef1d` |
| `SAFETY_ADMIN_EMAILS` | **Yes** | `smuserd3@gmail.com,smuserd31@gmail.com` (verified server-side by `/api/admin/verify`, never shown in browser HTML) |
| `FIREBASE_API_KEY`, `FIREBASE_AUTH_DOMAIN`, `FIREBASE_STORAGE_BUCKET`, `FIREBASE_MESSAGING_SENDER_ID`, `FIREBASE_APP_ID` | Optional | Set ONLY if migrating to a brand-new Firebase project (otherwise defaults to the current project automatically) |

5. Click **Deploy**. Your Super Admin Dashboard is live at **both**:
   - `https://<YOUR_VERCEL_DOMAIN>/` *(root redirects directly to the Super Admin Portal)*
   - `https://<YOUR_VERCEL_DOMAIN>/admin`

### 3.2 Two Mandatory 1-Minute Connections (CRITICAL — Fixes `auth/unauthorized-domain`!)
After Vercel finishes deploying, copy your Vercel domain (e.g. `valktalkv8.vercel.app`) and add it in TWO places:

1. **Firebase Authorized Domain (required for Google Sign-In popup on Vercel — fixes `Firebase: Error (auth/unauthorized-domain)`):**
   - Open **Firebase Console → Authentication → Settings → Authorized domains** → click **Add domain** → paste `<YOUR_VERCEL_DOMAIN>` (without `https://`, e.g. `valktalkv8.vercel.app`).
2. **Railway CORS Allowlist (required for Vercel → Railway live health & Supabase telemetry):**
   - Open **Railway → Variables → `ALLOWED_ORIGINS`** → set `https://<YOUR_VERCEL_DOMAIN>` (comma-separated if you also add a custom domain like `https://admin.yourdomain.com`). Railway auto-restarts in ~2 seconds.

### 3.3 Verify Everything Inside Vercel Super Admin Dashboard
1. Open `https://<YOUR_VERCEL_DOMAIN>/admin` and sign in with your verified Super Admin Google account (`smuserd3@gmail.com` or `smuserd31@gmail.com`).
2. Open the **Infra & DB (Railway / Supabase)** tab → click **Refresh Status**.
3. Confirm you see:
   - **Primary Realtime DB · Firebase Firestore:** `CONNECTED`
   - **Railway Backend Connection:** `RAILWAY ONLINE` + `JITSI JWT READY`
   - **Supabase Postgres Telemetry Mirror:** `Supabase Live` (if enabled) or `Firebase Only`

---

## 4. Step 4 — Database Setup: Firebase Firestore & Supabase Postgres

Voktalk supports **Firebase Firestore** (required for real-time Android voice rooms/chat/calls) AND **Supabase Postgres** (optional companion SQL database for analytics, audit mirroring, and push tokens), and lets you migrate either one cleanly.

### 4.1 Firebase Firestore (Primary Realtime Database)
Already configured for project `gen-lang-client-0277909087` and named database `ai-studio-android-vdaatalk-38dfaae0-a48d-4056-ab89-36d693c8ef1d`:
1. **Authentication (`Firebase Console → Authentication → Sign-in method`)**:
   - Enable **Google** sign-in.
   - Register your **Upload Keystore** and **Google Play App Signing** SHA-1 & SHA-256 fingerprints under **Project Settings → Android App (`com.aistudio.vdaatalk.cnqthi`)**, then download refreshed `google-services.json` into `app/google-services.json`.
2. **Test & Deploy Firestore Security Rules (`firestore.rules`)**:
   ```bash
   npx firebase-tools emulators:exec --only firestore "node --test firestore.test.js"
   npx firebase-tools deploy --only firestore:rules
   ```
3. **Switching to Your Own Separate Firebase Project Later (Optional):**
   - Create a new Firebase project, enable Auth (Google) + Firestore + Remote Config.
   - Replace `app/google-services.json` and update `app/src/main/res/values/firebase_applet_config.xml` (`firestore_database_id`, e.g. `(default)` or your named DB ID) + `firebase.json`.
   - Update `FIREBASE_PROJECT_ID` and `FIRESTORE_DATABASE_ID` in **Railway** and **Vercel** (plus optional `FIREBASE_API_KEY` etc. on Vercel).

### 4.2 Supabase Postgres (Optional Companion SQL Database)
If you want persistent SQL telemetry, BI reporting, call token logs, and a dual-written BIG BOSS audit mirror in Supabase:
1. Create a free project on **[supabase.com](https://supabase.com)** (pick **Mumbai `ap-south-1`** or **Singapore `ap-southeast-1`**).
2. Open **Supabase → SQL Editor → New Query**, paste the entire contents of `infrastructure/supabase/schema.sql`, and click **Run**.
   - Creates `public.call_audit_events`, `public.admin_audit_mirror`, and `public.user_push_tokens` with **Row Level Security enabled** and all `anon`/`authenticated` direct access revoked.
3. Open **Supabase → Project Settings → API**:
   - Copy **Project URL** → paste into Railway Variable `SUPABASE_URL`.
   - Copy **service_role secret** → paste into Railway Variable `SUPABASE_SERVICE_ROLE_KEY`.
4. Railway immediately begins recording:
   - Every Jitsi JWT token issued (`call_audit_events`)
   - Every BIG BOSS Super Admin action from Vercel (`admin_audit_mirror`)
   - View them live inside **Vercel `/admin` → Infra & DB (Railway / Supabase)** tab (protected server-side by Firebase RS256 ID token + `SAFETY_ADMIN_EMAIL` verification).

---

## 5. Step 5 — Self-Hosted Instant-Connect Jitsi Setup (Complete Step-by-Step)

### Can Self-Hosted Jitsi Be Deployed on Railway Automatically from GitHub?

**Short Answer: NO — do NOT deploy Jitsi Media (`jvb` / `coturn`) on Railway.** Here is why:

| Component | Deploy on Railway? | Why |
|---|---|---|
| **Voktalk Backend & JWT Token Issuer** (`infrastructure/token-service/`) | **YES — 100% Automatic from GitHub** | Pure HTTP/HTTPS API (`443/tcp`). Railway builds it automatically via `/railway.json`. |
| **BIG BOSS Super Admin Dashboard** (`public/admin.html`) | **Vercel** | Static UI + Serverless config API over HTTPS. |
| **Self-Hosted Jitsi Media Server** (`web`, `prosody`, `jicofo`, `jvb`, `coturn`) | **NO — Use an Ubuntu VPS** | Real-time voice WebRTC requires **public UDP ports (`10000/udp` for JVB + `3478/udp` & `49152-65535/udp` for CoTURN)** and multi-container Docker Compose with `network_mode: host`. Railway's public networking only supports HTTP/TCP (no UDP ingress), so Jitsi voice on Railway either fails with **no audio** or lags badly. |

> **Recommended Rollout Path:**
> - **Phase 1 (Zero VPS Cost — Works Right Now):** Keep the built-in free community server (`https://meet.ffmuc.net`) while running your **Railway Backend** + **Vercel Super Admin** + **Firebase/Supabase**.
> - **Phase 2 (Production Instant Connect `<300 ms`):** Spin up a cheap Ubuntu VPS in **Mumbai / Bengaluru / Singapore** (~$6–$24/mo) and run our **1-command installer script** below. Your Railway backend automatically authenticates users to your Jitsi VPS using the shared `JITSI_JWT_SECRET`!

---

### Step 5.1 — Rent a Linux VPS OR Claim a ₹0 Oracle Cloud Always-Free VM (Mumbai / Hyderabad)
Pick either a **₹0 Oracle Cloud Always-Free ARM VM** or a paid VPS with **Ubuntu 24.04 LTS** and a public IPv4 address:

| Scale | Recommended Specs | Suggested Providers | Est. Cost |
|---|---|---|---|
| **₹0 Forever Free Production (up to ~250 concurrent voice users)** | **Oracle Cloud `VM.Standard.A1.Flex`**: 4 OCPUs, 24 GB RAM, 200 GB SSD, **10 TB/mo egress**, Ubuntu 24.04 | **Oracle Cloud Always Free** (`ap-mumbai-1` Mumbai or `ap-hyderabad-1` Hyderabad) | **₹0 / month** |
| **Paid Starter VPS (up to ~80 concurrent voice users)** | **2 vCPU, 4 GB RAM**, Ubuntu 24.04 | Hostinger KVM 2 (Mumbai), Vultr Mumbai, DigitalOcean Bengaluru (`BLR1`), Hetzner Singapore | ~$6–$18/mo |
| **Paid Production VPS (up to ~300 concurrent voice users)** | **4 vCPU, 8 GB RAM**, Ubuntu 24.04 | Same regions above | ~$24–$40/mo |

After creating the VM/VPS, note its **Public IPv4 Address** (example: `13.234.56.78`).

> **Oracle Cloud Firewall Tip:** On Oracle Cloud Free Tier, open ports in **TWO places**: (1) Oracle Cloud Console → **VCN → Security Lists → Ingress Rules** AND (2) inside Ubuntu (`sudo iptables -I INPUT 6 -m state --state NEW -p udp --dport 10000 -j ACCEPT` or `ufw` — Oracle images come with default `iptables` DROP rules that must be flushed or allowed!).

---

### Step 5.2 — Point Two DNS `A` Records to Your VPS IP
In your domain registrar (Cloudflare, GoDaddy, Namecheap, Hostinger DNS), create **two `A` records**:

| Type | Name / Host | Value / Points To | Proxy Status |
|---|---|---|---|
| `A` | `meet` (creates `meet.yourdomain.com`) | `<YOUR_VPS_PUBLIC_IPV4>` | **DNS Only (Gray Cloud — OFF!)** |
| `A` | `turn` (creates `turn.yourdomain.com`) | `<YOUR_VPS_PUBLIC_IPV4>` | **DNS Only (Gray Cloud — OFF!)** |

> **CRITICAL (Cloudflare Users):** NEVER enable the orange-cloud proxy on `meet` or `turn` — Cloudflare's free proxy blocks UDP media ports (`10000/udp`, `3478/udp`) and breaks voice calls. Wait 2–5 minutes and verify with `ping meet.yourdomain.com` that it resolves to your VPS IP.

---

### Step 5.3 — Open Ports in Your Cloud Provider's Firewall / Security Group
In addition to Ubuntu's `ufw` firewall, open these exact inbound ports in your VPS provider's web panel (AWS Security Group / DigitalOcean Cloud Firewall / Hostinger Firewall):

| Port(s) | Protocol | Purpose |
|---|---|---|
| `22` | TCP | SSH access |
| `80` | TCP | Automatic Let's Encrypt HTTPS certificate verification |
| `443` | TCP | Jitsi HTTPS + Prosody/Colibri WebSockets (`wss://`) |
| `10000` | **UDP** | **Jitsi Videobridge (JVB) real-time voice audio (MOST IMPORTANT!)** |
| `3478` | **UDP & TCP** | CoTURN STUN/TURN server (crucial for Indian Jio/Airtel/Vi 4G/5G NATs) |
| `5349` | TCP | CoTURN TLS fallback (`turns://`) |
| `49152–65535` | **UDP** | CoTURN media relay port range |

---

### Step 5.4 — Option A: Automatic 1-Command Setup (Recommended — Takes ~3 Minutes!)
SSH into your Ubuntu VPS (`ssh root@<YOUR_VPS_PUBLIC_IPV4>`), clone your GitHub repo, and run Voktalk's built-in automated installer script:

```bash
git clone https://github.com/<YOUR_USERNAME>/<YOUR_REPO>.git ~/voktalk-repo
cd ~/voktalk-repo
chmod +x infrastructure/jitsi/install-jitsi-vps.sh
sudo ./infrastructure/jitsi/install-jitsi-vps.sh
```

The script asks only **4 questions** (`meet.yourdomain.com`, `turn.yourdomain.com`, your email for free SSL, and confirms your VPS Public IP) and then **automatically**:
1. Installs Docker & Docker Compose v2
2. Configures UFW firewall ports (`22, 80, 443, 3478, 5349, 10000/udp, 49152-65535/udp`)
3. Clones official `jitsi/docker-jitsi-meet` and runs `./gen-passwords.sh`
4. Generates strong 64-character random `JWT_APP_SECRET` and `TURN_CREDENTIALS`
5. Configures **automatic free Let's Encrypt HTTPS SSL** + all `<300 ms` instant-connect flags (`ENABLE_XMPP_WEBSOCKET=1`, `ENABLE_COLIBRI_WEBSOCKET=1`, `ENABLE_P2P=0`, `ENABLE_PREJOIN_PAGE=0`, `ENABLE_LOBBY=0`, `ENABLE_AUTH=1`, `AUTH_TYPE=jwt`)
6. Starts all 5 containers (`web`, `prosody`, `jicofo`, `jvb`, `coturn`)
7. Prints the exact 5 variables to copy-paste straight into **Railway**!

*(Once Option A finishes, skip straight to **Step 5.6**!)*

---

### Step 5.5 — Option B: Manual Step-by-Step Setup (If You Prefer Doing Every Step Yourself)

#### 1. Install Docker & Open UFW Firewall
```bash
sudo apt update && sudo apt install -y ca-certificates curl git openssl ufw
curl -fsSL https://get.docker.com | sudo sh
sudo usermod -aG docker $USER && newgrp docker

sudo ufw allow 22/tcp
sudo ufw allow 80/tcp
sudo ufw allow 443/tcp
sudo ufw allow 3478/udp
sudo ufw allow 3478/tcp
sudo ufw allow 5349/tcp
sudo ufw allow 10000/udp
sudo ufw allow 49152:65535/udp
sudo ufw --force enable
```

#### 2. Clone Official Jitsi & Copy Voktalk's Override
```bash
sudo mkdir -p /opt/voktalk-jitsi/cfg/{web,web/crontabs,transcripts,prosody/config,prosody/prosody-plugins-custom,jicofo,jvb,jigasi,jibri}
cd /opt/voktalk-jitsi
git clone --depth 1 https://github.com/jitsi/docker-jitsi-meet.git
cp ~/voktalk-repo/infrastructure/jitsi/docker-compose.yml /opt/voktalk-jitsi/voktalk-override.yml
```

#### 3. Generate Internal Jitsi Passwords & Secrets
```bash
cd /opt/voktalk-jitsi/docker-jitsi-meet
cp env.example .env
./gen-passwords.sh

# Generate your two shared secrets (SAVE BOTH — you will paste them in Railway!):
echo "JWT_APP_SECRET=$(openssl rand -hex 32)"
echo "TURN_CREDENTIALS=$(openssl rand -hex 32)"
```

#### 4. Edit `/opt/voktalk-jitsi/docker-jitsi-meet/.env`
Open `.env` with `nano /opt/voktalk-jitsi/docker-jitsi-meet/.env` and set these exact lines:
```env
CONFIG=/opt/voktalk-jitsi/cfg
TZ=Asia/Kolkata
HTTP_PORT=80
HTTPS_PORT=443
PUBLIC_URL=https://meet.yourdomain.com

# Free Automatic Let's Encrypt HTTPS SSL
ENABLE_LETSENCRYPT=1
LETSENCRYPT_DOMAIN=meet.yourdomain.com
LETSENCRYPT_EMAIL=you@yourdomain.com

# Strict JWT Authentication (matches Railway)
ENABLE_AUTH=1
AUTH_TYPE=jwt
ENABLE_GUESTS=0
JWT_ALLOW_EMPTY=0
JWT_APP_ID=vdaa_talk
JWT_APP_SECRET=<PASTE_GENERATED_JWT_APP_SECRET>
JWT_ACCEPTED_ISSUERS=vdaa_talk
JWT_ACCEPTED_AUDIENCES=vdaa_talk

# Instant-Connect (<300ms) WebSockets & Audio Tuning
ENABLE_XMPP_WEBSOCKET=1
ENABLE_COLIBRI_WEBSOCKET=1
ENABLE_PREJOIN_PAGE=0
ENABLE_WELCOME_PAGE=0
ENABLE_LOBBY=0
ENABLE_P2P=0
DISABLE_DEEP_LINKING=1
ENABLE_OPUS_RED=1
OPUS_MAX_AVERAGE_BITRATE=32000
START_WITH_VIDEO_MUTED=1
ENABLE_RECORDING=0
ENABLE_TRANSCRIPTIONS=0

# Public IP & CoTURN Relay
JVB_PORT=10000
DOCKER_HOST_ADDRESS=<YOUR_VPS_PUBLIC_IPV4>
JVB_ADVERTISE_IPS=<YOUR_VPS_PUBLIC_IPV4>
JVB_STUN_SERVERS=turn.yourdomain.com:3478,stun.l.google.com:19302
TURN_HOST=turn.yourdomain.com
TURN_PORT=3478
TURNS_PORT=5349
TURN_TRANSPORT=udp,tcp
TURN_CREDENTIALS=<PASTE_GENERATED_TURN_CREDENTIALS>
```

#### 5. Launch All 5 Containers
```bash
cd /opt/voktalk-jitsi
docker compose \
  --env-file docker-jitsi-meet/.env \
  -f docker-jitsi-meet/docker-compose.yml \
  -f voktalk-override.yml \
  up -d
```

---

### Step 5.6 — Connect Your Jitsi VPS to Your Railway Backend
Open **Railway → Your Voktalk Service → Variables** and set these **5 exact values** matching your VPS `.env`:

| Railway Variable | Must Match VPS `.env` Key | Example Value |
|---|---|---|
| `JITSI_DOMAIN` | `PUBLIC_URL` (hostname only) | `meet.yourdomain.com` |
| `JITSI_JWT_APP_ID` | `JWT_APP_ID` | `vdaa_talk` |
| `JITSI_JWT_SECRET` | `JWT_APP_SECRET` | `<EXACT 64-CHAR SECRET>` |
| `TURN_HOST` | `TURN_HOST` | `turn.yourdomain.com` |
| `TURN_CREDENTIALS` | `TURN_CREDENTIALS` | `<EXACT 64-CHAR SECRET>` |

Railway automatically restarts in ~2 seconds. Now every time an Android user enters a room or starts a 1-to-1 call, the app calls `https://<YOUR_RAILWAY_DOMAIN>/api/jitsi-token` → Railway verifies their Firebase ID token → returns a signed HS256 JWT + ephemeral CoTURN credentials → the app connects directly to `https://meet.yourdomain.com` in `<300 ms`!

---

### Step 5.7 — Verify Your Self-Hosted Jitsi VPS (Run All 4 Checks)
Run these commands on your VPS (or local terminal) to confirm 100% readiness:

```bash
# 1. Confirm all 5 containers (web, prosody, jicofo, jvb, coturn) are Up
docker ps --format "table {{.Names}}\t{{.Status}}\t{{.Ports}}"

# 2. Confirm HTTPS & Let's Encrypt SSL certificate is valid
curl -I https://meet.yourdomain.com

# 3. Confirm Prosody WebSocket responds immediately (no slow BOSH fallback)
curl -i -N -H "Connection: Upgrade" -H "Upgrade: websocket" https://meet.yourdomain.com/xmpp-websocket

# 4. Confirm JVB is bound to UDP 10000 & CoTURN is bound to UDP 3478
sudo ss -ulnp | grep -E '10000|3478'
```

Also open **Vercel `/admin` → Infra & DB (Railway / Supabase)** and verify both **`JITSI JWT READY`** and **`COTURN READY`** pills are green!

---

### Step 5.8 — Quick Troubleshooting (Self-Hosted Jitsi)
- **Connected to room but no audio / 1-way audio:** Check that **UDP `10000`** is open in BOTH `ufw` AND your cloud provider's web firewall (AWS Security Group / Hostinger Firewall), and verify `DOCKER_HOST_ADDRESS` & `JVB_ADVERTISE_IPS` equal your real public IPv4.
- **Audio fails only on Jio / Airtel mobile data (works on Wi-Fi):** Confirm `TURN_HOST` (`turn.yourdomain.com`) has DNS proxy **OFF**, UDP `3478` + `49152:65535/udp` + TCP `5349` are open, and `TURN_CREDENTIALS` matches on both VPS and Railway.
- **Let's Encrypt SSL certificate fails on boot:** Ensure TCP `80` and `443` are open, DNS `A` record for `meet.yourdomain.com` points directly to the VPS IP (no Cloudflare proxy), then run `docker compose ... restart web`.
- **"Authentication failed" / kicked immediately:** Verify `JITSI_JWT_SECRET` and `JITSI_JWT_APP_ID` (`vdaa_talk`) on **Railway** match `JWT_APP_SECRET` and `JWT_APP_ID` in `/opt/voktalk-jitsi/docker-jitsi-meet/.env` character-for-character, then restart Prosody.

---

### Step 5.9 — Future Upgrade Path: Self-Hosted LiveKit Server (`<150 ms` Ultra-Light Voice SFU)
As detailed in `MARKET_RESEARCH_AND_ROADMAP.md` (Phase 3), **LiveKit Server** (single Go binary, open-source Apache 2.0) uses ~5x less RAM than Jitsi and natively supports per-participant volume, Krisp/RNNoise noise suppression, and `<150 ms` joins on Indian 4G/5G. You can self-host LiveKit on the exact same **₹0 Oracle Always-Free VM** or **$6/mo Mumbai VPS**:

1. **Open LiveKit Firewall Ports** (Cloud Firewall + `ufw`):
   - `80/tcp`, `443/tcp` (Caddy automatic HTTPS + WebSocket signaling `wss://livekit.yourdomain.com`)
   - `7880/tcp` (LiveKit HTTP/WS API)
   - `7881/tcp` (WebRTC over TCP fallback for strict corporate/college Wi-Fi)
   - `7882/udp` + `50000:60000/udp` (Direct WebRTC UDP audio + embedded TURN)
2. **Generate Production Config (1 Official Command):**
   ```bash
   docker run --rm -it -v "$PWD:/output" livekit/generate
   ```
   Follow the interactive prompts (enter `livekit.yourdomain.com` and `turn.yourdomain.com`, enable embedded TURN, and generate your `LIVEKIT_API_KEY` + `LIVEKIT_API_SECRET`).
3. **Start LiveKit + Caddy SSL + Redis:**
   ```bash
   cd livekit.yourdomain.com
   docker compose up -d
   ```
4. **Verify:**
   ```bash
   curl -I https://livekit.yourdomain.com
   # Expected: HTTP/2 200 (OK)
   ```
   *(Keep your `LIVEKIT_API_KEY` and `LIVEKIT_API_SECRET` strictly in Railway environment variables — never inside the Android APK.)*

---

## 6. Step 6 — Connect Android App via Firebase Remote Config (Zero APK Rebuild!)

### Do You Need to Hardcode Railway or Vercel Credentials Inside the APK?
- **Vercel URL / Credentials:** **NO — NEVER.** Vercel hosts only the web Super Admin Dashboard. The Android APK never talks to Vercel.
- **Railway Secrets (`JITSI_JWT_SECRET`, `TURN_CREDENTIALS`, `SUPABASE_SERVICE_ROLE_KEY`):** **NO — NEVER.** Secrets stay strictly server-side on Railway and must never be bundled into an APK.
- **Railway Token Endpoint URL (`https://valktalkv8-production.up.railway.app/api/jitsi-token`):** **NO APK rebuild required!** The APK reads `jitsi_server_url`, `jitsi_token_endpoint`, and `is_self_hosted` live from **Firebase Remote Config** (`RemoteConfigManager.kt` + `JitsiConfigStore.kt`) and authenticates to Railway automatically using the logged-in user's Firebase ID Token.
- **Before self-hosted Jitsi is ready:** The APK works immediately out of the box with Firebase Firestore + free `https://meet.ffmuc.net`.

### Exact 4-Step Go-Live Checklist After Setting Up Self-Hosted Jitsi VPS
Once your VPS Jitsi server is running (Step 5), switch all installed Android apps over with **zero downtime and zero APK update**:

1. **Copy secrets from VPS installer output:** Note `JWT_APP_SECRET` (and `TURN_CREDENTIALS` if CoTURN is enabled) from `/opt/voktalk-jitsi/docker-jitsi-meet/.env`.
2. **Update Railway Variables** (*Railway Service → Variables*):
   - `JITSI_DOMAIN` = `meet.yourdomain.com` *(without `https://`)*
   - `JITSI_JWT_APP_ID` = `vdaa_talk`
   - `JITSI_JWT_SECRET` = `<exact VPS JWT_APP_SECRET>`
   - *(Optional)* `TURN_HOST` = `turn.yourdomain.com` and `TURN_CREDENTIALS` = `<exact VPS TURN_CREDENTIALS>`
   - Save — Railway auto-redeploys in ~2 seconds.
3. **Publish Firebase Remote Config** (*Firebase Console → Remote Config* for project `gen-lang-client-0277909087`):

| Parameter Key | Type | Production Value | Purpose |
|---|---|---|---|
| `jitsi_server_url` | String | `https://meet.yourdomain.com` | Your self-hosted Jitsi server URL (keep `https://meet.ffmuc.net` until VPS is ready) |
| `jitsi_token_endpoint` | String | `https://valktalkv8-production.up.railway.app/api/jitsi-token` | Your Railway JWT + CoTURN endpoint |
| `is_self_hosted` | Boolean | `true` | Switches app to JWT-authenticated self-hosted mode & hides public Jitsi attribution |
| `ads_enabled` | Boolean | `true` | Global master switch for Google AdMob placements |
| `voice_token_endpoint` | String | `https://valktalkv8-production.up.railway.app/api/voice-token` | Phase 4 cascading voice router (`LiveKit → Agora → Jitsi`) endpoint |
| `enable_livekit` | Boolean | `true` | Remote kill-switch for Tier 1 LiveKit voice routing |
| `enable_agora` | Boolean | `true` | Remote kill-switch for Tier 2 Agora voice failover |
| `force_voice_provider` | String | `""` (or `"LIVEKIT"`, `"AGORA"`, `"JITSI"`) | Optional instant override to pin all clients to a specific voice provider |

   Click **Publish Changes**.
4. **Verify Live Cutover:**
   - Open your **Vercel Super Admin Console** (`https://valktalkv8.vercel.app`) → **Infra & DB (Railway / Supabase)** tab → confirm **`RAILWAY ONLINE`**, **`JITSI JWT READY`**, and the **Cascading Voice Quota (`LiveKit → Agora → Jitsi`)** panel are live and green.
   - Restart the Android app and join any Voice Room or 1-to-1 Call — the app automatically fetches a signed HS256 JWT from Railway and connects to your self-hosted Jitsi VPS in `<300 ms`.

---

## 7. Step 7 — Google AdMob Production Setup

Debug builds (`BuildConfig.DEBUG == true`) automatically use Google Test Ad Units so testing never triggers invalid-traffic strikes. Before uploading your Release `.aab`:

1. Register `com.aistudio.vdaatalk.cnqthi` in **AdMob Console**.
2. Replace the test `com.google.android.gms.ads.APPLICATION_ID` in `app/src/main/AndroidManifest.xml` with your production AdMob App ID.
3. Paste your production Ad Unit IDs in `app/src/main/java/com/example/data/ads/AdManager.kt`:
   - `PROD_BANNER_AD_UNIT_ID`
   - `PROD_CALL_BANNER_AD_UNIT_ID`
   - `PROD_BROWSER_BANNER_AD_UNIT_ID`
   - `PROD_YOUTUBE_PICKER_BANNER_AD_UNIT_ID`
   - `PROD_NATIVE_AD_UNIT_ID`
   - `PROD_INTERSTITIAL_AD_UNIT_ID`
   - `PROD_REWARDED_AD_UNIT_ID`
4. Update `public/app-ads.txt` with your real AdMob publisher line (`google.com, pub-XXXXXXXXXXXXXXXX, DIRECT, f08c47fec0942fa0`), push to GitHub, and Railway will automatically publish it at `https://<YOUR_RAILWAY_DOMAIN>/app-ads.txt`.

---

## 8. Step 8 — Google Play Store Signed `.aab` & Launch Checklist

### 8.1 Generate Upload Keystore (Keep Safe Forever — Never Commit!)
```bash
keytool -genkey -v \
  -keystore voktalk-upload.jks \
  -alias upload \
  -keyalg RSA -keysize 2048 -validity 10000
```

### 8.2 Build Signed Release `.aab`
```bash
export KEYSTORE_PATH=/absolute/path/to/voktalk-upload.jks
export STORE_PASSWORD="your-store-password"
export KEY_PASSWORD="your-key-password"
gradle :app:bundleRelease
```
Output: `app/build/outputs/bundle/release/app-release.aab`

### 8.3 Pre-Launch Production Verification Checklist
- [ ] Repo pushed to GitHub (`main`), `.env` & keystores excluded by `.gitignore`
- [ ] **Railway** deployed automatically via root `/railway.json` + `infrastructure/token-service/Dockerfile`, `/` & `/health` return clean `ok: true` JSON, and `.env.railway.example` variables are saved
- [ ] **Vercel** deployed with Root Directory = `infrastructure/token-service`, `.env.vercel.example` variables (`RAILWAY_API_URL`, `SAFETY_ADMIN_EMAILS`, etc.) saved, and `/` opens BIG BOSS console with zero exposed internal details
- [ ] Vercel domain (`valktalkv8.vercel.app`) added to **Firebase Authorized Domains** AND **Railway `ALLOWED_ORIGINS`**
- [ ] Authenticated **Vercel → Infra & DB** tab shows `RAILWAY ONLINE` + `JITSI JWT READY` (after VPS setup)
- [ ] `firestore.rules` tested (`node --test firestore.test.js`) and deployed to Firebase
- [ ] *(Optional)* `infrastructure/supabase/schema.sql` executed in Supabase and `SUPABASE_URL` + `SUPABASE_SERVICE_ROLE_KEY` set on Railway
- [ ] Firebase Remote Config published (`jitsi_server_url`, `jitsi_token_endpoint`, `is_self_hosted`, `ads_enabled`)
- [ ] Play Store legal links pointed to Railway (`/privacy`, `/terms`, `/delete-account`, `/app-ads.txt`)
- [ ] Google Play App Signing SHA-1 & SHA-256 added to Firebase Console (`com.aistudio.vdaatalk.cnqthi`)
