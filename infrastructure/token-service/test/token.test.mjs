import { test } from "node:test";
import assert from "node:assert/strict";
import {
  base64UrlEncode,
  buildCorsHeaders,
  getPublicAdminConfig,
  handleTokenRequest,
  handleTurnCredentialsRequest,
  parseJwtUnsafe,
  signJitsiJwt,
  verifyFirebaseIdToken,
  verifySuperAdminRequest,
} from "../lib/jwt-core.mjs";
import {
  getVoiceQuotaSnapshot,
  handleVoiceTokenRequest,
  handleVoiceUsageRequest,
  recordVoiceUsageMinutes,
  resetVoiceQuotaCountersForTest,
  signAgoraRtcToken,
  signLiveKitToken,
} from "../lib/voice-router.mjs";
import {
  handleAdminGiftEconomyRequest,
  handleAdminJitsiMonitorRequest,
  handleAdminRoomEntryRequest,
  handleAdminUserBanRequest,
} from "../lib/admin-handlers.mjs";
import { fromFirestoreValue, toFirestoreValue } from "../lib/firestore-admin.mjs";

const encoder = new TextEncoder();

async function verifyHs256(jwt, secret) {
  const { signingInput, signatureBytes, header, payload } = parseJwtUnsafe(jwt);
  assert.equal(header.alg, "HS256");
  const key = await globalThis.crypto.subtle.importKey(
    "raw",
    encoder.encode(secret),
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["verify"]
  );
  const ok = await globalThis.crypto.subtle.verify(
    "HMAC",
    key,
    signatureBytes,
    encoder.encode(signingInput)
  );
  assert.equal(ok, true);
  return payload;
}

async function createMockFirebasePair(projectId, claims) {
  const { publicKey, privateKey } = await globalThis.crypto.subtle.generateKey(
    {
      name: "RSASSA-PKCS1-v1_5",
      modulusLength: 2048,
      publicExponent: new Uint8Array([1, 0, 1]),
      hash: "SHA-256",
    },
    true,
    ["sign", "verify"]
  );
  const jwk = await globalThis.crypto.subtle.exportKey("jwk", publicKey);
  jwk.kid = "test-kid-1";
  const now = Math.floor(Date.now() / 1000);
  const header = base64UrlEncode(JSON.stringify({ alg: "RS256", typ: "JWT", kid: "test-kid-1" }));
  const payload = base64UrlEncode(
    JSON.stringify({
      aud: projectId,
      iss: `https://securetoken.google.com/${projectId}`,
      sub: claims.uid,
      email: claims.email,
      email_verified: claims.emailVerified,
      name: claims.name,
      iat: now - 10,
      exp: now + 3600,
    })
  );
  const signingInput = `${header}.${payload}`;
  const sig = await globalThis.crypto.subtle.sign(
    "RSASSA-PKCS1-v1_5",
    privateKey,
    encoder.encode(signingInput)
  );
  return {
    idToken: `${signingInput}.${base64UrlEncode(sig)}`,
    jwks: [jwk],
  };
}

test("signJitsiJwt generates valid HS256 JWT with moderator flags and disabled recording", async () => {
  const secret = "super_secret_voktalk_test_key_123456";
  const jwt = await signJitsiJwt({
    secret,
    appId: "vdaa_talk",
    domain: "meet.voktalk.com",
    userId: "user_1",
    username: "Aria",
    roomName: "vdaa-room-vd112233",
    role: "owner",
  });

  const payload = await verifyHs256(jwt, secret);
  assert.equal(payload.aud, "vdaa_talk");
  assert.equal(payload.iss, "vdaa_talk");
  assert.equal(payload.sub, "meet.voktalk.com");
  assert.equal(payload.room, "vdaa-room-vd112233");
  assert.equal(payload.moderator, true);
  assert.equal(payload.context.user.moderator, true);
  assert.equal(payload.context.features.recording, false);
});

