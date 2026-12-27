# Voktalk — Oracle Cloud Free Tier (Always Free) Par Jitsi + CoTURN Self-Host Guide (No Domain First → Domain Later)

Is guide me step-by-step bataya gaya hai ki **Oracle Cloud Always Free** Ubuntu VM par **Voktalk ka apna self-hosted Jitsi Meet + CoTURN** bina domain ke abhi kaise live karein, aur **baad me jab aap domain khareed/connect karein** to sirf 2 minute me domain kaise switch karein.

> **Important Note (No Domain + Android App SSL):**
> - **Android `jitsi-meet-sdk` aur browsers ko trusted HTTPS SSL certificate chahiye** — pure IP (`https://140.x.x.x`) par Let's Encrypt SSL nahi milta (sirf self-signed cert banta hai, jise Android app reject kar deti hai).
> - **Best Zero-Cost Solution (Jab tak domain na ho):** Free **`sslip.io`** hostname use karo (jaise IP `140.238.12.34` ke liye **`140-238-12-34.sslip.io`**). Ye bina domain khareede aapke Oracle IP par point karta hai aur **real free Let's Encrypt HTTPS SSL** de deta hai — **Android app me turant kaam karega!**
> - Baad me jab apna domain connect karna ho, neeche **Step 9 (Connect Your Real Domain Later)** follow karo.

---

## ✅ Your Confirmed Oracle Config (READY TO CREATE!)

| Setting | Confirmed Value | Status |
|---|---|---|
| **Region / AD** | `ap-mumbai-1` (`AD 1`) | ✅ Best for India (Jio/Airtel) |
| **Image** | `Canonical Ubuntu 24.04 Minimal aarch64` | ✅ Arm64 compatible |
| **Shape** | `VM.Standard.A1.Flex` (`Always Free-eligible`) | ✅ ₹0 Forever |
| **Specs** | `1 OCPU`, `6 GB RAM`, `1 Gbps network` | ✅ Handles **50–100+ audio-only users** easily! |

> **Ab Aage Kya Karna Hai (Quick Roadmap):**
> 1. **Step 1:** Wizard complete karo (`Next → Security → Networking → Storage → Create`) aur **Public IPv4 + `.key` file** lo.
> 2. **Step 2:** Oracle Console **Security List** me 7 ports open karo (`80, 443, 10000/udp, 3478/udp+tcp, 5349/tcp, 49152-65535/udp`).
> 3. **Step 3:** PC terminal se VM me **SSH login** karo.
> 4. **Step 4:** Oracle Ubuntu ka built-in **`iptables` firewall** fix karo.
> 5. **Step 5:** **Docker** install karo.
> 6. **Step 6:** Free temporary HTTPS hostname **`sslip.io`** set karo *(bina domain ke real SSL!)*.
> 7. **Step 7:** **Jitsi + CoTURN** containers run karo.
> 8. **Step 8:** Live check + **values copy** karo (Railway/Vercel + Firebase Remote Config).
> 9. **Step 9:** Baad me apna domain connect karna ho to sirf **4 lines change** karo.

---

## Step 1: Wizard Finish Karein (`voktalk-jitsi`)

### Screen `1 — Basic information`
- **Name:** `voktalk-jitsi` ✅
- **Compartment:** `yksd0011 (root)` ✅
- **Availability domain:** `AD 1 (NJHK:AP-MUMBAI-1-AD-1)` ✅
- **Capacity type:** `On-demand capacity` ✅
- **Image:** `Canonical Ubuntu 24.04 Minimal aarch64` ✅
- **Shape:** `VM.Standard.A1.Flex` (`1 OCPU`, `6 GB RAM`, `1 Gbps`) ✅
- **Management / Tagging / Availability / Oracle Cloud Agent:** Sab **default** rehne dein ✅
- 👉 Click **`Next`**

### Screen `2 — Security`
- **`Shielded instance`, `Confidential computing`, etc.:** Sab **default** rehne dein ✅
- 👉 Click **`Next`**

