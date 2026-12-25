use js_sys::{Array, Date, Intl, Object, Reflect};
use wasm_bindgen::JsValue;

fn format_date(iso: &str, time_zone: &str, locale: &str, pairs: &[(&str, &str)]) -> String {
    let options = Object::new();
    let _ = Reflect::set(&options, &"timeZone".into(), &time_zone.into());
    for (key, value) in pairs {
        let _ = Reflect::set(&options, &(*key).into(), &(*value).into());
    }
    let locales = Array::of1(&JsValue::from_str(locale));
    let formatter = Intl::DateTimeFormat::new(&locales, &options);
    let date = Date::new(&JsValue::from_str(iso));
    formatter
        .format()
        .call1(&formatter, &date)
        .ok()
        .and_then(|value| value.as_string())
        .unwrap_or_default()
}

pub fn format_time(iso: &str, time_zone: &str) -> String {
    format_date(
        iso,
        time_zone,
        "en-GB",
        &[
            ("hour", "2-digit"),
            ("minute", "2-digit"),
            ("hourCycle", "h23"),
        ],
    )
}

pub fn format_day_label(iso: &str, time_zone: &str) -> String {
    format_date(
        iso,
        time_zone,
        "en-GB",
        &[("weekday", "short"), ("day", "numeric"), ("month", "short")],
    )
}

pub fn format_weekday(iso: &str, time_zone: &str) -> String {
    format_date(iso, time_zone, "en-GB", &[("weekday", "short")])
}

pub fn local_date_key(iso: &str, time_zone: &str) -> String {
    format_date(
        iso,
        time_zone,
        "en-CA",
        &[
            ("year", "numeric"),
            ("month", "2-digit"),
            ("day", "2-digit"),
        ],
    )
}

pub fn timezone_label(time_zone: &str, iso: &str) -> String {
    let options = Object::new();
    let _ = Reflect::set(&options, &"timeZone".into(), &time_zone.into());
    let _ = Reflect::set(&options, &"timeZoneName".into(), &"short".into());
    let _ = Reflect::set(&options, &"hour".into(), &"2-digit".into());
    let locales = Array::of1(&JsValue::from_str("en-GB"));
    let formatter = Intl::DateTimeFormat::new(&locales, &options);
    let date = Date::new(&JsValue::from_str(iso));
    let parts = formatter.format_to_parts(&date);
    let mut zone = time_zone.to_string();
    for part in parts.iter() {
        let kind = Reflect::get(&part, &"type".into())
            .ok()
            .and_then(|value| value.as_string());
        if kind.as_deref() == Some("timeZoneName") {
            if let Some(value) = Reflect::get(&part, &"value".into())
                .ok()
                .and_then(|value| value.as_string())
            {
                zone = value;
            }
        }
    }
    format!("{time_zone} ({zone})")
}

pub fn format_date_key(date_key: &str) -> String {
    format_date(
        &format!("{date_key}T12:00:00Z"),
        "UTC",
        "en-GB",
        &[("weekday", "short"), ("day", "numeric"), ("month", "short")],
    )
}

pub fn parse_time_ms(iso: &str) -> f64 {
    Date::new(&JsValue::from_str(iso)).get_time()
}

pub fn iso_from_ms(ms: f64) -> String {
    Date::new(&JsValue::from_f64(ms))
        .to_iso_string()
        .as_string()
        .unwrap_or_default()
}
