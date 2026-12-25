use crate::format::{format_day_label, format_time};
use crate::types::TidePrediction;
use leptos::prelude::*;
use tidely_common::{format_height, trend_label, TideTrend};

#[component]
pub fn TideSummary(tides: TidePrediction) -> impl IntoView {
    let unit = tides.units.clone();
    let zone = tides.timezone.clone();
    let trend = tides.now.trend;
    view! {
        <section class="summary-grid" aria-label="Current tide summary">
            <article class="summary-card summary-now">
                <p class="eyebrow">"Current tide"</p>
                <p class="summary-value">{format_height(tides.now.height, &unit)}</p>
                <p class=match trend {
                    TideTrend::Rising => "trend trend-rising",
                    TideTrend::Falling => "trend trend-falling",
                }>
                    <span aria-hidden="true">{if trend == TideTrend::Rising { "▲" } else { "▼" }}</span>
                    {trend_label(trend)}
                </p>
            </article>
            <article class="summary-card">
                <p class="eyebrow">"Next high"</p>
                {if let Some(next) = tides.next_high.clone() {
                    view! {
                        <p class="summary-value">{format_time(&next.time, &zone)}</p>
                        <p class="muted">{format!("{} · {}", format_height(next.height, &unit), format_day_label(&next.time, &zone))}</p>
                    }.into_any()
                } else {
                    view! { <p class="muted">"No high tide in the next 3 days"</p> }.into_any()
                }}
            </article>
            <article class="summary-card">
                <p class="eyebrow">"Next low"</p>
                {if let Some(next) = tides.next_low.clone() {
                    view! {
                        <p class="summary-value">{format_time(&next.time, &zone)}</p>
                        <p class="muted">{format!("{} · {}", format_height(next.height, &unit), format_day_label(&next.time, &zone))}</p>
                    }.into_any()
                } else {
                    view! { <p class="muted">"No low tide in the next 3 days"</p> }.into_any()
                }}
            </article>
        </section>
    }
}
