use crate::api::fetch_tides;
use crate::components::header_menu::HeaderMenu;
use crate::components::location_picker::LocationPicker;
use crate::components::tide_chart::TideChart;
use crate::components::tide_schedule::TideSchedule;
use crate::components::tide_summary::TideSummary;
use crate::format::timezone_label;
use crate::storage::{
    load_location, load_recents, load_units, remember_location, save_location, save_units,
};
use crate::types::TidePrediction;
use leptos::prelude::*;
use tidely_common::{format_distance, format_page_title, SavedLocation};
use wasm_bindgen_futures::spawn_local;

#[component]
pub fn App() -> impl IntoView {
    let location = RwSignal::new(load_location());
    let recents = RwSignal::new(load_recents());
    let units = RwSignal::new(load_units());
    let tides = RwSignal::new(None::<TidePrediction>);
    let error = RwSignal::new(None::<String>);
    let loading = RwSignal::new(true);
    let picker_open = RwSignal::new(false);
    let menu_open = RwSignal::new(false);

    Effect::new(move |_| {
        let loc = location.get();
        let unit = units.get();
        loading.set(true);
        error.set(None);
        spawn_local(async move {
            match fetch_tides(loc.latitude, loc.longitude, unit).await {
                Ok(result) => tides.set(Some(result)),
                Err(err) => error.set(Some(err)),
            }
            loading.set(false);
        });
        let interval = gloo_timers::callback::Interval::new(60_000, move || {
            let loc = location.get_untracked();
            let unit = units.get_untracked();
            spawn_local(async move {
                if let Ok(result) = fetch_tides(loc.latitude, loc.longitude, unit).await {
                    tides.set(Some(result));
                }
            });
        });
        interval.forget();
    });

    Effect::new(move |_| {
        save_units(units.get());
    });

    let page_title = Memo::new(move |_| format_page_title(Some(&location.get().name)));
    Effect::new(move |_| {
        if let Some(document) = web_sys::window().and_then(|w| w.document()) {
            document.set_title(&page_title.get());
        }
    });

    let select_location = Callback::new(move |next: SavedLocation| {
        save_location(&next);
        recents.set(remember_location(&next));
        location.set(next);
    });

    view! {
        <div class="app-shell">
            <header class="app-header">
                <div class="brand">
                    <span class="brand-mark" aria-hidden="true"></span>
                    <div class="brand-copy">
                        <p class="brand-kicker">"Ocean tides"</p>
                        <h1 title=move || page_title.get()>
                            "Tidely"
                            {move || {
                                let name = location.get().name.trim().to_string();
                                (!name.is_empty()).then(|| view! {
                                    " "
                                    <span class="brand-location">{format!("@ {name}")}</span>
                                })
                            }}
                        </h1>
                    </div>
                </div>
                <HeaderMenu
                    open=menu_open
                    location=location
                    units=units
                    on_open_location=Callback::new(move |_| {
                        menu_open.set(false);
                        picker_open.set(true);
                    })
                />
            </header>

            <LocationPicker
                open=picker_open
                location=location
                recents=recents
                on_select=select_location
            />

            {move || (loading.get() && tides.get().is_none()).then(|| view! {
                <p class="status-banner">"Loading tide predictions…"</p>
            })}
            {move || error.get().map(|message| view! {
                <p class="status-banner status-error">{message}</p>
            })}

            {move || tides.get().map(|prediction| {
                let station_name = match (&prediction.station.locality, &prediction.station.name) {
                    (Some(locality), name) if locality != name => format!("{locality} ({name})"),
                    (_, name) => name.clone(),
                };
                let station_line = format!(
                    "{} · {} · datum {} · {}",
                    station_name,
                    format_distance(prediction.station.distance_km, units.get_untracked()),
                    prediction.station.datum,
                    prediction.station.source
                );
                let inland = prediction.station.distance_km > 50.0;
                view! {
                    <TideChart tides=prediction.clone() />
                    <TideSchedule tides=prediction.clone() />
                    <TideSummary tides=prediction.clone() />
                    <section class="station-banner">
                        <div>
                            <p class="eyebrow">"Nearest reference station"</p>
                            <p class="station-name">{station_line}</p>
                            <p class="muted">
                                {format!("Times in {}", timezone_label(&prediction.timezone, &prediction.now.time))}
                                {inland.then_some(" · this shore is inland of the nearest gauge, so treat heights as indicative")}
                            </p>
                        </div>
                    </section>
                    <footer class="app-footer">
                        <p>{prediction.disclaimer.clone()}</p>
                        <p>{prediction.station.attribution.clone()}</p>
                    </footer>
                }
            })}
        </div>
    }
}
