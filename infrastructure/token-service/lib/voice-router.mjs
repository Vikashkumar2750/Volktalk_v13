import crypto from "node:crypto";
import zlib from "node:zlib";
import {
  base64UrlEncode,
  buildCorsHeaders,
  buildTurnIceServers,
  checkRateLimit,
  DEFAULT_FIREBASE_PROJECT_ID,
  DEFAULT_JITSI_APP_ID,
  DEFAULT_JITSI_DOMAIN,
  getAllowedSafetyAdminEmails,
  signJitsiJwt,
  verifyFirebaseIdToken,
} from "./jwt-core.mjs";

const encoder = new TextEncoder();

// Monthly in-memory quota counter keyed by YYYY-MM (auto-resets every month)
const monthlyUsageStore = new Map();

function currentMonthKey(nowMs = Date.now()) {
  const d = new Date(nowMs);
  const yyyy = d.getUTCFullYear();
  const mm = String(d.getUTCMonth() + 1).padStart(2, "0");
  return `${yyyy}-${mm}`;
}

function getMonthUsage(monthKey) {
  let bucket = monthlyUsageStore.get(monthKey);
  if (!bucket) {
    bucket = { LIVEKIT: 0, AGORA: 0, JITSI: 0 };
    monthlyUsageStore.set(monthKey, bucket);
    if (monthlyUsageStore.size > 6) {
      const oldest = monthlyUsageStore.keys().next().value;
      if (oldest) monthlyUsageStore.delete(oldest);
    }
  }
  return bucket;
}

export function resetVoiceQuotaCountersForTest() {
  monthlyUsageStore.clear();
}

export function recordVoiceUsageMinutes({ provider, minutes, nowMs = Date.now() }) {
  const cleanProvider = String(provider || "").trim().toUpperCase();
  const safeMinutes = Number(minutes);
  if (!["LIVEKIT", "AGORA", "JITSI"].includes(cleanProvider)) return null;
  if (!Number.isFinite(safeMinutes) || safeMinutes <= 0) return null;
  const monthKey = currentMonthKey(nowMs);
  const bucket = getMonthUsage(monthKey);
  bucket[cleanProvider] = Math.round((bucket[cleanProvider] + Math.min(safeMinutes, 120)) * 100) / 100;
  return { month: monthKey, ...bucket };
}

export function getVoiceQuotaSnapshot(env = {}, nowMs = Date.now()) {
  const monthKey = currentMonthKey(nowMs);
  const bucket = getMonthUsage(monthKey);
  const livekitLimit = Math.max(100, parseInt(env.LIVEKIT_MONTHLY_QUOTA_MINS || "5000", 10) || 5000);
  const agoraLimit = Math.max(100, parseInt(env.AGORA_MONTHLY_QUOTA_MINS || "10000", 10) || 10000);
  const thresholdRatio = 0.9;

  const livekitConfigured = Boolean(
    env.LIVEKIT_URL && env.LIVEKIT_API_KEY && env.LIVEKIT_API_SECRET
  );
  const agoraConfigured = Boolean(env.AGORA_APP_ID && env.AGORA_APP_CERTIFICATE);
  const jitsiConfigured = Boolean(env.JITSI_JWT_SECRET && env.JITSI_JWT_SECRET.length >= 16);

  return {
    month: monthKey,
    providers: {
      LIVEKIT: {
        configured: livekitConfigured,
        usedMins: bucket.LIVEKIT,
        limitMins: livekitLimit,
        remainingMins: Math.max(0, Math.floor(livekitLimit - bucket.LIVEKIT)),
        healthyForRouting: livekitConfigured && bucket.LIVEKIT < livekitLimit * thresholdRatio,
      },
      AGORA: {
        configured: agoraConfigured,
        usedMins: bucket.AGORA,
        limitMins: agoraLimit,
        remainingMins: Math.max(0, Math.floor(agoraLimit - bucket.AGORA)),
        healthyForRouting: agoraConfigured && bucket.AGORA < agoraLimit * thresholdRatio,
      },
      JITSI: {
        configured: jitsiConfigured,
        usedMins: bucket.JITSI,
        limitMins: null,
        remainingMins: null,
        healthyForRouting: true,
      },
    },
  };
}

/**
 * Signs an official LiveKit Server Access Token (HS256 JWT) with roomJoin/publish/subscribe grants.
 */
