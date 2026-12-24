import http from "node:http";
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import {
  buildCorsHeaders,
  checkRateLimit,
  getPublicAdminConfig,
  handleTokenRequest,
  handleTurnCredentialsRequest,
  verifySuperAdminRequest,
} from "./lib/jwt-core.mjs";
import {
  handleVoiceTokenRequest,
  handleVoiceUsageRequest,
} from "./lib/voice-router.mjs";
import {
  handleAdminAuditMirrorRequest,
  handleAdminGiftEconomyRequest,
  handleAdminJitsiMonitorRequest,
  handleAdminRoomEntryRequest,
  handleAdminTelemetryRequest,
  handleAdminUserBanRequest,
} from "./lib/admin-handlers.mjs";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const PORT = parseInt(process.env.PORT || "8080", 10);
const STARTED_AT_MS = Date.now();

const PUBLIC_ADMIN = path.join(__dirname, "public", "admin.html");

// Resolve Google Play legal pages whether built via root Dockerfile (./legal) or monorepo Nixpacks (../../public)
function resolveLegalFile(filename) {
  const candidates = [
    path.join(__dirname, "legal", filename),
    path.resolve(__dirname, "..", "..", "public", filename),
  ];
  for (const candidate of candidates) {
    if (fs.existsSync(candidate)) return candidate;
  }
  return null;
}

const LEGAL_ROUTES = new Map([
  ["/privacy", { file: "privacy.html", contentType: "text/html; charset=utf-8" }],
  ["/privacy.html", { file: "privacy.html", contentType: "text/html; charset=utf-8" }],
  ["/terms", { file: "terms.html", contentType: "text/html; charset=utf-8" }],
  ["/terms.html", { file: "terms.html", contentType: "text/html; charset=utf-8" }],
  ["/delete-account", { file: "delete-account.html", contentType: "text/html; charset=utf-8" }],
  ["/delete-account.html", { file: "delete-account.html", contentType: "text/html; charset=utf-8" }],
  ["/app-ads.txt", { file: "app-ads.txt", contentType: "text/plain; charset=utf-8" }],
]);

function getClientIp(req) {
  const forwarded = String(req.headers["x-forwarded-for"] || "").split(",")[0].trim();
  return forwarded || req.socket?.remoteAddress || "unknown";
}

function readJsonBody(req) {
  return new Promise((resolve, reject) => {
    let data = "";
    req.on("data", (chunk) => {
      data += chunk;
      if (data.length > 32 * 1024) {
        reject(new Error("Payload too large"));
        req.destroy();
      }
    });
    req.on("end", () => {
      if (!data.trim()) {
        resolve({});
        return;
      }
      try {
        const parsed = JSON.parse(data);
        if (parsed === null || typeof parsed !== "object" || Array.isArray(parsed)) {
          reject(new Error("JSON body must be an object"));
          return;
        }
        resolve(parsed);
      } catch {
        reject(new Error("Invalid JSON body"));
      }
    });
    req.on("error", reject);
  });
}

function sendJson(res, status, payload, extraHeaders = {}) {
  res.writeHead(status, {
    "Content-Type": "application/json; charset=utf-8",
    ...extraHeaders,
  });
  res.end(payload === null ? undefined : JSON.stringify(payload));
}

