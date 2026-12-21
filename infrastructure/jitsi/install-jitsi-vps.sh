#!/usr/bin/env bash
# ==============================================================================
# Voktalk — 1-Command Automated Self-Hosted Jitsi + CoTURN VPS Installer
# Target OS: Ubuntu 22.04 / 24.04 LTS (Mumbai / Bengaluru / Singapore VPS)
#
# NOTE: Self-hosted Jitsi requires public UDP ports (10000/udp for JVB media &
# 3478/udp for CoTURN) so it MUST run on a Linux VPS, NOT on Railway (HTTP/TCP only).
# Your Railway service talks to this VPS automatically via shared JWT_APP_SECRET.
#
# Usage:
#   chmod +x infrastructure/jitsi/install-jitsi-vps.sh
#   sudo ./infrastructure/jitsi/install-jitsi-vps.sh
# ==============================================================================

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
INSTALL_DIR="${JITSI_INSTALL_DIR:-/opt/voktalk-jitsi}"
CONFIG_DIR="${JITSI_CONFIG_DIR:-/opt/voktalk-jitsi/cfg}"

if [[ "${EUID}" -ne 0 ]]; then
  echo "Please run as root (use: sudo ./infrastructure/jitsi/install-jitsi-vps.sh)"
  exit 1
fi

echo "=================================================================="
echo "  Voktalk Self-Hosted Jitsi + CoTURN Automated VPS Setup"
echo "=================================================================="
echo ""

# 1. Gather required inputs (supports both interactive prompts and env vars)
DETECTED_IP="$(curl -4 -fsS https://api.ipify.org 2>/dev/null || true)"

if [[ -z "${JITSI_DOMAIN:-}" ]]; then
  read -r -p "Enter your Jitsi domain (e.g. meet.yourdomain.com): " JITSI_DOMAIN
fi
if [[ -z "${TURN_DOMAIN:-}" ]]; then
  read -r -p "Enter your CoTURN domain [default: turn.${JITSI_DOMAIN#meet.}]: " TURN_DOMAIN
  TURN_DOMAIN="${TURN_DOMAIN:-turn.${JITSI_DOMAIN#meet.}}"
fi
if [[ -z "${LETSENCRYPT_EMAIL:-}" ]]; then
  read -r -p "Enter email for free Let's Encrypt HTTPS SSL: " LETSENCRYPT_EMAIL
fi
if [[ -z "${VPS_PUBLIC_IP:-}" ]]; then
  read -r -p "Confirm VPS Public IPv4 [detected: ${DETECTED_IP:-none}]: " VPS_PUBLIC_IP
  VPS_PUBLIC_IP="${VPS_PUBLIC_IP:-$DETECTED_IP}"
fi

if [[ -z "${JITSI_DOMAIN}" || -z "${TURN_DOMAIN}" || -z "${LETSENCRYPT_EMAIL}" || -z "${VPS_PUBLIC_IP}" ]]; then
  echo "ERROR: JITSI_DOMAIN, TURN_DOMAIN, LETSENCRYPT_EMAIL, and VPS_PUBLIC_IP are all required."
  exit 1
fi

JWT_APP_ID="${JWT_APP_ID:-vdaa_talk}"
JWT_APP_SECRET="${JWT_APP_SECRET:-$(openssl rand -hex 32)}"
TURN_CREDENTIALS="${TURN_CREDENTIALS:-$(openssl rand -hex 32)}"

echo ""
echo "[1/6] Installing prerequisites & Docker Engine..."
apt-get update -qq
apt-get install -y -qq ca-certificates curl git openssl ufw

if ! command -v docker >/dev/null 2>&1; then
  curl -fsSL https://get.docker.com | sh
  systemctl enable --now docker
fi

if ! docker compose version >/dev/null 2>&1; then
  echo "ERROR: Docker Compose v2 plugin is not available. Please install docker-compose-plugin."
  exit 1