export async function signLiveKitToken({
  apiKey,
  apiSecret,
  identity,
  name,
  roomName,
  canPublish = true,
  canSubscribe = true,
  ttlSeconds = 600,
  nowSeconds = Math.floor(Date.now() / 1000),
}) {
  if (!apiKey || !apiSecret) {
    throw new Error("LIVEKIT_API_KEY and LIVEKIT_API_SECRET are required.");
  }
  const header = { alg: "HS256", typ: "JWT" };
  const payload = {
    iss: apiKey,
    sub: String(identity).slice(0, 128),
    name: String(name || "Voktalk_User").slice(0, 64),
    nbf: nowSeconds - 10,
    exp: nowSeconds + ttlSeconds,
    video: {
      roomJoin: true,
      room: String(roomName).slice(0, 80),
      canPublish: Boolean(canPublish),
      canSubscribe: Boolean(canSubscribe),
      canPublishData: true,
    },
  };
  const headerB64 = base64UrlEncode(JSON.stringify(header));
  const payloadB64 = base64UrlEncode(JSON.stringify(payload));
  const signingInput = `${headerB64}.${payloadB64}`;
  const key = await globalThis.crypto.subtle.importKey(
    "raw",
    encoder.encode(apiSecret),
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["sign"]
  );
  const sig = await globalThis.crypto.subtle.sign("HMAC", key, encoder.encode(signingInput));
  return `${signingInput}.${base64UrlEncode(sig)}`;
}

// --- Agora AccessToken2 ("007") Binary Pack Helpers ---
function packUint16LE(val) {
  const buf = Buffer.alloc(2);
  buf.writeUInt16LE(val & 0xffff, 0);
  return buf;
}

function packUint32LE(val) {
  const buf = Buffer.alloc(4);
  buf.writeUInt32LE(val >>> 0, 0);
  return buf;
}

function packStringBytes(str) {
  const bytes = Buffer.from(String(str), "utf8");
  return Buffer.concat([packUint16LE(bytes.length), bytes]);
}

function packMapUint32(entries) {
  const parts = [packUint16LE(entries.length)];
  for (const [k, v] of entries) {
    parts.push(packUint16LE(k), packUint32LE(v));
  }
  return Buffer.concat(parts);
}

/**
 * Signs an Agora RTC AccessToken2 ("007" version) using zero external npm packages
 * (pure Node `node:crypto` HMAC-SHA256 + `node:zlib` deflate).
 */
export function signAgoraRtcToken({
  appId,
  appCertificate,
  channelName,
  uid = 0,
  canPublish = true,
  ttlSeconds = 600,
  nowSeconds = Math.floor(Date.now() / 1000),
}) {
  if (!appId || !appCertificate) {
    throw new Error("AGORA_APP_ID and AGORA_APP_CERTIFICATE are required.");
  }
  const salt = crypto.randomInt(1, 99999999);
  const issueTs = nowSeconds;
  const expire = ttlSeconds;
  const accountStr = uid && Number(uid) > 0 ? String(Math.floor(Number(uid))) : "";

  // Service Type 1 = ServiceRtc; privileges: 1=JoinChannel, 2=PublishAudioStream
  const privileges = [[1, expire]];
  if (canPublish) {
    privileges.push([2, expire]);
  }
  const serviceRtcBuf = Buffer.concat([
    packUint16LE(1), // service type RTC
    packMapUint32(privileges),
    packStringBytes(channelName),
    packStringBytes(accountStr),
  ]);

  const signingBuf = Buffer.concat([
    packStringBytes(appId),
    packUint32LE(issueTs),
    packUint32LE(expire),
    packUint32LE(salt),
    packUint16LE(1), // 1 service
    serviceRtcBuf,
  ]);

  // AccessToken2 key derivation: HMAC(HMAC(cert, pack(issueTs)), pack(salt))
  const step1 = crypto.createHmac("sha256", Buffer.from(appCertificate, "utf8"))
    .update(packUint32LE(issueTs))
    .digest();
  const signingKey = crypto.createHmac("sha256", step1)
    .update(packUint32LE(salt))
    .digest();
  const signature = crypto.createHmac("sha256", signingKey)
    .update(signingBuf)
    .digest();

  const content = Buffer.concat([packStringBytes(signature.toString("binary")), signingBuf]);
  const compressed = zlib.deflateSync(content);
  return `007${compressed.toString("base64")}`;
}

export function deriveNumericUid(firebaseUid) {
  const hash = crypto.createHash("sha256").update(String(firebaseUid || "voktalk")).digest();
  return (hash.readUInt32BE(0) % 2_000_000_000) + 1;
}

