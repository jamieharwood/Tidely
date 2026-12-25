mod api;
mod app;
mod components;
mod format;
mod storage;
mod types;

use app::App;
use wasm_bindgen::JsCast;

fn main() {
    console_error_panic_hook::set_once();
    let document = web_sys::window()
        .and_then(|window| window.document())
        .expect("document");
    let root = document.get_element_by_id("root").expect("root");
    leptos::mount::mount_to(root.unchecked_into(), App).forget();
}
