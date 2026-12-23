/**
 * Authenticated Super Admin backend route handlers for Vercel Serverless & Railway.
 * Covers:
 *  - Real-time Room Entry (HS256 safety_admin JWT, CoTURN ICE, arrival trigger, audit log)
 *  - User Bans & Moderation (global/room/device bans, restrict/suspend/restore, lock clearing)
 *  - Gift Economy Overrides (private wallet inspect, atomic coin adjust + ledger, catalog config)
 *  - Live Jitsi Room Monitoring (aggregated room telemetry, optional Colibri/Prosody stats, observer JWT)
 *  - Telemetry & Audit Mirror (shared between Vercel & Railway)
 */

import {
  DEFAULT_FIREBASE_PROJECT_ID,
  DEFAULT_FIRESTORE_DATABASE_ID,
  DEFAULT_JITSI_APP_ID,
  DEFAULT_JITSI_DOMAIN,
  buildCorsHeaders,
  buildTurnIceServers,
  checkRateLimit,
  fetchSupabaseTelemetry,
  logAdminActionToSupabase,
  signJitsiJwt,
  verifySuperAdminRequest,
} from "./jwt-core.mjs";
import { getVoiceQuotaSnapshot } from "./voice-router.mjs";
import {
  createFirestoreAdminClient,
  isServiceAccountConfigured,
  toFirestoreFields,
} from "./firestore-admin.mjs";

const COMMUNITY_JITSI_ORIGIN = "https://meet.ffmuc.net";

export const DEFAULT_GIFT_CATALOG = [
  { id: "gift_clap", name: "Thunder Applause", emoji: "👏", coins: 0, xpBonus: 1, tier: "FREE", enabled: true },
  { id: "gift_fire", name: "Stage Flame", emoji: "🔥", coins: 0, xpBonus: 1, tier: "FREE", enabled: true },
  { id: "gift_heart", name: "Neon Heartbeat", emoji: "❤️", coins: 0, xpBonus: 1, tier: "FREE", enabled: true },
  { id: "gift_confetti", name: "Party Confetti", emoji: "🎉", coins: 0, xpBonus: 1, tier: "FREE", enabled: true },
  { id: "gift_wave", name: "Sound Wave", emoji: "🎵", coins: 10, xpBonus: 2, tier: "PREMIUM", enabled: true },
  { id: "gift_rose", name: "Neon Rose", emoji: "🌹", coins: 25, xpBonus: 3, tier: "PREMIUM", enabled: true },
  { id: "gift_mic", name: "Studio Mic", emoji: "🎙️", coins: 50, xpBonus: 5, tier: "PREMIUM", enabled: true },
  { id: "gift_crown", name: "Royal Crown", emoji: "👑", coins: 150, xpBonus: 10, tier: "PREMIUM", enabled: true },
  { id: "gift_galaxy", name: "Starlight Stage", emoji: "✨", coins: 500, xpBonus: 20, tier: "PREMIUM", enabled: true },
];

export const DEFAULT_GIFT_ECONOMY_CONFIG = {
  id: "global",
  giftingEnabled: true,
  globalPriceMultiplier: 1.0,
  globalXpMultiplier: 1.0,
  dailyRewardCoins: 50,
  promoBanner: "",
  gifts: DEFAULT_GIFT_CATALOG,
};

function sanitizeId(raw, maxLen = 128) {
  const s = String(raw || "").trim();
  if (!/^[A-Za-z0-9_.:-]{1,128}$/.test(s)) return "";
  return s.slice(0, maxLen);
}

function sanitizeHttpsUrl(raw) {
  const s = String(raw || "").trim();
  if (!s) return "";
  try {
    const u = new URL(s);
    if (u.protocol === "https:" || u.protocol === "http:") return u.href;
  } catch {}
  return "";
}

function sanitizeRoomSlug(raw) {
  const slug = String(raw || "")
    .trim()
    .toLowerCase()
    .replace(/[^a-z0-9_-]/g, "")
    .slice(0, 64);
  return slug || "lobby";
}

function randomId(prefix = "adm") {
  const bytes = new Uint8Array(8);
  globalThis.crypto.getRandomValues(bytes);
  const hex = Array.from(bytes, (b) => b.toString(16).padStart(2, "0")).join("");
  return `${prefix}_${Date.now().toString(36)}_${hex}`;
}

