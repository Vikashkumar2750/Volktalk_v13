# Voktalk — Self-Hosted Jitsi Meet + CoTURN Setup Guide (Ubuntu / Bedrock)

> **Quick Clarification ("Bedrock Ubuntu"):**
> - **Ubuntu 22.04 / 24.04 LTS VPS or Bare-Metal Server:** **Yes — 100% supported.** This is the exact setup Voktalk already expects.
> - **Bedrock Linux (Ubuntu stratum):** **Yes — works**, as long as Docker Engine runs on the host and public UDP ports are open.
> - **Amazon Bedrock (AWS AI service):** **No.** Amazon Bedrock is an LLM API service, not a VPS. You need an actual Linux server (e.g., AWS EC2, Contabo, Hostinger KVM, DigitalOcean, Oracle Cloud, Linode, Vultr, or bare-metal Ubuntu) with a **public IPv4 address** and open **UDP ports**.

---

## 1. Server Requirements (Recommended for India)

| Spec | Minimum (Up to ~60 audio users) | Recommended (150–300+ audio users) |
|---|---|---|
| **OS** | Ubuntu 22.04 / 24.04 LTS (x86_64) | Ubuntu 24.04 LTS (x86_64) |
| **CPU** | 2 vCPU | 4 vCPU |
| **RAM** | 4 GB | 8 GB |
| **Disk** | 40 GB SSD | 60 GB+ NVMe SSD |
| **Network** | 100 Mbps+ & **Static Public IPv4** | 1 Gbps & **Static Public IPv4** |
| **Location** | **Mumbai / Bengaluru / Singapore** | **Mumbai / Bengaluru** (lowest latency for Jio/Airtel) |

> **Important:** Railway / Vercel / Heroku **cannot** host Jitsi Videobridge (JVB) because they only support HTTP/TCP. Jitsi needs a Linux server that allows **UDP `10000`** and **UDP `3478`**. Keep your token service (`infrastructure/token-service/`) on Railway/Vercel and Jitsi + CoTURN on this Ubuntu server.

---

## 2. Domain & DNS Setup (Do This BEFORE Running the Installer)

Create **two `A` records** in your domain DNS (Cloudflare, Namecheap, GoDaddy, etc.) pointing to your Ubuntu server's **Public IPv4**:

| Type | Name / Host | Value | Cloudflare Proxy Status |
|---|---|---|---|
| `A` | `meet` (e.g., `meet.yourdomain.com`) | `<YOUR_VPS_PUBLIC_IP>` | **DNS Only (Grey Cloud)** |
| `A` | `turn` (e.g., `turn.yourdomain.com`) | `<YOUR_VPS_PUBLIC_IP>` | **DNS Only (Grey Cloud)** |

> **CRITICAL:** If you use Cloudflare, **turn OFF the Orange Proxy Cloud** on both `meet` and `turn` records. Cloudflare proxy blocks WebRTC UDP (`10000`, `3478`, `49152–65535`) and will cause silent / no-audio rooms.

Verify DNS propagation on the server or your PC:
```bash
dig +short meet.yourdomain.com
dig +short turn.yourdomain.com
```
Both commands must print your exact `<YOUR_VPS_PUBLIC_IP>`.

---

## 3. Open Required Firewall Ports

Open these ports in **BOTH** your Cloud Provider Security Group / Firewall panel (AWS EC2, Hostinger, Oracle Cloud, etc.) **AND** Ubuntu `ufw`:

| Port | Protocol | Purpose |
|---|---|---|
| `22` | TCP | SSH access (keep restricted to your IP if possible) |
| `80` | TCP | Let's Encrypt SSL verification (ACME HTTP-01) |
| `443` | TCP | HTTPS web UI, XMPP WebSocket (`wss://`), Colibri WebSocket |
| `3478` | UDP & TCP | CoTURN STUN/TURN (critical for Jio/Airtel CGNAT) |
| `5349` | TCP | CoTURN TURNS (TLS fallback on strict Wi-Fi/corporate networks) |
| `10000` | UDP | **Jitsi Videobridge (JVB) live voice media** |
| `49152-65535` | UDP | CoTURN relay port range for symmetric NAT users |

---

## 4. Special Note If Using **Bedrock Linux** (Ubuntu Stratum)

If your server literally runs **Bedrock Linux** with an `ubuntu` stratum:
```bash
# Check available strata
brl list

# Enter Ubuntu stratum shell (or prefix commands with: strat ubuntu <cmd>)
sudo strat ubuntu bash
```
Make sure `dockerd` is running via your host init system and avoid running two conflicting firewalls or duplicate `docker` daemons across strata. Once inside Ubuntu stratum, follow **Method A** or **Method B** below.