### Screen `3 — Networking` (Required)
1. **Primary network → Virtual cloud network:** **`Select existing virtual cloud network`** → **`pathayam-vcn`** *(already sahi hai ✅)*
2. **Subnet:** **`Select existing subnet`** → **`public subnet-pathayam-vcn (regional)`** *(already sahi hai ✅)*
3. **Private IPv4 address:** **`Automatically assign private IPv4 address`** *(default `10.0.0.0/24` rehne dein ✅)*
4. **Public IPv4 address assignment:** **`Automatically assign public IPv4 address` = ON / CHECKED** ⚠️ *(bahut zaroori — iske bina internet se access nahi hoga!)*
5. **IPv6 address assignment:** **OFF / unchecked rehne dein** ✅ *(Warning ignore kar dein — IPv6 Jitsi ke liye zaroori nahi hai)*
6. **Add SSH keys:**
   - **`Generate a key pair for me`** select karein.
   - **`Download private key`** button par click karke `.key` file PC par safe save karein *(ye dobara download nahi hoti!)*.
   - Optional: **`Download public key`** bhi save kar sakte ho.
- 👉 Ab **`Next`** par click karein → **`4 Storage` (Required)**.

### Screen `4 — Storage` (Required) — *Kuch Change Nahi Karna Hai!*
1. **Specify a custom boot volume size and performance setting:** **Unchecked (default `46.6 GB`)** rehne dein ✅ *(Ubuntu + Docker + Jitsi + CoTURN sirf ~6–8 GB lete hain, aur `46.6 GB` Always Free `200 GB` limit ke andar bilkul safe hai)*
2. **Use in-transit encryption:** **Default** rehne dein ✅
3. **Encrypt this volume with a key that you manage:** **Unchecked (default Oracle-managed key)** rehne dein ✅
4. **Block volumes:** **Empty** rehne dein *(koi extra block volume add nahi karna hai)* ✅
- 👉 Seedha **`Next`** par click karein → **`Review`**.

### Screen `Review` — ✅ Verified 100% Sahi Hai!
- **Name / Compartment / AD:** `voktalk-jitsi` / `yksd0011 (root)` / `AD-1` (`on-demand`) ✅
- **Image:** `Canonical Ubuntu 24.04 Minimal aarch64` (`2026.11.05-0`) ✅
- **Shape:** `VM.Standard.A1.Flex` (`1 OCPU`, `6 GB memory`, `1 Gbps`) ✅
- **Management:** `Authorization header: Enabled` (IMDSv2 — Ubuntu 24.04 me supported hai ✅) & `Restart after maintenance: Enabled` ✅
- **Security:** All disabled (default) ✅
- **Networking:** `pathayam-vcn` / `public subnet-pathayam-vcn` / **Public IPv4 address: `Yes`** / **SSH key attached** (`ssh-key-2026-12-27`) ✅
- **Storage:** Default `46.6 GB` / `Use in-transit encryption: Enabled` / Block volumes empty ✅

⚠️ **Final 1-second check:** Confirm karein ki `3 Networking` se **`ssh-key-2026-12-27.key` (private key)** aapke PC par saved hai.
- 👉 Ab seedha **`Create`** par click kar dein!

> **⚠️ Agar `"Out of capacity for shape VM.Standard.A1.Flex in availability domain AD-1"` error aaye (Mumbai `ap-mumbai-1` me sirf 1 AD hai, isliye Free Tier par bahut common hai!):**
> 1. **BEST & 100% Working Fix (₹0 inside Always Free):** Menu (`☰`) → **`Billing & Cost Management` → `Upgrade and Manage Payment`** → **`Pay As You Go (PAYG)`** upgrade karein *(card verify hota hai; **4 OCPU / 24 GB RAM / 200 GB** Always Free limit ke andar bill **₹0** hi rehta hai — safety ke liye **`Budgets`** me **`$1`** alert laga dein)*. PAYG approve hote hi Mumbai `AD-1` me `VM.Standard.A1.Flex` turant ban jata hai!
> 2. **Aaj Hi Bina Card Upgrade Start Karna Hai (`VM.Standard.E2.1.Micro` fallback):** `Basic information → Edit` → Image ko x86 **`Canonical Ubuntu 24.04`** *(NOT `aarch64`!)* karein → Shape ko **`Specialty and previous generation → VM.Standard.E2.1.Micro`** (`1 OCPU, 1 GB RAM`, Always Free) select karke **`Create`** karein. SSH login ke baad Step 4 se pehle **4 GB swap** zaroor banayein *(warna 1 GB RAM me Docker/Jitsi crash hoga)*:
>    ```bash
>    fallocate -l 4G /swapfile && chmod 600 /swapfile && mkswap /swapfile && swapon /swapfile
>    echo '/swapfile none swap sw 0 0' >> /etc/fstab && free -h
>    ```
> 3. **Retry Later (Bina PAYG, `A1.Flex` ke liye):** Early morning / late night IST (`2 AM – 7 AM`) me dubara `Create` try karein — jab purane free VMs release hote hain tab `1 OCPU / 6 GB` slot mil jata hai.

