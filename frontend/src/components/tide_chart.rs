use crate::format::{format_day_label, format_time, format_weekday, iso_from_ms, parse_time_ms};
use crate::types::{TidePoint, TidePrediction};
use leptos::prelude::*;
use tidely_common::{format_height, ExtremeType};
use wasm_bindgen::closure::Closure;
use wasm_bindgen::JsCast;

fn interpolate(timeline: &[TidePoint], time: f64) -> TidePoint {
    if timeline.is_empty() {
        return TidePoint {
            time: iso_from_ms(time),
            height: 0.0,
        };
    }
    if time <= parse_time_ms(&timeline[0].time) {
        return timeline[0].clone();
    }
    let last = timeline.last().unwrap();
    if time >= parse_time_ms(&last.time) {
        return last.clone();
    }
    let mut low = 0usize;
    let mut high = timeline.len() - 1;
    while low < high - 1 {
        let mid = (low + high) / 2;
        if parse_time_ms(&timeline[mid].time) <= time {
            low = mid;
        } else {
            high = mid;
        }
    }
    let a = &timeline[low];
    let b = &timeline[high];
    let at = parse_time_ms(&a.time);
    let bt = parse_time_ms(&b.time);
    let ratio = if bt == at {
        0.0
    } else {
        (time - at) / (bt - at)
    };
    TidePoint {
        time: iso_from_ms(time),
        height: a.height + (b.height - a.height) * ratio,
    }
}

fn local_midnight_times(start: f64, end: f64, time_zone: &str) -> Vec<f64> {
    let mut marks = Vec::new();
    let mut cursor = start;
    let mut previous = crate::format::local_date_key(&iso_from_ms(cursor), time_zone);
    while cursor <= end {
        cursor += 15.0 * 60.0 * 1000.0;
        let current = crate::format::local_date_key(&iso_from_ms(cursor), time_zone);
        if current != previous {
            marks.push(cursor);
            previous = current;
        }
    }
    marks
        .into_iter()
        .filter(|mark| *mark > start + 30.0 * 60.0 * 1000.0 && *mark < end - 30.0 * 60.0 * 1000.0)
        .collect()
}

