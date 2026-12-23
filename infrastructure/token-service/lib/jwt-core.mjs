/**
 * Zero-dependency WebCrypto JWT signer, Firebase ID Token verifier, CoTURN ICE generator,
 * Supabase Postgres telemetry bridge, and CORS/rate-limit middleware.
 *
 * Runs identically on Node 18/20/22+ (Railway Docker / Nixpacks, Vercel Serverless)
 * and Deno (Supabase Edge Functions).
 */

const GOOGLE_JWKS_URL =
  "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com";

export const DEFAULT_FIREBASE_PROJECT_ID = "gen-lang-client-0098159683";
export const DEFAULT_FIRESTORE_DATABASE_ID =
  "ai-studio-android-vdaatalk-38dfaae0-a48d-4056-ab89-36d693c8ef1d";
export const DEFAULT_SAFETY_ADMIN_EMAILS = [
  "smuserd3@gmail.com",
  "smuserd31@gmail.com",
];
export const DEFAULT_JITSI_DOMAIN = "meet.voktalk.com";
export const DEFAULT_JITSI_APP_ID = "vdaa_talk";

export function getAllowedSafetyAdminEmails(env = {}) {
  const raw = env.SAFETY_ADMIN_EMAILS || env.SAFETY_ADMIN_EMAIL || "";
  const parsed = String(raw)
    .split(/[,/\s;]+/)
    .map((e) => e.trim().toLowerCase())
    .filter((e) => e.includes("@"));
  return parsed.length > 0 ? parsed : DEFAULT_SAFETY_ADMIN_EMAILS;
}

const encoder = new TextEncoder();
const decoder = new TextDecoder();

let cachedJwks = null;
let cachedJwksExpiresAt = 0;

// Sliding-window in-memory rate limiter (auto-pruned)
const rateBuckets = new Map();
let lastPruneMs = 0;

export function checkRateLimit(clientKey, maxPerMinute = 120, nowMs = Date.now()) {
  const key = String(clientKey || "unknown").slice(0, 120);
  const windowMs = 60_000;

  if (nowMs - lastPruneMs > 120_000) {
    lastPruneMs = nowMs;
    for (const [k, stamps] of rateBuckets.entries()) {
      const fresh = stamps.filter((t) => nowMs - t < windowMs);
      if (fresh.length === 0) {
        rateBuckets.delete(k);
      } else {
        rateBuckets.set(k, fresh);
      }
    }
  }

  const existing = (rateBuckets.get(key) || []).filter((t) => nowMs - t < windowMs);
  if (existing.length >= maxPerMinute) {
    rateBuckets.set(key, existing);
    return { allowed: false, remaining: 0 };
  }
  existing.push(nowMs);
  rateBuckets.set(key, existing);
  return { allowed: true, remaining: Math.max(0, maxPerMinute - existing.length) };
}

export function base64UrlEncode(input) {
  const bytes = typeof input === "string" ? encoder.encode(input) : new Uint8Array(input);
  let binary = "";
  for (let i = 0; i < bytes.length; i += 1) {
    binary += String.fromCharCode(bytes[i]);
  }
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/g, "");
}

export function base64Encode(input) {
  const bytes = typeof input === "string" ? encoder.encode(input) : new Uint8Array(input);
  let binary = "";
  for (let i = 0; i < bytes.length; i += 1) {
    binary += String.fromCharCode(bytes[i]);
  }
  return btoa(binary);
}

export function base64UrlDecodeToBytes(str) {
  const padded = str.replace(/-/g, "+").replace(/_/g, "/") + "===".slice((str.length + 3) % 4);
  const binary = atob(padded);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i += 1) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes;
}

export function parseJwtUnsafe(token) {
  const parts = String(token || "").split(".");
  if (parts.length !== 3) {
    throw new Error("Malformed JWT format.");
  }
  const header = JSON.parse(decoder.decode(base64UrlDecodeToBytes(parts[0])));
  const payload = JSON.parse(decoder.decode(base64UrlDecodeToBytes(parts[1])));
  return {
    header,
    payload,
    signingInput: `${parts[0]}.${parts[1]}`,
    signatureBytes: base64UrlDecodeToBytes(parts[2]),
  };
}

/**
 * Builds origin-restricted CORS headers. Never emits wildcard "*" on authenticated routes.
 * Native Android HTTP clients send no Origin header and continue working seamlessly.
 */