**1–2 minute wait karein** jab tak instance **`Running` (green)** ho jaye, phir screen par dikh raha **Public IPv4 address** copy kar lein (example: `140.238.12.34`), aur neeche **Step 2 (Security List ports)** follow karein.

### Optional (Recommended): Public IP Ko Permanent (Reserved) Banayein
Instance page → **`Resources → Attached VNICs`** → VNIC name click → **`IPv4 Addresses`** → `...` → **`Edit`** → **`Reserved public IP`** select karein (reboot par IP kabhi change nahi hoga).

*(Future scale tip: Baad me users 100+ ho jayein to isi VM ko Stop → Edit Shape → `2–4 OCPU / 12–24 GB RAM` kar sakte hain — Always Free ke andar hi rahega!)*

---

## Step 2: Oracle Cloud VCN Firewall (Security List) Me Ports Open Karein

1. Instance (`voktalk-jitsi`) page → **Subnet** par click karein: **`public subnet-pathayam-vcn (regional)`**.
2. **`Default Security List for pathayam-vcn`** par click karein → **`Add Ingress Rules`** → ye **7 rules** ek-ek karke add karein (Source CIDR: **`0.0.0.0/0`** sabke liye):

| IP Protocol | Source Port | Destination Port Range | Purpose |
|---|---|---|---|
| **TCP** | All | `80` | Let's Encrypt HTTPS SSL verification |
| **TCP** | All | `443` | Jitsi HTTPS / XMPP WebSocket (`wss://`) |
| **UDP** | All | `10000` | **Jitsi Videobridge (JVB) live voice media** |
| **UDP** | All | `3478` | **CoTURN STUN/TURN (Jio/Airtel CGNAT fix)** |
| **TCP** | All | `3478` | CoTURN TCP fallback |
| **TCP** | All | `5349` | CoTURN TURNS (TLS fallback) |
| **UDP** | All | `49152-65535` | CoTURN relay ports (symmetric NAT) |

*(Port `22/TCP` SSH ke liye pehle se open rehta hai.)*

---

## Step 3: SSH Se Ubuntu VM Me Login Karein

Apne PC terminal (PowerShell / Git Bash / Terminal) se login karein:

```bash
chmod 400 ~/Downloads/ssh-key-*.key
ssh -i ~/Downloads/ssh-key-*.key ubuntu@<ORACLE_PUBLIC_IP>
```
*(Ubuntu image me default username `ubuntu` hota hai.)*

Login hone ke baad root access le lein (commands easy ho jayenge):
```bash
sudo -i
```

---

## Step 4: Oracle Ubuntu Ke Built-In `iptables` Firewall Ko Fix Karein (Bahut Zaroori!)

> **Oracle Cloud ka #1 Hidden Trap:** Cloud Console me port open karne ke baad bhi Oracle ki default Ubuntu image ke andar `iptables` rule `REJECT all with icmp-host-prohibited` saare ports (`80`, `443`, `10000`, `3478`) **block** kar deta hai!

Ye exact commands run karein:

