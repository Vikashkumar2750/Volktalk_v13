import { buildCorsHeaders } from "../lib/jwt-core.mjs";

export default function handler(req, res) {
  const headers = buildCorsHeaders(req.headers?.origin || "", process.env);
  Object.entries(headers).forEach(([k, v]) => res.setHeader(k, v));
  res.status(200).json({
    ok: true,
    status: "healthy",
  });
}
