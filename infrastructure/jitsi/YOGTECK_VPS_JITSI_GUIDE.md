# Voktalk — Live VPS (`root@yogteck:/var/www/Voktalk#`) Par Self-Hosted Jitsi + CoTURN Setup Guide

Aapka VPS already PowerShell me connected hai (`root@yogteck:/var/www/Voktalk#`). Saari commands seedha isi terminal me **copy-paste** karke run karni hain.

> **Smart Architecture Note:**
> - Jitsi & CoTURN ko `/opt/voktalk-jitsi` me rakhenge taaki `/var/www/Voktalk` clean & safe rahe.
> - **Domain abhi nahi hai?** Free **`sslip.io`** hostname use karenge (real trusted **Let's Encrypt HTTPS SSL** milta hai, jo **Android `jitsi-meet-sdk` me turant kaam karega!**). Baad me domain lene par sirf 4 lines change karni hain (**Step 7**).

---

## Step 1: Quick Pre-Check (Existing Ports, RAM, Disk & Public IP)

**PowerShell (`root@yogteck:/var/www/Voktalk#`) me ye paste karein:**

```bash
echo "=== PUBLIC IP ==="
curl -4 -s https://api.ipify.org; echo ""
echo "=== OS & ARCH ==="
uname -m && cat /etc/os-release | grep -E 'PRETTY_NAME|VERSION_ID'
echo "=== RAM & DISK ==="
free -h && df -h /
echo "=== PORTS 80 / 443 / 10000 / 3478 IN USE? ==="
ss -tulpn | grep -E ':(80|443|10000|3478)\b' || echo "All 4 ports are FREE!"
```

### Output Dekh Kar Decide Karein:
- Agar **`All 4 ports are FREE!`** dikhe → **Step 2 → Step 3 → Step 4 (Scenario A)** follow karein (Direct HTTPS!).
- Agar port **`80` ya `443` already `nginx` / `apache2`** use kar raha hai → **Step 2 → Step 3 → Step 4 (Scenario B)** follow karein (existing website 100% safe rahegi!).

*(Note: Agar RAM **2 GB ya usse kam** hai, to pehle ye 2 lines run karke 4 GB swap bana lein:)*
```bash
fallocate -l 4G /swapfile && chmod 600 /swapfile && mkswap /swapfile && swapon /swapfile
echo '/swapfile none swap sw 0 0' >> /etc/fstab
```

---

## Step 2: Prerequisites, Docker Engine & Firewall Ports

```bash
apt update && apt install -y ca-certificates curl git openssl ufw

# Docker + Compose v2 install (agar pehle se installed hai to skip ho jayega)
if ! command -v docker >/dev/null 2>&1; then
  curl -fsSL https://get.docker.com | sh
  systemctl enable --now docker
fi
docker --version && docker compose version

# Required firewall ports open karein
ufw allow 22/tcp
ufw allow 80/tcp
ufw allow 443/tcp
ufw allow 3478/udp
ufw allow 3478/tcp
ufw allow 5349/tcp
ufw allow 10000/udp
ufw allow 49152:65535/udp
ufw --force enable
ufw status numbered
```

*(⚠️ Agar aapka VPS provider (Hostinger / Contabo / DigitalOcean / AWS / Oracle) alag se Cloud Panel Firewall deta hai, to wahan bhi **`80/tcp`, `443/tcp`, `3478/udp+tcp`, `5349/tcp`, `10000/udp`, `49152-65535/udp`** allow kar dein!)*

---

## Step 3: Domain / Free `sslip.io` Hostname & Jitsi Base Files Setup

```bash
export VPS_PUBLIC_IP="$(curl -4 -s https://api.ipify.org)"
export DASH_IP="${VPS_PUBLIC_IP//./-}"

# Agar apna domain ALREADY ready hai (DNS A records pointing to VPS_PUBLIC_IP):
#   export JITSI_DOMAIN="meet.yourdomain.com"
#   export TURN_DOMAIN="turn.yourdomain.com"
#
# Abhi domain nahi hai to ye free sslip.io defaults rehne dein (real Let's Encrypt SSL milega!):
export JITSI_DOMAIN="meet.${DASH_IP}.sslip.io"
export TURN_DOMAIN="turn.${DASH_IP}.sslip.io"
export LETSENCRYPT_EMAIL="smuserd3@gmail.com"

echo "VPS_PUBLIC_IP = ${VPS_PUBLIC_IP}"
echo "JITSI_DOMAIN  = ${JITSI_DOMAIN}"
echo "TURN_DOMAIN   = ${TURN_DOMAIN}"

# Verify hostname resolves to your VPS IP
getent ahosts "${JITSI_DOMAIN}" | head -n 2

# Clone official docker-jitsi-meet cleanly into /opt/voktalk-jitsi
mkdir -p /opt/voktalk-jitsi/cfg/{web,web/crontabs,transcripts,prosody/config,prosody/prosody-plugins-custom,jicofo,jvb,jigasi,jibri}
if [[ ! -d /opt/voktalk-jitsi/docker-jitsi-meet/.git ]]; then
  git clone --depth 1 https://github.com/jitsi/docker-jitsi-meet.git /opt/voktalk-jitsi/docker-jitsi-meet
fi
cd /opt/voktalk-jitsi/docker-jitsi-meet
cp env.example .env
./gen-passwords.sh

# Voktalk JWT + CoTURN secrets generate karein
JWT_APP_ID="vdaa_talk"
JWT_APP_SECRET="$(openssl rand -hex 32)"
TURN_CREDENTIALS="$(openssl rand -hex 32)"

set_env() {
  local key="$1" val="$2"
  if grep -qE "^#?${key}=" .env; then
    sed -i "s|^#\?${key}=.*|${key}=${val}|g" .env
  else
    printf '%s=%s\n' "${key}" "${val}" >> .env
  fi
}

# Core Voktalk settings (dono Scenarios ke liye common)
set_env CONFIG "/opt/voktalk-jitsi/cfg"
set_env TZ "Asia/Kolkata"
set_env PUBLIC_URL "https://${JITSI_DOMAIN}"

# Strict JWT Authentication (matches Railway/Vercel token service)
set_env ENABLE_AUTH "1"
set_env AUTH_TYPE "jwt"
set_env ENABLE_GUESTS "0"
set_env JWT_ALLOW_EMPTY "0"
set_env JWT_APP_ID "${JWT_APP_ID}"
set_env JWT_APP_SECRET "${JWT_APP_SECRET}"
set_env JWT_ACCEPTED_ISSUERS "${JWT_APP_ID}"
set_env JWT_ACCEPTED_AUDIENCES "${JWT_APP_ID}"

# Instant-Connect Low-Latency Audio-First Tuning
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

# JVB + CoTURN Relay (Jio/Airtel 4G/5G CGNAT fix)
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
```

Ab Voktalk override file (`/opt/voktalk-jitsi/voktalk-override.yml`) banayein:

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

---

## Step 4: SSL Mode Choose Karein & Containers Start Karein

### Scenario A — Agar Step 1 Me Ports `80` & `443` **FREE** The:
```bash
cd /opt/voktalk-jitsi/docker-jitsi-meet
set_env HTTP_PORT "80"
set_env HTTPS_PORT "443"
set_env ENABLE_LETSENCRYPT "1"
set_env LETSENCRYPT_DOMAIN "${JITSI_DOMAIN}"
set_env LETSENCRYPT_EMAIL "${LETSENCRYPT_EMAIL}"
chmod 600 .env

docker compose \
  --env-file .env \
  -f docker-compose.yml \
  -f /opt/voktalk-jitsi/voktalk-override.yml \
  up -d
```

### Scenario B — Agar Ports `80` & `443` Par Already **Nginx** Chal Raha Hai:
```bash
cd /opt/voktalk-jitsi/docker-jitsi-meet
set_env HTTP_PORT "8080"
set_env HTTPS_PORT "8443"
set_env ENABLE_LETSENCRYPT "0"
chmod 600 .env

docker compose \
  --env-file .env \
  -f docker-compose.yml \
  -f /opt/voktalk-jitsi/voktalk-override.yml \
  up -d

# Nginx Reverse Proxy config banayein (existing sites untouched!)
cat <<EOF > /etc/nginx/sites-available/voktalk-jitsi
server {
    listen 80;
    server_name ${JITSI_DOMAIN};

    location / {
        proxy_pass http://127.0.0.1:8080;
        proxy_http_version 1.1;
        proxy_set_header Upgrade \$http_upgrade;
        proxy_set_header Connection "upgrade";
        proxy_set_header Host \$host;
        proxy_set_header X-Real-IP \$remote_addr;
        proxy_set_header X-Forwarded-For \$proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto \$scheme;
        proxy_read_timeout 900s;
    }
}
EOF

ln -sf /etc/nginx/sites-available/voktalk-jitsi /etc/nginx/sites-enabled/voktalk-jitsi
nginx -t && systemctl reload nginx

# Free Let's Encrypt HTTPS SSL lagayein
apt install -y certbot python3-certbot-nginx
certbot --nginx -d "${JITSI_DOMAIN}" --non-interactive --agree-tos -m "${LETSENCRYPT_EMAIL}" --redirect
```

> **Wait ~60 seconds** for SSL aur saare containers ready hone ke liye!

---

## Step 5: Verify Live Status (Must Pass All 3!)

```bash
# 1. Saare 5 containers "Up" dikhne chahiye (web, prosody, jicofo, jvb, coturn)
docker ps --format "table {{.Names}}\t{{.Status}}\t{{.Ports}}"

# 2. Check JVB UDP 10000 & CoTURN UDP 3478 listening
ss -ulnp | grep -E '10000|3478'

# 3. Check real trusted HTTPS (HTTP/2 200 or 302, NO SSL error!)
curl -I "https://${JITSI_DOMAIN}"
```

Agar koi container restart/fail ho to logs dekhein:
```bash
docker logs --tail 60 docker-jitsi-meet-web-1
docker logs --tail 60 docker-jitsi-meet-prosody-1
docker logs --tail 60 docker-jitsi-meet-jvb-1
docker logs --tail 60 docker-jitsi-meet-coturn-1
```

---

## Step 6: Values Copy Karein (App Connect Karne Ke Liye)

Run:
```bash
grep -E '^(PUBLIC_URL|JWT_APP_ID|JWT_APP_SECRET|TURN_HOST|TURN_CREDENTIALS)=' /opt/voktalk-jitsi/docker-jitsi-meet/.env
```

### A) Mujhe Chat Me Sirf Ye **Non-Secret** Details Bhejein:
- `JITSI_DOMAIN` (e.g., `meet.xxx-xxx-xxx-xxx.sslip.io`)
- `TURN_HOST` (e.g., `turn.xxx-xxx-xxx-xxx.sslip.io`)
- `VPS_PUBLIC_IP`
- `JITSI_JWT_APP_ID` (`vdaa_talk`)

### B) **Private Secrets** Seedha Railway / Vercel Env Vars Me Daalein *(Chat ya Git me NAHI!)*:
- `JITSI_JWT_SECRET` = exact value of `JWT_APP_SECRET`
- `TURN_CREDENTIALS` = exact value of `TURN_CREDENTIALS`
- Also set: `JITSI_DOMAIN`, `JITSI_JWT_APP_ID=vdaa_talk`, `TURN_HOST`, `TURN_PORT=3478`, `TURNS_PORT=5349`

### C) **Firebase Console → Remote Config** (Instant Live Switch, No App Update!):
| Key | Value |
|---|---|
| `jitsi_server_url` | `https://<YOUR_JITSI_DOMAIN>` |
| `jitsi_token_endpoint` | `https://<YOUR_RAILWAY_OR_VERCEL_BACKEND>/api/jitsi-token` |
| `is_self_hosted` | `true` |

---

## Step 7: Baad Me Real Domain Connect Karna Ho To (2 Minutes)

1. Domain DNS me 2 **`A` records** banayein *(Cloudflare use karo to **Grey Cloud / DNS Only** rakhna!)*:
   - `meet` → `<VPS_PUBLIC_IP>`
   - `turn` → `<VPS_PUBLIC_IP>`
2. VPS par run karein:
```bash
cd /opt/voktalk-jitsi/docker-jitsi-meet
NEW_MEET="meet.yourdomain.com"
NEW_TURN="turn.yourdomain.com"
sed -i "s|^PUBLIC_URL=.*|PUBLIC_URL=https://${NEW_MEET}|g" .env
sed -i "s|^LETSENCRYPT_DOMAIN=.*|LETSENCRYPT_DOMAIN=${NEW_MEET}|g" .env
sed -i "s|^TURN_HOST=.*|TURN_HOST=${NEW_TURN}|g" .env
sed -i "s|^JVB_STUN_SERVERS=.*|JVB_STUN_SERVERS=${NEW_TURN}:3478,stun.l.google.com:19302|g" .env
docker compose --env-file .env -f docker-compose.yml -f /opt/voktalk-jitsi/voktalk-override.yml up -d --force-recreate
```
*(Scenario B me `/etc/nginx/sites-available/voktalk-jitsi` me `server_name` update karke `certbot --nginx -d meet.yourdomain.com` run kar dein.)*
3. Railway/Vercel & Firebase Remote Config me `JITSI_DOMAIN`, `TURN_HOST`, `jitsi_server_url` update kar dein.