---

## 5. Method A — 1-Command Automated Setup (Recommended)

This repository already contains an automated installer tuned specifically for **Voktalk's `<300ms` audio-first instant-connect rooms**, strict JWT auth, Let's Encrypt SSL, and co-located CoTURN:
- `infrastructure/jitsi/install-jitsi-vps.sh`
- `infrastructure/jitsi/docker-compose.yml`

### Step 1: SSH into your Ubuntu server
```bash
ssh root@<YOUR_VPS_PUBLIC_IP>
# or: ssh ubuntu@<YOUR_VPS_PUBLIC_IP>
```

### Step 2: Upload those 2 files to the server
Create a folder on the server and copy `install-jitsi-vps.sh` and `docker-compose.yml` from this project:
```bash
mkdir -p ~/voktalk-jitsi-setup
```
From your local computer:
```bash
scp infrastructure/jitsi/install-jitsi-vps.sh infrastructure/jitsi/docker-compose.yml root@<YOUR_VPS_PUBLIC_IP>:~/voktalk-jitsi-setup/
```
*(Or paste both files directly onto the server using `nano`.)*

### Step 3: Run the installer
```bash
cd ~/voktalk-jitsi-setup
chmod +x install-jitsi-vps.sh
sudo ./install-jitsi-vps.sh
```
The script will ask you for:
1. **Jitsi domain** (e.g., `meet.yourdomain.com`)
2. **CoTURN domain** (default: `turn.yourdomain.com`)
3. **Email** for free Let's Encrypt HTTPS SSL
4. **Confirm VPS Public IPv4** (auto-detected)

It automatically installs Docker + Compose v2, configures `ufw`, clones `jitsi/docker-jitsi-meet` into `/opt/voktalk-jitsi/`, generates strong `JWT_APP_SECRET` + `TURN_CREDENTIALS`, applies Voktalk's low-latency override, enables HTTPS SSL, and starts all containers (`web`, `prosody`, `jicofo`, `jvb`, `coturn`).

> **Non-interactive option (optional):**
> ```bash
> sudo JITSI_DOMAIN=meet.yourdomain.com \
>      TURN_DOMAIN=turn.yourdomain.com \
>      LETSENCRYPT_EMAIL=you@yourdomain.com \
>      VPS_PUBLIC_IP=<YOUR_IP> \
>      ./install-jitsi-vps.sh
> ```

---

## 6. Method B — Manual Docker Compose Setup (If You Prefer Step-by-Step)

```bash
# 1. Update & install dependencies
sudo apt update && sudo apt upgrade -y
sudo apt install -y ca-certificates curl git openssl ufw

# 2. Install Docker Engine + Compose v2
curl -fsSL https://get.docker.com | sudo sh
sudo systemctl enable --now docker
docker compose version

# 3. Configure UFW Firewall
sudo ufw allow 22/tcp
sudo ufw allow 80/tcp
sudo ufw allow 443/tcp
sudo ufw allow 3478/udp
sudo ufw allow 3478/tcp
sudo ufw allow 5349/tcp
sudo ufw allow 10000/udp
sudo ufw allow 49152:65535/udp
sudo ufw --force enable

# 4. Clone official docker-jitsi-meet
sudo mkdir -p /opt/voktalk-jitsi/cfg/{web,web/crontabs,transcripts,prosody/config,prosody/prosody-plugins-custom,jicofo,jvb,jigasi,jibri}
sudo git clone --depth 1 https://github.com/jitsi/docker-jitsi-meet.git /opt/voktalk-jitsi/docker-jitsi-meet
cd /opt/voktalk-jitsi/docker-jitsi-meet

# 5. Generate internal passwords & secrets
sudo cp env.example .env
sudo ./gen-passwords.sh

# Generate Voktalk JWT secret & TURN secret (SAVE BOTH!)
echo "JWT_APP_SECRET=$(openssl rand -hex 32)"
echo "TURN_CREDENTIALS=$(openssl rand -hex 32)"
```

Edit `/opt/voktalk-jitsi/docker-jitsi-meet/.env` and ensure these exact values are set (replace placeholders with your values):