fi

echo "[2/6] Configuring UFW Firewall (HTTP/HTTPS + JVB UDP 10000 + CoTURN 3478/5349)..."
ufw allow 22/tcp >/dev/null
ufw allow 80/tcp >/dev/null
ufw allow 443/tcp >/dev/null
ufw allow 3478/udp >/dev/null
ufw allow 3478/tcp >/dev/null
ufw allow 5349/tcp >/dev/null
ufw allow 10000/udp >/dev/null
ufw allow 49152:65535/udp >/dev/null
ufw --force enable >/dev/null

echo "[3/6] Fetching official jitsi/docker-jitsi-meet into ${INSTALL_DIR}..."
mkdir -p "${INSTALL_DIR}"
if [[ ! -d "${INSTALL_DIR}/docker-jitsi-meet/.git" ]]; then
  git clone --depth 1 https://github.com/jitsi/docker-jitsi-meet.git "${INSTALL_DIR}/docker-jitsi-meet"
else
  git -C "${INSTALL_DIR}/docker-jitsi-meet" pull --ff-only || true
fi

cp "${SCRIPT_DIR}/docker-compose.yml" "${INSTALL_DIR}/voktalk-override.yml"

echo "[4/6] Generating Jitsi config directories and internal XMPP passwords..."
mkdir -p "${CONFIG_DIR}"/{web,web/crontabs,transcripts,prosody/config,prosody/prosody-plugins-custom,jicofo,jvb,jigasi,jibri}

cp "${INSTALL_DIR}/docker-jitsi-meet/env.example" "${INSTALL_DIR}/docker-jitsi-meet/.env"
(
  cd "${INSTALL_DIR}/docker-jitsi-meet"
  ./gen-passwords.sh
)

# Helper to cleanly set/replace KEY=VALUE in .env
set_env_var() {
  local file="$1"
  local key="$2"
  local val="$3"
  if grep -qE "^#?${key}=" "${file}"; then
    sed -i "s|^#\?${key}=.*|${key}=${val}|g" "${file}"
  else
    printf '%s=%s\n' "${key}" "${val}" >> "${file}"
  fi
}

ENV_FILE="${INSTALL_DIR}/docker-jitsi-meet/.env"

echo "[5/6] Applying Voktalk <300ms Instant-Connect + JWT + Let's Encrypt HTTPS settings..."
set_env_var "${ENV_FILE}" "CONFIG" "${CONFIG_DIR}"
set_env_var "${ENV_FILE}" "TZ" "Asia/Kolkata"
set_env_var "${ENV_FILE}" "HTTP_PORT" "80"
set_env_var "${ENV_FILE}" "HTTPS_PORT" "443"
set_env_var "${ENV_FILE}" "PUBLIC_URL" "https://${JITSI_DOMAIN}"

# Automatic Let's Encrypt HTTPS certificate
set_env_var "${ENV_FILE}" "ENABLE_LETSENCRYPT" "1"
set_env_var "${ENV_FILE}" "LETSENCRYPT_DOMAIN" "${JITSI_DOMAIN}"
set_env_var "${ENV_FILE}" "LETSENCRYPT_EMAIL" "${LETSENCRYPT_EMAIL}"

# Strict JWT Authentication (matches Railway Token Service)
set_env_var "${ENV_FILE}" "ENABLE_AUTH" "1"
set_env_var "${ENV_FILE}" "AUTH_TYPE" "jwt"
set_env_var "${ENV_FILE}" "ENABLE_GUESTS" "0"
set_env_var "${ENV_FILE}" "JWT_ALLOW_EMPTY" "0"
set_env_var "${ENV_FILE}" "JWT_APP_ID" "${JWT_APP_ID}"
set_env_var "${ENV_FILE}" "JWT_APP_SECRET" "${JWT_APP_SECRET}"
set_env_var "${ENV_FILE}" "JWT_ACCEPTED_ISSUERS" "${JWT_APP_ID}"
set_env_var "${ENV_FILE}" "JWT_ACCEPTED_AUDIENCES" "${JWT_APP_ID}"