test("handleTokenRequest verifies Firebase RS256 ID token, downgrades spoofed safety_admin, and emits CoTURN ICE", async () => {
  const projectId = "gen-lang-client-0098159683";
  const secret = "super_secret_voktalk_test_key_123456";
  const { idToken, jwks } = await createMockFirebasePair(projectId, {
    uid: "regular_uid_42",
    email: "regular@example.com",
    emailVerified: true,
    name: "RegularUser",
  });

  const verified = await verifyFirebaseIdToken(idToken, projectId, { jwksOverride: jwks });
  assert.equal(verified.uid, "regular_uid_42");

  const res = await handleTokenRequest({
    method: "POST",
    authorizationHeader: `Bearer ${idToken}`,
    originHeader: "https://valktalkv8.vercel.app",
    body: {
      roomName: "vdaa-room-vd998877",
      displayName: "RegularUser",
      role: "safety_admin",
    },
    env: {
      FIREBASE_PROJECT_ID: projectId,
      JITSI_JWT_SECRET: secret,
      JITSI_DOMAIN: "meet.voktalk.com",
      SAFETY_ADMIN_EMAILS: "smuserd3@gmail.com,smuserd31@gmail.com",
      TURN_HOST: "turn.voktalk.com",
      TURN_CREDENTIALS: "turn_static_secret_123456",
      ALLOWED_ORIGINS: "https://valktalkv8.vercel.app",
    },
    jwksOverride: jwks,
  });

  assert.equal(res.status, 200);
  assert.equal(res.json.role, "speaker");
  assert.equal(res.json.serverUrl, "https://meet.voktalk.com");
  assert.equal(res.json.ttlSeconds, 600);
  assert.equal(Array.isArray(res.json.iceServers), true);
  assert.equal(res.json.iceServers.length, 2);
  assert.equal(res.headers["Access-Control-Allow-Origin"], "https://valktalkv8.vercel.app");

  const claims = await verifyHs256(res.json.token, secret);
  assert.equal(claims.moderator, false);
  assert.equal(claims.context.user.id, "regular_uid_42");
});

test("handleTokenRequest rejects unauthenticated and invalid room requests", async () => {
  const unauth = await handleTokenRequest({
    method: "POST",
    authorizationHeader: "",
    body: { roomName: "vdaa-room-123" },
    env: { JITSI_JWT_SECRET: "super_secret_voktalk_test_key_123456" },
  });
  assert.equal(unauth.status, 401);

  const projectId = "gen-lang-client-0098159683";
  const { idToken, jwks } = await createMockFirebasePair(projectId, {
    uid: "admin_uid_1",
    email: "smuserd3@gmail.com",
    emailVerified: true,
    name: "SafetyAdmin",
  });

  const badRoom = await handleTokenRequest({
    method: "POST",
    authorizationHeader: `Bearer ${idToken}`,
    body: { roomName: "../bad room!" },
    env: {
      FIREBASE_PROJECT_ID: projectId,
      JITSI_JWT_SECRET: "super_secret_voktalk_test_key_123456",
    },
    jwksOverride: jwks,
  });
  assert.equal(badRoom.status, 400);
});

test("buildCorsHeaders enforces explicit allowlist and never returns wildcard", () => {
  const allowed = buildCorsHeaders("https://valktalkv8.vercel.app", {
    NODE_ENV: "production",
    ALLOWED_ORIGINS: "https://valktalkv8.vercel.app",
  });
  assert.equal(allowed["Access-Control-Allow-Origin"], "https://valktalkv8.vercel.app");

  const blocked = buildCorsHeaders("https://evil.example.com", {
    NODE_ENV: "production",
    ALLOWED_ORIGINS: "https://valktalkv8.vercel.app",
  });
  assert.equal(blocked["Access-Control-Allow-Origin"], undefined);
});

