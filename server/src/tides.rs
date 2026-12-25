use crate::coords::assert_coordinates;
use crate::database::{self, Station};
use crate::predictor::harmonics::{self};
use chrono::{DateTime, Duration, Utc};
use serde::Serialize;
use std::sync::LazyLock;
use tidely_common::{ExtremeType, TideTrend, UnitSystem};
use tzf_rs::DefaultFinder;

const PAST_MS: i64 = 24 * 60 * 60 * 1000;
const FUTURE_MS: i64 = 72 * 60 * 60 * 1000;
const TIMELINE_FIDELITY_SECONDS: i64 = 300;
const TREND_LOOKAHEAD_MS: i64 = 10 * 60 * 1000;
const FEET_PER_METER: f64 = 3.2808399;
const DISCLAIMER: &str = "Astronomical tide predictions from harmonic constituents. Not for navigation. Local weather, surge, and river flow can change actual water levels.";

static TZ_FINDER: LazyLock<DefaultFinder> = LazyLock::new(DefaultFinder::new);

#[derive(Debug, Clone, Serialize)]
pub struct TidePoint {
    pub time: String,
    pub height: f64,
}

#[derive(Debug, Clone, Serialize)]
pub struct TideExtreme {
    pub time: String,
    pub height: f64,
    #[serde(rename = "type")]
    pub kind: ExtremeType,
}

#[derive(Debug, Clone, Serialize)]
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

#[derive(Debug, Clone, Serialize)]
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

#[derive(Debug, Clone, Serialize)]
pub struct LocationOut {
    pub latitude: f64,
    pub longitude: f64,
}

#[derive(Debug, Clone, Serialize)]
pub struct WindowOut {
    pub start: String,
    pub end: String,
}

#[derive(Debug, Clone, Serialize)]
pub struct NowOut {
    pub time: String,
    pub height: f64,
    pub trend: TideTrend,
}

pub struct PredictInput {
    pub latitude: f64,
    pub longitude: f64,
    pub units: UnitSystem,
    pub now: DateTime<Utc>,
}

fn round_height(value: f64) -> f64 {
    (value * 1000.0).round() / 1000.0
}

fn to_iso(time: DateTime<Utc>) -> String {
    time.to_rfc3339_opts(chrono::SecondsFormat::Millis, true)
}

fn resolve_timezone(latitude: f64, longitude: f64, fallback: &str) -> String {
    let name = TZ_FINDER.get_tz_name(longitude, latitude);
    if name.is_empty() {
        if fallback.is_empty() {
            "UTC".into()
        } else {
            fallback.into()
        }
    } else {
        name.into()
    }
}

fn convert_units(level: f64, units: UnitSystem) -> f64 {
    match units {
        UnitSystem::Imperial => level * FEET_PER_METER,
        UnitSystem::Metric => level,
    }
}

fn station_datum(station: &Station, timeline_datum: Option<&str>) -> String {
    timeline_datum
        .map(str::to_string)
        .or_else(|| station.chart_datum.clone())
        .or_else(|| station.datums.keys().next().cloned())
        .unwrap_or_else(|| "station datum".into())
}

pub fn predict_tides(input: PredictInput) -> Result<TidePrediction, String> {
    assert_coordinates(input.latitude, input.longitude)?;
    let (station, distance_km) = database::nearest(input.latitude, input.longitude)
        .ok_or_else(|| "No tide station found for this location".to_string())?;

    let start = input.now - Duration::milliseconds(PAST_MS);
    let end = input.now + Duration::milliseconds(FUTURE_MS);
    let offset = station.datum_offset()?;
    let harmonics = station.harmonics();
    let offsets = station.extreme_offsets();
    let offsets_ref = offsets.as_ref();

    let (timeline_raw, _) = harmonics::predict(
        &harmonics,
        offset,
        start,
        end,
        TIMELINE_FIDELITY_SECONDS,
        offsets_ref,
    )?;
    let (_, extremes_raw) = harmonics::predict(&harmonics, offset, start, end, 600, offsets_ref)?;
    let current = harmonics::water_level_at(&harmonics, offset, input.now, offsets_ref)?;
    let later = harmonics::water_level_at(
        &harmonics,
        offset,
        input.now + Duration::milliseconds(TREND_LOOKAHEAD_MS),
        offsets_ref,
    )?;

    let timeline = timeline_raw
        .into_iter()
        .map(|point| TidePoint {
            time: to_iso(point.time),
            height: round_height(convert_units(point.level, input.units)),
        })
        .collect::<Vec<_>>();

    let extremes = extremes_raw
        .into_iter()
        .map(|event| TideExtreme {
            time: to_iso(event.time),
            height: round_height(convert_units(event.level, input.units)),
            kind: if event.high {
                ExtremeType::High
            } else {
                ExtremeType::Low
            },
        })
        .collect::<Vec<_>>();

    let upcoming: Vec<_> = extremes
        .iter()
        .filter(|event| {
            DateTime::parse_from_rfc3339(&event.time)
                .map(|t| t.timestamp_millis() > input.now.timestamp_millis())
                .unwrap_or(false)
        })
        .cloned()
        .collect();
    let next_high = upcoming
        .iter()
        .find(|event| event.kind == ExtremeType::High)
        .cloned();
    let next_low = upcoming
        .iter()
        .find(|event| event.kind == ExtremeType::Low)
        .cloned();

    let current_u = convert_units(current, input.units);
    let later_u = convert_units(later, input.units);
    let default_datum = station
        .chart_datum
        .as_ref()
        .filter(|datum| station.datums.contains_key(*datum))
        .map(String::as_str);

    Ok(TidePrediction {
        location: LocationOut {
            latitude: input.latitude,
            longitude: input.longitude,
        },
        timezone: resolve_timezone(input.latitude, input.longitude, &station.timezone),
        units: input.units.tide_unit().into(),
        window: WindowOut {
            start: to_iso(start),
            end: to_iso(end),
        },
        station: TideStationInfo {
            id: station.id.clone(),
            name: station.name.clone(),
            locality: station.locality.clone(),
            region: station.region.clone(),
            country: station.country.clone(),
            latitude: station.latitude,
            longitude: station.longitude,
            distance_km: (distance_km * 10.0).round() / 10.0,
            station_type: station.station_type.clone(),
            datum: station_datum(station, default_datum),
            source: station.source.name.clone(),
            source_url: station.source.url.clone(),
            attribution: station.attribution.clone(),
            timezone: station.timezone.clone(),
        },
        now: NowOut {
            time: to_iso(input.now),
            height: round_height(current_u),
            trend: if later_u >= current_u {
                TideTrend::Rising
            } else {
                TideTrend::Falling
            },
        },
        next_high,
        next_low,
        extremes,
        timeline,
        disclaimer: DISCLAIMER.into(),
    })
}
