use crate::cache::TtlCache;
use crate::coords::{format_coordinates, parse_coordinates};
use crate::database;
use serde::{Deserialize, Serialize};
use std::sync::Mutex;
use std::time::{Duration, Instant};

const USER_AGENT: &str = "Tidely/1.0 (ocean tide app; nominatim usage)";

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct GeocodeResult {
    pub name: String,
    pub label: String,
    pub latitude: f64,
    pub longitude: f64,
    pub timezone: Option<String>,
    pub country: Option<String>,
    pub source: String,
}

#[derive(Debug, Deserialize)]
struct OpenMeteoResponse {
    results: Option<Vec<OpenMeteoPlace>>,
}

#[derive(Debug, Deserialize)]
struct OpenMeteoPlace {
    name: String,
    latitude: f64,
    longitude: f64,
    timezone: Option<String>,
    country: Option<String>,
    admin1: Option<String>,
}

#[derive(Debug, Deserialize)]
struct NominatimResult {
    name: Option<String>,
    display_name: String,
    lat: String,
    lon: String,
    address: Option<NominatimAddress>,
}

#[derive(Debug, Deserialize)]
struct NominatimAddress {
    country: Option<String>,
}

pub struct Geocoder {
    client: reqwest::Client,
    cache: Mutex<TtlCache<String, Vec<GeocodeResult>>>,
    last_nominatim: Mutex<Instant>,
    open_meteo_base: String,
    nominatim_base: String,
}

impl Default for Geocoder {
    fn default() -> Self {
        Self::new()
    }
}

impl Geocoder {
    pub fn new() -> Self {
        Self::with_bases(
            "https://geocoding-api.open-meteo.com/v1/search",
            "https://nominatim.openstreetmap.org",
        )
    }

    pub fn with_bases(
        open_meteo_base: impl Into<String>,
        nominatim_base: impl Into<String>,
    ) -> Self {
        let client = reqwest::Client::builder()
            .timeout(Duration::from_secs(8))
            .user_agent(USER_AGENT)
            .build()
            .expect("http client");
        Self {
            client,
            cache: Mutex::new(TtlCache::new(Duration::from_secs(24 * 60 * 60), 500)),
            last_nominatim: Mutex::new(Instant::now() - Duration::from_secs(2)),
            open_meteo_base: open_meteo_base.into(),
            nominatim_base: nominatim_base.into(),
        }
    }

    fn cache_key(query: &str) -> String {
        query.trim().to_lowercase()
    }

    async fn fetch_json<T: serde::de::DeserializeOwned>(&self, url: &str) -> Result<T, String> {
        let response = self
            .client
            .get(url)
            .header("Accept", "application/json")
            .header("User-Agent", USER_AGENT)
            .send()
            .await
            .map_err(|err| err.to_string())?;
        if !response.status().is_success() {
            return Err(format!(
                "Geocoding request failed with HTTP {}",
                response.status().as_u16()
            ));
        }
        response.json::<T>().await.map_err(|err| err.to_string())
    }

    async fn search_open_meteo(&self, query: &str) -> Result<Vec<GeocodeResult>, String> {
        let url = format!(
            "{}?name={}&count=8&language=en&format=json",
            self.open_meteo_base,
            urlencoding_lite(query)
        );
        let data: OpenMeteoResponse = self.fetch_json(&url).await?;
        Ok(data
            .results
            .unwrap_or_default()
            .into_iter()
            .map(|result| {
                let parts = [
                    Some(result.name.clone()),
                    result.admin1.clone(),
                    result.country.clone(),
                ]
                .into_iter()
                .flatten()
                .collect::<Vec<_>>();
                GeocodeResult {
                    name: result.name,
                    label: parts.join(", "),
                    latitude: result.latitude,
                    longitude: result.longitude,
                    timezone: result.timezone,
                    country: result.country,
                    source: "open-meteo".into(),
                }
            })
            .collect())
    }

    async fn wait_for_nominatim(&self) {
        let sleep_for = {
            let last = self.last_nominatim.lock().expect("nominatim lock");
            let elapsed = last.elapsed();
            if elapsed < Duration::from_millis(1100) {
                Some(Duration::from_millis(1100) - elapsed)
            } else {
                None
            }
        };
        if let Some(duration) = sleep_for {
            tokio::time::sleep(duration).await;
        }
        *self.last_nominatim.lock().expect("nominatim lock") = Instant::now();
    }

    async fn search_nominatim(&self, query: &str) -> Result<Vec<GeocodeResult>, String> {
        self.wait_for_nominatim().await;
        let url = format!(
            "{}/search?q={}&format=jsonv2&addressdetails=1&limit=6",
            self.nominatim_base,
            urlencoding_lite(query)
        );
        let data: Vec<NominatimResult> = self.fetch_json(&url).await?;
        Ok(data
            .into_iter()
            .map(|result| GeocodeResult {
                name: result
                    .name
                    .or_else(|| result.display_name.split(',').next().map(str::to_string))
                    .unwrap_or_else(|| query.to_string()),
                label: result.display_name,
                latitude: result.lat.parse().unwrap_or(0.0),
                longitude: result.lon.parse().unwrap_or(0.0),
                timezone: None,
                country: result.address.and_then(|address| address.country),
                source: "nominatim".into(),
            })
            .collect())
    }

