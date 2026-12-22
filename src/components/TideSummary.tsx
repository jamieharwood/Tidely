import { formatDayLabel, formatHeight, formatTime, trendLabel } from "../lib/format";
import type { TidePrediction } from "../types";

interface TideSummaryProps {
  tides: TidePrediction;
}

export function TideSummary({ tides }: TideSummaryProps) {
  const unit = tides.units;
  const zone = tides.timezone;

  return (
    <section className="summary-grid" aria-label="Current tide summary">
      <article className="summary-card summary-now">
        <p className="eyebrow">Current tide</p>
        <p className="summary-value">{formatHeight(tides.now.height, unit)}</p>
        <p className={`trend trend-${tides.now.trend}`}>
          <span aria-hidden="true">{tides.now.trend === "rising" ? "▲" : "▼"}</span>
          {trendLabel(tides.now.trend)}
        </p>
      </article>

      <article className="summary-card">
        <p className="eyebrow">Next high</p>
        {tides.nextHigh ? (
          <>
            <p className="summary-value">{formatTime(tides.nextHigh.time, zone)}</p>
            <p className="muted">
              {formatHeight(tides.nextHigh.height, unit)} · {formatDayLabel(tides.nextHigh.time, zone)}
            </p>
          </>
        ) : (
          <p className="muted">No high tide in the next 3 days</p>
        )}
      </article>

      <article className="summary-card">
        <p className="eyebrow">Next low</p>
        {tides.nextLow ? (
          <>
            <p className="summary-value">{formatTime(tides.nextLow.time, zone)}</p>
            <p className="muted">
              {formatHeight(tides.nextLow.height, unit)} · {formatDayLabel(tides.nextLow.time, zone)}
            </p>
          </>
        ) : (
          <p className="muted">No low tide in the next 3 days</p>
        )}
      </article>
    </section>
  );
}
