import { buildCorsHeaders, getPublicAdminConfig } from "../lib/jwt-core.mjs";

export default function handler(req, res) {
  const headers = buildCorsHeaders(req.headers?.origin || "", process.env);
  Object.entries(headers).forEach(([k, v]) => res.setHeader(k, v));

  if (req.method === "OPTIONS") {
    res.status(204).end();
    return;
  }
  if (req.method !== "GET") {
    res.status(405).json({ error: "Method not allowed. Use GET." });
    return;
  }
  res.status(200).json(getPublicAdminConfig(process.env));
}
