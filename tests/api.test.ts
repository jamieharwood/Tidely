import { createServer, type Server } from "node:http";
import { afterAll, beforeAll, describe, expect, it } from "vitest";
import { createApp } from "../server/app.ts";

let server: Server;
let baseUrl: string;

beforeAll(async () => {
  const app = createApp();
  server = createServer(app);
  await new Promise<void>((resolve) => {
    server.listen(0, "127.0.0.1", () => resolve());
  });
  const address = server.address();
  if (!address || typeof address === "string") {
    throw new Error("Failed to bind test server");
  }
  baseUrl = `http://127.0.0.1:${address.port}`;
});

afterAll(async () => {
  await new Promise<void>((resolve, reject) => {
    server.close((error) => (error ? reject(error) : resolve()));
  });
});

describe("HTTP API", () => {
  it("returns HTTP 200 JSON from /health and /api/health", async () => {
    for (const path of ["/health", "/api/health"]) {
      const response = await fetch(`${baseUrl}${path}`);
      expect(response.status).toBe(200);
      expect(response.headers.get("content-type")).toMatch(/json/);
      const body = (await response.json()) as { status: string };
      expect(body.status).toBe("ok");
    }
  });

  it("returns tide predictions for Whitstable", async () => {
    const response = await fetch(
      `${baseUrl}/api/tides?lat=51.3606&lon=1.0257&units=metric`,
    );
    expect(response.status).toBe(200);
    const body = (await response.json()) as {
      location: { latitude: number; longitude: number };
      station: { name: string; distanceKm: number; datum: string };
      timeline: unknown[];
      extremes: unknown[];
      timezone: string;
    };
    expect(body.location.latitude).toBeCloseTo(51.3606, 4);
    expect(body.station.name).toBeTruthy();
    expect(body.station.datum).toBeTruthy();
    expect(body.timeline.length).toBeGreaterThan(100);
    expect(body.extremes.length).toBeGreaterThan(4);
    expect(body.timezone).toBe("Europe/London");
  });

  it("rejects missing tide coordinates", async () => {
    const response = await fetch(`${baseUrl}/api/tides`);
    expect(response.status).toBe(400);
    const body = (await response.json()) as { error: string };
    expect(body.error).toMatch(/lat/i);
  });

  it("geocodes a coordinate query without calling an external API", async () => {
    const response = await fetch(
      `${baseUrl}/api/geocode?q=${encodeURIComponent("51.3606, 1.0257")}`,
    );
    expect(response.status).toBe(200);
    const body = (await response.json()) as {
      results: Array<{ latitude: number; longitude: number; name: string }>;
    };
    expect(body.results).toHaveLength(1);
    expect(body.results[0]!.latitude).toBeCloseTo(51.3606, 4);
    expect(body.results[0]!.longitude).toBeCloseTo(1.0257, 4);
  });

  it("rejects an empty geocode query", async () => {
    const response = await fetch(`${baseUrl}/api/geocode?q=`);
    expect(response.status).toBe(400);
  });
});
