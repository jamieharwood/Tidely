import { describe, expect, it } from "vitest";
import { predictTides } from "../server/tides.ts";

const WHITSTABLE = { latitude: 51.3606, longitude: 1.0257 };
const NOW = new Date("2026-06-15T12:00:00.000Z");

describe("predictTides", () => {
  it("returns a 96-hour harmonic timeline for Whitstable", () => {
    const result = predictTides({ ...WHITSTABLE, units: "metric", now: NOW });

    expect(result.station.name.length).toBeGreaterThan(0);
    expect(result.station.distanceKm).toBeGreaterThan(0);
    expect(result.station.distanceKm).toBeLessThan(40);
    expect(result.station.datum).toBeTruthy();
    expect(result.station.source).toBeTruthy();
    expect(result.timezone).toBe("Europe/London");
    expect(result.units).toBe("m");

    const start = new Date(result.window.start).getTime();
    const end = new Date(result.window.end).getTime();
    expect(NOW.getTime() - start).toBe(24 * 60 * 60 * 1000);
    expect(end - NOW.getTime()).toBe(72 * 60 * 60 * 1000);

    expect(result.timeline.length).toBeGreaterThan(200);
    expect(new Date(result.timeline[0]!.time).getTime()).toBe(start);
    expect(new Date(result.timeline.at(-1)!.time).getTime()).toBeGreaterThanOrEqual(
      end - 10 * 60 * 1000,
    );

    const heights = result.timeline.map((point) => point.height);
    const min = Math.min(...heights);
    const max = Math.max(...heights);
    expect(max - min).toBeGreaterThan(1);
    expect(max).toBeLessThan(8);
  });

  it("identifies high and low tides and the current trend", () => {
    const result = predictTides({ ...WHITSTABLE, units: "metric", now: NOW });

    expect(result.extremes.length).toBeGreaterThanOrEqual(6);
    expect(result.extremes.some((event) => event.type === "high")).toBe(true);
    expect(result.extremes.some((event) => event.type === "low")).toBe(true);

    for (const event of result.extremes) {
      const time = new Date(event.time).getTime();
      expect(time).toBeGreaterThanOrEqual(new Date(result.window.start).getTime());
      expect(time).toBeLessThanOrEqual(new Date(result.window.end).getTime());
    }

    expect(["rising", "falling"]).toContain(result.now.trend);
    expect(result.nextHigh).not.toBeNull();
    expect(result.nextLow).not.toBeNull();
    expect(new Date(result.nextHigh!.time).getTime()).toBeGreaterThan(NOW.getTime());
    expect(new Date(result.nextLow!.time).getTime()).toBeGreaterThan(NOW.getTime());
  });

  it("converts heights to feet when imperial units are requested", () => {
    const metric = predictTides({ ...WHITSTABLE, units: "metric", now: NOW });
    const imperial = predictTides({ ...WHITSTABLE, units: "imperial", now: NOW });

    expect(imperial.units).toBe("ft");
    expect(imperial.now.height / metric.now.height).toBeCloseTo(3.28084, 3);
    expect(imperial.timeline[10]!.height / metric.timeline[10]!.height).toBeCloseTo(
      3.28084,
      3,
    );
  });

  it("finds a nearby station for other coastal cities", () => {
    const sydney = predictTides({
      latitude: -33.8688,
      longitude: 151.2093,
      units: "metric",
      now: NOW,
    });
    expect(sydney.station.distanceKm).toBeLessThan(30);
    expect(sydney.timezone).toBe("Australia/Sydney");
    expect(sydney.extremes.length).toBeGreaterThan(4);
  });

  it("rejects invalid coordinates", () => {
    expect(() =>
      predictTides({ latitude: 120, longitude: 0, units: "metric", now: NOW }),
    ).toThrow(/latitude/i);
  });
});
