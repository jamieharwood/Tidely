import { DEFAULT_LOCATION, type SavedLocation, type UnitSystem } from "../types";

const LOCATION_KEY = "tidely.location";
const RECENTS_KEY = "tidely.recents";
const UNITS_KEY = "tidely.units";
const MAX_RECENTS = 8;

function readJson<T>(key: string): T | null {
  try {
    const raw = localStorage.getItem(key);
    return raw ? (JSON.parse(raw) as T) : null;
  } catch {
    return null;
  }
}

function isLocation(value: unknown): value is SavedLocation {
  if (!value || typeof value !== "object") {
    return false;
  }
  const location = value as SavedLocation;
  return (
    typeof location.name === "string" &&
    typeof location.label === "string" &&
    typeof location.latitude === "number" &&
    typeof location.longitude === "number"
  );
}

export function loadLocation(): SavedLocation {
  const stored = readJson<unknown>(LOCATION_KEY);
  return isLocation(stored) ? stored : DEFAULT_LOCATION;
}

export function saveLocation(location: SavedLocation): void {
  localStorage.setItem(LOCATION_KEY, JSON.stringify(location));
}

export function loadRecents(): SavedLocation[] {
  const stored = readJson<unknown>(RECENTS_KEY);
  if (!Array.isArray(stored)) {
    return [];
  }
  return stored.filter(isLocation).slice(0, MAX_RECENTS);
}

export function rememberLocation(location: SavedLocation): SavedLocation[] {
  const next = [
    location,
    ...loadRecents().filter(
      (item) =>
        !(
          item.latitude.toFixed(4) === location.latitude.toFixed(4) &&
          item.longitude.toFixed(4) === location.longitude.toFixed(4)
        ),
    ),
  ].slice(0, MAX_RECENTS);
  localStorage.setItem(RECENTS_KEY, JSON.stringify(next));
  return next;
}

export function loadUnits(): UnitSystem {
  return localStorage.getItem(UNITS_KEY) === "imperial" ? "imperial" : "metric";
}

export function saveUnits(units: UnitSystem): void {
  localStorage.setItem(UNITS_KEY, units);
}
