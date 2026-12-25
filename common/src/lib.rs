use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "lowercase")]
pub enum UnitSystem {
    Metric,
    Imperial,
}

impl UnitSystem {
    pub fn parse(value: Option<&str>) -> Self {
        match value {
            Some("imperial") | Some("ft") => Self::Imperial,
            _ => Self::Metric,
        }
    }

    pub fn as_str(self) -> &'static str {
        match self {
            Self::Metric => "metric",
            Self::Imperial => "imperial",
        }
    }

    pub fn tide_unit(self) -> &'static str {
        match self {
            Self::Metric => "m",
            Self::Imperial => "ft",
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "lowercase")]
pub enum TideTrend {
    Rising,
    Falling,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "lowercase")]
pub enum ExtremeType {
    High,
    Low,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct SavedLocation {
    pub name: String,
    pub label: String,
    pub latitude: f64,
    pub longitude: f64,
}

pub fn default_location() -> SavedLocation {
    SavedLocation {
        name: "Whitstable".into(),
        label: "Whitstable, Kent, United Kingdom".into(),
        latitude: 51.3606,
        longitude: 1.0257,
    }
}

pub fn format_page_title(location_name: Option<&str>) -> String {
    let name = location_name.unwrap_or("").trim();
    if name.is_empty() {
        "Tidely".into()
    } else {
        format!("Tidely @ {name}")
    }
}

pub fn format_height(height: f64, units: &str) -> String {
    let digits = if units == "ft" { 1 } else { 2 };
    format!("{height:.digits$} {units}", digits = digits)
}

pub fn format_distance(km: f64, units: UnitSystem) -> String {
    match units {
        UnitSystem::Imperial => format!("{:.1} mi", km * 0.621371),
        UnitSystem::Metric => format!("{km:.1} km"),
    }
}

pub fn trend_label(trend: TideTrend) -> &'static str {
    match trend {
        TideTrend::Rising => "Rising",
        TideTrend::Falling => "Falling",
    }
}

pub fn add_local_date_key(date_key: &str, days: i64) -> String {
    let mut parts = date_key.split('-');
    let year: i32 = parts.next().and_then(|v| v.parse().ok()).unwrap_or(1970);
    let month: u32 = parts.next().and_then(|v| v.parse().ok()).unwrap_or(1);
    let day: u32 = parts.next().and_then(|v| v.parse().ok()).unwrap_or(1);
    let date = chrono_like_add(year, month, day, days);
    format!("{:04}-{:02}-{:02}", date.0, date.1, date.2)
}

fn chrono_like_add(year: i32, month: u32, day: u32, days: i64) -> (i32, u32, u32) {
    // Convert to a day count from a civil date, add, convert back (UTC).
    let z = days_from_civil(year, month, day) + days;
    civil_from_days(z)
}

fn days_from_civil(year: i32, month: u32, day: u32) -> i64 {
    let y = if month <= 2 { year - 1 } else { year };
    let era = if y >= 0 { y } else { y - 399 } / 400;
    let yoe = (y - era * 400) as u32;
    let mp = if month > 2 { month - 3 } else { month + 9 };
    let doy = (153 * mp + 2) / 5 + day - 1;
    let doe = yoe * 365 + yoe / 4 - yoe / 100 + doy;
    (era as i64) * 146097 + doe as i64 - 719468
}

fn civil_from_days(z: i64) -> (i32, u32, u32) {
    let z = z + 719468;
    let era = if z >= 0 { z } else { z - 146096 } / 146097;
    let doe = (z - era * 146097) as u32;
    let yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365;
    let y = yoe as i32 + era as i32 * 400;
    let doy = doe - (365 * yoe + yoe / 4 - yoe / 100);
    let mp = (5 * doy + 2) / 153;
    let d = doy - (153 * mp + 2) / 5 + 1;
    let m = if mp < 10 { mp + 3 } else { mp - 9 };
    let y = if m <= 2 { y + 1 } else { y };
    (y, m, d)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn page_title_includes_location() {
        assert_eq!(format_page_title(Some("Whitstable")), "Tidely @ Whitstable");
        assert_eq!(format_page_title(Some("Brighton")), "Tidely @ Brighton");
    }

    #[test]
    fn page_title_trims_whitespace() {
        assert_eq!(
            format_page_title(Some("  Lyme Regis  ")),
            "Tidely @ Lyme Regis"
        );
    }

    #[test]
    fn page_title_falls_back() {
        assert_eq!(format_page_title(None), "Tidely");
        assert_eq!(format_page_title(Some("")), "Tidely");
        assert_eq!(format_page_title(Some("   ")), "Tidely");
    }

    #[test]
    fn height_and_distance_formatting() {
        assert_eq!(format_height(2.766, "m"), "2.77 m");
        assert_eq!(format_height(9.1, "ft"), "9.1 ft");
        assert_eq!(format_distance(6.673, UnitSystem::Metric), "6.7 km");
        assert_eq!(format_distance(10.0, UnitSystem::Imperial), "6.2 mi");
    }

    #[test]
    fn date_key_addition() {
        assert_eq!(add_local_date_key("2026-06-15", 0), "2026-06-15");
        assert_eq!(add_local_date_key("2026-06-15", 3), "2026-06-18");
        assert_eq!(add_local_date_key("2026-12-30", 3), "2027-01-02");
    }
}
