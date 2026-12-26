use crate::format::{format_date_key, format_time, local_date_key};
use crate::types::TidePrediction;
use leptos::prelude::*;
use tidely_common::{add_local_date_key, format_height, ExtremeType};

#[component]
pub fn TideSchedule(tides: TidePrediction) -> impl IntoView {
    let today_key = local_date_key(&tides.now.time, &tides.timezone);
    let days = (0..4)
        .map(|offset| {
            let key = add_local_date_key(&today_key, offset);
            let label = if offset == 0 {
                "Today".to_string()
            } else {
                format_date_key(&key)
            };
            let events = tides
                .extremes
                .iter()
                .filter(|event| local_date_key(&event.time, &tides.timezone) == key)
                .cloned()
                .collect::<Vec<_>>();
            (key, label, events)
        })
        .collect::<Vec<_>>();
    let units = tides.units.clone();
    let zone = tides.timezone.clone();

    view! {
        <section class="schedule-panel" aria-label="High and low tide schedule">
            <div class="section-heading">
                <p class="eyebrow">"Today and the next 3 days"</p>
                <h3>"High and low tides"</h3>
            </div>
            <div class="schedule-grid">
                {days.into_iter().map(|(key, label, events)| {
                    let units = units.clone();
                    let zone = zone.clone();
                    view! {
                        <article class="schedule-day" data-day=key>
                            <h4>{label}</h4>
                            {if events.is_empty() {
                                view! { <p class="muted">"No extrema in range"</p> }.into_any()
                            } else {
                                view! {
                                    <ul>
                                        {events.into_iter().map(|event| {
                                            let high = event.kind == ExtremeType::High;
                                            view! {
                                                <li>
                                                    <span class=if high { "pill pill-high" } else { "pill pill-low" }>
                                                        {if high { "High" } else { "Low" }}
                                                    </span>
                                                    <span class="tide-time">{format_time(&event.time, &zone)}</span>
                                                    <strong class="tide-height">{format_height(event.height, &units)}</strong>
                                                </li>
                                            }
                                        }).collect_view()}
                                    </ul>
                                }.into_any()
                            }}
                        </article>
                    }
                }).collect_view()}
            </div>
        </section>
    }
}
