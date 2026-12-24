# Voktalk Self-Hosted Jitsi + CoTURN Guide (Oracle Cloud Always Free Tier)

Is guide me aap step-by-step **Oracle Cloud Infrastructure (OCI) Always Free Tier** par apna khud ka **Jitsi Meet + Prosody (JWT Auth) + JVB + CoTURN** deploy karoge, aur uske baad **Railway Backend**, **Vercel Super Admin**, aur **Android App (Firebase Remote Config)** me kya changes karne hain wo sab exact values ke saath diya hai.

> **Important:** Self-hosted Jitsi ko public **UDP ports** (`10000/udp`, `3478/udp`, `49152-65535/udp`) chahiye hote hain, isliye ye **Railway ya Vercel par nahi** chal sakta. Ye **Oracle Free VM** par chalega aur Railway backend `JWT_APP_SECRET` ke zariye isse securely connect karega.

---

## Architecture Overview

```
Android App (Voktalk)
   ├── 1. Firebase Remote Config  ──► jitsi_server_url, jitsi_token_endpoint, is_self_hosted
   ├── 2. Railway Backend API     ──► /api/jitsi-token  (HS256 JWT + HMAC-SHA1 CoTURN ICE)
   │                                  /api/turn-credentials (Jio/Airtel NAT traversal)
   └── 3. Oracle Free VM (Mumbai/Hyderabad)
           ├── nginx/web (80/443 TCP, Let's Encrypt HTTPS)
           ├── Prosody XMPP + JWT Auth (WebSocket enabled, guests disabled)
           ├── Jicofo (room orchestrator, lobby disabled for instant join)
           ├── JVB (UDP 10000 audio/video media bridge)
           └── CoTURN (UDP/TCP 3478, TLS 5349, relay 49152-65535 UDP)

Vercel Super Admin Dashboard ──► calls Railway API (via RAILWAY_API_URL)
```

---

## Prerequisites

1. **Oracle Cloud Always Free Account** (free tier region choose karo — India users ke liye best: **Mumbai `ap-mumbai-1`** ya **Hyderabad `ap-hyderabad-1`**).
2. **Ek Domain / Subdomain** (e.g., `voktalk.com`) jiska DNS control aapke paas ho (Cloudflare / Namecheap / GoDaddy).
3. Already deployed **Railway Backend** URL (e.g., `https://your-service.up.railway.app`).
4. Already deployed **Vercel Super Admin** URL (e.g., `https://voktalk-admin.vercel.app`).

---

## Step 1: Oracle Cloud Free VM Banayein

1. OCI Console me jayein → **Compute** → **Instances** → **Create Instance**.
2. **Name:** `voktalk-jitsi`
3. **Placement:** Apna India home region (Mumbai / Hyderabad).
4. **Image:** **Ubuntu 22.04 LTS** ya **Ubuntu 24.04 LTS** (`Canonical Ubuntu`).
5. **Shape (Always Free Eligible):**
   - **Best option:** **Ampere `VM.Standard.A1.Flex`** (`ARM64`) — free limit me up to **4 OCPUs / 24 GB RAM** milta hai (Jitsi audio rooms ke liye **2 OCPUs / 12 GB RAM** ya **4 OCPUs / 24 GB RAM** excellent hai).
   - **Fallback:** Agar ARM capacity out-of-stock ho to `VM.Standard.E2.1.Micro` (1 GB RAM) mat lo — Jitsi ke liye bahut chhota hai; dusre AD (Availability Domain) try karo ya Pay-As-You-Go upgrade karke *sirf Always Free limits* ke andar raho.
6. **Networking:**
   - **Assign a public IPv4 address:** **Yes**
   - Baad me **Reserved Public IP** assign karna recommended hai taaki reboot ke baad IP change na ho (`Networking → IP management → Reserved public IPs`).
7. **SSH Keys:** Apni SSH key download karo (`.key` / private key safe rakho).
8. **Boot Volume:** Default 50 GB (Always Free limit 200 GB total hai).
9. **Create** par click karo aur VM ka:
   - **Public IPv4** (e.g. `140.238.xxx.xxx`)
   - **Private IPv4** (e.g. `10.0.0.xxx`)
   dono note kar lo.

