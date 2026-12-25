use crate::predictor::harmonics::{ExtremeOffsets, HarmonicConstituent};
use flate2::read::GzDecoder;
use serde::Deserialize;
use std::collections::HashMap;
use std::io::Read;
use std::sync::LazyLock;

#[derive(Debug, Clone, Deserialize)]
pub struct SourceInfo {
    pub name: String,
    pub id: String,
    pub url: Option<String>,
}

#[derive(Debug, Clone, Deserialize)]
pub struct HarmonicIn {
    pub name: String,
    pub amplitude: f64,
    pub phase: f64,
}

#[derive(Debug, Clone, Deserialize)]
pub struct OffsetsIn {
    pub height: Option<HeightOffset>,
    pub time: Option<TimeOffset>,
}

#[derive(Debug, Clone, Deserialize)]
pub struct HeightOffset {
    pub high: Option<f64>,
    pub low: Option<f64>,
    #[serde(rename = "type")]
    pub kind: Option<String>,
}

#[derive(Debug, Clone, Deserialize)]
pub struct TimeOffset {
    pub high: Option<f64>,
    pub low: Option<f64>,
}

#[derive(Debug, Clone, Deserialize)]
pub struct Station {
    pub id: String,
    pub name: String,
    pub continent: String,
    pub country: String,
    pub locality: Option<String>,
    pub region: Option<String>,
    pub timezone: String,
    pub disclaimers: String,
    pub latitude: f64,
    pub longitude: f64,
    pub source: SourceInfo,
    pub datums: HashMap<String, f64>,
    pub chart_datum: Option<String>,
    #[serde(rename = "type")]
    pub station_type: String,
    pub harmonic_constituents: Vec<HarmonicIn>,
    pub offsets: Option<OffsetsIn>,
    pub attribution: String,
    #[serde(default)]
    pub aliases: Vec<String>,
}

impl Station {
    pub fn harmonics(&self) -> Vec<HarmonicConstituent> {
        self.harmonic_constituents
            .iter()
            .map(|c| HarmonicConstituent {
                name: c.name.clone(),
                amplitude: c.amplitude,
                phase: c.phase,
            })
            .collect()
    }

    pub fn extreme_offsets(&self) -> Option<ExtremeOffsets> {
        let offsets = self.offsets.as_ref()?;
        Some(ExtremeOffsets {
            height_high: offsets.height.as_ref().and_then(|h| h.high),
            height_low: offsets.height.as_ref().and_then(|h| h.low),
            height_fixed: offsets.height.as_ref().and_then(|h| h.kind.as_deref()) == Some("fixed"),
            time_high: offsets.time.as_ref().and_then(|t| t.high),
            time_low: offsets.time.as_ref().and_then(|t| t.low),
        })
    }

    pub fn datum_offset(&self) -> Result<Option<f64>, String> {
        let default_datum = self
            .chart_datum
            .as_ref()
            .filter(|datum| self.datums.contains_key(*datum));
        let Some(datum) = default_datum else {
            return Ok(None);
        };
        let datum_offset = self
            .datums
            .get(datum)
            .copied()
            .ok_or_else(|| format!("Station {} missing {datum} datum.", self.id))?;
        let msl = self.datums.get("MSL").copied().ok_or_else(|| {
            format!(
                "Station {} missing MSL datum, so predictions can't be given in {datum}.",
                self.id
            )
        })?;
        Ok(Some(msl - datum_offset))
    }
}

fn load_stations() -> Vec<Station> {
    let compressed = include_bytes!("../../data/stations.json.gz");
    let mut decoder = GzDecoder::new(&compressed[..]);
    let mut json = String::new();
    decoder
        .read_to_string(&mut json)
        .expect("decompress stations.json.gz");
    serde_json::from_str(&json).expect("parse stations.json")
}

pub fn stations() -> &'static [Station] {
    static STATIONS: LazyLock<Vec<Station>> = LazyLock::new(load_stations);
    &STATIONS
}

fn haversine_km(lat1: f64, lon1: f64, lat2: f64, lon2: f64) -> f64 {
    let r = 6371.0;
    let d_lat = (lat2 - lat1).to_radians();
    let d_lon = (lon2 - lon1).to_radians();
    let a = (d_lat / 2.0).sin().powi(2)
        + lat1.to_radians().cos() * lat2.to_radians().cos() * (d_lon / 2.0).sin().powi(2);
    2.0 * r * a.sqrt().asin()
}

pub fn nearest(latitude: f64, longitude: f64) -> Option<(&'static Station, f64)> {
    stations()
        .iter()
        .map(|station| {
            (
                station,
                haversine_km(latitude, longitude, station.latitude, station.longitude),
            )
        })
        .min_by(|a, b| a.1.partial_cmp(&b.1).unwrap_or(std::cmp::Ordering::Equal))
}

pub fn search(query: &str, max_results: usize) -> Vec<&'static Station> {
    let needle = query.trim().to_lowercase();
    if needle.is_empty() {
        return Vec::new();
    }
    let mut scored: Vec<(i32, &Station)> = stations()
        .iter()
        .filter_map(|station| {
            let name = station.name.to_lowercase();
            let locality = station.locality.clone().unwrap_or_default().to_lowercase();
            let region = station.region.clone().unwrap_or_default().to_lowercase();
            let country = station.country.to_lowercase();
            let aliases = station
                .aliases
                .iter()
                .map(|alias| alias.to_lowercase())
                .collect::<Vec<_>>();
            let score = if name == needle {
                100
            } else if name.starts_with(&needle) {
                80
            } else if name.contains(&needle) {
                60
            } else if aliases.iter().any(|alias| alias.contains(&needle)) {
                50
            } else if locality.contains(&needle) {
                40
            } else if region.contains(&needle) || country.contains(&needle) {
                20
            } else {
                return None;
            };
            Some((score, station))
        })
        .collect();
    scored.sort_by(|a, b| b.0.cmp(&a.0).then_with(|| a.1.name.cmp(&b.1.name)));
    scored
        .into_iter()
        .take(max_results)
        .map(|(_, station)| station)
        .collect()
}
