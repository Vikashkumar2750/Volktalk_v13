// Supabase Edge Function (Deno runtime)
// Deploy with: supabase functions deploy jitsi-token --no-verify-jwt
// (This function verifies Firebase Auth ID Tokens directly via Google's official JWKS.)

const GOOGLE_JWKS_URL =
  "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com";

const encoder = new TextEncoder();
const decoder = new TextDecoder();

const CORS_HEADERS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type, Authorization, apikey",
};

function base64UrlEncode(input: string | ArrayBuffer): string {
  const bytes = typeof input === "string" ? encoder.encode(input) : new Uint8Array(input);
  let binary = "";
  for (let i = 0; i < bytes.length; i += 1) {
    binary += String.fromCharCode(bytes[i]);
  }
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/g, "");
}

function base64UrlDecodeToBytes(str: string): Uint8Array {
  const padded = str.replace(/-/g, "+").replace(/_/g, "/") + "===".slice((str.length + 3) % 4);
  const binary = atob(padded);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i += 1) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes;
}

async function verifyFirebaseIdToken(idToken: string, expectedProjectId: string) {
  const parts = idToken.split(".");
  if (parts.length !== 3) throw new Error("Malformed Firebase JWT.");
  const header = JSON.parse(decoder.decode(base64UrlDecodeToBytes(parts[0])));
  const payload = JSON.parse(decoder.decode(base64UrlDecodeToBytes(parts[1])));
  const signatureBytes = base64UrlDecodeToBytes(parts[2]);
  const signingInput = `${parts[0]}.${parts[1]}`;

  if (header.alg !== "RS256" || !header.kid) {
    throw new Error("Unsupported Firebase token header.");
  }

  const jwksResp = await fetch(GOOGLE_JWKS_URL);
  if (!jwksResp.ok) throw new Error("Unable to load Google public JWKS.");
  const { keys = [] } = await jwksResp.json();
  const jwk = keys.find((k: { kid?: string }) => k.kid === header.kid);
  if (!jwk) throw new Error("Signing key not found.");

  const key = await crypto.subtle.importKey(
    "jwk",
    jwk,
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["verify"]
  );
  const valid = await crypto.subtle.verify(
    "RSASSA-PKCS1-v1_5",
    key,
    signatureBytes,
    encoder.encode(signingInput)
  );
  if (!valid) throw new Error("Invalid Firebase token signature.");

  const now = Math.floor(Date.now() / 1000);
  if (payload.aud !== expectedProjectId || payload.iss !== `https://securetoken.google.com/${expectedProjectId}`) {
    throw new Error("Firebase project/issuer mismatch.");
  }
  if (!payload.sub || typeof payload.exp !== "number" || payload.exp <= now) {
    throw new Error("Firebase token expired or missing UID.");
  }

  return {
    uid: String(payload.sub),
    email: String(payload.email || ""),
    emailVerified: payload.email_verified === true,
    name: String(payload.name || ""),
  };
}