test("verifySuperAdminRequest allows both smuserd3@gmail.com and smuserd31@gmail.com and rejects others", async () => {
  const projectId = "gen-lang-client-0098159683";
  const env = {
    FIREBASE_PROJECT_ID: projectId,
    SAFETY_ADMIN_EMAILS: "smuserd3@gmail.com,smuserd31@gmail.com",
  };

  const admin1 = await createMockFirebasePair(projectId, {
    uid: "boss_1",
    email: "smuserd3@gmail.com",
    emailVerified: true,
    name: "Big Boss 1",
  });
  const ok1 = await verifySuperAdminRequest({
    authorizationHeader: `Bearer ${admin1.idToken}`,
    env,
    jwksOverride: admin1.jwks,
  });
  assert.equal(ok1.ok, true);

  const admin2 = await createMockFirebasePair(projectId, {
    uid: "boss_2",
    email: "smuserd31@gmail.com",
    emailVerified: true,
    name: "Big Boss 2",
  });
  const ok2 = await verifySuperAdminRequest({
    authorizationHeader: `Bearer ${admin2.idToken}`,
    env,
    jwksOverride: admin2.jwks,
  });
  assert.equal(ok2.ok, true);

  const deniedToken = await createMockFirebasePair(projectId, {
    uid: "user_2",
    email: "smuserd1@gmail.com",
    emailVerified: true,
    name: "Not Admin",
  });
  const deniedRes = await verifySuperAdminRequest({
    authorizationHeader: `Bearer ${deniedToken.idToken}`,
    env,
    jwksOverride: deniedToken.jwks,
  });
  assert.equal(deniedRes.ok, false);
  assert.equal(deniedRes.status, 403);
});

test("getPublicAdminConfig never exposes server-side secrets, admin emails, or internal infra flags", () => {
  const cfg = getPublicAdminConfig({
    FIREBASE_PROJECT_ID: "gen-lang-client-0098159683",
    SAFETY_ADMIN_EMAILS: "smuserd3@gmail.com,smuserd31@gmail.com",
    JITSI_JWT_SECRET: "super_secret_should_not_leak",
    TURN_CREDENTIALS: "turn_secret_should_not_leak",
    SUPABASE_URL: "https://abc.supabase.co",
    SUPABASE_SERVICE_ROLE_KEY: "service_role_should_not_leak",
    RAILWAY_API_URL: "https://voktalk.up.railway.app/",
  });

  const serialized = JSON.stringify(cfg);
  assert.equal(serialized.includes("should_not_leak"), false);
  assert.equal(serialized.includes("smuserd3"), false);
  assert.equal(serialized.includes("smuserd31"), false);
  assert.equal("safetyAdminEmail" in cfg, false);
  assert.equal("jitsiJwtConfigured" in cfg, false);
  assert.equal("supabaseConfigured" in cfg, false);
  assert.equal(cfg.railwayApiUrl, "https://voktalk.up.railway.app");
});

test("signLiveKitToken issues valid HS256 LiveKit room grant JWT", async () => {
  const jwt = await signLiveKitToken({
    apiKey: "API_KEY_TEST_123",
    apiSecret: "livekit_secret_key_test_1234567890",
    identity: "uid_alice",
    name: "Alice",
    roomName: "vdaa-room-lk01",
    canPublish: true,
  });
  const claims = await verifyHs256(jwt, "livekit_secret_key_test_1234567890");
  assert.equal(claims.iss, "API_KEY_TEST_123");
  assert.equal(claims.sub, "uid_alice");
  assert.equal(claims.video.roomJoin, true);
  assert.equal(claims.video.room, "vdaa-room-lk01");
  assert.equal(claims.video.canPublish, true);
});

test("signAgoraRtcToken produces valid AccessToken2 007 token format", () => {
  const token = signAgoraRtcToken({
    appId: "970ca35de60c44645bbae8a215061b33",
    appCertificate: "5cfd2fd1755d40ecb72977518be15d3b",
    channelName: "vdaa-room-ag01",
    uid: 123456,
    canPublish: true,
  });
  assert.equal(token.startsWith("007"), true);
  assert.equal(token.length > 60, true);
});