---

## Step 2: Oracle Cloud Firewall (VCN Security List) Open Karein

> Ye step miss karne par call connect nahi hogi ya **one-way audio / black screen** aayega.

1. Instance page par → **Subnet** link par click karo.
2. **Security Lists** → `Default Security List for ...` open karo.
3. **Add Ingress Rules** me niche wale **saare rules** add karo (`Source CIDR: 0.0.0.0/0`):

| Stateless | IP Protocol | Destination Port Range | Purpose |
| :--- | :--- | :--- | :--- |
| No | TCP | `22` | SSH (already present) |
| No | TCP | `80` | Let's Encrypt HTTP validation |
| No | TCP | `443` | Jitsi Web + XMPP WebSocket (HTTPS) |
| No | UDP | `10000` | JVB WebRTC audio/video media |
| No | UDP | `3478` | CoTURN STUN/TURN |
| No | TCP | `3478` | CoTURN TURN TCP fallback |
| No | TCP | `5349` | CoTURN TURNS (TLS fallback for strict networks) |
| No | UDP | `49152-65535` | CoTURN media relay ports (Jio/Airtel CGNAT) |

---

## Step 3: DNS Records Setup Karein

Apne domain DNS provider me **2 A Records** add karo:

| Type | Name | IPv4 Address | Proxy Status |
| :--- | :--- | :--- | :--- |
| `A` | `meet` | `YOUR_ORACLE_PUBLIC_IP` | **DNS only (Grey Cloud)** |
| `A` | `turn` | `YOUR_ORACLE_PUBLIC_IP` | **DNS only (Grey Cloud)** |

> **CRITICAL (Cloudflare users):** Dono records par **Orange Cloud (Proxy) OFF** hona chahiye! Cloudflare HTTP proxy UDP ports (`10000`, `3478`, `49152-65535`) block kar deta hai.

Verify karo ki DNS propagate ho gaya hai (apne PC ya VM se):

```bash
dig +short meet.yourdomain.com
dig +short turn.yourdomain.com
```

Dono commands me aapka Oracle **Public IP** dikhna chahiye.

---

## Step 4: VM me SSH Karein aur Ubuntu `iptables` Firewall Fix Karein

Apne terminal se SSH connect karo:

```bash
ssh -i /path/to/your-oracle.key ubuntu@YOUR_ORACLE_PUBLIC_IP
```

> **Oracle Cloud Gotcha:** Oracle ki Ubuntu image me default `iptables` `REJECT` rules hote hain. Sirf `ufw allow` chalane se kaam **nahi** hota — ye commands pehle chalao:

```bash
sudo iptables -I INPUT 1 -p tcp --dport 80 -j ACCEPT
sudo iptables -I INPUT 1 -p tcp --dport 443 -j ACCEPT
sudo iptables -I INPUT 1 -p udp --dport 10000 -j ACCEPT
sudo iptables -I INPUT 1 -p udp --dport 3478 -j ACCEPT
sudo iptables -I INPUT 1 -p tcp --dport 3478 -j ACCEPT
sudo iptables -I INPUT 1 -p tcp --dport 5349 -j ACCEPT
sudo iptables -I INPUT 1 -p udp --dport 49152:65535 -j ACCEPT

# Persist rules across reboots
sudo apt-get update -qq
sudo DEBIAN_FRONTEND=noninteractive apt-get install -y iptables-persistent netfilter-persistent
sudo netfilter-persistent save
```

*(Optional)* VM par 2 GB swap add karna useful hai agar RAM kam ho:

```bash
sudo fallocate -l 2G /swapfile && sudo chmod 600 /swapfile
sudo mkswap /swapfile && sudo swapon /swapfile
echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab
```

---

## Step 5: Jitsi + CoTURN Deploy Karein (Repo Script Use Karke)

Is project me ready-made installer script already hai: `infrastructure/jitsi/install-jitsi-vps.sh`.

### Option A: Repo clone karke 1-command installer chalayein

