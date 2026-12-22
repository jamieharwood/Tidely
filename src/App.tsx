import { useCallback, useEffect, useMemo, useState } from "react";
import { LocationPicker } from "./components/LocationPicker";
import { TideChart } from "./components/TideChart";
import { TideSchedule } from "./components/TideSchedule";
import { TideSummary } from "./components/TideSummary";
import { fetchTides } from "./lib/api";
import { formatDistance, timezoneLabel } from "./lib/format";
import {
  loadLocation,
  loadRecents,
  loadUnits,
  rememberLocation,
  saveLocation,
  saveUnits,
} from "./lib/storage";
import type { SavedLocation, TidePrediction, UnitSystem } from "./types";

function locationButtonLabel(location: SavedLocation | null): string {
  const name = location?.name.trim();
  return name ? name : "Location";
}

export default function App() {
  const [location, setLocation] = useState<SavedLocation>(() => loadLocation());
  const [recents, setRecents] = useState<SavedLocation[]>(() => loadRecents());
  const [units, setUnits] = useState<UnitSystem>(() => loadUnits());
  const [tides, setTides] = useState<TidePrediction | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [pickerOpen, setPickerOpen] = useState(false);

  const closePicker = useCallback(() => {
    setPickerOpen(false);
  }, []);

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    setError(null);
    fetchTides(location.latitude, location.longitude, units)
      .then((result) => {
        if (!cancelled) {
          setTides(result);
        }
      })
      .catch((err: unknown) => {
        if (!cancelled) {
          setError(err instanceof Error ? err.message : "Unable to load tides");
        }
      })
      .finally(() => {
        if (!cancelled) {
          setLoading(false);
        }
      });

    const refresh = window.setInterval(() => {
      fetchTides(location.latitude, location.longitude, units)
        .then((result) => {
          if (!cancelled) {
            setTides(result);
          }
        })
        .catch(() => undefined);
    }, 60_000);

    return () => {
      cancelled = true;
      window.clearInterval(refresh);
    };
  }, [location, units]);

  const stationLine = useMemo(() => {
    if (!tides) {
      return null;
    }
    const stationName =
      tides.station.locality && tides.station.locality !== tides.station.name
        ? `${tides.station.locality} (${tides.station.name})`
        : tides.station.name;
    return `${stationName} · ${formatDistance(tides.station.distanceKm, units)} · datum ${tides.station.datum} · ${tides.station.source}`;
  }, [tides, units]);

  function selectLocation(next: SavedLocation) {
    setLocation(next);
    saveLocation(next);
    setRecents(rememberLocation(next));
  }

  function toggleUnits() {
    const next = units === "metric" ? "imperial" : "metric";
    setUnits(next);
    saveUnits(next);
  }

  const shoreLabel = locationButtonLabel(location);

  return (
    <div className="app-shell">
      <header className="app-header">
        <div className="brand">
          <span className="brand-mark" aria-hidden="true" />
          <div className="brand-copy">
            <p className="brand-kicker">Ocean tides</p>
            <h1>Tidely</h1>
          </div>
        </div>
        <div className="header-actions">
          <button
            type="button"
            className="location-toggle"
            onClick={() => setPickerOpen(true)}
            aria-haspopup="dialog"
            aria-expanded={pickerOpen}
            aria-controls="select-shore-dialog"
            title={shoreLabel}
          >
            <span className="location-toggle-label">{shoreLabel}</span>
          </button>
          <button type="button" className="units-toggle" onClick={toggleUnits} aria-pressed={units === "imperial"}>
            {units === "metric" ? "Metres" : "Feet"}
          </button>
        </div>
      </header>

      <LocationPicker
        open={pickerOpen}
        location={location}
        recents={recents}
        onSelect={selectLocation}
        onClose={closePicker}
      />

      {loading && !tides ? <p className="status-banner">Loading tide predictions…</p> : null}
      {error ? <p className="status-banner status-error">{error}</p> : null}

      {tides ? (
        <>
          <TideChart tides={tides} />
          <TideSchedule tides={tides} />
          <TideSummary tides={tides} />

          <section className="station-banner">
            <div>
              <p className="eyebrow">Nearest reference station</p>
              <p className="station-name">{stationLine}</p>
              <p className="muted">
                Times in {timezoneLabel(tides.timezone, tides.now.time)}
                {tides.station.distanceKm > 50
                  ? " · this shore is inland of the nearest gauge, so treat heights as indicative"
                  : ""}
              </p>
            </div>
          </section>

          <footer className="app-footer">
            <p>{tides.disclaimer}</p>
            <p>{tides.station.attribution}</p>
          </footer>
        </>
      ) : null}
    </div>
  );
}
