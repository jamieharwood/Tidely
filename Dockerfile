# syntax=docker/dockerfile:1

FROM node:22-alpine AS build
WORKDIR /src

COPY package.json package-lock.json ./
RUN npm ci

COPY . .
RUN npm run build && npm prune --omit=dev

FROM node:22-alpine AS runtime
WORKDIR /app

ENV NODE_ENV=production
ENV PORT=3000
ENV HOST=0.0.0.0

RUN addgroup --system --gid 1001 tidely && \
    adduser --system --uid 1001 --ingroup tidely tidely

COPY --from=build --chown=tidely:tidely /src/package.json ./
COPY --from=build --chown=tidely:tidely /src/node_modules ./node_modules
COPY --from=build --chown=tidely:tidely /src/dist ./dist

USER tidely
EXPOSE 3000

HEALTHCHECK --interval=30s --timeout=5s --start-period=15s --retries=3 \
  CMD node -e "fetch('http://127.0.0.1:'+(process.env.PORT||3000)+'/health').then((r)=>process.exit(r.ok?0:1)).catch(()=>process.exit(1))"

LABEL org.opencontainers.image.title="Tidely" \
      org.opencontainers.image.description="Ocean tides web app with a 96-hour interactive tide curve"

CMD ["node", "dist/server.js"]