async function authorizeAdmin({ method, allowedMethods, authorizationHeader, originHeader, clientIp, rateKey, env, jwksOverride, fetchImpl }) {
  const corsHeaders = buildCorsHeaders(originHeader, env);
  if (method === "OPTIONS") {
    return { done: true, response: { status: 204, headers: corsHeaders, json: null } };
  }
  if (!allowedMethods.includes(method)) {
    return {
      done: true,
      response: { status: 405, headers: corsHeaders, json: { error: `Method not allowed. Use ${allowedMethods.join(" or ")}.` } },
    };
  }
  const rate = checkRateLimit(`${rateKey}:${clientIp}`, 90);
  if (!rate.allowed) {
    return {
      done: true,
      response: { status: 429, headers: corsHeaders, json: { error: "Rate limit exceeded. Retry shortly." } },
    };
  }
  const authCheck = await verifySuperAdminRequest({
    authorizationHeader,
    env,
    jwksOverride,
    fetchImpl,
  });
  if (!authCheck.ok) {
    return {
      done: true,
      response: { status: authCheck.status, headers: corsHeaders, json: { error: authCheck.error } },
    };
  }
  return { done: false, corsHeaders, user: authCheck.user };
}

async function writeAudit(fsClient, env, actor, action, roomId, targetId, reason, fetchImpl) {
  const safeAction = String(action || "admin_action").trim().slice(0, 60);
  const safeReason = String(reason || safeAction).trim().slice(0, 200);
  if (fsClient?.configured) {
    const logId = randomId("aud");
    await fsClient.patchDoc(`audit_logs/${logId}`, {
      actorId: actor.uid,
      actorEmail: String(actor.email || "").trim().toLowerCase(),
      targetId: String(targetId || "").slice(0, 128),
      roomId: String(roomId || "").slice(0, 128),
      action: safeAction.length >= 2 ? safeAction : "admin_action",
      reason: safeReason.length >= 2 ? safeReason : "Super Admin action",
      createdAt: new Date(),
    }).catch(() => {});
  }
  await logAdminActionToSupabase({
    supabaseUrl: env.SUPABASE_URL,
    supabaseServiceKey: env.SUPABASE_SERVICE_ROLE_KEY,
    actorUid: actor.uid,
    actorEmail: actor.email,
    action: safeAction,
    roomId,
    targetId,
    reason: safeReason,
    fetchImpl,
  }).catch(() => {});
}

function getClient(env, fetchImpl, firestoreClientOverride) {
  return firestoreClientOverride || createFirestoreAdminClient({ env, fetchImpl });
}