```env
CONFIG=/opt/voktalk-jitsi/cfg
TZ=Asia/Kolkata
HTTP_PORT=80
HTTPS_PORT=443
PUBLIC_URL=https://meet.yourdomain.com

# Free Let's Encrypt HTTPS SSL
ENABLE_LETSENCRYPT=1
LETSENCRYPT_DOMAIN=meet.yourdomain.com
LETSENCRYPT_EMAIL=you@yourdomain.com

# Strict JWT Authentication (blocks unauthenticated guests)
ENABLE_AUTH=1
AUTH_TYPE=jwt
ENABLE_GUESTS=0
JWT_ALLOW_EMPTY=0
JWT_APP_ID=vdaa_talk
JWT_APP_SECRET=<PASTE_GENERATED_HEX_SECRET>
JWT_ACCEPTED_ISSUERS=vdaa_talk
JWT_ACCEPTED_AUDIENCES=vdaa_talk

# Voktalk Instant-Connect Audio-First Tuning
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

# JVB & CoTURN Relay
JVB_PORT=10000
DOCKER_HOST_ADDRESS=<YOUR_VPS_PUBLIC_IP>
JVB_ADVERTISE_IPS=<YOUR_VPS_PUBLIC_IP>
JVB_ENABLE_APIS=rest,colibri
JVB_STUN_SERVERS=turn.yourdomain.com:3478,stun.l.google.com:19302
TURN_HOST=turn.yourdomain.com
TURN_PORT=3478
TURNS_PORT=5349
TURN_TRANSPORT=udp,tcp
TURN_CREDENTIALS=<PASTE_GENERATED_TURN_SECRET>
```

Copy `infrastructure/jitsi/docker-compose.yml` to `/opt/voktalk-jitsi/voktalk-override.yml`, lock down `.env`, and launch:
```bash
sudo chmod 600 /opt/voktalk-jitsi/docker-jitsi-meet/.env
sudo docker compose \
  --env-file /opt/voktalk-jitsi/docker-jitsi-meet/.env \
  -f /opt/voktalk-jitsi/docker-jitsi-meet/docker-compose.yml \
  -f /opt/voktalk-jitsi/voktalk-override.yml \
  up -d
```

---

## 7. Verify Everything Is Live & Healthy

Run these checks on your Ubuntu server after waiting ~60 seconds for SSL generation:

```bash
# 1. All 5 containers must show "Up" (web, prosody, jicofo, jvb, coturn)
sudo docker ps --format "table {{.Names}}\t{{.Status}}\t{{.Ports}}"

# 2. Confirm JVB is listening on UDP 10000 and CoTURN on UDP 3478
sudo ss -ulnp | grep -E '10000|3478'

# 3. Verify HTTPS & Let's Encrypt certificate
curl -I https://meet.yourdomain.com

# 4. Check JVB / SSL / Prosody logs if anything looks stuck
sudo docker logs --tail 50 docker-jitsi-meet-web-1
sudo docker logs --tail 50 docker-jitsi-meet-prosody-1
sudo docker logs --tail 50 docker-jitsi-meet-jvb-1
sudo docker logs --tail 50 docker-jitsi-meet-coturn-1
```

### Confirm Auto-Restart After Reboot
All containers use `restart: unless-stopped` by default in `docker-jitsi-meet` and `voktalk-override.yml`. Verify Docker starts on boot:
```bash
sudo systemctl is-enabled docker
```

### Note on Super Admin Colibri Stats (Optional)
If you want live CPU, participant, and conference telemetry in the Voktalk Super Admin **Jitsi Monitor**, expose JVB's `/colibri/stats` endpoint **only behind nginx IP-allowlist or basic auth / private proxy** (do **not** leave JVB management endpoints openly accessible without restriction).

---

## 8. Troubleshooting Common Issues

| Problem | Cause & Fix |
|---|---|
| **HTTPS / SSL certificate fails** | Port `80/tcp` blocked in cloud firewall, DNS `A` record not propagated yet, or Cloudflare Orange Proxy enabled. Fix DNS/firewall and run `docker compose ... restart web`. |
| **Users join room but hear NO audio** | Port `10000/udp` or `3478/udp` blocked in cloud provider firewall, OR `DOCKER_HOST_ADDRESS` / `JVB_ADVERTISE_IPS` is wrong (must be your **public IPv4**, NOT `127.0.0.1` or `10.x.x.x`). |
| **Works on Wi-Fi, fails on Jio/Airtel 4G/5G** | CoTURN container isn't running or UDP `49152-65535` is closed. Check `docker ps` for `coturn` and open `49152:65535/udp`. |
| **"Invalid token / Not allowed to join"** | `JITSI_JWT_SECRET` or `JITSI_JWT_APP_ID` on Railway/token-service does not match `JWT_APP_SECRET` / `JWT_APP_ID` (`vdaa_talk`) in Jitsi `.env`. |
| **Docker Compose error: unknown flag** | Old `docker-compose` v1 installed. Use `docker compose` (space, v2 plugin) installed by `get.docker.com`. |
| **View generated secrets again later** | `sudo grep -E '^(PUBLIC_URL|JWT_APP_ID|JWT_APP_SECRET|TURN_HOST|TURN_CREDENTIALS)=' /opt/voktalk-jitsi/docker-jitsi-meet/.env` |

