import { handleAdminGiftEconomyRequest } from "../lib/admin-handlers.mjs";

export default async function handler(req, res) {
  let body = req.body;
  if (typeof body === "string") {
    try { body = JSON.parse(body); } catch { body = {}; }
  }
  const clientIp = String(req.headers?.["x-forwarded-for"] || "").split(",")[0].trim() || "vercel";
  const result = await handleAdminGiftEconomyRequest({
    method: req.method || "GET",
    authorizationHeader: req.headers?.authorization || req.headers?.Authorization || "",
    originHeader: req.headers?.origin || "",
    clientIp,
    query: req.query || {},
    body: body || {},
    env: process.env,
  });
  Object.entries(result.headers).forEach(([k, v]) => res.setHeader(k, v));
  if (result.status === 204 || result.json === null) return res.status(result.status).end();
  return res.status(result.status).json(result.json);
}