// =========================================================================
// 1. REAL-TIME ROOM ENTRY (POST /api/admin/room-entry)
// =========================================================================
export async function handleAdminRoomEntryRequest({
  method,
  authorizationHeader = "",
  originHeader = "",
  clientIp = "unknown",
  body = {},
  env = {},
  jwksOverride = null,
  fetchImpl = globalThis.fetch,
  firestoreClientOverride = null,
}) {
  const auth = await authorizeAdmin({
    method,
    allowedMethods: ["POST"],
    authorizationHeader,
    originHeader,
    clientIp,
    rateKey: "admin_room_entry",
    env,
    jwksOverride,
    fetchImpl,
  });
  if (auth.done) return auth.response;

  const roomId = sanitizeId(body.roomId || "");
  const roomCode = String(body.roomCode || roomId || "").trim();
  if (!roomCode) {
    return { status: 400, headers: auth.corsHeaders, json: { error: "Missing roomCode or roomId." } };
  }

  const mode = body.mode === "stealth" ? "stealth" : "normal";
  const fireArrival = mode === "normal" && body.fireArrival !== false;
  const conferenceName = `vdaa-room-${sanitizeRoomSlug(roomCode)}`;
  const displayName = String(body.displayName || (mode === "stealth" ? "Voktalk_Monitor" : "BIG BOSS"))
    .trim()
    .slice(0, 40);

  const secret = String(env.JITSI_JWT_SECRET || "");
  const jwtConfigured = secret.length >= 16;
  const domain = String(env.JITSI_DOMAIN || DEFAULT_JITSI_DOMAIN)
    .trim()
    .replace(/^https?:\/\//, "")
    .replace(/\/+$/, "");

  let token = "";
  let serverUrl = COMMUNITY_JITSI_ORIGIN;
  let serverMode = "community_fallback";
  const ttlSeconds = 1800;

  if (jwtConfigured) {
    token = await signJitsiJwt({
      secret,
      appId: env.JITSI_JWT_APP_ID || DEFAULT_JITSI_APP_ID,
      domain,
      userId: auth.user.uid,
      username: displayName,
      roomName: conferenceName,
      role: "safety_admin",
      ttlSeconds,
    });
    serverUrl = `https://${domain}`;
    serverMode = "self_hosted_jwt";
  }

  const extraTurnHosts = String(env.TURN_BACKUP_HOSTS || "")
    .split(",")
    .map((s) => s.trim())
    .filter(Boolean);
  const iceServers = await buildTurnIceServers({
    userId: auth.user.uid,
    turnHost: env.TURN_HOST,
    turnSecret: env.TURN_CREDENTIALS,
    turnPort: env.TURN_PORT || 3478,
    turnsPort: env.TURNS_PORT || 5349,
    extraTurnHosts,
    ttlSeconds: env.TURN_TTL_SECONDS || 3600,
  });

  const fsClient = getClient(env, fetchImpl, firestoreClientOverride);
  let arrivalTriggered = false;
  if (fsClient.configured && fireArrival && roomId) {
    try {
      const settings = await fsClient.getDoc("platform_settings/runtime").catch(() => null);
      const phrase = String(body.phrase || settings?.bigBossEntryPhrase || "Attention everyone! Big Boss is coming!")
        .trim()
        .slice(0, 200);
      const audioUrl = sanitizeHttpsUrl(body.audioUrl || settings?.bigBossEntryAudioUrl || "");
      await fsClient.patchDoc(`rooms/${roomId}`, {
        bigBossArrivalNonce: Date.now(),
        bigBossArrivalPhrase: phrase,
        bigBossArrivalAudioUrl: audioUrl,
        updatedAt: new Date(),
      });
      arrivalTriggered = true;
    } catch {
      arrivalTriggered = false;
    }
  }

  await writeAudit(
    fsClient,
    env,
    auth.user,
    mode === "stealth" ? "admin_stealth_enter" : "admin_room_enter",
    roomId || roomCode,
    "",
    `Web room entry (${serverMode}, arrival=${arrivalTriggered})`,
    fetchImpl
  );

  return {
    status: 200,
    headers: auth.corsHeaders,
    json: {
      ok: true,
      roomId,
      roomCode,
      conferenceName,
      displayName,
      mode,
      serverMode,
      serverUrl,
      domain: new URL(serverUrl).host,
      token,
      ttlSeconds: jwtConfigured ? ttlSeconds : 0,
      arrivalTriggered,
      serviceAccountConfigured: fsClient.configured,
      iceServers,
    },
  };
}

// =========================================================================
// 2. USER BANS & MODERATION (POST /api/admin/user-ban)
// =========================================================================
const ALLOWED_BAN_ACTIONS = new Set([
  "ban_global",
  "unban_global",
  "restrict",
  "restore",
  "ban_room",
  "unban_room",
  "ban_device",
  "clear_device_bans",
  "clear_room_lock",
]);

export async function handleAdminUserBanRequest({
  method,
  authorizationHeader = "",
  originHeader = "",
  clientIp = "unknown",
  body = {},
  env = {},
  jwksOverride = null,
  fetchImpl = globalThis.fetch,
  firestoreClientOverride = null,
}) {
  const auth = await authorizeAdmin({
    method,
    allowedMethods: ["POST"],
    authorizationHeader,
    originHeader,
    clientIp,
    rateKey: "admin_user_ban",
    env,
    jwksOverride,
    fetchImpl,
  });
  if (auth.done) return auth.response;

  const action = String(body.action || "").trim();
  if (!ALLOWED_BAN_ACTIONS.has(action)) {
    return { status: 400, headers: auth.corsHeaders, json: { error: `Invalid ban action "${action}".` } };
  }

  const targetUid = sanitizeId(body.targetUid || "");
  const roomId = sanitizeId(body.roomId || "");
  const deviceHash = sanitizeId(body.deviceHash || "", 64);
  const reason = String(body.reason || "Super Admin moderation action").trim().slice(0, 160);

  if (["ban_global", "unban_global", "restrict", "restore", "ban_room", "unban_room", "clear_room_lock"].includes(action) && !targetUid) {
    return { status: 400, headers: auth.corsHeaders, json: { error: "Valid targetUid is required." } };
  }
  if (["ban_room", "unban_room"].includes(action) && !roomId) {
    return { status: 400, headers: auth.corsHeaders, json: { error: "Valid roomId is required for room ban actions." } };
  }
  if (["ban_device", "clear_device_bans"].includes(action) && !deviceHash) {
    return { status: 400, headers: auth.corsHeaders, json: { error: "Valid deviceHash is required for device actions." } };
  }

  const fsClient = getClient(env, fetchImpl, firestoreClientOverride);
  if (!fsClient.configured) {
    return {
      status: 503,
      headers: auth.corsHeaders,
      json: {
        ok: false,
        serviceAccountConfigured: false,
        error: "FIREBASE_SERVICE_ACCOUNT_JSON is not set on server. Use client Firestore direct moderation or add the service account env var.",
      },
    };
  }

  try {
    const now = new Date();
    const summary = { action, targetUid, roomId, deviceHash, reason };

    if (action === "ban_global") {
      await fsClient.patchDoc(`profiles/${targetUid}`, {
        accountStatus: "suspended",
        roomBanned: true,
        roomBanReason: reason,
        updatedAt: now,
      });
      if (body.banDevice && deviceHash) {
        const dev = await fsClient.getDoc(`device_registry/${deviceHash}`);
        if (dev) {
          const banned = Array.from(new Set([...(dev.bannedUids || []), targetUid]));
          await fsClient.patchDoc(`device_registry/${deviceHash}`, { bannedUids: banned, updatedAt: now });
          summary.deviceBanned = true;
        }
      }
      if (body.clearRoomLock !== false) {
        await fsClient.deleteDoc(`user_active_rooms/${targetUid}`).catch(() => false);
        summary.roomLockCleared = true;
      }
      if (roomId) {
        const room = await fsClient.getDoc(`rooms/${roomId}`);
        if (room) {
          await fsClient.patchDoc(`rooms/${roomId}`, {
            bannedUids: Array.from(new Set([...(room.bannedUids || []), targetUid])),
            memberUids: (room.memberUids || []).filter((id) => id !== targetUid),
            adminUids: (room.adminUids || []).filter((id) => id !== targetUid),
            updatedAt: now,
          });
          summary.removedFromRoom = true;
        }
      }
    } else if (action === "unban_global") {
      await fsClient.patchDoc(`profiles/${targetUid}`, {
        accountStatus: "active",
        roomBanned: false,
        roomBanReason: "",
        updatedAt: now,
      });
    } else if (action === "restrict") {
      await fsClient.patchDoc(`profiles/${targetUid}`, { accountStatus: "restricted", updatedAt: now });
    } else if (action === "restore") {
      await fsClient.patchDoc(`profiles/${targetUid}`, { accountStatus: "active", updatedAt: now });
    } else if (action === "ban_room") {
      const room = await fsClient.getDoc(`rooms/${roomId}`);
      if (!room) return { status: 404, headers: auth.corsHeaders, json: { error: "Room not found." } };
      const nextMembers = (room.memberUids || []).filter((id) => id !== targetUid);
      await fsClient.patchDoc(`rooms/${roomId}`, {
        bannedUids: Array.from(new Set([...(room.bannedUids || []), targetUid])),
        memberUids: nextMembers,
        memberCount: nextMembers.length,
        adminUids: (room.adminUids || []).filter((id) => id !== targetUid),
        updatedAt: now,
      });
    } else if (action === "unban_room") {
      const room = await fsClient.getDoc(`rooms/${roomId}`);
      if (!room) return { status: 404, headers: auth.corsHeaders, json: { error: "Room not found." } };
      await fsClient.patchDoc(`rooms/${roomId}`, {
        bannedUids: (room.bannedUids || []).filter((id) => id !== targetUid),
        updatedAt: now,
      });
    } else if (action === "ban_device") {
      const dev = await fsClient.getDoc(`device_registry/${deviceHash}`);
      if (!dev) return { status: 404, headers: auth.corsHeaders, json: { error: "Device record not found." } };
      const nextBanned = targetUid
        ? Array.from(new Set([...(dev.bannedUids || []), targetUid]))
        : Array.from(new Set([...(dev.bannedUids || []), ...(dev.accountUids || [])]));
      await fsClient.patchDoc(`device_registry/${deviceHash}`, { bannedUids: nextBanned, updatedAt: now });
      summary.bannedCount = nextBanned.length;
    } else if (action === "clear_device_bans") {
      await fsClient.patchDoc(`device_registry/${deviceHash}`, { bannedUids: [], updatedAt: now });
    } else if (action === "clear_room_lock") {
      await fsClient.deleteDoc(`user_active_rooms/${targetUid}`);
    }

    await writeAudit(fsClient, env, auth.user, `srv_${action}`, roomId, targetUid || deviceHash, reason, fetchImpl);
    return { status: 200, headers: auth.corsHeaders, json: { ok: true, serviceAccountConfigured: true, ...summary } };
  } catch (err) {
    return { status: 500, headers: auth.corsHeaders, json: { error: err?.message || "User moderation failed." } };
  }
}

// =========================================================================
// 3. GIFT ECONOMY OVERRIDES (GET & POST /api/admin/gift-economy)
// =========================================================================
function normalizeGiftEconomyConfig(raw) {
  const input = raw || {};
  const sourceGifts = Array.isArray(input.gifts) && input.gifts.length ? input.gifts : DEFAULT_GIFT_CATALOG;
  const gifts = sourceGifts.slice(0, 40).map((g) => {
    const id = sanitizeId(g.id || "", 48) || `gift_${Date.now().toString(36)}`;
    const coins = Math.max(0, Math.min(100000, Math.round(Number(g.coins) || 0)));
    const xpBonus = Math.max(0, Math.min(500, Math.round(Number(g.xpBonus) || 0)));
    return {
      id,
      name: String(g.name || id).trim().slice(0, 50),
      emoji: String(g.emoji || "🎁").trim().slice(0, 8),
      coins,
      xpBonus,
      tier: coins === 0 ? "FREE" : "PREMIUM",
      enabled: g.enabled !== false,
    };
  });
  return {
    id: "global",
    giftingEnabled: input.giftingEnabled !== false,
    globalPriceMultiplier: Math.max(0.1, Math.min(5.0, Number(input.globalPriceMultiplier) || 1.0)),
    globalXpMultiplier: Math.max(0.5, Math.min(5.0, Number(input.globalXpMultiplier) || 1.0)),
    dailyRewardCoins: Math.max(0, Math.min(5000, Math.round(Number(input.dailyRewardCoins ?? 50)))),
    promoBanner: String(input.promoBanner || "").trim().slice(0, 160),
    gifts,
  };
}

export async function handleAdminGiftEconomyRequest({
  method,
  authorizationHeader = "",
  originHeader = "",
  clientIp = "unknown",
  query = {},
  body = {},
  env = {},
  jwksOverride = null,
  fetchImpl = globalThis.fetch,
  firestoreClientOverride = null,
}) {
  const auth = await authorizeAdmin({
    method,
    allowedMethods: ["GET", "POST"],
    authorizationHeader,
    originHeader,
    clientIp,
    rateKey: "admin_gift_economy",
    env,
    jwksOverride,
    fetchImpl,
  });
  if (auth.done) return auth.response;

  const fsClient = getClient(env, fetchImpl, firestoreClientOverride);

  if (method === "GET") {
    const action = String(query.action || "config").trim();
    if (action === "config") {
      if (!fsClient.configured) {
        return {
          status: 200,
          headers: auth.corsHeaders,
          json: {
            ok: true,
            serviceAccountConfigured: false,
            config: DEFAULT_GIFT_ECONOMY_CONFIG,
            note: "Set FIREBASE_SERVICE_ACCOUNT_JSON to persist economy overrides and read private user wallets.",
          },
        };
      }
      try {
        const stored = await fsClient.getDoc("gift_economy_config/global");
        return {
          status: 200,
          headers: auth.corsHeaders,
          json: {
            ok: true,
            serviceAccountConfigured: true,
            config: stored ? normalizeGiftEconomyConfig(stored) : DEFAULT_GIFT_ECONOMY_CONFIG,
          },
        };
      } catch (err) {
        return { status: 500, headers: auth.corsHeaders, json: { error: err?.message || "Could not load gift economy config." } };
      }
    }

    if (action === "wallet") {
      const userId = sanitizeId(query.userId || "");
      if (!userId) {
        return { status: 400, headers: auth.corsHeaders, json: { error: "Valid userId query parameter is required." } };
      }
      if (!fsClient.configured) {
        return {
          status: 503,
          headers: auth.corsHeaders,
          json: {
            ok: false,
            serviceAccountConfigured: false,
            error: "FIREBASE_SERVICE_ACCOUNT_JSON is required to inspect private user wallets server-side.",
          },
        };
      }
      try {
        const [wallet, txList] = await Promise.all([
          fsClient.getDoc(`users/${userId}/private/wallet`),
          fsClient.listCollection(`users/${userId}/wallet_transactions`, 25),
        ]);
        const sortedTx = txList
          .sort((a, b) => String(b.createdAt || "").localeCompare(String(a.createdAt || "")))
          .slice(0, 20);
        return {
          status: 200,
          headers: auth.corsHeaders,
          json: {
            ok: true,
            serviceAccountConfigured: true,
            userId,
            wallet: wallet || { userId, coinBalance: 0, totalSpentCoins: 0, missing: true },
            transactions: sortedTx,
          },
        };
      } catch (err) {
        return { status: 500, headers: auth.corsHeaders, json: { error: err?.message || "Wallet lookup failed." } };
      }
    }

    return { status: 400, headers: auth.corsHeaders, json: { error: `Unknown GET action "${action}".` } };
  }

  // POST overrides require service account
  if (!fsClient.configured) {
    return {
      status: 503,
      headers: auth.corsHeaders,
      json: {
        ok: false,
        serviceAccountConfigured: false,
        error: "FIREBASE_SERVICE_ACCOUNT_JSON is not configured on this server. Add it to Vercel/Railway env vars to enable privileged wallet & economy overrides.",
      },
    };
  }

  const action = String(body.action || "").trim();

  if (action === "adjust_coins") {
    const userId = sanitizeId(body.userId || "");
    const mode = String(body.mode || "grant").trim();
    const amount = Math.round(Number(body.amount));
    const reason = String(body.reason || "").trim().slice(0, 120);

    if (!userId) return { status: 400, headers: auth.corsHeaders, json: { error: "Valid userId is required." } };
    if (!["grant", "deduct", "set"].includes(mode)) {
      return { status: 400, headers: auth.corsHeaders, json: { error: "mode must be grant, deduct, or set." } };
    }
    if (!Number.isFinite(amount) || amount < 0 || amount > 1_000_000) {
      return { status: 400, headers: auth.corsHeaders, json: { error: "amount must be between 0 and 1,000,000." } };
    }
    if (reason.length < 3) {
      return { status: 400, headers: auth.corsHeaders, json: { error: "Provide an audit reason (min 3 characters)." } };
    }

    try {
      const existing = await fsClient.getDoc(`users/${userId}/private/wallet`);
      const prevBalance = Number(existing?.coinBalance || 0);
      const totalSpent = Number(existing?.totalSpentCoins || 0);
      const createdAtVal = existing?.createdAt ? { __timestampIso: existing.createdAt } : new Date();

      let nextBalance = prevBalance;
      if (mode === "grant") nextBalance = Math.min(10_000_000, prevBalance + amount);
      else if (mode === "deduct") {
        if (prevBalance - amount < 0) {
          return {
            status: 409,
            headers: auth.corsHeaders,
            json: { error: `Cannot deduct ${amount} coins from balance ${prevBalance}.` },
          };
        }
        nextBalance = prevBalance - amount;
      } else {
        nextBalance = Math.min(10_000_000, amount);
      }

      const delta = nextBalance - prevBalance;
      const now = new Date();
      const txId = randomId("wtx");
      const logId = randomId("aud");

      await fsClient.commitWrites([
        {
          update: {
            name: fsClient.fullDocName(`users/${userId}/private/wallet`),
            fields: toFirestoreFields({
              userId,
              coinBalance: nextBalance,
              totalSpentCoins: totalSpent,
              createdAt: createdAtVal,
              updatedAt: now,
            }),
          },
        },
        {
          update: {
            name: fsClient.fullDocName(`users/${userId}/wallet_transactions/${txId}`),
            fields: toFirestoreFields({
              userId,
              txType: delta >= 0 ? "reward" : "gift_sent",
              amount: Math.max(-100000, Math.min(100000, delta)),
              description: `BIG BOSS: ${reason}`.slice(0, 120),
              createdAt: now,
            }),
          },
        },
        {
          update: {
            name: fsClient.fullDocName(`audit_logs/${logId}`),
            fields: toFirestoreFields({
              actorId: auth.user.uid,
              actorEmail: String(auth.user.email || "").trim().toLowerCase(),
              targetId: userId,
              roomId: "",
              action: `wallet_${mode}_coins`,
              reason: `${prevBalance} -> ${nextBalance} (${delta >= 0 ? "+" : ""}${delta}) · ${reason}`.slice(0, 200),
              createdAt: now,
            }),
          },
        },
      ]);

      await logAdminActionToSupabase({
        supabaseUrl: env.SUPABASE_URL,
        supabaseServiceKey: env.SUPABASE_SERVICE_ROLE_KEY,
        actorUid: auth.user.uid,
        actorEmail: auth.user.email,
        action: `wallet_${mode}_coins`,
        targetId: userId,
        reason: `${prevBalance} -> ${nextBalance} · ${reason}`,
        fetchImpl,
      }).catch(() => {});

      return {
        status: 200,
        headers: auth.corsHeaders,
        json: {
          ok: true,
          userId,
          previousBalance: prevBalance,
          newBalance: nextBalance,
          delta,
          transactionId: txId,
        },
      };
    } catch (err) {
      return { status: 500, headers: auth.corsHeaders, json: { error: err?.message || "Coin adjustment failed." } };
    }
  }

  if (action === "update_config") {
    try {
      const normalized = normalizeGiftEconomyConfig(body.config);
      await fsClient.patchDoc("gift_economy_config/global", {
        ...normalized,
        updatedBy: String(auth.user.email || "").trim().toLowerCase(),
        updatedAt: new Date(),
      });
      await writeAudit(
        fsClient,
        env,
        auth.user,
        "gift_economy_updated",
        "",
        "global",
        `gifting=${normalized.giftingEnabled}, priceX=${normalized.globalPriceMultiplier}, xpX=${normalized.globalXpMultiplier}`,
        fetchImpl
      );
      return { status: 200, headers: auth.corsHeaders, json: { ok: true, config: normalized } };
    } catch (err) {
      return { status: 500, headers: auth.corsHeaders, json: { error: err?.message || "Failed to update gift economy config." } };
    }
  }

  return { status: 400, headers: auth.corsHeaders, json: { error: `Unknown POST action "${action}".` } };
}

// =========================================================================
// 4. LIVE JITSI ROOM MONITORING (GET & POST /api/admin/jitsi-monitor)
// =========================================================================
export async function handleAdminJitsiMonitorRequest({
  method,
  authorizationHeader = "",
  originHeader = "",
  clientIp = "unknown",
  body = {},
  env = {},
  jwksOverride = null,
  fetchImpl = globalThis.fetch,
  firestoreClientOverride = null,
}) {
  const auth = await authorizeAdmin({
    method,
    allowedMethods: ["GET", "POST"],
    authorizationHeader,
    originHeader,
    clientIp,
    rateKey: "admin_jitsi_monitor",
    env,
    jwksOverride,
    fetchImpl,
  });
  if (auth.done) return auth.response;

  const domain = String(env.JITSI_DOMAIN || DEFAULT_JITSI_DOMAIN)
    .trim()
    .replace(/^https?:\/\//, "")
    .replace(/\/+$/, "");
  const jwtConfigured = String(env.JITSI_JWT_SECRET || "").length >= 16;
  const colibriUrl = sanitizeHttpsUrl(env.JITSI_COLIBRI_STATS_URL || "");

  if (method === "POST") {
    if (body.action === "issue_observer_token") {
      const roomCode = String(body.roomCode || body.roomId || "").trim();
      if (!roomCode) {
        return { status: 400, headers: auth.corsHeaders, json: { error: "roomCode is required." } };
      }
      const conferenceName = `vdaa-room-${sanitizeRoomSlug(roomCode)}`;
      let token = "";
      let serverUrl = COMMUNITY_JITSI_ORIGIN;
      let serverMode = "community_fallback";
      if (jwtConfigured) {
        token = await signJitsiJwt({
          secret: env.JITSI_JWT_SECRET,
          appId: env.JITSI_JWT_APP_ID || DEFAULT_JITSI_APP_ID,
          domain,
          userId: auth.user.uid,
          username: "Voktalk_Monitor",
          roomName: conferenceName,
          role: "safety_admin",
          ttlSeconds: 900,
        });
        serverUrl = `https://${domain}`;
        serverMode = "self_hosted_jwt";
      }
      return {
        status: 200,
        headers: auth.corsHeaders,
        json: { ok: true, conferenceName, serverUrl, serverMode, token },
      };
    }
    return { status: 400, headers: auth.corsHeaders, json: { error: "Unknown monitor action." } };
  }

  const fsClient = getClient(env, fetchImpl, firestoreClientOverride);
  let bridgeStats = { configured: Boolean(colibriUrl), reachable: false, data: null };
  if (colibriUrl) {
    try {
      const controller = new AbortController();
      const timer = setTimeout(() => controller.abort(), 4000);
      const resp = await fetchImpl(colibriUrl, { signal: controller.signal, headers: { Accept: "application/json" } });
      clearTimeout(timer);
      if (resp.ok) {
        const json = await resp.json();
        bridgeStats = {
          configured: true,
          reachable: true,
          data: {
            conferences: Number(json.conferences ?? json.conference_count ?? 0),
            participants: Number(json.participants ?? json.participant_count ?? 0),
            bitRateDownload: Number(json.bit_rate_download ?? 0),
            bitRateUpload: Number(json.bit_rate_upload ?? 0),
            cpuUsage: Number(json.cpu_usage ?? 0),
          },
        };
      }
    } catch {
      bridgeStats = { configured: true, reachable: false, data: null };
    }
  }

  let roomSummary = null;
  if (fsClient.configured) {
    try {
      const rooms = await fsClient.listCollection("rooms", 150);
      const activeRooms = rooms.filter((r) => r.status === "active" || r.status === "locked");
      const staleRooms = activeRooms.filter((r) => (Number(r.memberCount) || 0) === 0);
      const providerBreakdown = { JITSI: 0, LIVEKIT: 0, AGORA: 0 };
      activeRooms.forEach((r) => {
        const p = String(r.voiceProvider || "JITSI").toUpperCase();
        providerBreakdown[p] = (providerBreakdown[p] || 0) + 1;
      });
      roomSummary = {
        totalRooms: rooms.length,
        activeCount: rooms.filter((r) => r.status === "active").length,
        lockedCount: rooms.filter((r) => r.status === "locked").length,
        suspendedCount: rooms.filter((r) => r.status === "suspended").length,
        takeoverCount: activeRooms.filter((r) => r.bigBossTakeoverActive === true).length,
        totalListeners: activeRooms.reduce((sum, r) => sum + (Number(r.memberCount) || 0), 0),
        totalSpeakers: activeRooms.reduce((sum, r) => sum + (Number(r.speakerCount) || 0), 0),
        staleCount: staleRooms.length,
        providerBreakdown,
        rooms: activeRooms.slice(0, 60).map((r) => ({
          id: r.id,
          roomCode: r.roomCode || r.id,
          title: r.title || "Untitled Room",
          ownerUsername: r.ownerUsername || "—",
          status: r.status || "active",
          visibility: r.visibility || "public",
          voiceProvider: r.voiceProvider || "JITSI",
          memberCount: Number(r.memberCount) || 0,
          speakerCount: Number(r.speakerCount) || 0,
          bigBossTakeoverActive: Boolean(r.bigBossTakeoverActive),
          conferenceName: `vdaa-room-${sanitizeRoomSlug(r.roomCode || r.id)}`,
        })),
      };
    } catch {
      roomSummary = null;
    }
  }

  return {
    status: 200,
    headers: auth.corsHeaders,
    json: {
      ok: true,
      checkedAt: new Date().toISOString(),
      jitsiDomain: jwtConfigured ? domain : "meet.ffmuc.net",
      jwtConfigured,
      turnConfigured: Boolean(env.TURN_HOST && env.TURN_CREDENTIALS),
      serviceAccountConfigured: fsClient.configured,
      bridgeStats,
      voiceQuota: getVoiceQuotaSnapshot(env),
      roomSummary,
    },
  };
}

// =========================================================================
// 5. TELEMETRY & AUDIT MIRROR (Vercel + Railway parity)
// =========================================================================
export async function handleAdminTelemetryRequest({
  method,
  authorizationHeader = "",
  originHeader = "",
  clientIp = "unknown",
  query = {},
  env = {},
  startedAtMs = Date.now(),
  jwksOverride = null,
  fetchImpl = globalThis.fetch,
}) {
  const auth = await authorizeAdmin({
    method,
    allowedMethods: ["GET"],
    authorizationHeader,
    originHeader,
    clientIp,
    rateKey: "admin_telemetry",
    env,
    jwksOverride,
    fetchImpl,
  });
  if (auth.done) return auth.response;

  const telemetry = await fetchSupabaseTelemetry({
    supabaseUrl: env.SUPABASE_URL,
    supabaseServiceKey: env.SUPABASE_SERVICE_ROLE_KEY,
    limit: query.limit || 25,
    fetchImpl,
  });
  const voiceQuota = getVoiceQuotaSnapshot(env);

  return {
    status: 200,
    headers: auth.corsHeaders,
    json: {
      ...telemetry,
      voiceQuota,
      service: {
        ok: true,
        uptimeSeconds: Math.floor((Date.now() - startedAtMs) / 1000),
        jitsiDomain: env.JITSI_DOMAIN || DEFAULT_JITSI_DOMAIN,
        firebaseProjectId: env.FIREBASE_PROJECT_ID || DEFAULT_FIREBASE_PROJECT_ID,
        firestoreDatabaseId: env.FIRESTORE_DATABASE_ID || DEFAULT_FIRESTORE_DATABASE_ID,
        jitsiJwtConfigured: String(env.JITSI_JWT_SECRET || "").length >= 16,
        turnConfigured: Boolean(env.TURN_HOST && env.TURN_CREDENTIALS),
        serviceAccountConfigured: isServiceAccountConfigured(env),
        supabaseConfigured: Boolean(env.SUPABASE_URL && env.SUPABASE_SERVICE_ROLE_KEY),
        voiceQuota,
      },
    },
  };
}

export async function handleAdminAuditMirrorRequest({
  method,
  authorizationHeader = "",
  originHeader = "",
  clientIp = "unknown",
  body = {},
  env = {},
  jwksOverride = null,
  fetchImpl = globalThis.fetch,
}) {
  const auth = await authorizeAdmin({
    method,
    allowedMethods: ["POST"],
    authorizationHeader,
    originHeader,
    clientIp,
    rateKey: "admin_audit_mirror",
    env,
    jwksOverride,
    fetchImpl,
  });
  if (auth.done) return auth.response;

  const action = String(body.action || "").trim();
  if (!/^[a-z0-9_:-]{2,80}$/i.test(action)) {
    return { status: 400, headers: auth.corsHeaders, json: { error: "Invalid action identifier." } };
  }
  const result = await logAdminActionToSupabase({
    supabaseUrl: env.SUPABASE_URL,
    supabaseServiceKey: env.SUPABASE_SERVICE_ROLE_KEY,
    actorUid: auth.user.uid,
    actorEmail: auth.user.email,
    action,
    roomId: body.roomId || "",
    targetId: body.targetId || "",
    reason: body.reason || "",
    fetchImpl,
  });
  return { status: 200, headers: auth.corsHeaders, json: result };
}
