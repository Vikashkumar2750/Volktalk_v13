import { handleTokenRequest } from "../lib/jwt-core.mjs";

export default async function handler(req, res) {
  let parsedBody = req.body;
  if (typeof parsedBody === "string") {
    try {
      parsedBody = JSON.parse(parsedBody);
    } catch {
      parsedBody = {};
    }
  }

  const forwarded = String(req.headers?.["x-forwarded-for"] || "").split(",")[0].trim();
  const result = await handleTokenRequest({
    method: req.method || "GET",
    authorizationHeader: req.headers?.authorization || req.headers?.Authorization || "",
    originHeader: req.headers?.origin || "",
    clientIp: forwarded || "vercel",
    body: parsedBody || {},
    env: process.env,
  });

  Object.entries(result.headers).forEach(([k, v]) => res.setHeader(k, v));
  if (result.status === 204) {
    res.status(204).end();
    return;
  }
  res.status(result.status).json(result.json);
}