```bash
# Pehle required packages install karein
apt update && apt install -y ca-certificates curl git openssl netfilter-persistent iptables-persistent

# Current INPUT rules line numbers dekh lein
iptables -L INPUT --line-numbers -n

# Oracle ke default REJECT line se PEHLE ports ALLOW karein (index 1..6 par insert)
iptables -I INPUT 1 -p tcp --dport 80 -j ACCEPT
iptables -I INPUT 2 -p tcp --dport 443 -j ACCEPT
iptables -I INPUT 3 -p udp --dport 10000 -j ACCEPT
iptables -I INPUT 4 -p udp --dport 3478 -j ACCEPT
iptables -I INPUT 5 -p tcp --dport 3478 -j ACCEPT
iptables -I INPUT 6 -p tcp --dport 5349 -j ACCEPT
iptables -I INPUT 7 -p udp --dport 49152:65535 -j ACCEPT

# Rules ko reboot ke liye permanently save karein
netfilter-persistent save

# Optional: Check rules saved
iptables -L INPUT --line-numbers -n | head -n 15
```

*(Note: Oracle par `ufw` enable karne ke bajaye upar `iptables` + `netfilter-persistent` hi clean & conflict-free rehta hai — ya agar `install-jitsi-vps.sh` chala rahe ho to neeche diya gaya manual method ARM64 + iptables ke saath best hai.)*

---

## Step 5: Docker Engine & Compose v2 Install Karein

```bash
curl -fsSL https://get.docker.com | sh
systemctl enable --now docker
docker --version
docker compose version
```
Both commands valid versions print karne chahiye (`Docker Compose version v2...`).

---

## Step 6: Apna Temporary Free HTTPS Hostname Set Karein (No Domain Required!)

Maan lo aapka Oracle Public IP hai **`140.238.12.34`**.  
Dots (`.`) ko dashes (`-`) se replace karke **`sslip.io`** hostname banao:

```bash
export VPS_PUBLIC_IP="<APNA_ORACLE_PUBLIC_IP>"
# Example: agar IP 140.238.12.34 hai to DASH_IP = 140-238-12-34
export DASH_IP="${VPS_PUBLIC_IP//./-}"

export JITSI_DOMAIN="meet.${DASH_IP}.sslip.io"
export TURN_DOMAIN="turn.${DASH_IP}.sslip.io"
export LETSENCRYPT_EMAIL="smuserd3@gmail.com"

echo "JITSI_DOMAIN = ${JITSI_DOMAIN}"
echo "TURN_DOMAIN  = ${TURN_DOMAIN}"

# Verify DNS automatically resolves to your Oracle IP:
getent ahosts "${JITSI_DOMAIN}" | head -n 2
getent ahosts "${TURN_DOMAIN}" | head -n 2
```
Dono lines me aapka exact Oracle Public IP dikhna chahiye!

*(Agar aapko `sslip.io` bilkul use nahi karna aur sirf raw IP testing karni hai, to Step 7 ke `.env` me `ENABLE_LETSENCRYPT=0` aur `PUBLIC_URL=https://${VPS_PUBLIC_IP}` set karein — lekin yaad rakhein self-signed cert Android app par kaam nahi karega, browser test only!)*

---

## Step 7: Jitsi Meet + CoTURN Deploy Karein (Voktalk Config Ke Saath)