test("handleVoiceTokenRequest cascades LIVEKIT -> AGORA -> JITSI at 90% monthly quota threshold", async () => {
  resetVoiceQuotaCountersForTest();
  const projectId = "gen-lang-client-0277909087";
  const { idToken, jwks } = await createMockFirebasePair(projectId, {
    uid: "speaker_uid_99",
    email: "speaker@example.com",
    emailVerified: true,
    name: "Speaker99",
  });
  const env = {
    FIREBASE_PROJECT_ID: projectId,
    LIVEKIT_URL: "wss://demo.livekit.cloud",
    LIVEKIT_API_KEY: "LK_KEY_1",
    LIVEKIT_API_SECRET: "livekit_secret_key_test_1234567890",
    LIVEKIT_MONTHLY_QUOTA_MINS: "1000",
    AGORA_APP_ID: "970ca35de60c44645bbae8a215061b33",
    AGORA_APP_CERTIFICATE: "5cfd2fd1755d40ecb72977518be15d3b",
    AGORA_MONTHLY_QUOTA_MINS: "2000",
    JITSI_JWT_SECRET: "super_secret_voktalk_test_key_123456",
    JITSI_DOMAIN: "meet.voktalk.com",
  };

  // 1. Fresh month -> routes to LIVEKIT
  const r1 = await handleVoiceTokenRequest({
    method: "POST",
    authorizationHeader: `Bearer ${idToken}`,
    body: { roomName: "vdaa-room-cascade1", role: "speaker" },
    env,
    jwksOverride: jwks,
  });
  assert.equal(r1.status, 200);
  assert.equal(r1.json.provider, "LIVEKIT");
  assert.equal(r1.json.serverUrl, "wss://demo.livekit.cloud");

  // 2. Push LiveKit usage >= 90% (900/1000 mins) -> automatically routes to AGORA
  for (let i = 0; i < 8; i++) {
    recordVoiceUsageMinutes({ provider: "LIVEKIT", minutes: 120 });
  }
  const r2 = await handleVoiceTokenRequest({
    method: "POST",
    authorizationHeader: `Bearer ${idToken}`,
    body: { roomName: "vdaa-room-cascade1", role: "speaker" },
    env,
    jwksOverride: jwks,
  });
  assert.equal(r2.status, 200);
  assert.equal(r2.json.provider, "AGORA");
  assert.equal(r2.json.token.startsWith("007"), true);

  // 3. Push Agora usage >= 90% (1800/2000 mins) -> automatically routes to JITSI unlimited
  for (let i = 0; i < 16; i++) {
    recordVoiceUsageMinutes({ provider: "AGORA", minutes: 120 });
  }
  const r3 = await handleVoiceTokenRequest({
    method: "POST",
    authorizationHeader: `Bearer ${idToken}`,
    body: { roomName: "vdaa-room-cascade1", role: "speaker" },
    env,
    jwksOverride: jwks,
  });
  assert.equal(r3.status, 200);
  assert.equal(r3.json.provider, "JITSI");
  assert.equal(r3.json.serverUrl, "https://meet.voktalk.com");

  // 4. Verify /api/voice-usage endpoint updates quota snapshot cleanly
  const usageRes = await handleVoiceUsageRequest({
    method: "POST",
    authorizationHeader: `Bearer ${idToken}`,
    body: { provider: "JITSI", minutes: 15 },
    env,
    jwksOverride: jwks,
  });
  assert.equal(usageRes.status, 200);
  assert.equal(getVoiceQuotaSnapshot(env).providers.JITSI.usedMins >= 15, true);
});

