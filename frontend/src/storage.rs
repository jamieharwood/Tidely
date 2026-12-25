use crate::types::{default_location, units_from_storage, Location, Units};
use serde::de::DeserializeOwned;
use tidely_common::SavedLocation;

const LOCATION_KEY: &str = "tidely.location";
const RECENTS_KEY: &str = "tidely.recents";
const UNITS_KEY: &str = "tidely.units";
const MAX_RECENTS: usize = 8;

fn storage() -> Option<web_sys::Storage> {
    web_sys::window()?.local_storage().ok().flatten()
}

fn read_json<T: DeserializeOwned>(key: &str) -> Option<T> {
    let raw = storage()?.get_item(key).ok().flatten()?;
    serde_json::from_str(&raw).ok()
}

fn is_location(location: &SavedLocation) -> bool {
    !location.name.is_empty() || location.latitude.is_finite()
}

pub fn load_location() -> Location {
    read_json::<SavedLocation>(LOCATION_KEY)
        .filter(is_location)
        .unwrap_or_else(default_location)
}

pub fn save_location(location: &Location) {
    if let (Some(store), Ok(raw)) = (storage(), serde_json::to_string(location)) {
        let _ = store.set_item(LOCATION_KEY, &raw);
    }
}

pub fn load_recents() -> Vec<Location> {
    read_json::<Vec<SavedLocation>>(RECENTS_KEY)
        .unwrap_or_default()
        .into_iter()
        .filter(is_location)
        .take(MAX_RECENTS)
        .collect()
}

pub fn remember_location(location: &Location) -> Vec<Location> {
    let mut next = vec![location.clone()];
    next.extend(load_recents().into_iter().filter(|item| {
        !(format!("{:.4}", item.latitude) == format!("{:.4}", location.latitude)
            && format!("{:.4}", item.longitude) == format!("{:.4}", location.longitude))
    }));
    next.truncate(MAX_RECENTS);
    if let (Some(store), Ok(raw)) = (storage(), serde_json::to_string(&next)) {
        let _ = store.set_item(RECENTS_KEY, &raw);
    }
    next
}

pub fn load_units() -> Units {
    units_from_storage(storage().and_then(|store| store.get_item(UNITS_KEY).ok().flatten()))
}

pub fn save_units(units: Units) {
    if let Some(store) = storage() {
        let _ = store.set_item(UNITS_KEY, units.as_str());
    }
}
