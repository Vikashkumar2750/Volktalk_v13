/**
 * Zero-dependency Firebase Service Account OAuth2 + Firestore REST v1 client.
 * Works identically on Node 18/20/22+ (Railway) and Vercel Serverless Functions.
 *
 * Reads FIREBASE_SERVICE_ACCOUNT_JSON (raw JSON or base64-encoded JSON) strictly
 * from server-side environment variables. Never logs or returns private keys.
 */

import {
  DEFAULT_FIREBASE_PROJECT_ID,
  DEFAULT_FIRESTORE_DATABASE_ID,
  base64UrlEncode,
} from "./jwt-core.mjs";

const encoder = new TextEncoder();
const TOKEN_ENDPOINT = "https://oauth2.googleapis.com/token";
const FIRESTORE_SCOPE = "https://www.googleapis.com/auth/datastore";

let cachedAccessToken = null;
let cachedAccessTokenExpMs = 0;

function pemToArrayBuffer(pem) {
  const clean = String(pem || "")
    .replace(/-----BEGIN [A-Z ]+-----/g, "")
    .replace(/-----END [A-Z ]+-----/g, "")
    .replace(/\s+/g, "");
  const binary = atob(clean);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i += 1) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes.buffer;
}

export function parseServiceAccount(env = {}) {
  const raw = String(env.FIREBASE_SERVICE_ACCOUNT_JSON || "").trim();
  if (!raw) return null;
  let jsonStr = raw;
  if (!raw.startsWith("{")) {
    try {
      jsonStr = atob(raw);
    } catch {
      return null;
    }
  }
  try {
    const parsed = JSON.parse(jsonStr);
    if (!parsed?.client_email || !parsed?.private_key) return null;
    return {
      clientEmail: String(parsed.client_email),
      privateKey: String(parsed.private_key).replace(/\\n/g, "\n"),
      projectId: String(parsed.project_id || env.FIREBASE_PROJECT_ID || DEFAULT_FIREBASE_PROJECT_ID),
      databaseId: String(env.FIRESTORE_DATABASE_ID || DEFAULT_FIRESTORE_DATABASE_ID),
    };
  } catch {
    return null;
  }
}

export function isServiceAccountConfigured(env = {}) {
  return Boolean(parseServiceAccount(env));
}

export function resetServiceAccountTokenCacheForTest() {
  cachedAccessToken = null;
  cachedAccessTokenExpMs = 0;
}

export async function getGoogleAccessToken(serviceAccount, fetchImpl = globalThis.fetch) {
  const nowMs = Date.now();
  if (cachedAccessToken && cachedAccessTokenExpMs - nowMs > 60_000) {
    return cachedAccessToken;
  }

  const nowSec = Math.floor(nowMs / 1000);
  const header = base64UrlEncode(JSON.stringify({ alg: "RS256", typ: "JWT" }));
  const claim = base64UrlEncode(
    JSON.stringify({
      iss: serviceAccount.clientEmail,
      scope: FIRESTORE_SCOPE,
      aud: TOKEN_ENDPOINT,
      iat: nowSec,
      exp: nowSec + 3600,
    })
  );
  const signingInput = `${header}.${claim}`;

  const cryptoKey = await globalThis.crypto.subtle.importKey(
    "pkcs8",
    pemToArrayBuffer(serviceAccount.privateKey),
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["sign"]
  );
  const sig = await globalThis.crypto.subtle.sign(
    "RSASSA-PKCS1-v1_5",
    cryptoKey,
    encoder.encode(signingInput)
  );
  const assertion = `${signingInput}.${base64UrlEncode(sig)}`;

  const resp = await fetchImpl(TOKEN_ENDPOINT, {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion,
    }).toString(),
  });
  if (!resp.ok) {
    const errText = await resp.text().catch(() => "");
    throw new Error(`Google OAuth token exchange failed (${resp.status}): ${errText.slice(0, 120)}`);
  }
  const data = await resp.json();
  if (!data?.access_token) {
    throw new Error("Google OAuth token response missing access_token.");
  }
  cachedAccessToken = data.access_token;
  cachedAccessTokenExpMs = nowMs + (Number(data.expires_in) || 3600) * 1000;
  return cachedAccessToken;
}

export function toFirestoreValue(val) {
  if (val === null || val === undefined) return { nullValue: null };
  if (val instanceof Date) return { timestampValue: val.toISOString() };
  if (typeof val === "boolean") return { booleanValue: val };
  if (typeof val === "number") {
    if (Number.isInteger(val)) return { integerValue: String(val) };
    return { doubleValue: val };
  }
  if (typeof val === "string") return { stringValue: val };
  if (Array.isArray(val)) {
    return { arrayValue: { values: val.map((item) => toFirestoreValue(item)) } };
  }
  if (typeof val === "object") {
    if (val.__timestampIso) return { timestampValue: String(val.__timestampIso) };
    const fields = {};
    for (const [k, v] of Object.entries(val)) {
      if (v !== undefined) fields[k] = toFirestoreValue(v);
    }
    return { mapValue: { fields } };
  }
  return { stringValue: String(val) };
}

export function toFirestoreFields(obj = {}) {
  const fields = {};
  for (const [k, v] of Object.entries(obj)) {
    if (v !== undefined) fields[k] = toFirestoreValue(v);
  }
  return fields;
}

