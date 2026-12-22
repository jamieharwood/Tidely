export type UnitSystem = "metric" | "imperial";
export type TideTrend = "rising" | "falling";
export type ExtremeType = "high" | "low";

export interface SavedLocation {
  name: string;
  label: string;
  latitude: number;
  longitude: number;
}

export interface GeocodeResult {
  name: string;
  label: string;
  latitude: number;
  longitude: number;
  timezone: string | null;
  country: string | null;
  source: string;
}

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

export interface TidePrediction {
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

export const DEFAULT_LOCATION: SavedLocation = {
  name: "Whitstable",
  label: "Whitstable, Kent, United Kingdom",
  latitude: 51.3606,
  longitude: 1.0257,
};
