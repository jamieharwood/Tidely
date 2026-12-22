import { search as searchStations } from "@neaps/tide-database";
import { TtlCache } from "./cache.ts";
import { formatCoordinates, parseCoordinates } from "./coords.ts";

export interface GeocodeResult {
  name: string;
  label: string;
  latitude: number;
  longitude: number;
  timezone: string | null;
  country: string | null;
  source: "coordinates" | "open-meteo" | "nominatim" | "tide-station";
}

const USER_AGENT = "Tidely/1.0 (ocean tide app; nominatim usage)";
const cache = new TtlCache<GeocodeResult[]>(24 * 60 * 60 * 1000);
let lastNominatimAt = 0;

interface OpenMeteoResponse {
  results?: Array<{
    name: string;
    latitude: number;
    longitude: number;
    timezone?: string;
    country?: string;
    admin1?: string;
    admin2?: string;
  }>;
}

interface NominatimResult {
  name?: string;
  display_name: string;
  lat: string;
  lon: string;
  address?: {
    country?: string;
  };
}

function cacheKey(query: string): string {
  return query.trim().toLowerCase();
}

function uniqueResults(results: GeocodeResult[]): GeocodeResult[] {
  const seen = new Set<string>();
  const unique: GeocodeResult[] = [];
  for (const result of results) {
    const key = `${result.latitude.toFixed(3)},${result.longitude.toFixed(3)}`;
    if (seen.has(key)) {
      continue;
    }
    seen.add(key);
    unique.push(result);
  }
  return unique.slice(0, 8);
}

async function fetchJson<T>(url: string, headers?: Record<string, string>): Promise<T> {
  const response = await fetch(url, {
    headers: {
      Accept: "application/json",
      "User-Agent": USER_AGENT,
      ...headers,
    },
    signal: AbortSignal.timeout(8000),
  });
  if (!response.ok) {
    throw new Error(`Geocoding request failed with HTTP ${response.status}`);
  }
  return (await response.json()) as T;
}

async function searchOpenMeteo(query: string): Promise<GeocodeResult[]> {
  const url = new URL("https://geocoding-api.open-meteo.com/v1/search");
  url.searchParams.set("name", query);
  url.searchParams.set("count", "8");
  url.searchParams.set("language", "en");
  url.searchParams.set("format", "json");

  const data = await fetchJson<OpenMeteoResponse>(url.toString());
  return (data.results ?? []).map((result) => {
    const parts = [result.name, result.admin1, result.country].filter(Boolean);
    return {
      name: result.name,
      label: parts.join(", "),
      latitude: result.latitude,
      longitude: result.longitude,
      timezone: result.timezone ?? null,
      country: result.country ?? null,
      source: "open-meteo" as const,
    };
  });
}

async function waitForNominatimSlot(): Promise<void> {
  const elapsed = Date.now() - lastNominatimAt;
  if (elapsed < 1100) {
    await new Promise((resolve) => setTimeout(resolve, 1100 - elapsed));
  }
  lastNominatimAt = Date.now();
}

async function searchNominatim(query: string): Promise<GeocodeResult[]> {
  await waitForNominatimSlot();
  const url = new URL("https://nominatim.openstreetmap.org/search");
  url.searchParams.set("q", query);
  url.searchParams.set("format", "jsonv2");
  url.searchParams.set("addressdetails", "1");
  url.searchParams.set("limit", "6");

  const data = await fetchJson<NominatimResult[]>(url.toString());
  return data.map((result) => ({
    name: result.name || result.display_name.split(",")[0] || query,
    label: result.display_name,
    latitude: Number(result.lat),
    longitude: Number(result.lon),
    timezone: null,
    country: result.address?.country ?? null,
    source: "nominatim" as const,
  }));
}

function searchTideStations(query: string): GeocodeResult[] {
  return searchStations(query, {
    maxResults: 5,
    filter: (station) => station.kind === "tide",
  }).map((station) => ({
    name: station.name,
    label: [station.name, station.region, station.country].filter(Boolean).join(", "),
    latitude: station.latitude,
    longitude: station.longitude,
    timezone: station.timezone,
    country: station.country,
    source: "tide-station" as const,
  }));
}

export async function geocode(query: string): Promise<GeocodeResult[]> {
  const trimmed = query.trim();
  if (!trimmed) {
    throw new Error("Search query is required");
  }

  const cached = cache.get(cacheKey(trimmed));
  if (cached) {
    return cached;
  }

  const coordinates = parseCoordinates(trimmed);
  if (coordinates) {
    const result: GeocodeResult[] = [
      {
        name: formatCoordinates(coordinates.latitude, coordinates.longitude),
        label: formatCoordinates(coordinates.latitude, coordinates.longitude),
        latitude: coordinates.latitude,
        longitude: coordinates.longitude,
        timezone: null,
        country: null,
        source: "coordinates",
      },
    ];
    cache.set(cacheKey(trimmed), result);
    return result;
  }

  const collected: GeocodeResult[] = [];
  const errors: string[] = [];

  try {
    collected.push(...(await searchOpenMeteo(trimmed)));
  } catch (error) {
    errors.push(error instanceof Error ? error.message : "Open-Meteo geocoding failed");
  }

  if (collected.length < 3) {
    try {
      collected.push(...(await searchNominatim(trimmed)));
    } catch (error) {
      errors.push(error instanceof Error ? error.message : "Nominatim geocoding failed");
    }
  }

  collected.push(...searchTideStations(trimmed));
  const results = uniqueResults(collected);

  if (results.length === 0 && errors.length > 0) {
    throw new Error(errors[0]);
  }

  cache.set(cacheKey(trimmed), results);
  return results;
}

export async function reverseGeocode(
  latitude: number,
  longitude: number,
): Promise<GeocodeResult> {
  const key = cacheKey(`rev:${latitude.toFixed(4)},${longitude.toFixed(4)}`);
  const cached = cache.get(key);
  if (cached?.[0]) {
    return cached[0];
  }

  try {
    await waitForNominatimSlot();
    const url = new URL("https://nominatim.openstreetmap.org/reverse");
    url.searchParams.set("lat", String(latitude));
    url.searchParams.set("lon", String(longitude));
    url.searchParams.set("format", "jsonv2");
    url.searchParams.set("zoom", "12");

    const data = await fetchJson<NominatimResult>(url.toString());
    const result: GeocodeResult = {
      name: data.name || data.display_name.split(",")[0] || formatCoordinates(latitude, longitude),
      label: data.display_name,
      latitude,
      longitude,
      timezone: null,
      country: data.address?.country ?? null,
      source: "nominatim",
    };
    cache.set(key, [result]);
    return result;
  } catch {
    return {
      name: formatCoordinates(latitude, longitude),
      label: formatCoordinates(latitude, longitude),
      latitude,
      longitude,
      timezone: null,
      country: null,
      source: "coordinates",
    };
  }
}
