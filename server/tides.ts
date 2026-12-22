import { nearest, type Station } from "@neaps/tide-database";
import { useStation, type Station as PredictorStation } from "@neaps/tide-predictor";
import tzLookup from "tz-lookup";
import { assertCoordinates } from "./coords.ts";

export type UnitSystem = "metric" | "imperial";
export type TideTrend = "rising" | "falling";
export type ExtremeType = "high" | "low";

export interface TidePoint {
  time: string;
  height: number;
}

export interface TideExtreme {
  time: string;
  height: number;
  type: ExtremeType;
}

export interface TideStationInfo {
  id: string;
  name: string;
  locality: string | null;
  region: string | null;
  country: string;
  latitude: number;
  longitude: number;
  distanceKm: number;
  type: "reference" | "subordinate";
  datum: string;
  source: string;
  sourceUrl: string | null;
  attribution: string;
  timezone: string;
}

export interface TidePredictionResult {
  location: {
    latitude: number;
    longitude: number;
  };
  timezone: string;
  units: "m" | "ft";
  window: {
    start: string;
    end: string;
  };
  station: TideStationInfo;
  now: {
    time: string;
    height: number;
    trend: TideTrend;
  };
  nextHigh: TideExtreme | null;
  nextLow: TideExtreme | null;
  extremes: TideExtreme[];
  timeline: TidePoint[];
  disclaimer: string;
}

export interface PredictTidesInput {
  latitude: number;
  longitude: number;
  units: UnitSystem;
  now?: Date;
}

const PAST_MS = 24 * 60 * 60 * 1000;
const FUTURE_MS = 72 * 60 * 60 * 1000;
const TIMELINE_FIDELITY_SECONDS = 300;
const TREND_LOOKAHEAD_MS = 10 * 60 * 1000;
const DISCLAIMER =
  "Astronomical tide predictions from harmonic constituents. Not for navigation. Local weather, surge, and river flow can change actual water levels.";

function isTideStation(station: Station): boolean {
  return station.kind === "tide";
}

function toPredictorStation(station: Station): PredictorStation {
  return {
    id: station.id,
    name: station.name,
    continent: station.continent,
    country: station.country,
    region: station.region,
    timezone: station.timezone,
    disclaimers: station.disclaimers ?? "",
    latitude: station.latitude,
    longitude: station.longitude,
    source: {
      name: station.source.name,
      id: station.source.id,
      url: station.source.url,
    },
    datums: station.datums,
    chart_datum: station.chart_datum,
    type: station.type,
    harmonic_constituents: station.harmonic_constituents,
    offsets: station.offsets,
  };
}

function toIso(date: Date): string {
  return date.toISOString();
}

function roundHeight(value: number): number {
  return Math.round(value * 1000) / 1000;
}

function resolveTimezone(latitude: number, longitude: number, fallback: string): string {
  try {
    return tzLookup(latitude, longitude);
  } catch {
    return fallback || "UTC";
  }
}

export function predictTides(input: PredictTidesInput): TidePredictionResult {
  const { latitude, longitude, units } = input;
  assertCoordinates(latitude, longitude);

  const now = input.now ?? new Date();
  const start = new Date(now.getTime() - PAST_MS);
  const end = new Date(now.getTime() + FUTURE_MS);
  const predictorUnits = units === "imperial" ? "feet" : "meters";

  const match = nearest({
    latitude,
    longitude,
    filter: isTideStation,
  });

  if (!match) {
    throw new Error("No tide station found for this location");
  }

  const [station, distanceKm] = match;
  const predictor = useStation(toPredictorStation(station), distanceKm);
  const predictionOptions = { units: predictorUnits } as const;

  const timelinePrediction = predictor.getTimelinePrediction({
    start,
    end,
    timeFidelity: TIMELINE_FIDELITY_SECONDS,
    ...predictionOptions,
  });
  const extremesPrediction = predictor.getExtremesPrediction({
    start,
    end,
    ...predictionOptions,
  });
  const current = predictor.getWaterLevelAtTime({
    time: now,
    ...predictionOptions,
  });
  const later = predictor.getWaterLevelAtTime({
    time: new Date(now.getTime() + TREND_LOOKAHEAD_MS),
    ...predictionOptions,
  });

  const timeline: TidePoint[] = timelinePrediction.timeline.map((point) => ({
    time: toIso(point.time),
    height: roundHeight(point.level),
  }));

  const extremes: TideExtreme[] = extremesPrediction.extremes.map((event) => ({
    time: toIso(event.time),
    height: roundHeight(event.level),
    type: event.high ? "high" : "low",
  }));

  const upcoming = extremes.filter((event) => new Date(event.time).getTime() > now.getTime());
  const nextHigh = upcoming.find((event) => event.type === "high") ?? null;
  const nextLow = upcoming.find((event) => event.type === "low") ?? null;

  const datum =
    timelinePrediction.datum ??
    station.chart_datum ??
    Object.keys(station.datums ?? {})[0] ??
    "station datum";

  return {
    location: { latitude, longitude },
    timezone: resolveTimezone(latitude, longitude, station.timezone),
    units: units === "imperial" ? "ft" : "m",
    window: {
      start: toIso(start),
      end: toIso(end),
    },
    station: {
      id: station.id,
      name: station.name,
      locality: station.locality ?? null,
      region: station.region ?? null,
      country: station.country,
      latitude: station.latitude,
      longitude: station.longitude,
      distanceKm: Math.round(distanceKm * 10) / 10,
      type: station.type,
      datum,
      source: station.source.name,
      sourceUrl: station.source.url ?? null,
      attribution: station.attribution,
      timezone: station.timezone,
    },
    now: {
      time: toIso(now),
      height: roundHeight(current.level),
      trend: later.level >= current.level ? "rising" : "falling",
    },
    nextHigh,
    nextLow,
    extremes,
    timeline,
    disclaimer: DISCLAIMER,
  };
}