async function signJitsiJwt(params: {
  secret: string;
  appId: string;
  domain: string;
  userId: string;
  username: string;
  roomName: string;
  role: string;
}) {
  const isModerator = params.role === "owner" || params.role === "safety_admin";
  const now = Math.floor(Date.now() / 1000);
  const header = base64UrlEncode(JSON.stringify({ alg: "HS256", typ: "JWT" }));
  const payload = base64UrlEncode(
    JSON.stringify({
      aud: params.appId,
      iss: params.appId,
      sub: params.domain,
      room: params.roomName,
      moderator: isModerator,
      iat: now,
      nbf: now - 5,
      exp: now + 600,
      context: {
        user: {
          id: params.userId,
          name: params.username.slice(0, 50),
          moderator: isModerator,
        },
        features: {
          recording: false,
          livestreaming: false,
          "outbound-call": false,
        },
      },
    })
  );
  const signingInput = `${header}.${payload}`;
  const key = await crypto.subtle.importKey(
    "raw",
    encoder.encode(params.secret),
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["sign"]
  );
  const sig = await crypto.subtle.sign("HMAC", key, encoder.encode(signingInput));
  return `${signingInput}.${base64UrlEncode(sig)}`;
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") {
    return new Response(null, { status: 204, headers: CORS_HEADERS });
  }
  if (req.method === "GET") {
    return new Response(
      JSON.stringify({
        ok: true,
        status: "healthy",
      }),
      { status: 200, headers: { "Content-Type": "application/json", ...CORS_HEADERS } }
    );
  }
  if (req.method !== "POST") {
    return new Response(JSON.stringify({ error: "Method not allowed" }), {
      status: 405,
      headers: { "Content-Type": "application/json", ...CORS_HEADERS },
    });
  }

  const secret = Deno.env.get("JITSI_JWT_SECRET") || "";
  const appId = Deno.env.get("JITSI_JWT_APP_ID") || "vdaa_talk";
  const domain = Deno.env.get("JITSI_DOMAIN") || "meet.vdaatalk.com";
  const projectId = Deno.env.get("FIREBASE_PROJECT_ID") || "gen-lang-client-0098159683";
  const adminEmails = (Deno.env.get("SAFETY_ADMIN_EMAILS") || Deno.env.get("SAFETY_ADMIN_EMAIL") || "smuserd3@gmail.com,smuserd31@gmail.com")
    .split(/[,/\s;]+/)
    .map((e) => e.trim().toLowerCase())
    .filter(Boolean);

  if (!secret || secret.length < 16) {
    return new Response(JSON.stringify({ error: "JITSI_JWT_SECRET not configured." }), {
      status: 500,
      headers: { "Content-Type": "application/json", ...CORS_HEADERS },
    });
  }

  const authHeader = req.headers.get("authorization") || "";
  const bearer = authHeader.match(/^Bearer\s+(.+)$/i)?.[1]?.trim();
  if (!bearer) {
    return new Response(JSON.stringify({ error: "Missing Authorization Bearer token." }), {
      status: 401,
      headers: { "Content-Type": "application/json", ...CORS_HEADERS },
    });
  }

  try {
    const user = await verifyFirebaseIdToken(bearer, projectId);
    const body = await req.json();
    const roomName = String(body?.roomName || "").trim();
    if (!/^[A-Za-z0-9_-]{3,80}$/.test(roomName)) {
      return new Response(JSON.stringify({ error: "Invalid roomName format." }), {
        status: 400,
        headers: { "Content-Type": "application/json", ...CORS_HEADERS },
      });
    }

    const allowedRoles = new Set(["listener", "speaker", "room_admin", "owner", "safety_admin"]);
    let role = allowedRoles.has(body?.role) ? body.role : "listener";
    if (role === "safety_admin" && (!user.emailVerified || !adminEmails.includes(user.email.toLowerCase()))) {
      role = "speaker";
    }

    const token = await signJitsiJwt({
      secret,
      appId,
      domain,
      userId: user.uid,
      username: String(body?.displayName || user.name || "Vdaa_Speaker"),
      roomName,
      role,
    });

    // Optional audit insert into Supabase Postgres when SUPABASE_URL + SUPABASE_SERVICE_ROLE_KEY are set
    const sbUrl = Deno.env.get("SUPABASE_URL");
    const sbServiceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
    if (sbUrl && sbServiceKey) {
      fetch(`${sbUrl.replace(/\/+$/, "")}/rest/v1/call_audit_events`, {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          apikey: sbServiceKey,
          Authorization: `Bearer ${sbServiceKey}`,
          Prefer: "return=minimal",
        },
        body: JSON.stringify({
          user_id: user.uid,
          room_name: roomName,
          role,
          event_type: "jitsi_jwt_issued",
        }),
      }).catch(() => {});
    }

    return new Response(
      JSON.stringify({ token, domain, roomName, role, expiresInSeconds: 600 }),
      { status: 200, headers: { "Content-Type": "application/json", ...CORS_HEADERS } }
    );
  } catch (err) {
    return new Response(JSON.stringify({ error: (err as Error).message || "Unauthorized" }), {
      status: 401,
      headers: { "Content-Type": "application/json", ...CORS_HEADERS },
    });
  }
});