const server = http.createServer(async (req, res) => {
  const url = new URL(req.url || "/", `http://${req.headers.host || "localhost"}`);
  const originHeader = req.headers.origin || "";
  const corsHeaders = buildCorsHeaders(originHeader, process.env);
  const clientIp = getClientIp(req);

  if (req.method === "OPTIONS") {
    res.writeHead(204, corsHeaders);
    res.end();
    return;
  }

  // 1. Minimal Public Healthcheck (no internal project/DB/host metadata exposed publicly)
  if (url.pathname === "/health" || url.pathname === "/api/health") {
    sendJson(
      res,
      200,
      {
        ok: true,
        status: "healthy",
      },
      corsHeaders
    );
    return;
  }

  // 2. Minimal Public Firebase Bootstrap Config for Vercel Super Admin Console
  if (url.pathname === "/api/admin-config" && req.method === "GET") {
    sendJson(res, 200, getPublicAdminConfig(process.env), corsHeaders);
    return;
  }

  // 2b. Server-Side Super Admin Authorization Verification (keeps admin allowlist off frontend)
  if ((url.pathname === "/api/admin/verify" || url.pathname === "/api/admin-verify") && req.method === "POST") {
    const rate = checkRateLimit(`admin:${clientIp}`, 60);
    if (!rate.allowed) {
      sendJson(res, 429, { authorized: false, error: "Rate limit exceeded." }, corsHeaders);
      return;
    }
    const authCheck = await verifySuperAdminRequest({
      authorizationHeader: req.headers.authorization || "",
      env: process.env,
    });
    if (!authCheck.ok) {
      sendJson(res, authCheck.status, { authorized: false, error: "Access denied." }, corsHeaders);
      return;
    }
    sendJson(
      res,
      200,
      {
        authorized: true,
        uid: authCheck.user.uid,
        email: authCheck.user.email,
      },
      corsHeaders
    );
    return;
  }

  // 3. Jitsi HS256 JWT + Optional CoTURN ICE Credential Issuer (Android + Web clients)
  if (url.pathname === "/api/jitsi-token") {
    let body = {};
    if (req.method === "POST") {
      try {
        body = await readJsonBody(req);
      } catch (err) {
        sendJson(res, 400, { error: err.message }, corsHeaders);
        return;
      }
    }

    const result = await handleTokenRequest({
      method: req.method || "GET",
      authorizationHeader: req.headers.authorization || "",
      originHeader,
      clientIp,
      body,
      env: process.env,
    });
    sendJson(res, result.status, result.json, result.headers);
    return;
  }

  // 3a. Dynamic HMAC-SHA1 CoTURN Credentials Endpoint (Jio & Airtel NAT Traversal)
  if (url.pathname === "/api/turn-credentials" || url.pathname === "/api/coturn-credentials") {
    let body = {};
    if (req.method === "POST") {
      try {
        body = await readJsonBody(req);
      } catch (err) {
        sendJson(res, 400, { error: err.message }, corsHeaders);
        return;
      }
    }
    const result = await handleTurnCredentialsRequest({
      method: req.method || "GET",
      authorizationHeader: req.headers.authorization || "",
      originHeader,
      clientIp,
      body,
      query: {
        ttlSeconds: url.searchParams.get("ttlSeconds") || undefined,
        carrier: url.searchParams.get("carrier") || undefined,
      },
      env: process.env,
    });
    sendJson(res, result.status, result.json, result.headers);
    return;
  }

  // 3b. Phase 4 Multi-Provider Cascading Voice Quota Router (LiveKit -> Agora -> Jitsi)
  if (url.pathname === "/api/voice-token") {
    let body = {};
    if (req.method === "POST") {
      try {
        body = await readJsonBody(req);
      } catch (err) {
        sendJson(res, 400, { error: err.message }, corsHeaders);
        return;
      }
    }
    const result = await handleVoiceTokenRequest({
      method: req.method || "GET",
      authorizationHeader: req.headers.authorization || "",
      originHeader,
      clientIp,
      body,
      env: process.env,
    });
    sendJson(res, result.status, result.json, result.headers);
    return;
  }

  // 3c. Voice Session Minutes Usage Telemetry Reporter
  if (url.pathname === "/api/voice-usage") {
    let body = {};
    if (req.method === "POST") {
      try {
        body = await readJsonBody(req);
      } catch (err) {
        sendJson(res, 400, { error: err.message }, corsHeaders);
        return;
      }
    }
    const result = await handleVoiceUsageRequest({
      method: req.method || "GET",
      authorizationHeader: req.headers.authorization || "",
      originHeader,
      clientIp,
      body,
      env: process.env,
    });
    sendJson(res, result.status, result.json, result.headers);
    return;
  }

  // 4. Verified Super Admin Telemetry Reader (Vercel -> Railway -> Supabase)
  if (url.pathname === "/api/admin/telemetry") {
    const result = await handleAdminTelemetryRequest({
      method: req.method || "GET",
      authorizationHeader: req.headers.authorization || "",
      originHeader,
      clientIp,
      query: { limit: url.searchParams.get("limit") || "25" },
      env: process.env,
      startedAtMs: STARTED_AT_MS,
    });
    sendJson(res, result.status, result.json, result.headers);
    return;
  }

  // 4a. Real-time Super Admin Room Entry (JWT + CoTURN + arrival trigger + audit)
  if (url.pathname === "/api/admin/room-entry") {
    let body = {};
    if (req.method === "POST") {
      try {
        body = await readJsonBody(req);
      } catch (err) {
        sendJson(res, 400, { error: err.message }, corsHeaders);
        return;
      }
    }
    const result = await handleAdminRoomEntryRequest({
      method: req.method || "GET",
      authorizationHeader: req.headers.authorization || "",
      originHeader,
      clientIp,
      body,
      env: process.env,
    });
    sendJson(res, result.status, result.json, result.headers);
    return;
  }

  // 4b. Server-side Super Admin User / Room / Device Bans
  if (url.pathname === "/api/admin/user-ban") {
    let body = {};
    if (req.method === "POST") {
      try {
        body = await readJsonBody(req);
      } catch (err) {
        sendJson(res, 400, { error: err.message }, corsHeaders);
        return;
      }
    }
    const result = await handleAdminUserBanRequest({
      method: req.method || "GET",
      authorizationHeader: req.headers.authorization || "",
      originHeader,
      clientIp,
      body,
      env: process.env,
    });
    sendJson(res, result.status, result.json, result.headers);
    return;
  }

  // 4c. Privileged Gift Economy & Private Wallet Overrides
  if (url.pathname === "/api/admin/gift-economy") {
    let body = {};
    if (req.method === "POST") {
      try {
        body = await readJsonBody(req);
      } catch (err) {
        sendJson(res, 400, { error: err.message }, corsHeaders);
        return;
      }
    }
    const result = await handleAdminGiftEconomyRequest({
      method: req.method || "GET",
      authorizationHeader: req.headers.authorization || "",
      originHeader,
      clientIp,
      query: {
        action: url.searchParams.get("action") || "config",
        userId: url.searchParams.get("userId") || "",
      },
      body,
      env: process.env,
    });
    sendJson(res, result.status, result.json, result.headers);
    return;
  }

  // 4d. Live Jitsi Room Monitoring & Observer Token Issuer
  if (url.pathname === "/api/admin/jitsi-monitor") {
    let body = {};
    if (req.method === "POST") {
      try {
        body = await readJsonBody(req);
      } catch (err) {
        sendJson(res, 400, { error: err.message }, corsHeaders);
        return;
      }
    }
    const result = await handleAdminJitsiMonitorRequest({
      method: req.method || "GET",
      authorizationHeader: req.headers.authorization || "",
      originHeader,
      clientIp,
      body,
      env: process.env,
    });
    sendJson(res, result.status, result.json, result.headers);
    return;
  }

  // 5. Verified Super Admin Action Mirror to Supabase Postgres (optional dual-write from Vercel)
  if (url.pathname === "/api/admin/audit-mirror") {
    let body = {};
    if (req.method === "POST") {
      try {
        body = await readJsonBody(req);
      } catch (err) {
        sendJson(res, 400, { error: err.message }, corsHeaders);
        return;
      }
    }
    const result = await handleAdminAuditMirrorRequest({
      method: req.method || "GET",
      authorizationHeader: req.headers.authorization || "",
      originHeader,
      clientIp,
      body,
      env: process.env,
    });
    sendJson(res, result.status, result.json, result.headers);
    return;
  }

  // 6. Super Admin Web Console (hosted on Vercel by default; opt-in on Railway via SERVE_ADMIN_UI=true)
  if (process.env.SERVE_ADMIN_UI === "true") {
    const adminAssets = new Map([
      ["/admin", { file: "admin.html", type: "text/html; charset=utf-8" }],
      ["/admin.html", { file: "admin.html", type: "text/html; charset=utf-8" }],
      ["/admin.css", { file: "admin.css", type: "text/css; charset=utf-8" }],
      ["/admin-core.js", { file: "admin-core.js", type: "text/javascript; charset=utf-8" }],
      ["/admin-app.js", { file: "admin-app.js", type: "text/javascript; charset=utf-8" }],
      ["/admin-learn.js", { file: "admin-learn.js", type: "text/javascript; charset=utf-8" }],
      ["/admin-economy.js", { file: "admin-economy.js", type: "text/javascript; charset=utf-8" }],
      ["/admin-room-console.js", { file: "admin-room-console.js", type: "text/javascript; charset=utf-8" }],
      ["/learn-seed/vocab.json", { file: "learn-seed/vocab.json", type: "application/json; charset=utf-8" }],
      ["/learn-seed/grammar.json", { file: "learn-seed/grammar.json", type: "application/json; charset=utf-8" }],
      ["/learn-seed/intellectual.json", { file: "learn-seed/intellectual.json", type: "application/json; charset=utf-8" }],
      ["/learn-seed/sanatan.json", { file: "learn-seed/sanatan.json", type: "application/json; charset=utf-8" }],
      ["/learn-seed/questions.json", { file: "learn-seed/questions.json", type: "application/json; charset=utf-8" }],
      ["/learn-seed/sources.json", { file: "learn-seed/sources.json", type: "application/json; charset=utf-8" }],
    ]);
    const asset = adminAssets.get(url.pathname);
    if (asset) {
      const assetPath = path.join(path.dirname(PUBLIC_ADMIN), asset.file);
      if (fs.existsSync(assetPath)) {
        const body = fs.readFileSync(assetPath, "utf8");
        res.writeHead(200, {
          "Content-Type": asset.type,
          "X-Content-Type-Options": "nosniff",
          "Cache-Control": "no-store",
        });
        res.end(body);
        return;
      }
    }
  }

  // 7. Google Play Legal Pages & AdMob app-ads.txt
  const legalRoute = LEGAL_ROUTES.get(url.pathname);
  if (legalRoute) {
    const resolvedPath = resolveLegalFile(legalRoute.file);
    if (resolvedPath) {
      const content = fs.readFileSync(resolvedPath, "utf8");
      res.writeHead(200, {
        "Content-Type": legalRoute.contentType,
        "X-Content-Type-Options": "nosniff",
        "Cache-Control": "public, max-age=300",
      });
      res.end(content);
      return;
    }
  }

  // 8. Backend API Root Status (clean JSON so Railway is unmistakably the Backend API)
  if (url.pathname === "/") {
    sendJson(
      res,
      200,
      {
        ok: true,
        service: "voktalk-backend-api",
        status: "healthy",
      },
      corsHeaders
    );
    return;
  }

  sendJson(res, 404, { error: "Not found" }, corsHeaders);
});

server.listen(PORT, "0.0.0.0", () => {
  console.log(`Voktalk Railway Backend listening on http://0.0.0.0:${PORT}`);
});

function shutdown(signal) {
  console.log(`Received ${signal}; closing Voktalk backend cleanly...`);
  server.close(() => process.exit(0));
  setTimeout(() => process.exit(1), 8000).unref();
}

process.on("SIGTERM", () => shutdown("SIGTERM"));
process.on("SIGINT", () => shutdown("SIGINT"));
