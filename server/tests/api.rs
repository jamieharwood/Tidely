use axum::body::Body;
use axum::http::{Request, StatusCode};
use http_body_util::BodyExt;
use std::sync::Arc;
use tidely_server::app::{create_app, AppState};
use tidely_server::geocode::Geocoder;
use tower::ServiceExt;
use wiremock::matchers::{method, path, query_param};
use wiremock::{Mock, MockServer, ResponseTemplate};

async fn body_json(response: axum::response::Response) -> serde_json::Value {
    let bytes = response.into_body().collect().await.unwrap().to_bytes();
    serde_json::from_slice(&bytes).unwrap()
}

fn app_with(geocoder: Geocoder) -> axum::Router {
    create_app(AppState {
        geocoder: Arc::new(geocoder),
        static_dir: None,
    })
}

#[tokio::test]
async fn health_endpoints() {
    let app = app_with(Geocoder::new());
    for path in ["/health", "/api/health"] {
        let response = app
            .clone()
            .oneshot(Request::builder().uri(path).body(Body::empty()).unwrap())
            .await
            .unwrap();
        assert_eq!(response.status(), StatusCode::OK);
        let json = body_json(response).await;
        assert_eq!(json["status"], "ok");
        assert_eq!(json["service"], "tidely");
    }
}

#[tokio::test]
async fn tides_for_whitstable() {
    let app = app_with(Geocoder::new());
    let response = app
        .oneshot(
            Request::builder()
                .uri("/api/tides?lat=51.3606&lon=1.0257&units=metric")
                .body(Body::empty())
                .unwrap(),
        )
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::OK);
    let json = body_json(response).await;
    assert!((json["location"]["latitude"].as_f64().unwrap() - 51.3606).abs() < 1e-4);
    assert!(!json["station"]["name"].as_str().unwrap().is_empty());
    assert!(json["timeline"].as_array().unwrap().len() > 100);
    assert!(json["extremes"].as_array().unwrap().len() > 4);
    assert_eq!(json["timezone"], "Europe/London");
}

#[tokio::test]
async fn rejects_missing_tide_coordinates() {
    let app = app_with(Geocoder::new());
    let response = app
        .oneshot(
            Request::builder()
                .uri("/api/tides")
                .body(Body::empty())
                .unwrap(),
        )
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::BAD_REQUEST);
    let json = body_json(response).await;
    assert!(json["error"]
        .as_str()
        .unwrap()
        .to_lowercase()
        .contains("lat"));
}

#[tokio::test]
async fn geocodes_coordinates_without_network() {
    let app = app_with(Geocoder::new());
    let response = app
        .oneshot(
            Request::builder()
                .uri("/api/geocode?q=51.3606,%201.0257")
                .body(Body::empty())
                .unwrap(),
        )
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::OK);
    let json = body_json(response).await;
    let results = json["results"].as_array().unwrap();
    assert_eq!(results.len(), 1);
    assert!((results[0]["latitude"].as_f64().unwrap() - 51.3606).abs() < 1e-4);
}

#[tokio::test]
async fn rejects_empty_geocode_query() {
    let app = app_with(Geocoder::new());
    let response = app
        .oneshot(
            Request::builder()
                .uri("/api/geocode?q=")
                .body(Body::empty())
                .unwrap(),
        )
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::BAD_REQUEST);
}

#[tokio::test]
async fn geocode_uses_mocked_open_meteo() {
    let mock = MockServer::start().await;
    Mock::given(method("GET"))
        .and(path("/"))
        .and(query_param("name", "Whitstable"))
        .respond_with(ResponseTemplate::new(200).set_body_json(serde_json::json!({
            "results": [{
                "name": "Whitstable",
                "latitude": 51.3607,
                "longitude": 1.0257,
                "timezone": "Europe/London",
                "country": "United Kingdom",
                "admin1": "England"
            }]
        })))
        .mount(&mock)
        .await;

    let geocoder = Geocoder::with_bases(mock.uri(), "http://127.0.0.1:9");
    let app = app_with(geocoder);
    let response = app
        .oneshot(
            Request::builder()
                .uri("/api/geocode?q=Whitstable")
                .body(Body::empty())
                .unwrap(),
        )
        .await
        .unwrap();
    assert_eq!(response.status(), StatusCode::OK);
    let json = body_json(response).await;
    let results = json["results"].as_array().unwrap();
    assert!(!results.is_empty());
    assert_eq!(results[0]["name"], "Whitstable");
}
