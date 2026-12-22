import { useEffect, useMemo, useRef, useState, type PointerEvent } from "react";
import { formatDayLabel, formatHeight, formatTime, formatWeekday } from "../lib/format";
import type { TideExtreme, TidePoint, TidePrediction } from "../types";

interface TideChartProps {
  tides: TidePrediction;
}

function interpolate(timeline: TidePoint[], time: number): TidePoint {
  if (timeline.length === 0) {
    return { time: new Date(time).toISOString(), height: 0 };
  }
  if (time <= new Date(timeline[0]!.time).getTime()) {
    return timeline[0]!;
  }
  const last = timeline[timeline.length - 1]!;
  if (time >= new Date(last.time).getTime()) {
    return last;
  }

  let low = 0;
  let high = timeline.length - 1;
  while (low < high - 1) {
    const mid = Math.floor((low + high) / 2);
    if (new Date(timeline[mid]!.time).getTime() <= time) {
      low = mid;
    } else {
      high = mid;
    }
  }

  const a = timeline[low]!;
  const b = timeline[high]!;
  const at = new Date(a.time).getTime();
  const bt = new Date(b.time).getTime();
  const ratio = bt === at ? 0 : (time - at) / (bt - at);
  return {
    time: new Date(time).toISOString(),
    height: a.height + (b.height - a.height) * ratio,
  };
}

function localMidnightTimes(start: number, end: number, timeZone: string): number[] {
  const marks: number[] = [];
  const formatter = new Intl.DateTimeFormat("en-CA", {
    timeZone,
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
  });

  let cursor = start;
  let previous = formatter.format(new Date(cursor));
  while (cursor <= end) {
    cursor += 15 * 60 * 1000;
    const current = formatter.format(new Date(cursor));
    if (current !== previous) {
      marks.push(cursor);
      previous = current;
    }
  }
  return marks.filter((mark) => mark > start + 30 * 60 * 1000 && mark < end - 30 * 60 * 1000);
}

function useElementWidth<T extends HTMLElement>() {
  const ref = useRef<T>(null);
  const [width, setWidth] = useState(320);

  useEffect(() => {
    const node = ref.current;
    if (!node) {
      return;
    }
    const update = () => setWidth(Math.max(280, Math.floor(node.clientWidth)));
    update();
    const observer = new ResizeObserver(update);
    observer.observe(node);
    return () => observer.disconnect();
  }, []);

  return { ref, width };
}

