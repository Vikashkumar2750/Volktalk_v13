import { handleVoiceTokenRequest } from "../lib/voice-router.mjs";

export default async function handler(req, res) {
  const clientIp =
    String(req.headers["x-forwarded-for"] || "").split(",")[0].trim() ||
    req.socket?.remoteAddress ||
    "unknown";

  const result = await handleVoiceTokenRequest({
    method: req.method || "GET",
    authorizationHeader: req.headers.authorization || "",
    originHeader: req.headers.origin || "",
    clientIp,
    body: req.body || {},
    env: process.env,
  });

  Object.entries(result.headers || {}).forEach(([k, v]) => res.setHeader(k, v));
  if (result.json === null) {
    res.status(result.status).end();
  } else {
    res.status(result.status).json(result.json);
  }
}