export function buildCorsHeaders(originHeader = "", env = {}) {
  const origin = String(originHeader || "").trim();
  const baseHeaders = {
    "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
    "Access-Control-Allow-Headers": "Content-Type, Authorization, apikey",
    Vary: "Origin",
    "X-Content-Type-Options": "nosniff",
    "Referrer-Policy": "strict-origin-when-cross-origin",
  };

  if (!origin) {
    return baseHeaders;
  }

  const configuredOrigins = String(env.ALLOWED_ORIGINS || "")
    .split(",")
    .map((s) => s.trim().replace(/\/+$/, ""))
    .filter(Boolean);

  if (env.VERCEL_URL) {
    configuredOrigins.push(`https://${String(env.VERCEL_URL).trim().replace(/^https?:\/\//, "")}`);
  }
  if (env.RAILWAY_PUBLIC_DOMAIN) {
    configuredOrigins.push(
      `https://${String(env.RAILWAY_PUBLIC_DOMAIN).trim().replace(/^https?:\/\//, "")}`
    );
  }

  const normalizedOrigin = origin.replace(/\/+$/, "");
  const isLocalDev =
    env.NODE_ENV !== "production" &&
    /^https?:\/\/(localhost|127\.0\.0\.1)(:\d+)?$/i.test(normalizedOrigin);

  if (configuredOrigins.includes(normalizedOrigin) || isLocalDev) {
    return {
      ...baseHeaders,
      "Access-Control-Allow-Origin": normalizedOrigin,
    };
  }

  return baseHeaders;
}

// Preserved export for legacy callers/tests without wildcard origin exposure
export const CORS_HEADERS = buildCorsHeaders("", {});

export async function signJitsiJwt({
  secret,
  appId = DEFAULT_JITSI_APP_ID,
  domain = DEFAULT_JITSI_DOMAIN,
  userId,
  username,
  roomName,
  role = "listener",
  ttlSeconds = 600,
  nowSeconds = Math.floor(Date.now() / 1000),
}) {
  if (!secret || secret.length < 16) {
    throw new Error("JITSI_JWT_SECRET must be set (minimum 16 characters).");
  }
  if (!userId || !roomName) {
    throw new Error("userId and roomName are required.");
  }

  const isModerator = role === "owner" || role === "safety_admin" || role === "room_admin";
  const header = { alg: "HS256", typ: "JWT" };
  const payload = {
    aud: appId,
    iss: appId,
    sub: domain,
    room: roomName,
    moderator: isModerator,
    iat: nowSeconds,
    nbf: nowSeconds - 5,
    exp: nowSeconds + ttlSeconds,
    context: {
      user: {
        id: userId,
        name: String(username || "Voktalk_Speaker").slice(0, 50),
        moderator: isModerator,
      },
      features: {
        recording: false,
        livestreaming: false,
        "outbound-call": false,
      },
    },
  };

  const encodedHeader = base64UrlEncode(JSON.stringify(header));
  const encodedPayload = base64UrlEncode(JSON.stringify(payload));
  const signingInput = `${encodedHeader}.${encodedPayload}`;

  const cryptoKey = await globalThis.crypto.subtle.importKey(
    "raw",
    encoder.encode(secret),
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["sign"]
  );
  const sig = await globalThis.crypto.subtle.sign("HMAC", cryptoKey, encoder.encode(signingInput));
  return `${signingInput}.${base64UrlEncode(sig)}`;
}

/**
 * Generates short-lived Coturn REST API (RFC-style HMAC-SHA1) TURN/STUN ICE credentials
 * whenever TURN_HOST and TURN_CREDENTIALS are configured on Railway.
 */
