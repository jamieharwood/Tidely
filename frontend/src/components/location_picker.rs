use crate::api::{reverse_place, search_places};
use crate::types::{to_saved, GeocodeResult};
use leptos::prelude::*;
use tidely_common::SavedLocation;
use wasm_bindgen::closure::Closure;
use wasm_bindgen::JsCast;
use wasm_bindgen_futures::spawn_local;

#[component]
pub fn LocationPicker(
    open: RwSignal<bool>,
    location: RwSignal<SavedLocation>,
    recents: RwSignal<Vec<SavedLocation>>,
    on_select: Callback<SavedLocation>,
) -> impl IntoView {
    let query = RwSignal::new(String::new());
    let results = RwSignal::new(Vec::<GeocodeResult>::new());
    let results_open = RwSignal::new(false);
    let busy = RwSignal::new(false);
    let error = RwSignal::new(None::<String>);
    let request_id = RwSignal::new(0u32);
    let search_ref = NodeRef::<leptos::html::Input>::new();

    Effect::new(move |_| {
        if !open.get() {
            query.set(String::new());
            results.set(Vec::new());
            results_open.set(false);
            error.set(None);
            busy.set(false);
            request_id.update(|id| *id += 1);
            return;
        }
        if let Some(body) = web_sys::window()
            .and_then(|w| w.document())
            .and_then(|d| d.body())
        {
            let _ = body.style().set_property("overflow", "hidden");
        }
        if let Some(input) = search_ref.get() {
            let _ = input.focus();
        }
        let on_key = Closure::<dyn FnMut(web_sys::KeyboardEvent)>::new(
            move |event: web_sys::KeyboardEvent| {
                if event.key() == "Escape" {
                    event.prevent_default();
                    open.set(false);
                }
            },
        );
        if let Some(document) = web_sys::window().and_then(|w| w.document()) {
            let _ = document
                .add_event_listener_with_callback("keydown", on_key.as_ref().unchecked_ref());
        }
        on_key.forget();
    });

    Effect::new(move |_| {
        if !open.get() {
            return;
        }
        let trimmed = query.get().trim().to_string();
        if trimmed.len() < 2 {
            results.set(Vec::new());
            results_open.set(false);
            return;
        }
        let handle = gloo_timers::callback::Timeout::new(280, move || {
            let id = request_id.get_untracked() + 1;
            request_id.set(id);
            busy.set(true);
            error.set(None);
            spawn_local(async move {
                match search_places(&trimmed).await {
                    Ok(next) => {
                        if request_id.get_untracked() == id {
                            results.set(next);
                            results_open.set(true);
                        }
                    }
                    Err(err) => {
                        if request_id.get_untracked() == id {
                            error.set(Some(err));
                            results.set(Vec::new());
                        }
                    }
                }
                if request_id.get_untracked() == id {
                    busy.set(false);
                }
            });
        });
        handle.forget();
    });

    let choose = move |next: SavedLocation| {
        request_id.update(|id| *id += 1);
        on_select.run(next);
        query.set(String::new());
        results.set(Vec::new());
        results_open.set(false);
        error.set(None);
        busy.set(false);
        open.set(false);
        if let Some(body) = web_sys::window()
            .and_then(|w| w.document())
            .and_then(|d| d.body())
        {
            let _ = body.style().set_property("overflow", "");
        }
    };

    view! {
        <Show when=move || open.get()>
            <div class="modal-backdrop" on:click=move |event| {
                if event.target() == event.current_target() {
                    open.set(false);
                }
            }>
                <div id="select-shore-dialog" class="location-modal" role="dialog" aria-modal="true" aria-labelledby="select-shore-title" tabindex="-1">
                    <div class="modal-header">
                        <div class="location-current">
                            <p class="eyebrow">"Select shore"</p>
                            <h2 id="select-shore-title">{move || location.get().name}</h2>
                            <p class="muted location-label">{move || location.get().label}</p>
                        </div>
                        <button type="button" class="modal-close" aria-label="Close location picker" on:click=move |_| open.set(false)>"Close"</button>
                    </div>
                    <form class="search-form" on:submit=move |event| {
                        event.prevent_default();
                        let trimmed = query.get().trim().to_string();
                        if trimmed.is_empty() {
                            return;
                        }
                        busy.set(true);
                        error.set(None);
                        spawn_local(async move {
                            let current = results.get_untracked();
                            let next = if current.is_empty() {
                                search_places(&trimmed).await
                            } else {
                                Ok(current)
                            };
                            match next {
                                Ok(list) => {
                                    if let Some(first) = list.first() {
                                        choose(to_saved(first));
                                    } else {
                                        error.set(Some("No matching coastal places found".into()));
                                    }
                                }
                                Err(err) => error.set(Some(err)),
                            }
                            busy.set(false);
                        });
                    }>
                        <label class="sr-only" for="place-search">"Search town, city, beach, harbour, or coordinates"</label>
                        <input
                            node_ref=search_ref
                            id="place-search"
                            type="search"
                            autocomplete="off"
                            spellcheck="false"
                            placeholder="Town, beach, harbour, or 51.36, 1.03"
                            prop:value=move || query.get()
                            on:input=move |ev| query.set(event_target_value(&ev))
                            on:focus=move |_| {
                                if !results.get().is_empty() {
                                    results_open.set(true);
                                }
                            }
                            aria-controls="place-search-results"
                            aria-expanded=move || results_open.get().to_string()
                        />
                        <button type="submit" class="btn" disabled=move || busy.get()>"Search"</button>
                        <button type="button" class="btn btn-ghost" disabled=move || busy.get() on:click=move |_| {
                            let Some(window) = web_sys::window() else { return; };
                            let Ok(geo) = window.navigator().geolocation() else {
                                error.set(Some("Geolocation is not available in this browser".into()));
                                return;
                            };
                            busy.set(true);
                            error.set(None);
                            let success = Closure::<dyn FnMut(web_sys::Position)>::new(move |position: web_sys::Position| {
                                let coords = position.coords();
                                let latitude = coords.latitude();
                                let longitude = coords.longitude();
                                spawn_local(async move {
                                    match reverse_place(latitude, longitude).await {
                                        Ok(place) => choose(SavedLocation {
                                            name: place.name,
                                            label: place.label,
                                            latitude,
                                            longitude,
                                        }),
                                        Err(_) => choose(SavedLocation {
                                            name: "My location".into(),
                                            label: format!("{latitude:.4}, {longitude:.4}"),
                                            latitude,
                                            longitude,
                                        }),
                                    }
                                    busy.set(false);
                                });
                            });
                            let failure = Closure::<dyn FnMut(web_sys::PositionError)>::new(move |geo_error: web_sys::PositionError| {
                                busy.set(false);
                                let message = geo_error.message();
                                error.set(Some(if message.is_empty() { "Unable to read your location".into() } else { message }));
                            });
                            let mut options = web_sys::PositionOptions::new();
                            options.set_enable_high_accuracy(true);
                            options.set_timeout(12000);
                            let _ = geo.get_current_position_with_error_callback_and_options(
                                success.as_ref().unchecked_ref(),
                                Some(failure.as_ref().unchecked_ref()),
                                &options,
                            );
                            success.forget();
                            failure.forget();
                        }>"Use my location"</button>
                    </form>
                    {move || error.get().map(|message| view! { <p class="form-error">{message}</p> })}
                    <Show when=move || results_open.get() && !results.get().is_empty()>
                        <ul id="place-search-results" class="search-results" role="listbox">
                            {move || results.get().into_iter().map(|result| {
                                let saved = to_saved(&result);
                                view! {
                                    <li>
                                        <button type="button" on:click=move |_| choose(saved.clone())>
                                            <strong>{result.name.clone()}</strong>
                                            <span>{result.label.clone()}</span>
                                        </button>
                                    </li>
                                }
                            }).collect_view()}
                        </ul>
                    </Show>
                    <Show when=move || !recents.get().is_empty()>
                        <div class="recents">
                            <p class="eyebrow">"Recent"</p>
                            <div class="recent-chips">
                                {move || recents.get().into_iter().map(|recent| {
                                    let active = {
                                        let current = location.get();
                                        recent.latitude == current.latitude && recent.longitude == current.longitude
                                    };
                                    let recent_click = recent.clone();
                                    view! {
                                        <button
                                            type="button"
                                            class=if active { "chip chip-active" } else { "chip" }
                                            on:click=move |_| choose(recent_click.clone())
                                        >
                                            {recent.name.clone()}
                                        </button>
                                    }
                                }).collect_view()}
                            </div>
                        </div>
                    </Show>
                </div>
            </div>
        </Show>
    }
}
