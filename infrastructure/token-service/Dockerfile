# syntax=docker/dockerfile:1
# Voktalk Railway Production Backend (Zero-Dependency Node 22 LTS)
# Serves:
#   - POST /api/jitsi-token    (Firebase RS256 verified -> Jitsi HS256 JWT + optional CoTURN ICE)
#   - GET  /api/health         (Railway healthcheck & service readiness)
#   - GET  /api/admin-config   (Safe public config for Vercel Super Admin Dashboard)
#   - GET  /api/admin/telemetry (Verified BIG BOSS Supabase telemetry reader)
#   - GET  /privacy, /terms, /delete-account, /app-ads.txt (Google Play & AdMob pages)

FROM node:22-alpine

ENV NODE_ENV=production
ENV PORT=8080

WORKDIR /app

# Copy zero-dependency Node backend
COPY infrastructure/token-service/package.json ./package.json
COPY infrastructure/token-service/server.mjs ./server.mjs
COPY infrastructure/token-service/lib ./lib
COPY infrastructure/token-service/api ./api
COPY infrastructure/token-service/public ./public

# Bundle Google Play Store legal pages and app-ads.txt alongside the backend
COPY public/privacy.html ./legal/privacy.html
COPY public/terms.html ./legal/terms.html
COPY public/delete-account.html ./legal/delete-account.html
COPY public/app-ads.txt ./legal/app-ads.txt

RUN chown -R node:node /app
USER node

EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=10s --retries=3 \
  CMD node -e "const p=process.env.PORT||8080;fetch('http://127.0.0.1:'+p+'/health').then(r=>process.exit(r.ok?0:1)).catch(()=>process.exit(1))"

CMD ["node", "server.mjs"]
