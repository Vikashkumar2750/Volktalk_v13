import { handleAdminTelemetryRequest } from "../lib/admin-handlers.mjs";

const STARTED_AT_MS = Date.now();

export default async function handler(req, res) {
  const clientIp = String(req.headers?.["x-forwarded-for"] || "").split(",")[0].trim() || "vercel";
  const result = await handleAdminTelemetryRequest({
    method: req.method || "GET",
    authorizationHeader: req.headers?.authorization || req.headers?.Authorization || "",
    originHeader: req.headers?.origin || "",
    clientIp,
    query: req.query || {},
    env: process.env,
    startedAtMs: STARTED_AT_MS,
  });
  Object.entries(result.headers).forEach(([k, v]) => res.setHeader(k, v));
  if (result.status === 204 || result.json === null) return res.status(result.status).end();
  return res.status(result.status).json(result.json);
}