# Instant-Connect Low-Latency WebRTC Tuning
set_env_var "${ENV_FILE}" "ENABLE_XMPP_WEBSOCKET" "1"
set_env_var "${ENV_FILE}" "ENABLE_COLIBRI_WEBSOCKET" "1"
set_env_var "${ENV_FILE}" "ENABLE_PREJOIN_PAGE" "0"
set_env_var "${ENV_FILE}" "ENABLE_WELCOME_PAGE" "0"
set_env_var "${ENV_FILE}" "ENABLE_LOBBY" "0"
set_env_var "${ENV_FILE}" "ENABLE_P2P" "0"
set_env_var "${ENV_FILE}" "DISABLE_DEEP_LINKING" "1"
set_env_var "${ENV_FILE}" "ENABLE_OPUS_RED" "1"
set_env_var "${ENV_FILE}" "OPUS_MAX_AVERAGE_BITRATE" "32000"
set_env_var "${ENV_FILE}" "START_WITH_VIDEO_MUTED" "1"
set_env_var "${ENV_FILE}" "ENABLE_RECORDING" "0"
set_env_var "${ENV_FILE}" "ENABLE_TRANSCRIPTIONS" "0"

# JVB & CoTURN Public IP + Relay
set_env_var "${ENV_FILE}" "JVB_PORT" "10000"
set_env_var "${ENV_FILE}" "DOCKER_HOST_ADDRESS" "${VPS_PUBLIC_IP}"
set_env_var "${ENV_FILE}" "JVB_ADVERTISE_IPS" "${VPS_PUBLIC_IP}"
set_env_var "${ENV_FILE}" "JVB_STUN_SERVERS" "${TURN_DOMAIN}:3478,stun.l.google.com:19302"
set_env_var "${ENV_FILE}" "TURN_HOST" "${TURN_DOMAIN}"
set_env_var "${ENV_FILE}" "TURN_PORT" "3478"
set_env_var "${ENV_FILE}" "TURNS_PORT" "5349"
set_env_var "${ENV_FILE}" "TURN_TRANSPORT" "udp,tcp"
set_env_var "${ENV_FILE}" "TURN_CREDENTIALS" "${TURN_CREDENTIALS}"

chmod 600 "${ENV_FILE}"

echo "[6/6] Starting Jitsi Meet + JVB + Prosody + Jicofo + CoTURN containers..."
docker compose \
  --env-file "${ENV_FILE}" \
  -f "${INSTALL_DIR}/docker-jitsi-meet/docker-compose.yml" \
  -f "${INSTALL_DIR}/voktalk-override.yml" \
  up -d

echo ""
echo "=================================================================="
echo "  Voktalk Self-Hosted Jitsi is LIVE!"
echo "=================================================================="
echo ""
echo "1) Copy these EXACT variables into Railway -> Service -> Variables:"
echo "   JITSI_DOMAIN=${JITSI_DOMAIN}"
echo "   JITSI_JWT_APP_ID=${JWT_APP_ID}"
echo "   JITSI_JWT_SECRET=${JWT_APP_SECRET}"
echo "   TURN_HOST=${TURN_DOMAIN}"
echo "   TURN_CREDENTIALS=${TURN_CREDENTIALS}"
echo ""
echo "2) Publish these values in Firebase Console -> Remote Config:"
echo "   jitsi_server_url     = https://${JITSI_DOMAIN}"
echo "   jitsi_token_endpoint = https://<YOUR_RAILWAY_DOMAIN>/api/jitsi-token"
echo "   is_self_hosted       = true"
echo ""
echo "3) Verify containers & UDP 10000:"
echo "   docker ps"
echo "   ss -ulnp | grep 10000"
echo "=================================================================="