test("handleTurnCredentialsRequest generates RFC HMAC-SHA1 CoTURN credentials for Jio and Airtel NAT traversal", async () => {
  const projectId = "gen-lang-client-0098159683";
  const { idToken, jwks } = await createMockFirebasePair(projectId, {
    uid: "jio_user_99",
    email: "learner@voktalk.com",
    emailVerified: true,
    name: "Learner",
  });
  const nowSec = Math.floor(Date.now() / 1000);

  // Missing config returns 503 cleanly
  const unconfigured = await handleTurnCredentialsRequest({
    method: "POST",
    authorizationHeader: `Bearer ${idToken}`,
    env: { FIREBASE_PROJECT_ID: projectId },
    jwksOverride: jwks,
    nowSeconds: nowSec,
  });
  assert.equal(unconfigured.status, 503);

  // Missing auth returns 401
  const env = {
    FIREBASE_PROJECT_ID: projectId,
    TURN_HOST: "turn.voktalk.com",
    TURN_PORT: "3478",
    TURNS_PORT: "443",
    TURN_BACKUP_HOSTS: "turn2.voktalk.com",
    TURN_CREDENTIALS: "super_secret_coturn_key",
  };
  const noAuth = await handleTurnCredentialsRequest({
    method: "GET",
    authorizationHeader: "",
    env,
    jwksOverride: jwks,
    nowSeconds: nowSec,
  });
  assert.equal(noAuth.status, 401);

  // Valid request returns STUN + TURN UDP + TURN TCP + TURNS TLS with valid HMAC-SHA1 signature
  const res = await handleTurnCredentialsRequest({
    method: "POST",
    authorizationHeader: `Bearer ${idToken}`,
    body: { carrier: "jio", ttlSeconds: 1800 },
    env,
    jwksOverride: jwks,
    nowSeconds: nowSec,
  });
  assert.equal(res.status, 200);
  assert.equal(res.json.ok, true);
  assert.equal(res.json.carrierProfile, "jio");
  assert.equal(res.json.ttlSeconds, 1800);
  assert.equal(res.json.username, `${nowSec + 1800}:jio_user_99`);
  assert.equal(res.headers["Cache-Control"], "no-store");

  // Verify HMAC-SHA1 credential matches RFC CoTURN secret derivation
  const hmacKey = await globalThis.crypto.subtle.importKey(
    "raw",
    encoder.encode(env.TURN_CREDENTIALS),
    { name: "HMAC", hash: "SHA-1" },
    false,
    ["sign"]
  );
  const expectedSig = await globalThis.crypto.subtle.sign(
    "HMAC",
    hmacKey,
    encoder.encode(res.json.username)
  );
  const expectedCred = Buffer.from(expectedSig).toString("base64");
  assert.equal(res.json.credential, expectedCred);

  const turnEntry = res.json.iceServers.find((s) => s.username);
  assert.ok(turnEntry.urls.includes("turn:turn.voktalk.com:3478?transport=udp"));
  assert.ok(turnEntry.urls.includes("turn:turn.voktalk.com:3478?transport=tcp"));
  assert.ok(turnEntry.urls.includes("turns:turn.voktalk.com:443?transport=tcp"));
  assert.ok(turnEntry.urls.includes("turns:turn2.voktalk.com:443?transport=tcp"));
});

function createMockFirestore() {
  const docs = new Map();
  const commits = [];
  return {
    docs,
    commits,
    configured: true,
    fullDocName: (p) => `projects/test/databases/db/documents/${p}`,
    async getDoc(p) {
      return docs.has(p) ? { id: p.split("/").pop(), ...docs.get(p) } : null;
    },
    async listCollection(prefix) {
      const clean = `${prefix}/`;
      const out = [];
      for (const [k, v] of docs.entries()) {
        if (k.startsWith(clean) && !k.slice(clean.length).includes("/")) {
          out.push({ id: k.slice(clean.length), ...v });
        }
      }
      return out;
    },
    async patchDoc(p, data) {
      const prev = docs.get(p) || {};
      const next = { ...prev, ...data };
      docs.set(p, next);
      return { id: p.split("/").pop(), ...next };
    },
    async deleteDoc(p) {
      return docs.delete(p);
    },
    async commitWrites(writes) {
      commits.push(writes);
      return { ok: true, writeResults: writes.map(() => ({})) };
    },
  };
}

