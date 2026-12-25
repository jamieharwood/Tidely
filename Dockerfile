# syntax=docker/dockerfile:1

FROM rust:1.92-bookworm AS builder
WORKDIR /src

RUN rustup target add wasm32-unknown-unknown \
    && cargo install trunk --locked --version 0.21.14 \
    && curl -sSL -o /tmp/binaryen.tar.gz https://github.com/WebAssembly/binaryen/releases/download/version_123/binaryen-version_123-x86_64-linux.tar.gz \
    && tar -xzf /tmp/binaryen.tar.gz -C /tmp \
    && cp /tmp/binaryen-version_123/bin/wasm-opt /usr/local/bin/wasm-opt

COPY Cargo.toml Cargo.lock ./
COPY common ./common
COPY server ./server
COPY frontend ./frontend
COPY data ./data
COPY static ./static

RUN cd frontend && trunk build --release
RUN cargo build -p tidely-server --release

FROM debian:bookworm-slim AS runtime
WORKDIR /app

RUN apt-get update \
    && apt-get install -y --no-install-recommends ca-certificates \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --system --gid 1001 tidely \
    && useradd --system --uid 1001 --gid tidely tidely

ENV PORT=3000
ENV HOST=0.0.0.0
ENV TIDELY_STATIC_DIR=/app/static

COPY --from=builder --chown=tidely:tidely /src/target/release/tidely /usr/local/bin/tidely
COPY --from=builder --chown=tidely:tidely /src/frontend/dist /app/static

USER tidely
EXPOSE 3000

HEALTHCHECK --interval=30s --timeout=5s --start-period=15s --retries=3 \
  CMD ["tidely", "--healthcheck"]

LABEL org.opencontainers.image.title="Tidely" \
      org.opencontainers.image.description="Ocean tides web app with a 96-hour interactive tide curve"

CMD ["tidely"]