```bash
# 1. Folders aur official docker-jitsi-meet clone
mkdir -p /opt/voktalk-jitsi/cfg/{web,web/crontabs,transcripts,prosody/config,prosody/prosody-plugins-custom,jicofo,jvb,jigasi,jibri}
git clone --depth 1 https://github.com/jitsi/docker-jitsi-meet.git /opt/voktalk-jitsi/docker-jitsi-meet
cd /opt/voktalk-jitsi/docker-jitsi-meet

# 2. Internal XMPP passwords generate karein
cp env.example .env
./gen-passwords.sh

# 3. Voktalk JWT & CoTURN secrets generate karein
JWT_APP_ID="vdaa_talk"
JWT_APP_SECRET="$(openssl rand -hex 32)"
TURN_CREDENTIALS="$(openssl rand -hex 32)"

# 4. Helper function to update .env cleanly
set_env() {
  local key="$1" val="$2"
  if grep -qE "^#?${key}=" .env; then
    sed -i "s|^#\?${key}=.*|${key}=${val}|g" .env
  else
    printf '%s=%s\n' "${key}" "${val}" >> .env
  fi
}

# 5. Core + HTTPS SSL (free Let's Encrypt via sslip.io!)
set_env CONFIG "/opt/voktalk-jitsi/cfg"
set_env TZ "Asia/Kolkata"
set_env HTTP_PORT "80"
set_env HTTPS_PORT "443"
set_env PUBLIC_URL "https://${JITSI_DOMAIN}"

set_env ENABLE_LETSENCRYPT "1"
set_env LETSENCRYPT_DOMAIN "${JITSI_DOMAIN}"
set_env LETSENCRYPT_EMAIL "${LETSENCRYPT_EMAIL}"

# 6. Strict Voktalk JWT Authentication (matches token-service!)
set_env ENABLE_AUTH "1"
set_env AUTH_TYPE "jwt"
set_env ENABLE_GUESTS "0"
set_env JWT_ALLOW_EMPTY "0"
set_env JWT_APP_ID "${JWT_APP_ID}"
set_env JWT_APP_SECRET "${JWT_APP_SECRET}"
set_env JWT_ACCEPTED_ISSUERS "${JWT_APP_ID}"
set_env JWT_ACCEPTED_AUDIENCES "${JWT_APP_ID}"

# 7. Instant-Connect Low-Latency Audio-First Tuning
set_env ENABLE_XMPP_WEBSOCKET "1"
set_env ENABLE_COLIBRI_WEBSOCKET "1"
set_env ENABLE_PREJOIN_PAGE "0"
set_env ENABLE_WELCOME_PAGE "0"
set_env ENABLE_LOBBY "0"
set_env ENABLE_P2P "0"
set_env DISABLE_DEEP_LINKING "1"
set_env ENABLE_OPUS_RED "1"
set_env OPUS_MAX_AVERAGE_BITRATE "32000"
set_env START_WITH_VIDEO_MUTED "1"
set_env ENABLE_RECORDING "0"
set_env ENABLE_TRANSCRIPTIONS "0"

# 8. JVB + CoTURN Relay (Critical for Jio/Airtel 4G/5G)
set_env JVB_PORT "10000"
set_env DOCKER_HOST_ADDRESS "${VPS_PUBLIC_IP}"
set_env JVB_ADVERTISE_IPS "${VPS_PUBLIC_IP}"
set_env JVB_ENABLE_APIS "rest,colibri"
set_env JVB_STUN_SERVERS "${TURN_DOMAIN}:3478,stun.l.google.com:19302"
set_env TURN_HOST "${TURN_DOMAIN}"
set_env TURN_PORT "3478"
set_env TURNS_PORT "5349"
set_env TURN_TRANSPORT "udp,tcp"
set_env TURN_CREDENTIALS "${TURN_CREDENTIALS}"

chmod 600 .env
```

