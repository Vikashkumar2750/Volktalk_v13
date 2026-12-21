/**
 * Vdaa Talk Jitsi JWT & Ephemeral TURN Credential Issuer (Blueprint §8.2)
 * Pairs with infrastructure/jitsi/.env.example:
 *   ENABLE_AUTH=1, AUTH_TYPE=jwt, JWT_APP_ID=vdaa_talk
 *   TURN_HOST=turn.vdaatalk.com, TURN_PORT=3478, TURNS_PORT=5349, TURN_CREDENTIALS=...
 * Only the trusted backend should hold JITSI_JWT_SECRET and TURN_CREDENTIALS.
 */
import crypto from "crypto";
import { SignJWT } from "jose";

export interface JitsiTokenInput {
  userId: string;
  username?: string;
  displayName?: string;
  roomName: string;
  role: "listener" | "speaker" | "room_admin" | "owner" | "safety_admin";
}

export interface JitsiIceServerConfig {
  urls: string[];
  username?: string;
  credential?: string;
}

export interface JitsiSessionCredentialsPayload {
  token: string;
  serverUrl: string;
  iceServers: JitsiIceServerConfig[];
  ttlSeconds: number;
}

export async function createJitsiToken(input: JitsiTokenInput): Promise<string> {
  const secretValue = process.env.JITSI_JWT_SECRET || process.env.JWT_APP_SECRET;
  const appId = process.env.JITSI_JWT_APP_ID || process.env.JWT_APP_ID || "vdaa_talk";
  const publicUrl = process.env.PUBLIC_URL || "https://meet.vdaatalk.com";
  const domain = process.env.JITSI_DOMAIN || new URL(publicUrl).host;

  if (!secretValue) {
    throw new Error("JITSI_JWT_SECRET (or JWT_APP_SECRET) environment variable is required.");
  }

  const secret = new TextEncoder().encode(secretValue);
  const now = Math.floor(Date.now() / 1000);
  const isModerator = input.role === "owner" || input.role === "safety_admin";
  const resolvedName = (input.username || input.displayName || "Voktalk User").trim();

  return new SignJWT({
    aud: appId,
    iss: appId,
    sub: domain,
    room: input.roomName,
    moderator: isModerator,
    context: {
      user: {
        id: input.userId,
        name: resolvedName,
        moderator: isModerator,
      },
      features: {
        recording: false,
        livestreaming: false,
        "outbound-call": false,
      },
    },
  })
    .setProtectedHeader({ alg: "HS256", typ: "JWT" })
    .setIssuedAt(now)
    .setNotBefore(now - 5)
    .setExpirationTime(now + 600)
    .sign(secret);
}

/**
 * Generates Coturn time-limited HMAC-SHA1 TURN/STUN credentials matching --use-auth-secret
 * in infrastructure/jitsi/docker-compose.yml so Android clients connect cleanly across CG-NAT.
 */
export function createTurnIceServers(userId: string, ttlSeconds = 3600): JitsiIceServerConfig[] {
  const turnHost = (process.env.TURN_HOST || "").trim();
  const turnSecret = (process.env.TURN_CREDENTIALS || "").trim();
  const turnPort = Number(process.env.TURN_PORT || 3478);
  const turnsPort = Number(process.env.TURNS_PORT || 5349);

  if (!turnHost || !turnSecret) {
    return [{ urls: ["stun:stun.l.google.com:19302"] }];
  }

  const expiry = Math.floor(Date.now() / 1000) + ttlSeconds;
  const username = `${expiry}:${userId}`;
  const credential = crypto
    .createHmac("sha1", turnSecret)
    .update(username)
    .digest("base64");

  return [
    {
      urls: [`stun:${turnHost}:${turnPort}`],
    },
    {
      urls: [
        `turn:${turnHost}:${turnPort}?transport=udp`,
        `turn:${turnHost}:${turnPort}?transport=tcp`,
        `turns:${turnHost}:${turnsPort}?transport=tcp`,
      ],
      username,
      credential,
    },
  ];
}

export async function createJitsiSessionCredentials(
  input: JitsiTokenInput
): Promise<JitsiSessionCredentialsPayload> {
  const token = await createJitsiToken(input);
  const serverUrl = (process.env.PUBLIC_URL || "https://meet.vdaatalk.com").replace(/\/+$/, "");
  const iceServers = createTurnIceServers(input.userId, 3600);
  return {
    token,
    serverUrl,
    iceServers,
    ttlSeconds: 600,
  };
}