```bash
git clone --depth 1 <YOUR_GIT_REPO_URL> voktalk-repo
cd voktalk-repo
chmod +x infrastructure/jitsi/install-jitsi-vps.sh

sudo \
  JITSI_DOMAIN="meet.yourdomain.com" \
  TURN_DOMAIN="turn.yourdomain.com" \
  LETSENCRYPT_EMAIL="contact@voktalk.com" \
  VPS_PUBLIC_IP="YOUR_ORACLE_PUBLIC_IP" \
  JWT_APP_ID="vdaa_talk" \
  ./infrastructure/jitsi/install-jitsi-vps.sh
```

Script automatically generate aur print karega:
- `JWT_APP_SECRET` (random 64-char hex)
- `TURN_CREDENTIALS` (random 64-char hex)

**In dono secrets ko kahin safe jagah save kar lo** — yahi exact values Step 7 me Railway me dalegi.

---

## Step 6: Oracle 1:1 NAT ke liye CoTURN `--external-ip` Add Karein (IMPORTANT!)

Oracle Cloud VM ke andar network card ko sirf **Private IP** (`10.0.x.x`) dikhta hai, jabki users **Public IP** se connect karte hain. Isliye CoTURN ko `--external-ip=PUBLIC_IP/PRIVATE_IP` batana zaroori hai, warna Jio/Airtel users par relay audio drop ho sakti hai.

1. Apna private IP dekho:

```bash
hostname -I
# Example output: 10.0.0.123 172.17.0.1
```

2. `/opt/voktalk-jitsi/voktalk-override.yml` edit karo:

```bash
sudo nano /opt/voktalk-jitsi/voktalk-override.yml
```

`coturn:` section ke `command:` list me ye 2 lines add karo (apne actual IPs daalo):

```yaml
      - "--external-ip=YOUR_ORACLE_PUBLIC_IP/YOUR_ORACLE_PRIVATE_IP"
      - "--relay-ip=YOUR_ORACLE_PRIVATE_IP"
```

*(Note: Agar `ARM64` shape par `coturn/coturn:4.6.2` pull fail ho, to `image: coturn/coturn:4.6.3` use karo jo multi-arch `linux/arm64` support karta hai.)*

3. Containers recreate karo:

```bash
sudo docker compose \
  --env-file /opt/voktalk-jitsi/docker-jitsi-meet/.env \
  -f /opt/voktalk-jitsi/docker-jitsi-meet/docker-compose.yml \
  -f /opt/voktalk-jitsi/voktalk-override.yml \
  up -d --force-recreate coturn jvb
```

4. Check karo ki sab containers healthy aur running hain:

```bash
sudo docker ps
sudo ss -ulnp | grep -E "10000|3478"
sudo docker logs --tail 40 $(sudo docker ps -qf name=web)
```

> **Note:** First boot par Let's Encrypt SSL certificate lene me 1–2 minute lag sakte hain. Browser me `https://meet.yourdomain.com` khol kar SSL verify karo.

> **Super Admin Iframe Embedding (Vercel ke andar direct audio ke liye):** Public `meet.ffmuc.net` `X-Frame-Options: SAMEORIGIN` bhejta hai isliye iframe block hota hai. Apne Oracle Jitsi server par Vercel Super Admin domain ko embed allow karne ke liye `/opt/voktalk-jitsi/cfg/web/nginx/site-confs/default` (ya `custom-meet.conf`) me ye header add karke web container restart karo:
> ```nginx
> add_header Content-Security-Policy "frame-ancestors 'self' https://valktalkv8.vercel.app https://admin.voktalk.com;" always;
> ```
> (Default `X-Frame-Options` header ko comment out karke sirf `frame-ancestors` rakho.)

*(Security note: `/opt/voktalk-jitsi/docker-jitsi-meet/.env` file me `chmod 600` already set hota hai. `colibri/stats` ya JVB port `8080` ko **publicly open mat karo**; agar live stats chahiye to reverse proxy me Basic Auth / IP allowlist laga kar hi expose karo.)*

---

## Step 7: Railway Backend Env Vars Update Karein

