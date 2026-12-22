import type { TideTrend } from "../types";

export function formatHeight(height: number, units: "m" | "ft"): string {
  const digits = units === "ft" ? 1 : 2;
  return `${height.toFixed(digits)} ${units}`;
}

export function formatDistance(km: number, units: "metric" | "imperial"): string {
  if (units === "imperial") {
    return `${(km * 0.621371).toFixed(1)} mi`;
  }
  return `${km.toFixed(1)} km`;
}

export function formatTime(iso: string, timeZone: string): string {
  return new Intl.DateTimeFormat("en-GB", {
    timeZone,
    hour: "2-digit",
    minute: "2-digit",
    hourCycle: "h23",
  }).format(new Date(iso));
}

export function formatDayLabel(iso: string, timeZone: string): string {
  return new Intl.DateTimeFormat("en-GB", {
    timeZone,
    weekday: "short",
    day: "numeric",
    month: "short",
  }).format(new Date(iso));
}

export function formatWeekday(iso: string, timeZone: string): string {
  return new Intl.DateTimeFormat("en-GB", {
    timeZone,
    weekday: "short",
  }).format(new Date(iso));
}

export function localDateKey(iso: string, timeZone: string): string {
  return new Intl.DateTimeFormat("en-CA", {
    timeZone,
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
  }).format(new Date(iso));
}

export function timezoneLabel(timeZone: string, iso: string): string {
  const parts = new Intl.DateTimeFormat("en-GB", {
    timeZone,
    timeZoneName: "short",
    hour: "2-digit",
  }).formatToParts(new Date(iso));
  const zone = parts.find((part) => part.type === "timeZoneName")?.value ?? timeZone;
  return `${timeZone} (${zone})`;
}

export function trendLabel(trend: TideTrend): string {
  switch (trend) {
    case "rising":
      return "Rising";
    case "falling":
      return "Falling";
    default: {
      const exhaustive: never = trend;
      return exhaustive;
    }
  }
}

export function addLocalDateKey(dateKey: string, days: number): string {
  const [year, month, day] = dateKey.split("-").map(Number);
  const utc = new Date(Date.UTC(year!, month! - 1, day! + days));
  return utc.toISOString().slice(0, 10);
}

export function formatDateKey(dateKey: string): string {
  return new Intl.DateTimeFormat("en-GB", {
    weekday: "short",
    day: "numeric",
    month: "short",
    timeZone: "UTC",
  }).format(new Date(`${dateKey}T12:00:00Z`));
}