test("Firestore REST value round-trip handles primitives, arrays, maps, and dates", () => {
  const sample = {
    a: 42,
    b: 1.5,
    c: true,
    d: "voktalk",
    e: null,
    f: [1, "two", { nested: true }],
    g: new Date("2026-12-23T00:00:00.000Z"),
  };
  const encoded = toFirestoreValue(sample);
  const decoded = fromFirestoreValue(encoded);
  assert.equal(decoded.a, 42);
  assert.equal(decoded.b, 1.5);
  assert.equal(decoded.c, true);
  assert.equal(decoded.d, "voktalk");
  assert.equal(decoded.e, null);
  assert.deepEqual(decoded.f, [1, "two", { nested: true }]);
  assert.equal(decoded.g, "2026-12-23T00:00:00.000Z");
});

test("handleAdminRoomEntryRequest enforces RBAC, mints safety_admin JWT, and triggers arrival only when non-stealth", async () => {
  const projectId = "gen-lang-client-0098159683";
  const secret = "super_secret_voktalk_test_key_123456";
  const { idToken: userToken, jwks: userJwks } = await createMockFirebasePair(projectId, {
    uid: "normal_1",
    email: "user@example.com",
    emailVerified: true,
    name: "Normal",
  });
  const { idToken: adminToken, jwks: adminJwks } = await createMockFirebasePair(projectId, {
    uid: "boss_1",
    email: "smuserd3@gmail.com",
    emailVerified: true,
    name: "Big Boss",
  });
  const env = {
    FIREBASE_PROJECT_ID: projectId,
    JITSI_JWT_SECRET: secret,
    JITSI_DOMAIN: "meet.voktalk.com",
    TURN_HOST: "turn.voktalk.com",
    TURN_CREDENTIALS: "coturn_secret_test",
  };
  const mockFs = createMockFirestore();
  mockFs.docs.set("platform_settings/runtime", { bigBossEntryPhrase: "Boss has arrived!" });

  const forbidden = await handleAdminRoomEntryRequest({
    method: "POST",
    authorizationHeader: `Bearer ${userToken}`,
    body: { roomId: "r1", roomCode: "VD1234" },
    env,
    jwksOverride: userJwks,
    firestoreClientOverride: mockFs,
  });
  assert.equal(forbidden.status, 403);

  const normalEntry = await handleAdminRoomEntryRequest({
    method: "POST",
    authorizationHeader: `Bearer ${adminToken}`,
    body: { roomId: "r1", roomCode: "VD1234", mode: "normal", fireArrival: true },
    env,
    jwksOverride: adminJwks,
    firestoreClientOverride: mockFs,
  });
  assert.equal(normalEntry.status, 200);
  assert.equal(normalEntry.json.serverMode, "self_hosted_jwt");
  assert.equal(normalEntry.json.arrivalTriggered, true);
  assert.equal(normalEntry.json.conferenceName, "vdaa-room-vd1234");
  const claims = await verifyHs256(normalEntry.json.token, secret);
  assert.equal(claims.moderator, true);
  assert.equal(mockFs.docs.get("rooms/r1").bigBossArrivalPhrase, "Boss has arrived!");
  assert.ok(normalEntry.json.iceServers.length >= 2);

  mockFs.docs.delete("rooms/r1");
  const stealthEntry = await handleAdminRoomEntryRequest({
    method: "POST",
    authorizationHeader: `Bearer ${adminToken}`,
    body: { roomId: "r1", roomCode: "VD1234", mode: "stealth", fireArrival: true },
    env,
    jwksOverride: adminJwks,
    firestoreClientOverride: mockFs,
  });
  assert.equal(stealthEntry.status, 200);
  assert.equal(stealthEntry.json.arrivalTriggered, false);
  assert.equal(mockFs.docs.has("rooms/r1"), false);
});

