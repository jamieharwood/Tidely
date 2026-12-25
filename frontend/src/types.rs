use serde::{Deserialize, Serialize};
use tidely_common::{ExtremeType, SavedLocation, TideTrend, UnitSystem};

pub use tidely_common::{default_location, SavedLocation as Location, UnitSystem as Units};

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct GeocodeResult {
    pub name: String,
    pub label: String,
    pub latitude: f64,
    pub longitude: f64,
    pub timezone: Option<String>,
    pub country: Option<String>,
    pub source: String,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct TidePoint {
    pub time: String,
    pub height: f64,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct TideExtreme {
    pub time: String,
    pub height: f64,
    #[serde(rename = "type")]
    pub kind: ExtremeType,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct TideStationInfo {
    pub id: String,
    pub name: String,
    pub locality: Option<String>,
    pub region: Option<String>,
    pub country: String,
    pub latitude: f64,
    pub longitude: f64,
    pub distance_km: f64,
    #[serde(rename = "type")]
    pub station_type: String,
    pub datum: String,
    pub source: String,
    pub source_url: Option<String>,
    pub attribution: String,
    pub timezone: String,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct LocationOut {
    pub latitude: f64,
    pub longitude: f64,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct WindowOut {
    pub start: String,
    pub end: String,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct NowOut {
    pub time: String,
    pub height: f64,
    pub trend: TideTrend,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct TidePrediction {
    pub location: LocationOut,
    pub timezone: String,
    pub units: String,
    pub window: WindowOut,
    pub station: TideStationInfo,
    pub now: NowOut,
    pub next_high: Option<TideExtreme>,
    pub next_low: Option<TideExtreme>,
    pub extremes: Vec<TideExtreme>,
    pub timeline: Vec<TidePoint>,
    pub disclaimer: String,
}

pub fn to_saved(result: &GeocodeResult) -> SavedLocation {
    SavedLocation {
        name: result.name.clone(),
        label: result.label.clone(),
        latitude: result.latitude,
        longitude: result.longitude,
    }
}

pub fn units_from_storage(value: Option<String>) -> UnitSystem {
    if value.as_deref() == Some("imperial") {
        UnitSystem::Imperial
    } else {
        UnitSystem::Metric
    }
}
