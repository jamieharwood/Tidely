import { addLocalDateKey, formatDateKey, formatHeight, formatTime, localDateKey } from "../lib/format";
import type { TidePrediction } from "../types";

interface TideScheduleProps {
  tides: TidePrediction;
}

export function TideSchedule({ tides }: TideScheduleProps) {
  const todayKey = localDateKey(tides.now.time, tides.timezone);
  const days = [0, 1, 2, 3].map((offset) => {
    const key = addLocalDateKey(todayKey, offset);
    return {
      key,
      label: offset === 0 ? "Today" : formatDateKey(key),
      events: tides.extremes.filter((event) => localDateKey(event.time, tides.timezone) === key),
    };
  });

  return (
    <section className="schedule-panel" aria-label="High and low tide schedule">
      <div className="section-heading">
        <p className="eyebrow">Today and the next 3 days</p>
        <h3>High and low tides</h3>
      </div>
      <div className="schedule-grid">
        {days.map((day) => (
          <article key={day.key} className="schedule-day">
            <h4>{day.label}</h4>
            {day.events.length === 0 ? (
              <p className="muted">No extrema in range</p>
            ) : (
              <ul>
                {day.events.map((event) => (
                  <li key={`${event.type}-${event.time}`}>
                    <span className={`pill pill-${event.type}`}>{event.type === "high" ? "High" : "Low"}</span>
                    <span>{formatTime(event.time, tides.timezone)}</span>
                    <strong>{formatHeight(event.height, tides.units)}</strong>
                  </li>
                ))}
              </ul>
            )}
          </article>
        ))}
      </div>
    </section>
  );
}
