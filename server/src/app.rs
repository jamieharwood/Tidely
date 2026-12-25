use crate::coords::{assert_coordinates, parse_number};
use crate::geocode::Geocoder;
use crate::tides::{predict_tides, PredictInput};
use axum::body::Body;
use axum::extract::{Query, State};
use axum::http::{header, HeaderValue, StatusCode, Uri};
use axum::response::{IntoResponse, Response};
use axum::routing::get;
use axum::{Json, Router};
use chrono::Utc;
use serde::Deserialize;
use serde_json::json;
use std::path::{Path, PathBuf};
use std::sync::Arc;
use tidely_common::UnitSystem;

#[derive(Clone)]
pub struct AppState {
    pub geocoder: Arc<Geocoder>,
    pub static_dir: Option<PathBuf>,
}

#[derive(Debug, Deserialize)]
pub struct TideQuery {
    lat: Option<String>,
    lon: Option<String>,
    units: Option<String>,
}

#[derive(Debug, Deserialize)]
pub struct GeocodeQuery {
    q: Option<String>,
}

#[derive(Debug, Deserialize)]
pub struct ReverseQuery {
    lat: Option<String>,
    lon: Option<String>,
}

pub fn create_app(state: AppState) -> Router {
    let mut app = Router::new()
        .route("/health", get(health))
        .route("/api/health", get(health))
        .route("/api/tides", get(tides))
        .route("/api/geocode", get(geocode))
        .route("/api/reverse", get(reverse));

    if state.static_dir.is_some() {
        app = app.fallback(spa_fallback);
    }
    app.with_state(state)
}

async fn spa_fallback(State(state): State<AppState>, uri: Uri) -> Response {
    if uri.path().starts_with("/api/") {
        return error_json(StatusCode::NOT_FOUND, "Not found");
    }
    let Some(dir) = state.static_dir.as_ref() else {
        return StatusCode::NOT_FOUND.into_response();
    };
    let requested = dir.join(uri.path().trim_start_matches('/'));
    let path = if requested.is_file() {
        requested
    } else {
        dir.join("index.html")
    };
    match tokio::fs::read(&path).await {
        Ok(bytes) => {
            let mime = mime_guess::from_path(&path).first_or_octet_stream();
            let mut response = Response::new(Body::from(bytes));
            response.headers_mut().insert(
                header::CONTENT_TYPE,
                HeaderValue::from_str(mime.as_ref())
                    .unwrap_or(HeaderValue::from_static("application/octet-stream")),
            );
            response
        }
        Err(_) => StatusCode::NOT_FOUND.into_response(),
    }
}

#[derive(serde::Serialize)]
struct HealthBody {
    status: &'static str,
    service: &'static str,
}

async fn health() -> impl IntoResponse {
    Json(HealthBody {
        status: "ok",
        service: "tidely",
    })
}

async fn tides(Query(query): Query<TideQuery>) -> Response {
    let latitude = parse_number(query.lat.as_deref());
    let longitude = parse_number(query.lon.as_deref());
    let (Some(latitude), Some(longitude)) = (latitude, longitude) else {
        return error_json(
            StatusCode::BAD_REQUEST,
            "Query parameters lat and lon are required",
        );
    };
    match predict_tides(PredictInput {
        latitude,
        longitude,
        units: UnitSystem::parse(query.units.as_deref()),
        now: Utc::now(),
    }) {
        Ok(result) => {
            let mut response = Json(result).into_response();
            response.headers_mut().insert(
                header::CACHE_CONTROL,
                HeaderValue::from_static("public, max-age=60"),
            );
            response
        }
        Err(message) => {
            let status = if message.to_lowercase().contains("latitude")
                || message.to_lowercase().contains("longitude")
            {
                StatusCode::BAD_REQUEST
            } else {
                StatusCode::INTERNAL_SERVER_ERROR
            };
            error_json(status, &message)
        }
    }
}

async fn geocode(State(state): State<AppState>, Query(query): Query<GeocodeQuery>) -> Response {
    let q = query.q.unwrap_or_default();
    let trimmed = q.trim();
    if trimmed.is_empty() {
        return error_json(StatusCode::BAD_REQUEST, "Query parameter q is required");
    }
    match state.geocoder.geocode(trimmed).await {
        Ok(results) => Json(json!({ "results": results })).into_response(),
        Err(message) => error_json(StatusCode::BAD_GATEWAY, &message),
    }
}

async fn reverse(State(state): State<AppState>, Query(query): Query<ReverseQuery>) -> Response {
    let latitude = parse_number(query.lat.as_deref());
    let longitude = parse_number(query.lon.as_deref());
    let (Some(latitude), Some(longitude)) = (latitude, longitude) else {
        return error_json(
            StatusCode::BAD_REQUEST,
            "Query parameters lat and lon are required",
        );
    };
    if let Err(message) = assert_coordinates(latitude, longitude) {
        return error_json(StatusCode::BAD_REQUEST, &message);
    }
    let result = state.geocoder.reverse(latitude, longitude).await;
    Json(json!({ "result": result })).into_response()
}

fn error_json(status: StatusCode, message: &str) -> Response {
    (status, Json(json!({ "error": message }))).into_response()
}

pub fn find_static_dir() -> Option<PathBuf> {
    let candidates = [
        PathBuf::from("frontend/dist"),
        PathBuf::from("dist/client"),
        PathBuf::from("/app/static"),
        std::env::current_exe()
            .ok()
            .and_then(|exe| exe.parent().map(|dir| dir.join("static")))
            .unwrap_or_else(|| PathBuf::from("static")),
    ];
    candidates
        .into_iter()
        .find(|candidate| candidate.join("index.html").exists())
}

pub fn static_dir_from_env() -> Option<PathBuf> {
    std::env::var("TIDELY_STATIC_DIR")
        .ok()
        .map(PathBuf::from)
        .filter(|path| Path::new(path).join("index.html").exists())
        .or_else(find_static_dir)
}