#[component]
pub fn TideChart(tides: TidePrediction) -> impl IntoView {
    let wrap_ref = NodeRef::<leptos::html::Div>::new();
    let width = RwSignal::new(320.0);
    let scrub = RwSignal::new(None::<TidePoint>);

    Effect::new(move |_| {
        let Some(node) = wrap_ref.get() else {
            return;
        };
        let update = {
            let node = node.clone();
            move || {
                let next = (node.client_width() as f64).floor().max(280.0);
                width.set(next);
            }
        };
        update();
        let callback = Closure::<dyn FnMut(js_sys::Array)>::new(move |_entries: js_sys::Array| {
            update();
        });
        if let Ok(observer) = web_sys::ResizeObserver::new(callback.as_ref().unchecked_ref()) {
            observer.observe(&node);
            callback.forget();
            std::mem::forget(observer);
        }
    });

    let tides_for_model = tides.clone();
    let model = Memo::new(move |_| {
        let tides = tides_for_model.clone();
        let width = width.get();
        let compact = width < 520.0;
        let height = if compact { 280.0 } else { 360.0 };
        let pad = if compact {
            (28.0, 10.0, 34.0, 36.0)
        } else {
            (36.0, 18.0, 42.0, 52.0)
        };
        let start = parse_time_ms(&tides.window.start);
        let end = parse_time_ms(&tides.window.end);
        let now = parse_time_ms(&tides.now.time);
        let mut min_h = tides.now.height;
        let mut max_h = tides.now.height;
        for point in &tides.timeline {
            min_h = min_h.min(point.height);
            max_h = max_h.max(point.height);
        }
        let span = (max_h - min_h).max(0.4);
        let y_min = min_h - span * 0.12;
        let y_max = max_h + span * 0.18;
        let inner_w = width - pad.3 - pad.1;
        let inner_h = height - pad.0 - pad.2;
        let x_for = move |time: f64| pad.3 + ((time - start) / (end - start)) * inner_w;
        let y_for = move |value: f64| pad.0 + ((y_max - value) / (y_max - y_min)) * inner_h;
        let points: Vec<(f64, f64)> = tides
            .timeline
            .iter()
            .map(|point| (x_for(parse_time_ms(&point.time)), y_for(point.height)))
            .collect();
        let line = points
            .iter()
            .enumerate()
            .map(|(index, (x, y))| {
                format!("{}{:.2},{:.2}", if index == 0 { "M" } else { "L" }, x, y)
            })
            .collect::<Vec<_>>()
            .join(" ");
        let area = if let (Some(first), Some(last)) = (points.first(), points.last()) {
            format!(
                "{line} L{:.2},{:.2} L{:.2},{:.2} Z",
                last.0,
                height - pad.2,
                first.0,
                height - pad.2
            )
        } else {
            String::new()
        };
        ChartModel {
            start,
            end,
            now,
            y_min,
            y_max,
            width,
            height,
            pad,
            inner_w,
            line,
            area,
            midnights: local_midnight_times(start, end, &tides.timezone),
            compact,
        }
    });

    let handle_pointer = {
        let tides = tides.clone();
        move |event: web_sys::PointerEvent| {
            let model = model.get();
            let Some(target) = event.current_target() else {
                return;
            };
            let Ok(svg) = target.dyn_into::<web_sys::Element>() else {
                return;
            };
            let rect = svg.get_bounding_client_rect();
            let x = event.client_x() as f64 - rect.left();
            let clamped = x.clamp(model.pad.3, model.width - model.pad.1);
            let ratio = (clamped - model.pad.3) / model.inner_w;
            let time = model.start + ratio * (model.end - model.start);
            scrub.set(Some(interpolate(&tides.timeline, time)));
        }
    };

    let tides_view = tides.clone();
    view! {
        <section class="chart-panel" aria-label="Tide curve">
            <div class="chart-toolbar">
                <div>
                    <p class="eyebrow">"Last 24 hours to next 3 days"</p>
                    <h3>"Tide curve"</h3>
                </div>
                <p class="scrub-readout" data-testid="scrub-readout">
                    {move || {
                        let active = scrub.get().unwrap_or_else(|| TidePoint {
                            time: tides_view.now.time.clone(),
                            height: tides_view.now.height,
                        });
                        format!(
                            "{} · {} · {}",
                            format_day_label(&active.time, &tides_view.timezone),
                            format_time(&active.time, &tides_view.timezone),
                            format_height(active.height, &tides_view.units)
                        )
                    }}
                </p>
            </div>
            <div class="chart-wrap" node_ref=wrap_ref>
                {move || {
                    let model = model.get();
                    let tides = tides.clone();
                    let handle_pointer = handle_pointer.clone();
                    let handle_down = handle_pointer.clone();
                    let active = scrub.get().unwrap_or_else(|| TidePoint {
                        time: tides.now.time.clone(),
                        height: tides.now.height,
                    });
                    let active_time = parse_time_ms(&active.time);
                    let marker_x = model.x_for(active_time);
                    let marker_y = model.y_for(active.height);
                    let now_x = model.x_for(model.now);
                    let y_ticks = [model.y_min, (model.y_min + model.y_max) / 2.0, model.y_max];
                    let labeled = label_extremes(&tides, &model);
                    view! {
                        <svg
                            class="tide-chart"
                            width=model.width
                            height=model.height
                            viewBox=format!("0 0 {} {}", model.width, model.height)
                            role="img"
                            aria-label="Sinusoidal tide height from 24 hours ago through the next 3 days"
                            on:pointerdown=move |event| {
                                if let Some(target) = event.current_target() {
                                    if let Ok(el) = target.dyn_into::<web_sys::Element>() {
                                        let _ = el.set_pointer_capture(event.pointer_id());
                                    }
                                }
                                handle_down(event);
                            }
                            on:pointermove=handle_pointer
                            on:pointerleave=move |_| scrub.set(None)
                        >
                            <defs>
                                <linearGradient id="tide-fill" x1="0" x2="0" y1="0" y2="1">
                                    <stop offset="0%" stop-color="#3ee0c5" stop-opacity="0.38"></stop>
                                    <stop offset="100%" stop-color="#3ee0c5" stop-opacity="0.02"></stop>
                                </linearGradient>
                                <filter id="now-glow" x="-80%" y="-80%" width="260%" height="260%">
                                    <feGaussianBlur stdDeviation="4.5" result="blur"></feGaussianBlur>
                                    <feMerge>
                                        <feMergeNode in="blur"></feMergeNode>
                                        <feMergeNode in="SourceGraphic"></feMergeNode>
                                    </feMerge>
                                </filter>
                            </defs>
                            <rect class="past-shade" x=model.pad.3 y=model.pad.0 width=(now_x - model.pad.3).max(0.0) height=model.height - model.pad.0 - model.pad.2></rect>
                            <rect class="future-shade" x=now_x y=model.pad.0 width=(model.width - model.pad.1 - now_x).max(0.0) height=model.height - model.pad.0 - model.pad.2></rect>
                            {y_ticks.into_iter().map(|tick| {
                                let y = model.y_for(tick);
                                let digits = if tides.units == "ft" { 0 } else { 1 };
                                view! {
                                    <g>
                                        <line class="grid-line" x1=model.pad.3 x2=model.width - model.pad.1 y1=y y2=y></line>
                                        <text class="axis-label" x=model.pad.3 - 6.0 y=y + 4.0 text-anchor="end">{format!("{tick:.digits$}", digits = digits)}</text>
                                    </g>
                                }
                            }).collect_view()}
                            {model.midnights.iter().copied().map(|mark| {
                                let x = model.x_for(mark);
                                view! {
                                    <g>
                                        <line class="day-line" x1=x x2=x y1=model.pad.0 y2=model.height - model.pad.2></line>
                                        <text class="day-label" x=(x + 4.0).min(model.width - 28.0) y=model.pad.0 - 10.0>
                                            {format_weekday(&iso_from_ms(mark), &tides.timezone)}
                                        </text>
                                    </g>
                                }
                            }).collect_view()}
                            <path class="tide-area" d=model.area.clone()></path>
                            <path class="tide-line" d=model.line.clone()></path>
                            {labeled.into_iter().map(|item| extreme_mark(item, &model, &tides)).collect_view()}
                            <line class="now-line" x1=now_x x2=now_x y1=model.pad.0 y2=model.height - model.pad.2></line>
                            <text class="now-label" x=now_x y=model.height - 12.0 text-anchor="middle">"Now"</text>
                            <circle class="now-marker" cx=model.x_for(model.now) cy=model.y_for(tides.now.height) r="7" filter="url(#now-glow)"></circle>
                            {scrub.get().map(|_| view! {
                                <line class="scrub-line" x1=marker_x x2=marker_x y1=model.pad.0 y2=model.height - model.pad.2></line>
                                <circle class="scrub-marker" cx=marker_x cy=marker_y r="5"></circle>
                            })}
                        </svg>
                    }
                }}
            </div>
            <p class="chart-hint">"Drag or hover along the curve to read the exact height and time."</p>
        </section>
    }
}