---

## 9. Checklist: Server Se Kya-Kya Lekar Aana Hai (What to Collect & Where It Goes)

Once the installer finishes, it prints **all 5 core values** at the bottom of your terminal.

### A. Non-Secret Details (Safe to Share With Me in Chat)
Send me these so I can wire your Android defaults / guide / Remote Config mapping:
1. **`JITSI_DOMAIN`** — e.g. `meet.yourdomain.com`
2. **`TURN_HOST`** — e.g. `turn.yourdomain.com`
3. **`VPS_PUBLIC_IP`** — e.g. `13.232.xxx.xxx`
4. **`JITSI_JWT_APP_ID`** — `vdaa_talk` (default from the script)
5. **Your Railway / Backend Token API URL** — e.g. `https://your-service.up.railway.app` (if already deployed; this serves `/api/jitsi-token` and `/api/turn-credentials`)
6. **`JITSI_COLIBRI_STATS_URL`** *(optional)* — only if you configured protected Colibri stats for Super Admin Jitsi Monitor

### B. Private Secrets (Put Directly Into Railway / Vercel — NEVER Commit to Git!)
Copy these directly from your Ubuntu server terminal (`/opt/voktalk-jitsi/docker-jitsi-meet/.env`) into your **Railway Service → Variables** (and **Vercel → Project Settings → Environment Variables** if Vercel runs your API handlers):
1. **`JITSI_JWT_SECRET`** — exact match of `JWT_APP_SECRET` on the Ubuntu server
2. **`TURN_CREDENTIALS`** — exact match of `TURN_CREDENTIALS` on the Ubuntu server

> **Security Tip:** Keep `JITSI_JWT_SECRET` and `TURN_CREDENTIALS` server-side only (in Railway/Vercel environment variables). The Android app **never** stores these secrets — it only fetches short-lived signed tokens from `/api/jitsi-token`.

### C. Exact Mapping Table (Where Every Value Goes)

| Variable / Key | Exact Value | Where to Put It |
|---|---|---|
| `JITSI_DOMAIN` | `meet.yourdomain.com` | Railway / Vercel Env Vars |
| `JITSI_JWT_APP_ID` | `vdaa_talk` | Railway / Vercel Env Vars |
| `JITSI_JWT_SECRET` | *(from server output)* | Railway / Vercel Env Vars *(Secret)* |
| `TURN_HOST` | `turn.yourdomain.com` | Railway / Vercel Env Vars |
| `TURN_PORT` | `3478` | Railway / Vercel Env Vars |
| `TURNS_PORT` | `5349` | Railway / Vercel Env Vars |
| `TURN_CREDENTIALS` | *(from server output)* | Railway / Vercel Env Vars *(Secret)* |
| `JITSI_COLIBRI_STATS_URL` | `https://meet.yourdomain.com/colibri/stats` *(optional, protected)* | Railway / Vercel Env Vars |
| `jitsi_server_url` | `https://meet.yourdomain.com` | **Firebase Console → Remote Config** |
| `jitsi_token_endpoint` | `https://<YOUR_BACKEND_DOMAIN>/api/jitsi-token` | **Firebase Console → Remote Config** |
| `is_self_hosted` | `true` | **Firebase Console → Remote Config** |

---

## 10. Useful Maintenance Commands

```bash
# View live container logs
sudo docker compose \
  --env-file /opt/voktalk-jitsi/docker-jitsi-meet/.env \
  -f /opt/voktalk-jitsi/docker-jitsi-meet/docker-compose.yml \
  -f /opt/voktalk-jitsi/voktalk-override.yml \
  logs -f --tail=100

# Restart Jitsi + CoTURN cleanly (e.g. after editing .env)
sudo docker compose \
  --env-file /opt/voktalk-jitsi/docker-jitsi-meet/.env \
  -f /opt/voktalk-jitsi/docker-jitsi-meet/docker-compose.yml \
  -f /opt/voktalk-jitsi/voktalk-override.yml \
  up -d --force-recreate

# Check disk & RAM usage
free -h && df -h
```
