# Tidely

Ocean tides web app with an interactive curve covering the last 24 hours and the next 3 days.

Tidely finds the nearest harmonic tide station for any coastal location, predicts water levels locally, and shows the current height, rising or falling trend, and the high/low schedule. No paid API keys are required.

The production stack is a Rust `axum` API with a `Leptos` WebAssembly frontend.

## Features

- Open the banner menu to choose a shore or switch metres and feet; **Select shore** searches a town, city, beach, harbour, or coordinates, or uses device geolocation
- Defaults to Whitstable, UK (`51.3606, 1.0257`)
- Remembers the chosen location and recent places in `localStorage`
- Harmonic predictions from the open [Neaps](https://github.com/openwatersio/neaps) tide database
- Metric (`m`) and imperial (`ft`) units, switched from the banner menu
- Times shown in the selected location's timezone
- Smooth 96-hour tide curve with a live **Now** marker, high/low labels, day dividers, and hover/touch scrubbing
- Page title and heading use `Tidely @ {location name}`

Predictions are astronomical only and are **not for navigation**.

## Local development

Install a current stable Rust toolchain with the `wasm32-unknown-unknown` target, plus [`trunk`](https://trunkrs.dev/).

```bash
rustup target add wasm32-unknown-unknown
cargo install trunk --locked
cargo test --workspace
cd frontend && trunk build --release && cd ..
TIDELY_STATIC_DIR=frontend/dist cargo run -p tidely-server --release
```

The app listens on [http://127.0.0.1:3000](http://127.0.0.1:3000).

Health checks: `GET /health` and `GET /api/health`.

## Docker on a NAS

The container listens on port `3000` (`PORT` is configurable) and binds to `0.0.0.0`, so it works on localhost and behind a Cloudflare Tunnel.

```bash
docker compose up -d --build
```

`docker-compose.yml` publishes `${TIDELY_PORT:-3000}` on the host. Point the tunnel at `http://127.0.0.1:3000` (or the NAS LAN address). The app uses relative URLs only, so it does not depend on a public hostname.

Example Cloudflare Tunnel origin:

```text
http://localhost:3000
```

## Data sources

- Tide harmonics and station metadata: Neaps tide database
- Place search: Open-Meteo Geocoding, with Nominatim fallback (cached, identified User-Agent)
- Timezones: coordinates looked up locally

Each station's attribution is shown in the app footer.