export function TideChart({ tides }: TideChartProps) {
  const { ref, width } = useElementWidth<HTMLDivElement>();
  const [scrub, setScrub] = useState<TidePoint | null>(null);
  const compact = width < 520;
  const height = compact ? 280 : 360;
  const pad = compact
    ? { top: 28, right: 10, bottom: 34, left: 36 }
    : { top: 36, right: 18, bottom: 42, left: 52 };

  const model = useMemo(() => {
    const start = new Date(tides.window.start).getTime();
    const end = new Date(tides.window.end).getTime();
    const now = new Date(tides.now.time).getTime();
    const heights = tides.timeline.map((point) => point.height);
    const minH = Math.min(...heights, tides.now.height);
    const maxH = Math.max(...heights, tides.now.height);
    const span = Math.max(maxH - minH, 0.4);
    const yMin = minH - span * 0.12;
    const yMax = maxH + span * 0.18;
    const innerW = width - pad.left - pad.right;
    const innerH = height - pad.top - pad.bottom;

    const xFor = (time: number) => pad.left + ((time - start) / (end - start)) * innerW;
    const yFor = (value: number) => pad.top + ((yMax - value) / (yMax - yMin)) * innerH;

    const points = tides.timeline.map((point) => {
      const time = new Date(point.time).getTime();
      return { x: xFor(time), y: yFor(point.height), time, height: point.height };
    });

    const line = points
      .map((point, index) => `${index === 0 ? "M" : "L"}${point.x.toFixed(2)},${point.y.toFixed(2)}`)
      .join(" ");
    const area = `${line} L${points.at(-1)?.x.toFixed(2)},${(height - pad.bottom).toFixed(2)} L${points[0]?.x.toFixed(2)},${(height - pad.bottom).toFixed(2)} Z`;

    return {
      start,
      end,
      now,
      yMin,
      yMax,
      xFor,
      yFor,
      line,
      area,
      midnights: localMidnightTimes(start, end, tides.timezone),
      innerW,
    };
  }, [tides, width, height, pad.bottom, pad.left, pad.right, pad.top]);

  function handlePointer(event: PointerEvent<SVGSVGElement>) {
    const svg = event.currentTarget;
    const rect = svg.getBoundingClientRect();
    const x = event.clientX - rect.left;
    const clamped = Math.min(Math.max(x, pad.left), width - pad.right);
    const ratio = (clamped - pad.left) / model.innerW;
    const time = model.start + ratio * (model.end - model.start);
    setScrub(interpolate(tides.timeline, time));
  }

  const active = scrub ?? tides.now;
  const activeTime = new Date(active.time).getTime();
  const markerX = model.xFor(activeTime);
  const markerY = model.yFor(active.height);
  const nowX = model.xFor(model.now);
  const yTicks = [model.yMin, (model.yMin + model.yMax) / 2, model.yMax];
  const labeled = labelExtremes(tides.extremes, model.xFor, compact ? 46 : 62);

  return (
    <section className="chart-panel" aria-label="Tide curve">
      <div className="chart-toolbar">
        <div>
          <p className="eyebrow">Last 24 hours to next 3 days</p>
          <h3>Tide curve</h3>
        </div>
        <p className="scrub-readout" data-testid="scrub-readout">
          {formatDayLabel(active.time, tides.timezone)} · {formatTime(active.time, tides.timezone)} ·{" "}
          {formatHeight(active.height, tides.units)}
        </p>
      </div>

      <div className="chart-wrap" ref={ref}>
        <svg
          className="tide-chart"
          width={width}
          height={height}
          viewBox={`0 0 ${width} ${height}`}
          role="img"
          aria-label="Sinusoidal tide height from 24 hours ago through the next 3 days"
          onPointerDown={(event) => {
            event.currentTarget.setPointerCapture(event.pointerId);
            handlePointer(event);
          }}
          onPointerMove={handlePointer}
          onPointerLeave={() => setScrub(null)}
        >
          <defs>
            <linearGradient id="tide-fill" x1="0" x2="0" y1="0" y2="1">
              <stop offset="0%" stopColor="#3ee0c5" stopOpacity="0.38" />
              <stop offset="100%" stopColor="#3ee0c5" stopOpacity="0.02" />
            </linearGradient>
            <filter id="now-glow" x="-80%" y="-80%" width="260%" height="260%">
              <feGaussianBlur stdDeviation="4.5" result="blur" />
              <feMerge>
                <feMergeNode in="blur" />
                <feMergeNode in="SourceGraphic" />
              </feMerge>
            </filter>
          </defs>

          <rect
            className="past-shade"
            x={pad.left}
            y={pad.top}
            width={Math.max(nowX - pad.left, 0)}
            height={height - pad.top - pad.bottom}
          />
          <rect
            className="future-shade"
            x={nowX}
            y={pad.top}
            width={Math.max(width - pad.right - nowX, 0)}
            height={height - pad.top - pad.bottom}
          />

          {yTicks.map((tick) => (
            <g key={tick}>
              <line
                className="grid-line"
                x1={pad.left}
                x2={width - pad.right}
                y1={model.yFor(tick)}
                y2={model.yFor(tick)}
              />
              <text className="axis-label" x={pad.left - 6} y={model.yFor(tick) + 4} textAnchor="end">
                {tick.toFixed(tides.units === "ft" ? 0 : 1)}
              </text>
            </g>
          ))}

          {model.midnights.map((mark) => {
            const x = model.xFor(mark);
            return (
              <g key={mark}>
                <line className="day-line" x1={x} x2={x} y1={pad.top} y2={height - pad.bottom} />
                <text className="day-label" x={Math.min(x + 4, width - 28)} y={pad.top - 10}>
                  {formatWeekday(new Date(mark).toISOString(), tides.timezone)}
                </text>
              </g>
            );
          })}

          <path className="tide-area" d={model.area} />
          <path className="tide-line" d={model.line} />

          {labeled.map(({ event, x, showLabel }) => (
            <ExtremeMark
              key={`${event.type}-${event.time}`}
              event={event}
              x={x}
              y={model.yFor(event.height)}
              units={tides.units}
              timeZone={tides.timezone}
              chartTop={pad.top}
              chartBottom={height - pad.bottom}
              chartWidth={width}
              showLabel={showLabel}
              compact={compact}
            />
          ))}

          <line className="now-line" x1={nowX} x2={nowX} y1={pad.top} y2={height - pad.bottom} />
          <text className="now-label" x={nowX} y={height - 12} textAnchor="middle">
            Now
          </text>
          <circle
            className="now-marker"
            cx={model.xFor(model.now)}
            cy={model.yFor(tides.now.height)}
            r="7"
            filter="url(#now-glow)"
          />

          {scrub ? (
            <>
              <line
                className="scrub-line"
                x1={markerX}
                x2={markerX}
                y1={pad.top}
                y2={height - pad.bottom}
              />
              <circle className="scrub-marker" cx={markerX} cy={markerY} r="5" />
            </>
          ) : null}
        </svg>
      </div>
      <p className="chart-hint">Drag or hover along the curve to read the exact height and time.</p>
    </section>
  );
}

function labelExtremes(
  extremes: TideExtreme[],
  xFor: (time: number) => number,
  minGap: number,
): Array<{ event: TideExtreme; x: number; showLabel: boolean }> {
  let lastLabelX = Number.NEGATIVE_INFINITY;
  return extremes.map((event) => {
    const x = xFor(new Date(event.time).getTime());
    const showLabel = x - lastLabelX >= minGap;
    if (showLabel) {
      lastLabelX = x;
    }
    return { event, x, showLabel };
  });
}

function ExtremeMark({
  event,
  x,
  y,
  units,
  timeZone,
  chartTop,
  chartBottom,
  chartWidth,
  showLabel,
  compact,
}: {
  event: TideExtreme;
  x: number;
  y: number;
  units: "m" | "ft";
  timeZone: string;
  chartTop: number;
  chartBottom: number;
  chartWidth: number;
  showLabel: boolean;
  compact: boolean;
}) {
  const high = event.type === "high";
  const labelY = high ? Math.max(chartTop + 11, y - 14) : Math.min(chartBottom - 6, y + 16);
  const anchor = x < 28 ? "start" : x > chartWidth - 28 ? "end" : "middle";
  return (
    <g className={high ? "extreme extreme-high" : "extreme extreme-low"}>
      <circle cx={x} cy={y} r="3.5" />
      {showLabel ? (
        <>
          <text x={x} y={labelY} textAnchor={anchor}>
            {high ? "H" : "L"} {formatTime(event.time, timeZone)}
          </text>
          {compact ? null : (
            <text className="extreme-height" x={x} y={high ? labelY - 12 : labelY + 12} textAnchor={anchor}>
              {formatHeight(event.height, units)}
            </text>
          )}
        </>
      ) : null}
    </g>
  );
}