export function fromFirestoreValue(val) {
  if (!val || typeof val !== "object") return null;
  if ("nullValue" in val) return null;
  if ("booleanValue" in val) return Boolean(val.booleanValue);
  if ("integerValue" in val) return Number(val.integerValue);
  if ("doubleValue" in val) return Number(val.doubleValue);
  if ("stringValue" in val) return String(val.stringValue);
  if ("timestampValue" in val) return String(val.timestampValue);
  if ("arrayValue" in val) {
    return (val.arrayValue?.values || []).map((item) => fromFirestoreValue(item));
  }
  if ("mapValue" in val) {
    const out = {};
    for (const [k, v] of Object.entries(val.mapValue?.fields || {})) {
      out[k] = fromFirestoreValue(v);
    }
    return out;
  }
  return null;
}

export function fromFirestoreDoc(doc) {
  if (!doc || !doc.name) return null;
  const parts = String(doc.name).split("/");
  const id = parts[parts.length - 1];
  const out = { id };
  for (const [k, v] of Object.entries(doc.fields || {})) {
    out[k] = fromFirestoreValue(v);
  }
  return out;
}

export function createFirestoreAdminClient({
  env = {},
  fetchImpl = globalThis.fetch,
  accessTokenOverride = null,
}) {
  const sa = parseServiceAccount(env);
  const projectId = sa?.projectId || env.FIREBASE_PROJECT_ID || DEFAULT_FIREBASE_PROJECT_ID;
  const databaseId = sa?.databaseId || env.FIRESTORE_DATABASE_ID || DEFAULT_FIRESTORE_DATABASE_ID;
  const dbRoot = `projects/${encodeURIComponent(projectId)}/databases/${encodeURIComponent(databaseId)}/documents`;
  const apiBase = `https://firestore.googleapis.com/v1/${dbRoot}`;

  async function authHeaders() {
    const token = accessTokenOverride || (sa ? await getGoogleAccessToken(sa, fetchImpl) : null);
    if (!token) {
      throw new Error("FIREBASE_SERVICE_ACCOUNT_JSON is not configured on this server.");
    }
    return {
      Authorization: `Bearer ${token}`,
      "Content-Type": "application/json",
      Accept: "application/json",
    };
  }

  function fullDocName(docPath) {
    const clean = String(docPath || "").replace(/^\/+/, "");
    return `projects/${projectId}/databases/${databaseId}/documents/${clean}`;
  }

  return {
    configured: Boolean(sa || accessTokenOverride),
    projectId,
    databaseId,
    fullDocName,

    async getDoc(docPath) {
      const headers = await authHeaders();
      const resp = await fetchImpl(`${apiBase}/${String(docPath).replace(/^\/+/, "")}`, {
        method: "GET",
        headers,
      });
      if (resp.status === 404) return null;
      if (!resp.ok) {
        const txt = await resp.text().catch(() => "");
        throw new Error(`Firestore get failed (${resp.status}): ${txt.slice(0, 140)}`);
      }
      return fromFirestoreDoc(await resp.json());
    },

    async listCollection(collectionPath, pageSize = 100) {
      const headers = await authHeaders();
      const safeSize = Math.max(1, Math.min(300, Number(pageSize) || 100));
      const cleanPath = String(collectionPath).replace(/^\/+/, "");
      const resp = await fetchImpl(`${apiBase}/${cleanPath}?pageSize=${safeSize}`, {
        method: "GET",
        headers,
      });
      if (resp.status === 404) return [];
      if (!resp.ok) {
        const txt = await resp.text().catch(() => "");
        throw new Error(`Firestore list failed (${resp.status}): ${txt.slice(0, 140)}`);
      }
      const data = await resp.json();
      return Array.isArray(data?.documents) ? data.documents.map(fromFirestoreDoc).filter(Boolean) : [];
    },

    async patchDoc(docPath, obj, fieldPaths = null) {
      const headers = await authHeaders();
      const cleanPath = String(docPath).replace(/^\/+/, "");
      const keys = fieldPaths || Object.keys(obj);
      const mask = keys.map((k) => `updateMask.fieldPaths=${encodeURIComponent(k)}`).join("&");
      const url = `${apiBase}/${cleanPath}${mask ? `?${mask}` : ""}`;
      const resp = await fetchImpl(url, {
        method: "PATCH",
        headers,
        body: JSON.stringify({ fields: toFirestoreFields(obj) }),
      });
      if (!resp.ok) {
        const txt = await resp.text().catch(() => "");
        throw new Error(`Firestore patch failed (${resp.status}): ${txt.slice(0, 140)}`);
      }
      return fromFirestoreDoc(await resp.json());
    },

    async deleteDoc(docPath) {
      const headers = await authHeaders();
      const resp = await fetchImpl(`${apiBase}/${String(docPath).replace(/^\/+/, "")}`, {
        method: "DELETE",
        headers,
      });
      if (resp.status === 404) return false;
      if (!resp.ok) {
        const txt = await resp.text().catch(() => "");
        throw new Error(`Firestore delete failed (${resp.status}): ${txt.slice(0, 140)}`);
      }
      return true;
    },

    async commitWrites(writes = []) {
      if (!writes.length) return { ok: true, writeResults: [] };
      const headers = await authHeaders();
      const resp = await fetchImpl(`${apiBase}:commit`, {
        method: "POST",
        headers,
        body: JSON.stringify({ writes }),
      });
      if (!resp.ok) {
        const txt = await resp.text().catch(() => "");
        throw new Error(`Firestore commit failed (${resp.status}): ${txt.slice(0, 160)}`);
      }
      return resp.json();
    },
  };
}
