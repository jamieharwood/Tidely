import type { GeocodeResult, TidePrediction, UnitSystem } from "../types";

async function readJson<T>(response: Response): Promise<T> {
  const body = (await response.json()) as T & { error?: string };
  if (!response.ok) {
    throw new Error(body.error || `Request failed (${response.status})`);
  }
  return body;
}

export async function fetchTides(
  latitude: number,
  longitude: number,
  units: UnitSystem,
): Promise<TidePrediction> {
  const params = new URLSearchParams({
    lat: String(latitude),
    lon: String(longitude),
    units,
  });
  const response = await fetch(`/api/tides?${params.toString()}`);
  return readJson<TidePrediction>(response);
}

export async function searchPlaces(query: string): Promise<GeocodeResult[]> {
  const params = new URLSearchParams({ q: query });
  const response = await fetch(`/api/geocode?${params.toString()}`);
  const body = await readJson<{ results: GeocodeResult[] }>(response);
  return body.results;
}

export async function reversePlace(
  latitude: number,
  longitude: number,
): Promise<GeocodeResult> {
  const params = new URLSearchParams({
    lat: String(latitude),
    lon: String(longitude),
  });
  const response = await fetch(`/api/reverse?${params.toString()}`);
  const body = await readJson<{ result: GeocodeResult }>(response);
  return body.result;
}
