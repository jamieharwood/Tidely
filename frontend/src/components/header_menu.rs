use leptos::prelude::*;
use tidely_common::{SavedLocation, UnitSystem};
use wasm_bindgen::closure::Closure;
use wasm_bindgen::JsCast;

#[component]
pub fn HeaderMenu(
    open: RwSignal<bool>,
    location: RwSignal<SavedLocation>,
    units: RwSignal<UnitSystem>,
    on_open_location: Callback<()>,
) -> impl IntoView {
    let root_ref = NodeRef::<leptos::html::Div>::new();

    Effect::new(move |_| {
        if !open.get() {
            return;
        }
        let on_key = Closure::<dyn FnMut(web_sys::KeyboardEvent)>::new(
            move |event: web_sys::KeyboardEvent| {
                if event.key() == "Escape" {
                    event.prevent_default();
                    open.set(false);
                }
            },
        );
        let on_pointer = Closure::<dyn FnMut(web_sys::PointerEvent)>::new(
            move |event: web_sys::PointerEvent| {
                if let Some(root) = root_ref.get_untracked() {
                    if let Some(target) = event.target() {
                        if let Ok(node) = target.dyn_into::<web_sys::Node>() {
                            if !root.contains(Some(&node)) {
                                open.set(false);
                            }
                        }
                    }
                }
            },
        );
        if let Some(document) = web_sys::window().and_then(|w| w.document()) {
            let _ = document
                .add_event_listener_with_callback("keydown", on_key.as_ref().unchecked_ref());
            let _ = document.add_event_listener_with_callback(
                "pointerdown",
                on_pointer.as_ref().unchecked_ref(),
            );
        }
        on_key.forget();
        on_pointer.forget();
    });

    let shore_label = move || {
        let name = location.get().name.trim().to_string();
        if name.is_empty() {
            "Location".to_string()
        } else {
            name
        }
    };

    view! {
        <div class="hamburger-menu" node_ref=root_ref>
            <button
                type="button"
                class=move || if open.get() { "menu-btn open" } else { "menu-btn" }
                aria-label="Menu"
                aria-haspopup="true"
                aria-expanded=move || open.get().to_string()
                aria-controls="tidely-menu"
                on:click=move |_| open.update(|value| *value = !*value)
            >
                <span class="menu-icon" aria-hidden="true">
                    <span></span>
                    <span></span>
                    <span></span>
                </span>
            </button>
            <Show when=move || open.get()>
                <div id="tidely-menu" class="menu-dropdown" role="dialog" aria-label="Menu">
                    <section class="menu-section">
                        <p class="menu-label">"Location"</p>
                        <button
                            type="button"
                            class="menu-location"
                            aria-haspopup="dialog"
                            aria-controls="select-shore-dialog"
                            title=shore_label
                            on:click=move |_| {
                                open.set(false);
                                on_open_location.run(());
                            }
                        >
                            <span class="menu-location-label">{shore_label}</span>
                        </button>
                    </section>
                    <section class="menu-section">
                        <p class="menu-label" id="tidely-menu-units">"Measurement"</p>
                        <div class="unit-segmented" role="radiogroup" aria-labelledby="tidely-menu-units">
                            <button
                                type="button"
                                class=move || if units.get() == UnitSystem::Metric { "unit-seg active" } else { "unit-seg" }
                                role="radio"
                                aria-checked=move || (units.get() == UnitSystem::Metric).to_string()
                                on:click=move |_| units.set(UnitSystem::Metric)
                            >
                                "m"
                            </button>
                            <button
                                type="button"
                                class=move || if units.get() == UnitSystem::Imperial { "unit-seg active" } else { "unit-seg" }
                                role="radio"
                                aria-checked=move || (units.get() == UnitSystem::Imperial).to_string()
                                on:click=move |_| units.set(UnitSystem::Imperial)
                            >
                                "ft"
                            </button>
                        </div>
                    </section>
                </div>
            </Show>
        </div>
    }
}
