import { useEffect, useId, useRef, useState, type FormEvent, type MouseEvent } from "react";
import { reversePlace, searchPlaces } from "../lib/api";
import type { GeocodeResult, SavedLocation } from "../types";

interface LocationPickerProps {
  open: boolean;
  location: SavedLocation;
  recents: SavedLocation[];
  onSelect: (location: SavedLocation) => void;
  onClose: () => void;
}

function toSaved(result: GeocodeResult): SavedLocation {
  return {
    name: result.name,
    label: result.label,
    latitude: result.latitude,
    longitude: result.longitude,
  };
}

function focusableElements(root: HTMLElement): HTMLElement[] {
  return [...root.querySelectorAll<HTMLElement>("button:not([disabled]), input:not([disabled]), [href], [tabindex]:not([tabindex='-1'])")].filter(
    (element) => !element.hasAttribute("disabled") && element.tabIndex !== -1,
  );
}

export function LocationPicker({ open, location, recents, onSelect, onClose }: LocationPickerProps) {
  const titleId = useId();
  const listId = useId();
  const dialogRef = useRef<HTMLDivElement>(null);
  const searchRef = useRef<HTMLInputElement>(null);
  const [query, setQuery] = useState("");
  const [results, setResults] = useState<GeocodeResult[]>([]);
  const [resultsOpen, setResultsOpen] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const requestIdRef = useRef(0);

  useEffect(() => {
    if (!open) {
      setQuery("");
      setResults([]);
      setResultsOpen(false);
      setError(null);
      setBusy(false);
      requestIdRef.current += 1;
      return;
    }

    const previouslyFocused = document.activeElement instanceof HTMLElement ? document.activeElement : null;
    const previousOverflow = document.body.style.overflow;
    document.body.style.overflow = "hidden";
    const focusTimer = window.setTimeout(() => {
      searchRef.current?.focus();
    }, 0);

    function onKeyDown(event: KeyboardEvent) {
      if (event.key === "Escape") {
        event.preventDefault();
        onClose();
        return;
      }
      if (event.key !== "Tab") {
        return;
      }
      const dialog = dialogRef.current;
      if (!dialog) {
        return;
      }
      const nodes = focusableElements(dialog);
      if (nodes.length === 0) {
        event.preventDefault();
        dialog.focus();
        return;
      }
      const first = nodes[0]!;
      const last = nodes[nodes.length - 1]!;
      if (event.shiftKey && document.activeElement === first) {
        event.preventDefault();
        last.focus();
      } else if (!event.shiftKey && document.activeElement === last) {
        event.preventDefault();
        first.focus();
      }
    }

    document.addEventListener("keydown", onKeyDown);
    return () => {
      window.clearTimeout(focusTimer);
      document.removeEventListener("keydown", onKeyDown);
      document.body.style.overflow = previousOverflow;
      previouslyFocused?.focus();
    };
  }, [open, onClose]);

  useEffect(() => {
    if (!open) {
      return;
    }

    const trimmed = query.trim();
    if (trimmed.length < 2) {
      setResults([]);
      setResultsOpen(false);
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
            setResultsOpen(true);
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
  }, [open, query]);

  function choose(next: SavedLocation) {
    requestIdRef.current += 1;
    onSelect(next);
    setQuery("");
    setResults([]);
    setResultsOpen(false);
    setError(null);
    setBusy(false);
    onClose();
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

  function onBackdropClick(event: MouseEvent<HTMLDivElement>) {
    if (event.target === event.currentTarget) {
      onClose();
    }
  }

  if (!open) {
    return null;
  }

  return (
    <div className="modal-backdrop" onClick={onBackdropClick}>
      <div
        ref={dialogRef}
        id="select-shore-dialog"
        className="location-modal"
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
        tabIndex={-1}
      >
        <div className="modal-header">
          <div className="location-current">
            <p className="eyebrow">Select shore</p>
            <h2 id={titleId}>{location.name}</h2>
            <p className="muted location-label">{location.label}</p>
          </div>
          <button type="button" className="modal-close" onClick={onClose} aria-label="Close location picker">
            Close
          </button>
        </div>

        <form className="search-form" onSubmit={onSubmit}>
          <label className="sr-only" htmlFor="place-search">
            Search town, city, beach, harbour, or coordinates
          </label>
          <input
            ref={searchRef}
            id="place-search"
            type="search"
            autoComplete="off"
            spellCheck={false}
            placeholder="Town, beach, harbour, or 51.36, 1.03"
            value={query}
            onChange={(event) => setQuery(event.target.value)}
            onFocus={() => results.length > 0 && setResultsOpen(true)}
            aria-controls={listId}
            aria-expanded={resultsOpen}
          />
          <button type="submit" className="btn" disabled={busy}>
            Search
          </button>
          <button type="button" className="btn btn-ghost" onClick={useMyLocation} disabled={busy}>
            Use my location
          </button>
        </form>

        {error ? <p className="form-error">{error}</p> : null}

        {resultsOpen && results.length > 0 ? (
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
      </div>
    </div>
  );
}
