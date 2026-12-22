import { useEffect, useId, useRef } from "react";
import type { SavedLocation, UnitSystem } from "../types";

interface HeaderMenuProps {
  open: boolean;
  location: SavedLocation | null;
  units: UnitSystem;
  onOpenChange: (open: boolean) => void;
  onOpenLocation: () => void;
  onUnitsChange: (units: UnitSystem) => void;
}

function locationMenuLabel(location: SavedLocation | null): string {
  const name = location?.name.trim();
  return name ? name : "Location";
}

export function HeaderMenu({
  open,
  location,
  units,
  onOpenChange,
  onOpenLocation,
  onUnitsChange,
}: HeaderMenuProps) {
  const menuId = useId();
  const rootRef = useRef<HTMLDivElement>(null);
  const shoreLabel = locationMenuLabel(location);

  useEffect(() => {
    if (!open) {
      return;
    }

    function onKeyDown(event: KeyboardEvent) {
      if (event.key === "Escape") {
        event.preventDefault();
        onOpenChange(false);
      }
    }

    function onPointerDown(event: PointerEvent) {
      const root = rootRef.current;
      if (root && event.target instanceof Node && !root.contains(event.target)) {
        onOpenChange(false);
      }
    }

    document.addEventListener("keydown", onKeyDown);
    document.addEventListener("pointerdown", onPointerDown);
    return () => {
      document.removeEventListener("keydown", onKeyDown);
      document.removeEventListener("pointerdown", onPointerDown);
    };
  }, [open, onOpenChange]);

  function openLocation() {
    onOpenChange(false);
    onOpenLocation();
  }

  return (
    <div className="hamburger-menu" ref={rootRef}>
      <button
        type="button"
        className={open ? "menu-btn open" : "menu-btn"}
        aria-label="Menu"
        aria-haspopup="true"
        aria-expanded={open}
        aria-controls={menuId}
        onClick={() => onOpenChange(!open)}
      >
        <span className="menu-icon" aria-hidden="true">
          <span />
          <span />
          <span />
        </span>
      </button>

      {open ? (
        <div id={menuId} className="menu-dropdown" role="dialog" aria-label="Menu">
          <section className="menu-section">
            <p className="menu-label">Location</p>
            <button
              type="button"
              className="menu-location"
              onClick={openLocation}
              aria-haspopup="dialog"
              aria-controls="select-shore-dialog"
              title={shoreLabel}
            >
              <span className="menu-location-label">{shoreLabel}</span>
            </button>
          </section>

          <section className="menu-section">
            <p className="menu-label" id={`${menuId}-units`}>
              Measurement
            </p>
            <div className="unit-segmented" role="radiogroup" aria-labelledby={`${menuId}-units`}>
              <button
                type="button"
                className={units === "metric" ? "unit-seg active" : "unit-seg"}
                role="radio"
                aria-checked={units === "metric"}
                onClick={() => onUnitsChange("metric")}
              >
                m
              </button>
              <button
                type="button"
                className={units === "imperial" ? "unit-seg active" : "unit-seg"}
                role="radio"
                aria-checked={units === "imperial"}
                onClick={() => onUnitsChange("imperial")}
              >
                ft
              </button>
            </div>
          </section>
        </div>
      ) : null}
    </div>
  );
}