test("handleAdminUserBanRequest executes global ban, device ban, and lock clear atomically", async () => {
  const projectId = "gen-lang-client-0098159683";
  const { idToken, jwks } = await createMockFirebasePair(projectId, {
    uid: "boss_1",
    email: "smuserd3@gmail.com",
    emailVerified: true,
    name: "Big Boss",
  });
  const env = { FIREBASE_PROJECT_ID: projectId };
  const mockFs = createMockFirestore();
  mockFs.docs.set("profiles/bad_u", { accountStatus: "active", roomBanned: false });
  mockFs.docs.set("device_registry/dev_abc12345", { accountUids: ["bad_u"], bannedUids: [] });
  mockFs.docs.set("user_active_rooms/bad_u", { roomId: "r9", active: true });

  const noSa = await handleAdminUserBanRequest({
    method: "POST",
    authorizationHeader: `Bearer ${idToken}`,
    body: { action: "ban_global", targetUid: "bad_u", reason: "Abuse" },
    env,
    jwksOverride: jwks,
  });
  assert.equal(noSa.status, 503);

  const res = await handleAdminUserBanRequest({
    method: "POST",
    authorizationHeader: `Bearer ${idToken}`,
    body: {
      action: "ban_global",
      targetUid: "bad_u",
      deviceHash: "dev_abc12345",
      banDevice: true,
      clearRoomLock: true,
      reason: "Harassment in voice room",
    },
    env,
    jwksOverride: jwks,
    firestoreClientOverride: mockFs,
  });
  assert.equal(res.status, 200);
  assert.equal(res.json.deviceBanned, true);
  assert.equal(res.json.roomLockCleared, true);
  assert.equal(mockFs.docs.get("profiles/bad_u").accountStatus, "suspended");
  assert.equal(mockFs.docs.get("profiles/bad_u").roomBanned, true);
  assert.deepEqual(mockFs.docs.get("device_registry/dev_abc12345").bannedUids, ["bad_u"]);
  assert.equal(mockFs.docs.has("user_active_rooms/bad_u"), false);
});

test("handleAdminGiftEconomyRequest handles wallet lookup, atomic adjust, overdraft guard, and catalog config", async () => {
  const projectId = "gen-lang-client-0098159683";
  const { idToken, jwks } = await createMockFirebasePair(projectId, {
    uid: "boss_1",
    email: "smuserd31@gmail.com",
    emailVerified: true,
    name: "Big Boss",
  });
  const env = { FIREBASE_PROJECT_ID: projectId };
  const mockFs = createMockFirestore();
  mockFs.docs.set("users/u_vip/private/wallet", {
    userId: "u_vip",
    coinBalance: 250,
    totalSpentCoins: 100,
  });

  const walletResp = await handleAdminGiftEconomyRequest({
    method: "GET",
    authorizationHeader: `Bearer ${idToken}`,
    query: { action: "wallet", userId: "u_vip" },
    env,
    jwksOverride: jwks,
    firestoreClientOverride: mockFs,
  });
  assert.equal(walletResp.status, 200);
  assert.equal(walletResp.json.wallet.coinBalance, 250);

  const overdraft = await handleAdminGiftEconomyRequest({
    method: "POST",
    authorizationHeader: `Bearer ${idToken}`,
    body: { action: "adjust_coins", userId: "u_vip", mode: "deduct", amount: 500, reason: "Chargeback" },
    env,
    jwksOverride: jwks,
    firestoreClientOverride: mockFs,
  });
  assert.equal(overdraft.status, 409);

  const grant = await handleAdminGiftEconomyRequest({
    method: "POST",
    authorizationHeader: `Bearer ${idToken}`,
    body: { action: "adjust_coins", userId: "u_vip", mode: "grant", amount: 300, reason: "Event winner" },
    env,
    jwksOverride: jwks,
    firestoreClientOverride: mockFs,
  });
  assert.equal(grant.status, 200);
  assert.equal(grant.json.previousBalance, 250);
  assert.equal(grant.json.newBalance, 550);
  assert.equal(grant.json.delta, 300);
  assert.equal(mockFs.commits.length, 1);
  assert.equal(mockFs.commits[0].length, 3); // wallet + transaction + audit log

  const cfgResp = await handleAdminGiftEconomyRequest({
    method: "POST",
    authorizationHeader: `Bearer ${idToken}`,
    body: {
      action: "update_config",
      config: {
        giftingEnabled: true,
        globalPriceMultiplier: 1.5,
        globalXpMultiplier: 2.0,
        dailyRewardCoins: 75,
        promoBanner: "2x XP Weekend!",
        gifts: [{ id: "gift_crown", name: "Royal Crown", emoji: "👑", coins: 200, xpBonus: 15, enabled: true }],
      },
    },
    env,
    jwksOverride: jwks,
    firestoreClientOverride: mockFs,
  });
  assert.equal(cfgResp.status, 200);
  assert.equal(cfgResp.json.config.globalPriceMultiplier, 1.5);
  assert.equal(mockFs.docs.get("gift_economy_config/global").gifts[0].coins, 200);
});

