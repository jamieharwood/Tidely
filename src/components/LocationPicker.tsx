import { useEffect, useId, useRef, useState, type FormEvent } from "react";
import { reversePlace, searchPlaces } from "../lib/api";
import type { GeocodeResult, SavedLocation } from "../types";

interface LocationPickerProps {
  location: SavedLocation;
  recents: SavedLocation[];
  onSelect: (location: SavedLocation) => void;
}

function toSaved(result: GeocodeResult): SavedLocation {
  return {
    name: result.name,
    label: result.label,
    latitude: result.latitude,
    longitude: result.longitude,
  };
}

export function LocationPicker({ location, recents, onSelect }: LocationPickerProps) {
  const listId = useId();
  const [query, setQuery] = useState("");
  const [results, setResults] = useState<GeocodeResult[]>([]);
  const [open, setOpen] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const requestIdRef = useRef(0);

  useEffect(() => {
    const trimmed = query.trim();
    if (trimmed.length < 2) {
      setResults([]);
      setOpen(false);
      return;
    }

    const handle = window.setTimeout(() => {
      const requestId = ++requestIdRef.current;
      setBusy(true);
      setError(null);
      searchPlaces(trimmed)
        .then((next) => {
          if (requestId === requestIdRef.current) {
            setResults(next);
            setOpen(true);
          }
        })
        .catch((err: unknown) => {
          if (requestId === requestIdRef.current) {
            setError(err instanceof Error ? err.message : "Search failed");
            setResults([]);
          }
        })
        .finally(() => {
          if (requestId === requestIdRef.current) {
            setBusy(false);
          }
        });
    }, 280);

    return () => window.clearTimeout(handle);
  }, [query]);

  function choose(next: SavedLocation) {
    requestIdRef.current += 1;
    onSelect(next);
    setQuery("");
    setResults([]);
    setOpen(false);
    setError(null);
    setBusy(false);
  }

  async function onSubmit(event: FormEvent) {
    event.preventDefault();
    const trimmed = query.trim();
    if (!trimmed) {
      return;
    }
    setBusy(true);
    setError(null);
    try {
      const next = results[0] ? results : await searchPlaces(trimmed);
      if (!next[0]) {
        setError("No matching coastal places found");
        return;
      }
      choose(toSaved(next[0]));
    } catch (err) {
      setError(err instanceof Error ? err.message : "Search failed");
    } finally {
      setBusy(false);
    }
  }

  function useMyLocation() {
    if (!navigator.geolocation) {
      setError("Geolocation is not available in this browser");
      return;
    }
    setBusy(true);
    setError(null);
    navigator.geolocation.getCurrentPosition(
      async (position) => {
        const latitude = position.coords.latitude;
        const longitude = position.coords.longitude;
        try {
          const place = await reversePlace(latitude, longitude);
          choose({
            name: place.name,
            label: place.label,
            latitude,
            longitude,
          });
        } catch {
          choose({
            name: "My location",
            label: `${latitude.toFixed(4)}, ${longitude.toFixed(4)}`,
            latitude,
            longitude,
          });
        } finally {
          setBusy(false);
        }
      },
      (geoError) => {
        setBusy(false);
        setError(geoError.message || "Unable to read your location");
      },
      { enableHighAccuracy: true, timeout: 12000 },
    );
  }

  return (
    <section className="location-panel" aria-label="Location">
      <div className="location-current">
        <p className="eyebrow">Selected shore</p>
        <h2>{location.name}</h2>
        <p className="muted location-label">{location.label}</p>
      </div>

      <form className="search-form" onSubmit={onSubmit}>
        <label className="sr-only" htmlFor="place-search">
          Search town, city, beach, harbour, or coordinates
        </label>
        <input
          id="place-search"
          type="search"
          autoComplete="off"
          spellCheck={false}
          placeholder="Town, beach, harbour, or 51.36, 1.03"
          value={query}
          onChange={(event) => setQuery(event.target.value)}
          onFocus={() => results.length > 0 && setOpen(true)}
          aria-controls={listId}
          aria-expanded={open}
        />
        <button type="submit" className="btn" disabled={busy}>
          Search
        </button>
        <button type="button" className="btn btn-ghost" onClick={useMyLocation} disabled={busy}>
          Use my location
        </button>
      </form>

      {error ? <p className="form-error">{error}</p> : null}

      {open && results.length > 0 ? (
        <ul id={listId} className="search-results" role="listbox">
          {results.map((result) => (
            <li key={`${result.latitude},${result.longitude},${result.label}`}>
              <button type="button" onClick={() => choose(toSaved(result))}>
                <strong>{result.name}</strong>
                <span>{result.label}</span>
              </button>
            </li>
          ))}
        </ul>
      ) : null}

      {recents.length > 0 ? (
        <div className="recents">
          <p className="eyebrow">Recent</p>
          <div className="recent-chips">
            {recents.map((recent) => (
              <button
                key={`${recent.latitude},${recent.longitude}`}
                type="button"
                className={
                  recent.latitude === location.latitude && recent.longitude === location.longitude
                    ? "chip chip-active"
                    : "chip"
                }
                onClick={() => choose(recent)}
              >
                {recent.name}
              </button>
            ))}
          </div>
        </div>
      ) : null}
    </section>
  );
}