Ab Voktalk override file (`/opt/voktalk-jitsi/voktalk-override.yml`) banayein (exact match of repo's `infrastructure/jitsi/docker-compose.yml`):

```bash
cat <<'EOF' > /opt/voktalk-jitsi/voktalk-override.yml
services:
  web:
    environment:
      - PUBLIC_URL=${PUBLIC_URL}
      - ENABLE_XMPP_WEBSOCKET=${ENABLE_XMPP_WEBSOCKET:-1}
      - ENABLE_COLIBRI_WEBSOCKET=${ENABLE_COLIBRI_WEBSOCKET:-1}
      - ENABLE_PREJOIN_PAGE=0
      - ENABLE_WELCOME_PAGE=0
      - ENABLE_LOBBY=0
      - ENABLE_P2P=0
      - DISABLE_DEEP_LINKING=1
      - ENABLE_OPUS_RED=${ENABLE_OPUS_RED:-1}
      - OPUS_MAX_AVERAGE_BITRATE=${OPUS_MAX_AVERAGE_BITRATE:-32000}
      - START_WITH_VIDEO_MUTED=1

  prosody:
    environment:
      - ENABLE_XMPP_WEBSOCKET=${ENABLE_XMPP_WEBSOCKET:-1}
      - ENABLE_AUTH=${ENABLE_AUTH:-1}
      - AUTH_TYPE=${AUTH_TYPE:-jwt}
      - ENABLE_GUESTS=${ENABLE_GUESTS:-0}
      - ENABLE_LOBBY=0
      - JWT_ALLOW_EMPTY=${JWT_ALLOW_EMPTY:-0}
      - JWT_APP_ID=${JWT_APP_ID:-vdaa_talk}
      - JWT_APP_SECRET=${JWT_APP_SECRET}
      - JWT_ACCEPTED_ISSUERS=${JWT_ACCEPTED_ISSUERS:-vdaa_talk}
      - JWT_ACCEPTED_AUDIENCES=${JWT_ACCEPTED_AUDIENCES:-vdaa_talk}
      - TURN_HOST=${TURN_HOST}
      - TURN_PORT=${TURN_PORT:-3478}
      - TURNS_PORT=${TURNS_PORT:-5349}
      - TURN_TRANSPORT=${TURN_TRANSPORT:-udp,tcp}
      - TURN_CREDENTIALS=${TURN_CREDENTIALS}

  jicofo:
    environment:
      - ENABLE_AUTH=${ENABLE_AUTH:-1}
      - AUTH_TYPE=${AUTH_TYPE:-jwt}
      - ENABLE_LOBBY=0

  jvb:
    ports:
      - "${JVB_PORT:-10000}:10000/udp"
    environment:
      - DOCKER_HOST_ADDRESS=${DOCKER_HOST_ADDRESS}
      - JVB_ADVERTISE_IPS=${JVB_ADVERTISE_IPS:-${DOCKER_HOST_ADDRESS}}
      - JVB_PORT=${JVB_PORT:-10000}
      - ENABLE_COLIBRI_WEBSOCKET=${ENABLE_COLIBRI_WEBSOCKET:-1}
      - JVB_ENABLE_APIS=${JVB_ENABLE_APIS:-rest,colibri}
      - JVB_STUN_SERVERS=${JVB_STUN_SERVERS}

  coturn:
    image: coturn/coturn:4.6.2
    restart: unless-stopped
    network_mode: host
    command:
      - "-n"
      - "--log-file=stdout"
      - "--listening-port=${TURN_PORT:-3478}"
      - "--tls-listening-port=${TURNS_PORT:-5349}"
      - "--use-auth-secret"
      - "--static-auth-secret=${TURN_CREDENTIALS}"
      - "--realm=${TURN_HOST}"
      - "--min-port=49152"
      - "--max-port=65535"
      - "--no-cli"
EOF
```

Ab saare containers launch karein:

```bash
docker compose \
  --env-file /opt/voktalk-jitsi/docker-jitsi-meet/.env \
  -f /opt/voktalk-jitsi/docker-jitsi-meet/docker-compose.yml \
  -f /opt/voktalk-jitsi/voktalk-override.yml \
  up -d
```

> **Wait ~60–90 seconds** for Let's Encrypt certificate issue hone aur containers ready hone ke liye!

---

## Step 8: Live Status Verify Karein + Required Values Copy Karein

```bash
# 1. Saare 5 containers "Up" dikhne chahiye (web, prosody, jicofo, jvb, coturn)
docker ps --format "table {{.Names}}\t{{.Status}}\t{{.Ports}}"

# 2. Check UDP 10000 (JVB) & UDP 3478 (CoTURN) listening
ss -ulnp | grep -E '10000|3478'

# 3. Check real HTTPS SSL working (no certificate error!)
curl -I "https://${JITSI_DOMAIN}"

# 4. Print values to copy for Railway / Vercel / Firebase Remote Config
grep -E '^(PUBLIC_URL|JWT_APP_ID|JWT_APP_SECRET|TURN_HOST|TURN_CREDENTIALS)=' /opt/voktalk-jitsi/docker-jitsi-meet/.env
```

### App Se Connect Karne Ke Liye Values Kahan Daalni Hain

**A) Non-Secret Values (Mujhe chat me bhej sakte ho):**
- `JITSI_DOMAIN` → `meet.<DASH-IP>.sslip.io` *(baad me `meet.yourdomain.com`)*
- `TURN_HOST` → `turn.<DASH-IP>.sslip.io` *(baad me `turn.yourdomain.com`)*
- `VPS_PUBLIC_IP` → `<ORACLE_PUBLIC_IP>`
- `JITSI_JWT_APP_ID` → `vdaa_talk`

