use chrono::{TimeZone, Utc};
use serde::Deserialize;
use tidely_common::UnitSystem;
use tidely_server::tides::{predict_tides, PredictInput};

#[derive(Deserialize)]
struct GoldenFile {
    whitstable: GoldenPrediction,
    sydney: GoldenPrediction,
}

#[derive(Deserialize)]
struct GoldenPrediction {
    station: GoldenStation,
    now: GoldenNow,
    timeline: Vec<GoldenPoint>,
    extremes: Vec<GoldenExtreme>,
}

#[derive(Deserialize)]
struct GoldenStation {
    id: String,
    #[serde(rename = "distanceKm")]
    distance_km: f64,
}

#[derive(Deserialize)]
struct GoldenNow {
    height: f64,
}

#[derive(Deserialize)]
struct GoldenPoint {
    height: f64,
}

#[derive(Deserialize)]
struct GoldenExtreme {
    height: f64,
}

fn now() -> chrono::DateTime<Utc> {
    Utc.with_ymd_and_hms(2026, 6, 15, 12, 0, 0).unwrap()
}

#[test]
fn whitstable_matches_reference_prediction() {
    let golden: GoldenFile =
        serde_json::from_str(include_str!("fixtures/golden.json")).expect("golden");
    let result = predict_tides(PredictInput {
        latitude: 51.3606,
        longitude: 1.0257,
        units: UnitSystem::Metric,
        now: now(),
    })
    .expect("predict");

    assert_eq!(result.station.id, golden.whitstable.station.id);
    assert!(result.station.distance_km > 0.0);
    assert!(result.station.distance_km < 40.0);
    assert_eq!(result.timezone, "Europe/London");
    assert_eq!(result.units, "m");
    assert!(result.timeline.len() > 200);
    assert_eq!(result.timeline[0].time, "2026-06-14T12:00:00.000Z");
    assert!((result.now.height - golden.whitstable.now.height).abs() < 0.05);
    assert!(
        (result.timeline[10].height - golden.whitstable.timeline[10].height).abs() < 0.05,
        "timeline mismatch {} vs {}",
        result.timeline[10].height,
        golden.whitstable.timeline[10].height
    );
    assert!(result.extremes.len() >= 6);
    assert!(result.next_high.is_some());
    assert!(result.next_low.is_some());
    let _ = golden.whitstable.extremes[0].height;
    let _ = golden.whitstable.station.distance_km;
}

#[test]
fn imperial_conversion() {
    let metric = predict_tides(PredictInput {
        latitude: 51.3606,
        longitude: 1.0257,
        units: UnitSystem::Metric,
        now: now(),
    })
    .unwrap();
    let imperial = predict_tides(PredictInput {
        latitude: 51.3606,
        longitude: 1.0257,
        units: UnitSystem::Imperial,
        now: now(),
    })
    .unwrap();
    assert_eq!(imperial.units, "ft");
    assert!((imperial.now.height / metric.now.height - 3.28084).abs() < 0.01);
}

#[test]
fn sydney_station() {
    let golden: GoldenFile =
        serde_json::from_str(include_str!("fixtures/golden.json")).expect("golden");
    let result = predict_tides(PredictInput {
        latitude: -33.8688,
        longitude: 151.2093,
        units: UnitSystem::Metric,
        now: now(),
    })
    .unwrap();
    assert_eq!(result.timezone, "Australia/Sydney");
    assert!(result.station.distance_km < 30.0);
    assert_eq!(result.station.id, golden.sydney.station.id);
}

#[test]
fn rejects_invalid_coordinates() {
    let err = predict_tides(PredictInput {
        latitude: 120.0,
        longitude: 0.0,
        units: UnitSystem::Metric,
        now: now(),
    })
    .unwrap_err();
    assert!(err.to_lowercase().contains("latitude"));
}