export async function buildTurnIceServers({
  userId,
  turnHost,
  turnSecret,
  turnPort = 3478,
  turnsPort = 5349,
  extraTurnHosts = [],
  ttlSeconds = 3600,
  nowSeconds = Math.floor(Date.now() / 1000),
}) {
  const hosts = [
    String(turnHost || "").trim(),
    ...extraTurnHosts.map((h) => String(h || "").trim()),
  ].filter(Boolean);
  const uniqueHosts = [...new Set(hosts)];
  const secret = String(turnSecret || "").trim();
  if (uniqueHosts.length === 0 || !secret) return [];

  const safePort = Math.max(1, Math.min(65535, parseInt(String(turnPort), 10) || 3478));
  const safeTlsPort = Math.max(1, Math.min(65535, parseInt(String(turnsPort), 10) || 5349));
  const safeTtl = Math.max(60, Math.min(86_400, parseInt(String(ttlSeconds), 10) || 3600));
  const expiry = nowSeconds + safeTtl;
  const safeUid = String(userId || "user")
    .replace(/[^A-Za-z0-9_-]/g, "")
    .slice(0, 32) || "user";
  const username = `${expiry}:${safeUid}`;
  const key = await globalThis.crypto.subtle.importKey(
    "raw",
    encoder.encode(secret),
    { name: "HMAC", hash: "SHA-1" },
    false,
    ["sign"]
  );
  const sig = await globalThis.crypto.subtle.sign("HMAC", key, encoder.encode(username));
  const credential = base64Encode(sig);

  const stunUrls = uniqueHosts.map((h) => `stun:${h}:${safePort}`);
  const turnUrls = uniqueHosts.flatMap((h) => [
    `turn:${h}:${safePort}?transport=udp`,
    `turn:${h}:${safePort}?transport=tcp`,
    `turns:${h}:${safeTlsPort}?transport=tcp`,
  ]);

  return [
    { urls: stunUrls },
    {
      urls: turnUrls,
      username,
      credential,
    },
  ];
}

/**
 * Authenticated endpoint handler for GET/POST /api/turn-credentials.
 * Dynamically generates short-lived RFC CoTURN REST API HMAC-SHA1 credentials
 * optimized for Jio (IPv6/CGNAT) and Airtel (symmetric NAT) traversal.
 */
export async function handleTurnCredentialsRequest({
  method,
  authorizationHeader = "",
  originHeader = "",
  clientIp = "unknown",
  body = {},
  query = {},
  env = {},
  jwksOverride = null,
  fetchImpl = globalThis.fetch,
  nowSeconds = Math.floor(Date.now() / 1000),
}) {
  const corsHeaders = buildCorsHeaders(originHeader, env);

  if (method === "OPTIONS") {
    return { status: 204, headers: corsHeaders, json: null };
  }
  if (method !== "GET" && method !== "POST") {
    return {
      status: 405,
      headers: corsHeaders,
      json: { error: "Method not allowed. Use GET or POST." },
    };
  }

  const rate = checkRateLimit(`turn:${clientIp}`, 60);
  if (!rate.allowed) {
    return {
      status: 429,
      headers: corsHeaders,
      json: { error: "Too many TURN credential requests. Please retry shortly." },
    };
  }

  const turnHost = String(env.TURN_HOST || "").trim();
  const turnSecret = String(env.TURN_CREDENTIALS || "").trim();
  if (!turnHost || !turnSecret) {
    return {
      status: 503,
      headers: corsHeaders,
      json: { error: "CoTURN service is not configured on this server." },
    };
  }

  const projectId = env.FIREBASE_PROJECT_ID || DEFAULT_FIREBASE_PROJECT_ID;
  const bearerMatch = String(authorizationHeader || "").match(/^Bearer\s+(.+)$/i);
  if (!bearerMatch) {
    return {
      status: 401,
      headers: corsHeaders,
      json: { error: "Missing Authorization: Bearer <Firebase ID Token> header." },
    };
  }

  let verifiedUser;
  try {
    verifiedUser = await verifyFirebaseIdToken(bearerMatch[1].trim(), projectId, {
      jwksOverride,
      fetchImpl,
      nowSeconds,
    });
  } catch (err) {
    return {
      status: 401,
      headers: corsHeaders,
      json: { error: err?.message || "Invalid Firebase authentication token." },
    };
  }

  const requestedTtlRaw = body?.ttlSeconds ?? query?.ttlSeconds ?? env.TURN_TTL_SECONDS ?? 3600;
  const ttlSeconds = Math.max(60, Math.min(86_400, parseInt(String(requestedTtlRaw), 10) || 3600));
  const extraHosts = String(env.TURN_BACKUP_HOSTS || "")
    .split(",")
    .map((s) => s.trim())
    .filter(Boolean);

  const turnPort = env.TURN_PORT || 3478;
  const turnsPort = env.TURNS_PORT || 5349;
  const iceServers = await buildTurnIceServers({
    userId: verifiedUser.uid,
    turnHost,
    turnSecret,
    turnPort,
    turnsPort,
    extraTurnHosts: extraHosts,
    ttlSeconds,
    nowSeconds,
  });

  const carrierHintRaw = String(body?.carrier || query?.carrier || "").trim().toLowerCase();
  const carrierHint = ["jio", "airtel", "vi", "bsnl", "wifi"].includes(carrierHintRaw)
    ? carrierHintRaw
    : "auto";
  const relayCreds = iceServers.find((entry) => entry.username && entry.credential);

  return {
    status: 200,
    headers: {
      ...corsHeaders,
      "Cache-Control": "no-store",
    },
    json: {
      ok: true,
      username: relayCreds?.username || "",
      credential: relayCreds?.credential || "",
      ttlSeconds,
      expiresAtEpochSeconds: nowSeconds + ttlSeconds,
      iceTransportPolicy: "all",
      carrierProfile: carrierHint,
      recommendedOrder: ["udp", "tcp", "tls"],
      iceServers,
    },
  };
}