**B) Private Secrets (Sirf Railway / Vercel Env Vars me daalein — chat ya Git me NAHI!):**
- `JITSI_JWT_SECRET` → exact value of `JWT_APP_SECRET`
- `TURN_CREDENTIALS` → exact value of `TURN_CREDENTIALS`

**C) Firebase Console → Remote Config (Live switch without app update!):**
| Key | Value |
|---|---|
| `jitsi_server_url` | `https://meet.<DASH-IP>.sslip.io` *(baad me `https://meet.yourdomain.com`)* |
| `jitsi_token_endpoint` | `https://<YOUR_RAILWAY_OR_VERCEL_BACKEND>/api/jitsi-token` |
| `is_self_hosted` | `true` |

---

## Step 9: Baad Me Apna Real Domain Connect Kaise Karein (2-Minute Migration)

Jab aap apna domain (e.g., `voktalk.com`) khareed lein:

1. **DNS me 2 `A` records banayein** (Cloudflare use karo to **Grey Cloud / DNS Only** rakhna — Orange Proxy band!):
   - `meet` → `<ORACLE_PUBLIC_IP>`
   - `turn` → `<ORACLE_PUBLIC_IP>`
2. Check propagation:
   ```bash
   dig +short meet.voktalk.com
   dig +short turn.voktalk.com
   ```
3. Oracle VM par `.env` me sirf **4 lines update** karein (secrets same rehne dein!):
   ```bash
   sudo -i
   cd /opt/voktalk-jitsi/docker-jitsi-meet
   NEW_MEET="meet.voktalk.com"
   NEW_TURN="turn.voktalk.com"

   sed -i "s|^PUBLIC_URL=.*|PUBLIC_URL=https://${NEW_MEET}|g" .env
   sed -i "s|^LETSENCRYPT_DOMAIN=.*|LETSENCRYPT_DOMAIN=${NEW_MEET}|g" .env
   sed -i "s|^TURN_HOST=.*|TURN_HOST=${NEW_TURN}|g" .env
   sed -i "s|^JVB_STUN_SERVERS=.*|JVB_STUN_SERVERS=${NEW_TURN}:3478,stun.l.google.com:19302|g" .env

   # Naya Let's Encrypt cert & config recreate karein
   docker compose \
     --env-file .env \
     -f docker-compose.yml \
     -f /opt/voktalk-jitsi/voktalk-override.yml \
     up -d --force-recreate
   ```
4. **Railway / Vercel Env Vars** me update karein:
   - `JITSI_DOMAIN=meet.voktalk.com`
   - `TURN_HOST=turn.voktalk.com`
5. **Firebase Remote Config** me update karein:
   - `jitsi_server_url=https://meet.voktalk.com`

---

## Quick Troubleshooting (Oracle Cloud Specific)

| Issue | Fix |
|---|---|
| **`curl https://...` timeout / SSL fail** | Oracle VCN Ingress Rule **AND** VM `iptables` dono check karein (`sudo iptables -L INPUT -n --line-numbers`). Port `80` & `443` `REJECT` rule ke **upar** hone chahiye. |
| **Room join ho raha hai but NO AUDIO** | Oracle VCN me `10000/UDP` & `3478/UDP` aur `49152-65535/UDP` open karein + `DOCKER_HOST_ADDRESS` check karein (public IP hona chahiye, `10.0.0.x` internal IP nahi!). |
| **Jitsi web log me Let's Encrypt rate limit error** | `docker logs --tail 50 docker-jitsi-meet-web-1` check karein. `sslip.io` par rarely rate limit aata hai; agar aaye to `nip.io` try karein (`meet.<DASH-IP>.nip.io`). |
| **Ampere ARM64 container crash / exec format error** | `docker logs <container>` check karein. Official `jitsi/*:stable` aur `coturn/coturn:4.6.2` multi-arch ARM64 support karte hain; agar purana image ho to `docker compose pull` run karein. |
| **Oracle Free VM Idle Reclamation se bachein** | Oracle Always Free A1 instances par extreme idle hone par notification aa sakta hai; live Voktalk traffic chalne par safe rehta hai (aur optional PAYG upgrade se reclamation band ho jaata hai, bill ₹0 inside free tier). |