/**
 * Multi-Provider Monthly Quota Router (`POST /api/voice-token`):
 * Evaluates LIVEKIT (< 90% monthly quota) -> AGORA (< 90% monthly quota) -> JITSI (unlimited),
 * honors client `preferredProvider` & `excludeProviders`, and issues real signed credentials.
 */
export async function handleVoiceTokenRequest({
  method,
  authorizationHeader = "",
  originHeader = "",
  clientIp = "unknown",
  body = {},
  env = {},
  jwksOverride = null,
  fetchImpl = globalThis.fetch,
  nowMs = Date.now(),
}) {
  const corsHeaders = buildCorsHeaders(originHeader, env);
  if (method === "OPTIONS") {
    return { status: 204, headers: corsHeaders, json: null };
  }
  if (method !== "POST") {
    return { status: 405, headers: corsHeaders, json: { error: "Method not allowed. Use POST." } };
  }

  const rate = checkRateLimit(`voice_token:${clientIp}`, 120);
  if (!rate.allowed) {
    return {
      status: 429,
      headers: corsHeaders,
      json: { error: "Too many voice token requests.", fallbackProvider: "JITSI" },
    };
  }

  const bearerMatch = String(authorizationHeader || "").match(/^Bearer\s+(.+)$/i);
  if (!bearerMatch) {
    return {
      status: 401,
      headers: corsHeaders,
      json: { error: "Missing Authorization: Bearer <Firebase ID Token> header." },
    };
  }

  const projectId = env.FIREBASE_PROJECT_ID || DEFAULT_FIREBASE_PROJECT_ID;
  let verifiedUser;
  try {
    verifiedUser = await verifyFirebaseIdToken(bearerMatch[1].trim(), projectId, {
      jwksOverride,
      fetchImpl,
    });
  } catch (err) {
    return {
      status: 401,
      headers: corsHeaders,
      json: { error: err?.message || "Invalid Firebase authentication token." },
    };
  }

  const roomName = String(body?.roomName || body?.channelId || "").trim();
  if (!/^[A-Za-z0-9_-]{3,80}$/.test(roomName)) {
    return {
      status: 400,
      headers: corsHeaders,
      json: { error: "Invalid roomName (must be 3-80 alphanumeric, _ or - characters)." },
    };
  }

  const allowedRoles = new Set(["listener", "speaker", "room_admin", "owner", "safety_admin"]);
  let requestedRole = allowedRoles.has(body?.role) ? body.role : "listener";
  const adminEmails = getAllowedSafetyAdminEmails(env);
  if (
    requestedRole === "safety_admin" &&
    (!verifiedUser.emailVerified || !adminEmails.includes(verifiedUser.email.toLowerCase()))
  ) {
    requestedRole = "speaker";
  }

  const displayName = String(body?.displayName || verifiedUser.name || "Voktalk_User").slice(0, 60);
  const canPublish = requestedRole !== "listener";
  const excludeSet = new Set(
    (Array.isArray(body?.excludeProviders) ? body.excludeProviders : [])
      .map((p) => String(p || "").trim().toUpperCase())
  );
  const preferred = String(body?.preferredProvider || "").trim().toUpperCase();
  const snapshot = getVoiceQuotaSnapshot(env, nowMs);

  const ordered = [];
  if (["LIVEKIT", "AGORA", "JITSI"].includes(preferred)) {
    ordered.push(preferred);
  }
  for (const p of ["LIVEKIT", "AGORA", "JITSI"]) {
    if (!ordered.includes(p)) ordered.push(p);
  }

  const selectedProvider =
    ordered.find((p) => !excludeSet.has(p) && snapshot.providers[p]?.healthyForRouting) || "JITSI";

  const ttlSeconds = 600;
  const nowSeconds = Math.floor(nowMs / 1000);

  if (selectedProvider === "LIVEKIT") {
    const token = await signLiveKitToken({
      apiKey: env.LIVEKIT_API_KEY,
      apiSecret: env.LIVEKIT_API_SECRET,
      identity: verifiedUser.uid,
      name: displayName,
      roomName,
      canPublish,
      canSubscribe: true,
      ttlSeconds,
      nowSeconds,
    });
    return {
      status: 200,
      headers: corsHeaders,
      json: {
        provider: "LIVEKIT",
        token,
        serverUrl: String(env.LIVEKIT_URL).trim().replace(/\/+$/, ""),
        channelId: roomName,
        participantIdentity: verifiedUser.uid,
        role: requestedRole,
        ttlSeconds,
        quotaRemainingMins: snapshot.providers.LIVEKIT.remainingMins,
      },
    };
  }

  if (selectedProvider === "AGORA") {
    const numericUid = deriveNumericUid(verifiedUser.uid);
    const token = signAgoraRtcToken({
      appId: env.AGORA_APP_ID,
      appCertificate: env.AGORA_APP_CERTIFICATE,
      channelName: roomName,
      uid: numericUid,
      canPublish,
      ttlSeconds,
      nowSeconds,
    });
    return {
      status: 200,
      headers: corsHeaders,
      json: {
        provider: "AGORA",
        token,
        appId: String(env.AGORA_APP_ID).trim(),
        channelId: roomName,
        participantIdentity: verifiedUser.uid,
        numericUid,
        role: requestedRole,
        ttlSeconds,
        quotaRemainingMins: snapshot.providers.AGORA.remainingMins,
      },
    };
  }

  // Layer-3 Unlimited Fallback: Jitsi (self-hosted JWT if configured, or public meet.ffmuc.net)
  const domain = (env.JITSI_DOMAIN || DEFAULT_JITSI_DOMAIN)
    .trim()
    .replace(/^https?:\/\//, "")
    .replace(/\/+$/, "");
  const jitsiSecret = env.JITSI_JWT_SECRET || "";
  const token = jitsiSecret.length >= 16
    ? await signJitsiJwt({
        secret: jitsiSecret,
        appId: env.JITSI_JWT_APP_ID || DEFAULT_JITSI_APP_ID,
        domain,
        userId: verifiedUser.uid,
        username: displayName,
        roomName,
        role: requestedRole,
        ttlSeconds,
        nowSeconds,
      })
    : "";
  const iceServers = await buildTurnIceServers({
    userId: verifiedUser.uid,
    turnHost: env.TURN_HOST,
    turnSecret: env.TURN_CREDENTIALS,
    nowSeconds,
  });

  return {
    status: 200,
    headers: corsHeaders,
    json: {
      provider: "JITSI",
      token,
      serverUrl: jitsiSecret.length >= 16 ? `https://${domain}` : "https://meet.ffmuc.net",
      channelId: roomName,
      participantIdentity: verifiedUser.uid,
      role: requestedRole,
      ttlSeconds,
      quotaRemainingMins: null,
      ...(iceServers.length > 0 ? { iceServers } : {}),
    },
  };
}

export async function handleVoiceUsageRequest({
  method,
  authorizationHeader = "",
  originHeader = "",
  clientIp = "unknown",
  body = {},
  env = {},
  jwksOverride = null,
  fetchImpl = globalThis.fetch,
  nowMs = Date.now(),
}) {
  const corsHeaders = buildCorsHeaders(originHeader, env);
  if (method === "OPTIONS") {
    return { status: 204, headers: corsHeaders, json: null };
  }
  if (method !== "POST") {
    return { status: 405, headers: corsHeaders, json: { error: "Method not allowed. Use POST." } };
  }
  const rate = checkRateLimit(`voice_usage:${clientIp}`, 180);
  if (!rate.allowed) {
    return { status: 429, headers: corsHeaders, json: { error: "Rate limit exceeded." } };
  }
  const bearerMatch = String(authorizationHeader || "").match(/^Bearer\s+(.+)$/i);
  if (!bearerMatch) {
    return { status: 401, headers: corsHeaders, json: { error: "Missing Authorization header." } };
  }
  const projectId = env.FIREBASE_PROJECT_ID || DEFAULT_FIREBASE_PROJECT_ID;
  try {
    await verifyFirebaseIdToken(bearerMatch[1].trim(), projectId, { jwksOverride, fetchImpl });
  } catch (err) {
    return { status: 401, headers: corsHeaders, json: { error: err?.message || "Invalid Firebase token." } };
  }

  const updated = recordVoiceUsageMinutes({
    provider: body?.provider,
    minutes: body?.minutes,
    nowMs,
  });
  if (!updated) {
    return { status: 400, headers: corsHeaders, json: { error: "Invalid provider or minutes value." } };
  }
  return {
    status: 200,
    headers: corsHeaders,
    json: { ok: true, usage: updated, quota: getVoiceQuotaSnapshot(env, nowMs) },
  };
}
