use regex::Regex;
use std::sync::LazyLock;

static COORD_PATTERN: LazyLock<Regex> = LazyLock::new(|| {
    Regex::new(r"^\s*([+-]?\d+(?:\.\d+)?)\s*[, ]\s*([+-]?\d+(?:\.\d+)?)\s*$").expect("coord regex")
});

#[derive(Debug, Clone, Copy, PartialEq)]
pub struct Coordinates {
    pub latitude: f64,
    pub longitude: f64,
}

pub fn parse_coordinates(query: &str) -> Option<Coordinates> {
    let captures = COORD_PATTERN.captures(query)?;
    let latitude: f64 = captures.get(1)?.as_str().parse().ok()?;
    let longitude: f64 = captures.get(2)?.as_str().parse().ok()?;
    if !latitude.is_finite() || !longitude.is_finite() {
        return None;
    }
    if !(-90.0..=90.0).contains(&latitude) || !(-180.0..=180.0).contains(&longitude) {
        return None;
    }
    Some(Coordinates {
        latitude,
        longitude,
    })
}

pub fn assert_coordinates(latitude: f64, longitude: f64) -> Result<(), String> {
    if !latitude.is_finite() || !(-90.0..=90.0).contains(&latitude) {
        return Err("Latitude must be a number between -90 and 90".into());
    }
    if !longitude.is_finite() || !(-180.0..=180.0).contains(&longitude) {
        return Err("Longitude must be a number between -180 and 180".into());
    }
    Ok(())
}

pub fn format_coordinates(latitude: f64, longitude: f64) -> String {
    let ns = if latitude >= 0.0 { "N" } else { "S" };
    let ew = if longitude >= 0.0 { "E" } else { "W" };
    format!("{:.4}°{ns}, {:.4}°{ew}", latitude.abs(), longitude.abs())
}

pub fn parse_number(value: Option<&str>) -> Option<f64> {
    let value = value?.trim();
    if value.is_empty() {
        return None;
    }
    let parsed: f64 = value.parse().ok()?;
    parsed.is_finite().then_some(parsed)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parses_comma_separated() {
        assert_eq!(
            parse_coordinates("51.3606, 1.0257"),
            Some(Coordinates {
                latitude: 51.3606,
                longitude: 1.0257
            })
        );
    }

    #[test]
    fn parses_whitespace_separated() {
        assert_eq!(
            parse_coordinates("51.3606 1.0257"),
            Some(Coordinates {
                latitude: 51.3606,
                longitude: 1.0257
            })
        );
    }

    #[test]
    fn parses_southern_and_western() {
        assert_eq!(
            parse_coordinates("-33.8688, 151.2093"),
            Some(Coordinates {
                latitude: -33.8688,
                longitude: 151.2093
            })
        );
        assert_eq!(
            parse_coordinates("37.7749, -122.4194"),
            Some(Coordinates {
                latitude: 37.7749,
                longitude: -122.4194
            })
        );
    }

    #[test]
    fn rejects_out_of_range() {
        assert_eq!(parse_coordinates("91, 0"), None);
        assert_eq!(parse_coordinates("0, 181"), None);
    }

    #[test]
    fn returns_none_for_place_names() {
        assert_eq!(parse_coordinates("Whitstable"), None);
        assert_eq!(parse_coordinates("Herne Bay harbour"), None);
    }
}