test("handleAdminJitsiMonitorRequest aggregates live rooms, reads Colibri stats, and mints observer JWT", async () => {
  const projectId = "gen-lang-client-0098159683";
  const secret = "super_secret_voktalk_test_key_123456";
  const { idToken, jwks } = await createMockFirebasePair(projectId, {
    uid: "boss_1",
    email: "smuserd3@gmail.com",
    emailVerified: true,
    name: "Big Boss",
  });
  const env = {
    FIREBASE_PROJECT_ID: projectId,
    JITSI_JWT_SECRET: secret,
    JITSI_DOMAIN: "meet.voktalk.com",
    JITSI_COLIBRI_STATS_URL: "https://meet.voktalk.com/colibri/stats",
  };
  const mockFs = createMockFirestore();
  mockFs.docs.set("rooms/r1", { roomCode: "VD100", title: "Music", status: "active", voiceProvider: "JITSI", memberCount: 8, speakerCount: 3 });
  mockFs.docs.set("rooms/r2", { roomCode: "VD200", title: "Idle", status: "locked", voiceProvider: "LIVEKIT", memberCount: 0, speakerCount: 0 });
  const mockFetch = async () => ({
    ok: true,
    json: async () => ({ conferences: 2, participants: 8, bit_rate_download: 420, bit_rate_upload: 380, cpu_usage: 0.24 }),
  });

  const mon = await handleAdminJitsiMonitorRequest({
    method: "GET",
    authorizationHeader: `Bearer ${idToken}`,
    env,
    jwksOverride: jwks,
    fetchImpl: mockFetch,
    firestoreClientOverride: mockFs,
  });
  assert.equal(mon.status, 200);
  assert.equal(mon.json.roomSummary.totalListeners, 8);
  assert.equal(mon.json.roomSummary.staleCount, 1);
  assert.equal(mon.json.roomSummary.providerBreakdown.JITSI, 1);
  assert.equal(mon.json.roomSummary.providerBreakdown.LIVEKIT, 1);
  assert.equal(mon.json.bridgeStats.reachable, true);
  assert.equal(mon.json.bridgeStats.data.conferences, 2);

  const obs = await handleAdminJitsiMonitorRequest({
    method: "POST",
    authorizationHeader: `Bearer ${idToken}`,
    body: { action: "issue_observer_token", roomCode: "VD100" },
    env,
    jwksOverride: jwks,
    firestoreClientOverride: mockFs,
  });
  assert.equal(obs.status, 200);
  assert.equal(obs.json.serverMode, "self_hosted_jwt");
  const payload = await verifyHs256(obs.json.token, secret);
  assert.equal(payload.room, "vdaa-room-vd100");
});