#[derive(Clone, PartialEq)]
struct ChartModel {
    start: f64,
    end: f64,
    now: f64,
    y_min: f64,
    y_max: f64,
    width: f64,
    height: f64,
    pad: (f64, f64, f64, f64),
    inner_w: f64,
    line: String,
    area: String,
    midnights: Vec<f64>,
    compact: bool,
}

impl ChartModel {
    fn x_for(&self, time: f64) -> f64 {
        self.pad.3 + ((time - self.start) / (self.end - self.start)) * self.inner_w
    }
    fn y_for(&self, value: f64) -> f64 {
        let inner_h = self.height - self.pad.0 - self.pad.2;
        self.pad.0 + ((self.y_max - value) / (self.y_max - self.y_min)) * inner_h
    }
}

struct LabeledExtreme {
    event: crate::types::TideExtreme,
    x: f64,
    show_label: bool,
}

fn label_extremes(tides: &TidePrediction, model: &ChartModel) -> Vec<LabeledExtreme> {
    let min_gap = if model.compact { 46.0 } else { 62.0 };
    let mut last_label_x = f64::NEG_INFINITY;
    tides
        .extremes
        .iter()
        .map(|event| {
            let x = model.x_for(parse_time_ms(&event.time));
            let show_label = x - last_label_x >= min_gap;
            if show_label {
                last_label_x = x;
            }
            LabeledExtreme {
                event: event.clone(),
                x,
                show_label,
            }
        })
        .collect()
}

fn extreme_mark(item: LabeledExtreme, model: &ChartModel, tides: &TidePrediction) -> impl IntoView {
    let high = item.event.kind == ExtremeType::High;
    let y = model.y_for(item.event.height);
    let chart_bottom = model.height - model.pad.2;
    let label_y = if high {
        (model.pad.0 + 11.0).max(y - 14.0)
    } else {
        (chart_bottom - 6.0).min(y + 16.0)
    };
    let anchor = if item.x < 28.0 {
        "start"
    } else if item.x > model.width - 28.0 {
        "end"
    } else {
        "middle"
    };
    view! {
        <g class=if high { "extreme extreme-high" } else { "extreme extreme-low" }>
            <circle cx=item.x cy=y r="3.5"></circle>
            {item.show_label.then(|| view! {
                <text x=item.x y=label_y text-anchor=anchor>
                    {format!("{} {}", if high { "H" } else { "L" }, format_time(&item.event.time, &tides.timezone))}
                </text>
                {(!model.compact).then(|| view! {
                    <text class="extreme-height" x=item.x y=if high { label_y - 12.0 } else { label_y + 12.0 } text-anchor=anchor>
                        {format_height(item.event.height, &tides.units)}
                    </text>
                })}
            })}
        </g>
    }
}