    fn search_tide_stations(query: &str) -> Vec<GeocodeResult> {
        database::search(query, 5)
            .into_iter()
            .map(|station| GeocodeResult {
                name: station.name.clone(),
                label: [
                    Some(station.name.clone()),
                    station.region.clone(),
                    Some(station.country.clone()),
                ]
                .into_iter()
                .flatten()
                .collect::<Vec<_>>()
                .join(", "),
                latitude: station.latitude,
                longitude: station.longitude,
                timezone: Some(station.timezone.clone()),
                country: Some(station.country.clone()),
                source: "tide-station".into(),
            })
            .collect()
    }

    pub async fn geocode(&self, query: &str) -> Result<Vec<GeocodeResult>, String> {
        let trimmed = query.trim();
        if trimmed.is_empty() {
            return Err("Search query is required".into());
        }
        let key = Self::cache_key(trimmed);
        if let Some(cached) = self.cache.lock().expect("cache").get(&key) {
            return Ok(cached);
        }

        if let Some(coordinates) = parse_coordinates(trimmed) {
            let label = format_coordinates(coordinates.latitude, coordinates.longitude);
            let result = vec![GeocodeResult {
                name: label.clone(),
                label,
                latitude: coordinates.latitude,
                longitude: coordinates.longitude,
                timezone: None,
                country: None,
                source: "coordinates".into(),
            }];
            self.cache.lock().expect("cache").set(key, result.clone());
            return Ok(result);
        }

        let mut collected = Vec::new();
        let mut errors = Vec::new();
        match self.search_open_meteo(trimmed).await {
            Ok(results) => collected.extend(results),
            Err(error) => errors.push(error),
        }
        if collected.len() < 3 {
            match self.search_nominatim(trimmed).await {
                Ok(results) => collected.extend(results),
                Err(error) => errors.push(error),
            }
        }
        collected.extend(Self::search_tide_stations(trimmed));
        let results = unique_results(collected);
        if results.is_empty() && !errors.is_empty() {
            return Err(errors.remove(0));
        }
        self.cache.lock().expect("cache").set(key, results.clone());
        Ok(results)
    }

    pub async fn reverse(&self, latitude: f64, longitude: f64) -> GeocodeResult {
        let key = Self::cache_key(&format!("rev:{latitude:.4},{longitude:.4}"));
        if let Some(cached) = self.cache.lock().expect("cache").get(&key) {
            if let Some(first) = cached.into_iter().next() {
                return first;
            }
        }
        match self.reverse_nominatim(latitude, longitude).await {
            Ok(result) => {
                self.cache
                    .lock()
                    .expect("cache")
                    .set(key, vec![result.clone()]);
                result
            }
            Err(_) => GeocodeResult {
                name: format_coordinates(latitude, longitude),
                label: format_coordinates(latitude, longitude),
                latitude,
                longitude,
                timezone: None,
                country: None,
                source: "coordinates".into(),
            },
        }
    }

    async fn reverse_nominatim(
        &self,
        latitude: f64,
        longitude: f64,
    ) -> Result<GeocodeResult, String> {
        self.wait_for_nominatim().await;
        let url = format!(
            "{}/reverse?lat={latitude}&lon={longitude}&format=jsonv2&zoom=12",
            self.nominatim_base
        );
        let data: NominatimResult = self.fetch_json(&url).await?;
        Ok(GeocodeResult {
            name: data
                .name
                .or_else(|| data.display_name.split(',').next().map(str::to_string))
                .unwrap_or_else(|| format_coordinates(latitude, longitude)),
            label: data.display_name,
            latitude,
            longitude,
            timezone: None,
            country: data.address.and_then(|address| address.country),
            source: "nominatim".into(),
        })
    }
}

fn unique_results(results: Vec<GeocodeResult>) -> Vec<GeocodeResult> {
    let mut seen = std::collections::HashSet::new();
    let mut unique = Vec::new();
    for result in results {
        let key = format!("{:.3},{:.3}", result.latitude, result.longitude);
        if seen.insert(key) {
            unique.push(result);
        }
        if unique.len() == 8 {
            break;
        }
    }
    unique
}

fn urlencoding_lite(value: &str) -> String {
    let mut out = String::new();
    for byte in value.as_bytes() {
        match *byte {
            b'A'..=b'Z' | b'a'..=b'z' | b'0'..=b'9' | b'-' | b'_' | b'.' | b'~' => {
                out.push(*byte as char)
            }
            b' ' => out.push_str("%20"),
            _ => out.push_str(&format!("%{byte:02X}")),
        }
    }
    out
}