async function getGoogleJwks(fetchImpl = globalThis.fetch) {
  const now = Date.now();
  if (cachedJwks && now < cachedJwksExpiresAt) {
    return cachedJwks;
  }
  const resp = await fetchImpl(GOOGLE_JWKS_URL);
  if (!resp.ok) {
    throw new Error(`Failed to fetch Google JWKS (${resp.status})`);
  }
  const json = await resp.json();
  const cacheHeader = resp.headers?.get?.("cache-control") || "";
  const maxAgeMatch = cacheHeader.match(/max-age=(\d+)/i);
  const ttlMs = maxAgeMatch ? parseInt(maxAgeMatch[1], 10) * 1000 : 3600 * 1000;
  cachedJwks = json.keys || [];
  cachedJwksExpiresAt = now + Math.min(ttlMs, 6 * 3600 * 1000);
  return cachedJwks;
}

export async function verifyFirebaseIdToken(
  idToken,
  expectedProjectId,
  { jwksOverride = null, nowSeconds = Math.floor(Date.now() / 1000), fetchImpl = globalThis.fetch } = {}
) {
  if (!expectedProjectId) {
    throw new Error("FIREBASE_PROJECT_ID is required to verify Firebase tokens.");
  }
  const { header, payload, signingInput, signatureBytes } = parseJwtUnsafe(idToken);
  if (header.alg !== "RS256" || !header.kid) {
    throw new Error("Unsupported Firebase token header.");
  }

  const keys = jwksOverride || (await getGoogleJwks(fetchImpl));
  const jwk = keys.find((k) => k.kid === header.kid);
  if (!jwk) {
    throw new Error("Matching Firebase signing key not found.");
  }

  const publicKey = await globalThis.crypto.subtle.importKey(
    "jwk",
    jwk,
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["verify"]
  );
  const validSig = await globalThis.crypto.subtle.verify(
    "RSASSA-PKCS1-v1_5",
    publicKey,
    signatureBytes,
    encoder.encode(signingInput)
  );
  if (!validSig) {
    throw new Error("Invalid Firebase token signature.");
  }

  const expectedIss = `https://securetoken.google.com/${expectedProjectId}`;
  if (payload.aud !== expectedProjectId || payload.iss !== expectedIss) {
    throw new Error("Firebase token project/issuer mismatch.");
  }
  if (!payload.sub || typeof payload.sub !== "string") {
    throw new Error("Firebase token missing subject UID.");
  }
  if (typeof payload.exp !== "number" || payload.exp <= nowSeconds) {
    throw new Error("Firebase token has expired.");
  }
  if (typeof payload.iat === "number" && payload.iat > nowSeconds + 300) {
    throw new Error("Firebase token issued in the future.");
  }

  return {
    uid: payload.sub,
    email: payload.email || "",
    emailVerified: payload.email_verified === true,
    name: payload.name || "",
  };
}

/**
 * Verifies that an incoming request carries a valid Firebase ID token belonging strictly
 * to the verified SAFETY_ADMIN_EMAIL (BIG BOSS Super Admin).
 */
export async function verifySuperAdminRequest({
  authorizationHeader = "",
  env = {},
  jwksOverride = null,
  fetchImpl = globalThis.fetch,
}) {
  const bearerMatch = String(authorizationHeader || "").match(/^Bearer\s+(.+)$/i);
  if (!bearerMatch) {
    return { ok: false, status: 401, error: "Missing Authorization: Bearer <Firebase ID Token> header." };
  }
  const projectId = env.FIREBASE_PROJECT_ID || DEFAULT_FIREBASE_PROJECT_ID;
  const adminEmails = getAllowedSafetyAdminEmails(env);

  try {
    const user = await verifyFirebaseIdToken(bearerMatch[1].trim(), projectId, {
      jwksOverride,
      fetchImpl,
    });
    if (!user.emailVerified || !adminEmails.includes(user.email.trim().toLowerCase())) {
      return { ok: false, status: 403, error: "Forbidden: Verified Super Admin account required." };
    }
    return { ok: true, status: 200, user };
  } catch (err) {
    return {
      ok: false,
      status: 401,
      error: err?.message || "Invalid Firebase authentication token.",
    };
  }
}

