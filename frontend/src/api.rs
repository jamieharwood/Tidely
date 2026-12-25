use crate::types::{GeocodeResult, TidePrediction, Units};
use gloo_net::http::Request;
use serde::Deserialize;

#[derive(Deserialize)]
struct ErrorBody {
    error: Option<String>,
}

async fn read_json<T: serde::de::DeserializeOwned>(
    response: gloo_net::http::Response,
) -> Result<T, String> {
    let status = response.status();
    let text = response.text().await.map_err(|err| err.to_string())?;
    if !(200..300).contains(&status) {
        let message = serde_json::from_str::<ErrorBody>(&text)
            .ok()
            .and_then(|body| body.error)
            .unwrap_or_else(|| format!("Request failed ({status})"));
        return Err(message);
    }
    serde_json::from_str(&text).map_err(|err| err.to_string())
}

pub async fn fetch_tides(
    latitude: f64,
    longitude: f64,
    units: Units,
) -> Result<TidePrediction, String> {
    let url = format!(
        "/api/tides?lat={latitude}&lon={longitude}&units={}",
        units.as_str()
    );
    let response = Request::get(&url)
        .send()
        .await
        .map_err(|err| err.to_string())?;
    read_json(response).await
}

#[derive(Deserialize)]
struct GeocodeBody {
    results: Vec<GeocodeResult>,
}

pub async fn search_places(query: &str) -> Result<Vec<GeocodeResult>, String> {
    let url = format!("/api/geocode?q={}", js_sys::encode_uri_component(query));
    let response = Request::get(&url)
        .send()
        .await
        .map_err(|err| err.to_string())?;
    let body: GeocodeBody = read_json(response).await?;
    Ok(body.results)
}

#[derive(Deserialize)]
struct ReverseBody {
    result: GeocodeResult,
}

pub async fn reverse_place(latitude: f64, longitude: f64) -> Result<GeocodeResult, String> {
    let url = format!("/api/reverse?lat={latitude}&lon={longitude}");
    let response = Request::get(&url)
        .send()
        .await
        .map_err(|err| err.to_string())?;
    let body: ReverseBody = read_json(response).await?;
    Ok(body.result)
}
