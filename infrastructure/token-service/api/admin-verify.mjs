import { buildCorsHeaders, verifySuperAdminRequest } from "../lib/jwt-core.mjs";

export default async function handler(req, res) {
  const headers = buildCorsHeaders(req.headers?.origin || "", process.env);
  Object.entries(headers).forEach(([k, v]) => res.setHeader(k, v));

  if (req.method === "OPTIONS") {
    res.status(204).end();
    return;
  }
  if (req.method !== "POST") {
    res.status(405).json({ error: "Method not allowed. Use POST." });
    return;
  }

  const result = await verifySuperAdminRequest({
    authorizationHeader: req.headers?.authorization || req.headers?.Authorization || "",
    env: process.env,
  });

  if (!result.ok) {
    res.status(result.status).json({ authorized: false, error: "Access denied." });
    return;
  }

  res.status(200).json({
    authorized: true,
    uid: result.user.uid,
    email: result.user.email,
  });
}