export async function logTokenAuditToSupabase({
  supabaseUrl,
  supabaseServiceKey,
  userId,
  roomName,
  role,
  fetchImpl = globalThis.fetch,
}) {
  if (!supabaseUrl || !supabaseServiceKey) return false;
  try {
    const endpoint = `${supabaseUrl.replace(/\/+$/, "")}/rest/v1/call_audit_events`;
    const resp = await fetchImpl(endpoint, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        apikey: supabaseServiceKey,
        Authorization: `Bearer ${supabaseServiceKey}`,
        Prefer: "return=minimal",
      },
      body: JSON.stringify({
        user_id: String(userId).slice(0, 128),
        room_name: String(roomName).slice(0, 128),
        role: String(role).slice(0, 32),
        event_type: "jitsi_jwt_issued",
      }),
    });
    return resp.ok;
  } catch {
    // Telemetry logging must never block live call token issuance
    return false;
  }
}

export async function logAdminActionToSupabase({
  supabaseUrl,
  supabaseServiceKey,
  actorUid,
  actorEmail,
  action,
  roomId = "",
  targetId = "",
  reason = "",
  fetchImpl = globalThis.fetch,
}) {
  if (!supabaseUrl || !supabaseServiceKey) {
    return { ok: false, configured: false };
  }
  try {
    const endpoint = `${supabaseUrl.replace(/\/+$/, "")}/rest/v1/admin_audit_mirror`;
    const resp = await fetchImpl(endpoint, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        apikey: supabaseServiceKey,
        Authorization: `Bearer ${supabaseServiceKey}`,
        Prefer: "return=minimal",
      },
      body: JSON.stringify({
        actor_uid: String(actorUid).slice(0, 128),
        actor_email: String(actorEmail).slice(0, 160),
        action: String(action).slice(0, 80),
        room_id: String(roomId || "").slice(0, 128),
        target_id: String(targetId || "").slice(0, 128),
        reason: String(reason || "").slice(0, 500),
      }),
    });
    return { ok: resp.ok, configured: true };
  } catch {
    return { ok: false, configured: true };
  }
}

export async function fetchSupabaseTelemetry({
  supabaseUrl,
  supabaseServiceKey,
  limit = 25,
  fetchImpl = globalThis.fetch,
}) {
  if (!supabaseUrl || !supabaseServiceKey) {
    return {
      configured: false,
      callAuditEvents: [],
      adminAuditMirror: [],
    };
  }
  const safeLimit = Math.max(1, Math.min(100, parseInt(String(limit), 10) || 25));
  const base = supabaseUrl.replace(/\/+$/, "");
  const headers = {
    apikey: supabaseServiceKey,
    Authorization: `Bearer ${supabaseServiceKey}`,
    Accept: "application/json",
  };

  const [callsResp, adminResp] = await Promise.all([
    fetchImpl(
      `${base}/rest/v1/call_audit_events?select=id,user_id,room_name,role,event_type,created_at&order=created_at.desc&limit=${safeLimit}`,
      { headers }
    ).catch(() => null),
    fetchImpl(
      `${base}/rest/v1/admin_audit_mirror?select=id,actor_email,action,room_id,target_id,reason,created_at&order=created_at.desc&limit=${safeLimit}`,
      { headers }
    ).catch(() => null),
  ]);

  const callAuditEvents = callsResp && callsResp.ok ? await callsResp.json() : [];
  const adminAuditMirror = adminResp && adminResp.ok ? await adminResp.json() : [];

  return {
    configured: true,
    callAuditEvents: Array.isArray(callAuditEvents) ? callAuditEvents : [],
    adminAuditMirror: Array.isArray(adminAuditMirror) ? adminAuditMirror : [],
  };
}

/**
 * Returns ONLY minimal public Firebase Web SDK bootstrap params & Railway API origin
 * for the Vercel Super Admin Console.
 * NEVER exposes admin emails, secrets, Jitsi hosts, or internal infrastructure status publicly.
 */