Railway Dashboard → apna Backend Service → **Variables** me ye exact values update/add karein:

```env
# --- Core Firebase (Required) ---
FIREBASE_PROJECT_ID=gen-lang-client-0098159683
FIRESTORE_DATABASE_ID=ai-studio-android-vdaatalk-38dfaae0-a48d-4056-ab89-36d693c8ef1d
SAFETY_ADMIN_EMAILS=smuserd3@gmail.com,smuserd31@gmail.com

# --- Self-Hosted Jitsi JWT (EXACT MATCH with Oracle .env!) ---
JITSI_DOMAIN=meet.yourdomain.com
JITSI_JWT_APP_ID=vdaa_talk
JITSI_JWT_SECRET=<PASTE_JWT_APP_SECRET_FROM_STEP_5>

# --- CoTURN Relay for Jio/Airtel NAT (EXACT MATCH with Oracle .env!) ---
TURN_HOST=turn.yourdomain.com
TURN_PORT=3478
TURNS_PORT=5349
TURN_TTL_SECONDS=3600
TURN_CREDENTIALS=<PASTE_TURN_CREDENTIALS_FROM_STEP_5>

# --- CORS Allowlist (Required for Vercel Super Admin) ---
ALLOWED_ORIGINS=https://<YOUR_VERCEL_DOMAIN>.vercel.app

# --- Privileged Super Admin Actions (Wallet overrides, server bans, arrival writes) ---
# Firebase Console → Project Settings → Service Accounts → Generate new private key
# Entire JSON ko single-line string ya base64 me daalo (NEVER expose to browser/git)
FIREBASE_SERVICE_ACCOUNT_JSON=<YOUR_SERVICE_ACCOUNT_JSON_OR_BASE64>

# --- Optional: Live JVB Colibri Stats (sirf agar reverse-proxy auth ke peeche expose kiya ho) ---
# JITSI_COLIBRI_STATS_URL=https://meet.yourdomain.com/colibri/stats
```

Save karne ke baad Railway automatically redeploy karega.

---

## Step 8: Vercel Super Admin Env Vars Update Karein

Vercel Dashboard → Project → **Settings** → **Environment Variables**:

```env
# Railway Backend URL (NO trailing slash)
RAILWAY_API_URL=https://<YOUR_RAILWAY_DOMAIN>.up.railway.app

# Core Firebase
FIREBASE_PROJECT_ID=gen-lang-client-0098159683
FIRESTORE_DATABASE_ID=ai-studio-android-vdaatalk-38dfaae0-a48d-4056-ab89-36d693c8ef1d
SAFETY_ADMIN_EMAILS=smuserd3@gmail.com,smuserd31@gmail.com
```

> **Note:** Agar aap Vercel serverless functions (`/api/*`) directly call karte ho (Railway bypass karke), tabhi Vercel par bhi `JITSI_DOMAIN`, `JITSI_JWT_APP_ID`, `JITSI_JWT_SECRET`, `TURN_HOST`, `TURN_CREDENTIALS`, aur `FIREBASE_SERVICE_ACCOUNT_JSON` daalo. Agar saare calls `RAILWAY_API_URL` par jaate hain to upar wale 4 env vars kaafi hain.

Env add karne ke baad Vercel me **Redeploy** trigger karo.

---

## Step 9: Android App Switch Karein (Zero-Downtime via Firebase Remote Config)

**Best part:** Naya APK/AAB upload kiye bina app turant self-hosted Oracle Jitsi par switch ho jayegi!

1. **Firebase Console** → `gen-lang-client-0098159683` → **Run** → **Remote Config**.
2. Ye parameters add/update karo aur **Publish Changes** dabao:

| Parameter Key | Type | Value |
| :--- | :--- | :--- |
| `jitsi_server_url` | String | `https://meet.yourdomain.com` |
| `jitsi_token_endpoint` | String | `https://<YOUR_RAILWAY_DOMAIN>.up.railway.app/api/jitsi-token` |
| `is_self_hosted` | Boolean | `true` |
| `voice_token_endpoint` | String | `https://<YOUR_RAILWAY_DOMAIN>.up.railway.app/api/voice-token` *(optional, multi-provider router ke liye)* |

