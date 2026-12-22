import { existsSync } from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import express, { type Express, type NextFunction, type Request, type Response } from "express";
import { assertCoordinates } from "./coords.ts";
import { geocode, reverseGeocode } from "./geocode.ts";
import { predictTides, type UnitSystem } from "./tides.ts";

const HEALTH_BODY = {
  status: "ok",
  service: "tidely",
};

function parseNumber(value: unknown): number | null {
  if (typeof value !== "string" || value.trim() === "") {
    return null;
  }
  const parsed = Number(value);
  return Number.isFinite(parsed) ? parsed : null;
}

function parseUnits(value: unknown): UnitSystem {
  return value === "imperial" || value === "ft" ? "imperial" : "metric";
}

function clientDir(): string | null {
  const here = path.dirname(fileURLToPath(import.meta.url));
  const candidates = [
    path.resolve(here, "client"),
    path.resolve(here, "../dist/client"),
    path.resolve(process.cwd(), "dist/client"),
  ];
  return candidates.find((candidate) => existsSync(path.join(candidate, "index.html"))) ?? null;
}

export function createApp(): Express {
  const app = express();
  app.disable("x-powered-by");
  app.set("trust proxy", true);

  app.get(["/health", "/api/health"], (_req, res) => {
    res.status(200).json(HEALTH_BODY);
  });

  app.get("/api/tides", (req, res) => {
    const latitude = parseNumber(req.query.lat);
    const longitude = parseNumber(req.query.lon);
    if (latitude === null || longitude === null) {
      res.status(400).json({ error: "Query parameters lat and lon are required" });
      return;
    }

    try {
      assertCoordinates(latitude, longitude);
      const result = predictTides({
        latitude,
        longitude,
        units: parseUnits(req.query.units),
      });
      res.setHeader("Cache-Control", "public, max-age=60");
      res.json(result);
    } catch (error) {
      const message = error instanceof Error ? error.message : "Unable to predict tides";
      const status = /latitude|longitude/i.test(message) ? 400 : 500;
      res.status(status).json({ error: message });
    }
  });

  app.get("/api/geocode", async (req, res) => {
    const query = typeof req.query.q === "string" ? req.query.q.trim() : "";
    if (!query) {
      res.status(400).json({ error: "Query parameter q is required" });
      return;
    }

    try {
      const results = await geocode(query);
      res.json({ results });
    } catch (error) {
      const message = error instanceof Error ? error.message : "Geocoding failed";
      res.status(502).json({ error: message });
    }
  });

  app.get("/api/reverse", async (req, res) => {
    const latitude = parseNumber(req.query.lat);
    const longitude = parseNumber(req.query.lon);
    if (latitude === null || longitude === null) {
      res.status(400).json({ error: "Query parameters lat and lon are required" });
      return;
    }

    try {
      assertCoordinates(latitude, longitude);
      const result = await reverseGeocode(latitude, longitude);
      res.json({ result });
    } catch (error) {
      const message = error instanceof Error ? error.message : "Reverse geocoding failed";
      res.status(400).json({ error: message });
    }
  });

  const staticDir = clientDir();
  if (staticDir) {
    app.use(express.static(staticDir, { index: false, maxAge: "1h" }));
    app.get(/^(?!\/api\/|\/health$).*/, (_req, res) => {
      res.sendFile(path.join(staticDir, "index.html"));
    });
  }

  app.use((error: unknown, _req: Request, res: Response, _next: NextFunction) => {
    const message = error instanceof Error ? error.message : "Internal server error";
    res.status(500).json({ error: message });
  });

  return app;
}