export function getPublicAdminConfig(env = {}) {
  const projectId = env.FIREBASE_PROJECT_ID || DEFAULT_FIREBASE_PROJECT_ID;
  const firestoreDatabaseId = env.FIRESTORE_DATABASE_ID || DEFAULT_FIRESTORE_DATABASE_ID;
  const railwayApiUrl = String(env.RAILWAY_API_URL || "").trim().replace(/\/+$/, "");

  const firebaseOverride = {};
  if (env.FIREBASE_API_KEY) firebaseOverride.apiKey = String(env.FIREBASE_API_KEY).trim();
  if (env.FIREBASE_AUTH_DOMAIN) firebaseOverride.authDomain = String(env.FIREBASE_AUTH_DOMAIN).trim();
  if (env.FIREBASE_STORAGE_BUCKET) firebaseOverride.storageBucket = String(env.FIREBASE_STORAGE_BUCKET).trim();
  if (env.FIREBASE_MESSAGING_SENDER_ID) {
    firebaseOverride.messagingSenderId = String(env.FIREBASE_MESSAGING_SENDER_ID).trim();
  }
  if (env.FIREBASE_APP_ID) firebaseOverride.appId = String(env.FIREBASE_APP_ID).trim();
  firebaseOverride.projectId = projectId;

  return {
    firebase: firebaseOverride,
    firestoreDatabaseId,
    railwayApiUrl,
  };
}

export async function handleTokenRequest({
  method,
  authorizationHeader = "",
  originHeader = "",
  clientIp = "unknown",
  body = {},
  env = {},
  jwksOverride = null,
  fetchImpl = globalThis.fetch,
}) {
  const corsHeaders = buildCorsHeaders(originHeader, env);

  if (method === "OPTIONS") {
    return { status: 204, headers: corsHeaders, json: null };
  }
  if (method !== "POST") {
    return {
      status: 405,
      headers: corsHeaders,
      json: { error: "Method not allowed. Use POST." },
    };
  }

  const rate = checkRateLimit(`token:${clientIp}`, 120);
  if (!rate.allowed) {
    return {
      status: 429,
      headers: corsHeaders,
      json: { error: "Too many token requests. Please retry in a few seconds." },
    };
  }

  const projectId = env.FIREBASE_PROJECT_ID || DEFAULT_FIREBASE_PROJECT_ID;
  const secret = env.JITSI_JWT_SECRET || "";
  const appId = env.JITSI_JWT_APP_ID || DEFAULT_JITSI_APP_ID;
  const domain = (env.JITSI_DOMAIN || DEFAULT_JITSI_DOMAIN)
    .trim()
    .replace(/^https?:\/\//, "")
    .replace(/\/+$/, "");

  if (!secret || secret.length < 16) {
    return {
      status: 500,
      headers: corsHeaders,
      json: { error: "Server misconfigured: JITSI_JWT_SECRET missing or too short." },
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

  const roomName = String(body?.roomName || "").trim();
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

  const ttlSeconds = 600;
  const token = await signJitsiJwt({
    secret,
    appId,
    domain,
    userId: verifiedUser.uid,
    username: body?.displayName || body?.username || verifiedUser.name || "Voktalk_Speaker",
    roomName,
    role: requestedRole,
    ttlSeconds,
  });

  const extraTurnHosts = String(env.TURN_BACKUP_HOSTS || "")
    .split(",")
    .map((s) => s.trim())
    .filter(Boolean);
  const iceServers = await buildTurnIceServers({
    userId: verifiedUser.uid,
    turnHost: env.TURN_HOST,
    turnSecret: env.TURN_CREDENTIALS,
    turnPort: env.TURN_PORT || 3478,
    turnsPort: env.TURNS_PORT || 5349,
    extraTurnHosts,
    ttlSeconds: env.TURN_TTL_SECONDS || 3600,
  });

  await logTokenAuditToSupabase({
    supabaseUrl: env.SUPABASE_URL,
    supabaseServiceKey: env.SUPABASE_SERVICE_ROLE_KEY,
    userId: verifiedUser.uid,
    roomName,
    role: requestedRole,
    fetchImpl,
  });

  return {
    status: 200,
    headers: corsHeaders,
    json: {
      token,
      domain,
      serverUrl: `https://${domain}`,
      roomName,
      role: requestedRole,
      ttlSeconds,
      expiresInSeconds: ttlSeconds,
      ...(iceServers.length > 0 ? { iceServers } : {}),
    },
  };
}