> **Kaise kaam karta hai:** App me `RemoteConfigManager.kt` already ye saare keys read karta hai (`jitsi_server_url`, `jitsi_token_endpoint`, `is_self_hosted`, `voice_token_endpoint`). Release build me fetch interval 1 hour hai aur Debug build me instant (`0s`).

### Optional: APK ke andar Fallback Defaults Update Karna

Agar aap chahte ho ki first-launch (jab Remote Config abhi fetch nahi hua ho) se hi Oracle server default rahe, to **next app update** ke time `app/src/main/java/com/example/data/config/RemoteConfigManager.kt` me ye 3 constants update kar sakte ho:

```kotlin
const val DEFAULT_JITSI_SERVER_URL = "https://meet.yourdomain.com"
const val DEFAULT_JITSI_TOKEN_ENDPOINT = "https://<YOUR_RAILWAY_DOMAIN>.up.railway.app/api/jitsi-token"
const val DEFAULT_IS_SELF_HOSTED = true
```

*(Note: Agar `DEFAULT_JITSI_SERVER_URL` change karoge to ensure `jitsi_token_endpoint` hamesha live aur reachable rahe, warna JWT-locked server anonymous users ko join nahi karne dega.)*

---

## Step 10: End-to-End Verification Checklist

1. **Oracle VM Health:**
   ```bash
   curl -I https://meet.yourdomain.com
   # Expected: HTTP/2 200
   ```
2. **Railway Health:**
   ```bash
   curl https://<YOUR_RAILWAY_DOMAIN>.up.railway.app/health
   # Expected: {"ok":true,"status":"healthy"}
   ```
3. **Vercel Config Endpoint:**
   ```bash
   curl https://<YOUR_VERCEL_DOMAIN>.vercel.app/api/admin-config
   # Expected: railwayApiUrl matches Railway domain, koi secret leak nahi
   ```
4. **Super Admin Room Entry:**
   - Vercel Super Admin open karo → authorised Google account se login karo → **Jitsi Monitor** tab check karo → kisi live room me **Enter Room (Stealth)** try karo.
5. **Android App Test (Jio + Airtel / Wi-Fi):**
   - App force-close karke reopen karo (Remote Config fetch ke liye).
   - 2 phones par (ek Wi-Fi, ek Jio/Airtel mobile data) ek voice room join karo + ek private friend call karo.
   - Verify karo: instant connect (<1s), two-way crystal-clear audio, aur no OAuth login wall.

---

## Quick Troubleshooting

| Issue | Likely Cause & Fix |
| :--- | :--- |
| Room join hone par "Login required" popup | `JWT_APP_ID` / `JWT_APP_SECRET` Oracle `.env` aur Railway me exact match nahi kar rahe, ya `is_self_hosted` / `jitsi_token_endpoint` Remote Config me publish nahi hua. |
| Join hota hai par 10s baad disconnect / no audio | Oracle VCN Security List **ya** Ubuntu `iptables` me `10000/udp` ya `49152:65535/udp` blocked hai, ya Cloudflare Proxy (Orange Cloud) ON hai. |
| Wi-Fi par audio sahi, Jio/Airtel par silent | Step 6 ka `--external-ip=PUBLIC_IP/PRIVATE_IP` CoTURN me missing hai, ya Railway me `TURN_HOST` / `TURN_CREDENTIALS` set nahi hue. |
| Let's Encrypt SSL fail | DNS `A` record abhi propagate nahi hua, ya port `80/tcp` Oracle VCN / `iptables` me blocked hai. Logs check karo: `sudo docker logs $(sudo docker ps -qf name=web)`. |
| Vercel se Railway API calls CORS error | Railway me `ALLOWED_ORIGINS` me exact `https://<your-vercel-app>.vercel.app` (bina trailing slash) add karo aur redeploy karo. |
| Super Admin wallet override / ban pe HTTP 503 | Railway (aur agar direct Vercel API use kar rahe ho to Vercel) me `FIREBASE_SERVICE_ACCOUNT_JSON` set nahi hai. |
