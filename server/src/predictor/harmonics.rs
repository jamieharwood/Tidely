use super::astronomy::{astro, d2r};
use super::constituents::catalog;
use chrono::{DateTime, Duration, Utc};

const CORRECTION_INTERVAL_HOURS: f64 = 24.0;
const TOLERANCE_HOURS: f64 = 1.0 / 3600.0;
const BUFFER_HOURS: f64 = 36.0;

#[derive(Clone, Debug)]
pub struct HarmonicConstituent {
    pub name: String,
    pub amplitude: f64,
    pub phase: f64,
}

#[derive(Clone, Debug, Default)]
pub struct ExtremeOffsets {
    pub height_high: Option<f64>,
    pub height_low: Option<f64>,
    pub height_fixed: bool,
    pub time_high: Option<f64>,
    pub time_low: Option<f64>,
}

#[derive(Clone, Debug)]
pub struct Extreme {
    pub time: DateTime<Utc>,
    pub level: f64,
    pub high: bool,
}

#[derive(Clone, Debug)]
pub struct TimelinePoint {
    pub time: DateTime<Utc>,
    pub hour: f64,
    pub level: f64,
}

#[derive(Clone, Copy)]
struct Param {
    a: f64,
    w: f64,
    phi: f64,
}

pub fn get_timeline(
    start: DateTime<Utc>,
    end: DateTime<Utc>,
    seconds: i64,
) -> (Vec<DateTime<Utc>>, Vec<f64>) {
    let end_time = ((end.timestamp() as f64 / seconds as f64).ceil() as i64) * seconds;
    let start_time = ((start.timestamp() as f64 / seconds as f64).floor() as i64) * seconds;
    let mut items = Vec::new();
    let mut hours = Vec::new();
    let mut last = start_time;
    while last <= end_time {
        items.push(DateTime::<Utc>::from_timestamp(last, 0).unwrap_or(start));
        hours.push((last - start_time) as f64 / 3600.0);
        last += seconds;
    }
    (items, hours)
}

fn eval_h(t: f64, params: &[Param]) -> f64 {
    params.iter().map(|p| p.a * (p.w * t + p.phi).cos()).sum()
}

fn eval_h_prime(t: f64, params: &[Param]) -> f64 {
    params
        .iter()
        .map(|p| -p.a * p.w * (p.w * t + p.phi).sin())
        .sum()
}

fn eval_h_double_prime(t: f64, params: &[Param]) -> f64 {
    params
        .iter()
        .map(|p| -p.a * p.w * p.w * (p.w * t + p.phi).cos())
        .sum()
}

fn bisect(mut a: f64, mut b: f64, mut fa: f64, params: &[Param]) -> f64 {
    loop {
        let mid = (a + b) / 2.0;
        if b - a < TOLERANCE_HOURS {
            return mid;
        }
        let f_mid = eval_h_prime(mid, params);
        if f_mid == 0.0 {
            return mid;
        }
        if if fa > 0.0 { f_mid > 0.0 } else { f_mid < 0.0 } {
            a = mid;
            fa = f_mid;
        } else {
            b = mid;
        }
    }
}

struct Prepared {
    constituents: Vec<HarmonicConstituent>,
    start: DateTime<Utc>,
    start_ms: i64,
    end_hour: f64,
    is_double_tide: bool,
    prominence_threshold: f64,
}

impl Prepared {
    fn prepare_params(&self, correction_time: DateTime<Utc>) -> Vec<Param> {
        let catalog = catalog();
        let base = astro(self.start);
        let correction_astro = astro(correction_time);
        let mut params = Vec::new();
        for constituent in &self.constituents {
            if constituent.amplitude == 0.0 {
                continue;
            }
            let Some(speed) = catalog.speed(&constituent.name) else {
                continue;
            };
            let Some(v0_deg) = catalog.value(&constituent.name, &base) else {
                continue;
            };
            let correction = catalog.correction(&constituent.name, &correction_astro);
            params.push(Param {
                a: constituent.amplitude * correction.f,
                w: d2r() * speed,
                phi: d2r() * v0_deg + d2r() * correction.u - constituent.phase,
            });
        }
        params
    }

    fn params_at(&self, hour: f64, cache: &mut ParamCache) -> Vec<Param> {
        if hour >= cache.next_correction_at {
            let chunk_end =
                (cache.next_correction_at + CORRECTION_INTERVAL_HOURS).min(self.end_hour);
            let mid = (cache.next_correction_at + chunk_end) / 2.0;
            cache.params = self.prepare_params(self.start + duration_hours(mid));
            cache.next_correction_at += CORRECTION_INTERVAL_HOURS;
        }
        cache.params.clone()
    }
}

struct ParamCache {
    params: Vec<Param>,
    next_correction_at: f64,
}

impl ParamCache {
    fn new(prepared: &Prepared) -> Self {
        let mid = CORRECTION_INTERVAL_HOURS.min(prepared.end_hour) / 2.0;
        Self {
            params: prepared.prepare_params(prepared.start + duration_hours(mid)),
            next_correction_at: CORRECTION_INTERVAL_HOURS,
        }
    }
}

fn duration_hours(hours: f64) -> Duration {
    Duration::milliseconds((hours * 3_600_000.0).round() as i64)
}

fn find_extremes(from_hour: f64, to_hour: f64, prepared: &Prepared) -> Vec<Extreme> {
    let mut cache = ParamCache::new(prepared);
    let mut params = prepared.params_at(from_hour.max(0.0), &mut cache);
    if params.is_empty() {
        return Vec::new();
    }
    let mut max_speed: f64 = 0.0;
    for param in &params {
        if param.w > max_speed {
            max_speed = param.w;
        }
    }
    if max_speed == 0.0 {
        return Vec::new();
    }
    let tidal_min_w = std::f64::consts::PI / 15.0;
    let tidal_max_w = 2.0 * std::f64::consts::PI;
    let mut dominant_a = 0.0;
    let mut dominant_w = 0.0;
    for param in &params {
        if param.w >= tidal_min_w && param.w <= tidal_max_w && param.a > dominant_a {
            dominant_a = param.a;
            dominant_w = param.w;
        }
    }
    if dominant_w == 0.0 {
        dominant_w = max_speed;
    }
    let min_gap_h = if prepared.is_double_tide {
        0.0
    } else {
        std::f64::consts::PI / (1.85 * dominant_w)
    };
    let bracket = std::f64::consts::PI / (2.0 * max_speed);
    let mut results = Vec::new();
    let mut t_prev = from_hour;
    let mut d_prev = eval_h_prime(t_prev, &params);
    let mut t_next = t_prev + bracket;
    while t_next <= to_hour + bracket {
        let new_params = prepared.params_at(t_prev, &mut cache);
        if new_params.len() != params.len()
            || new_params
                .iter()
                .zip(params.iter())
                .any(|(a, b)| a.a != b.a || a.phi != b.phi)
        {
            params = new_params;
            d_prev = eval_h_prime(t_prev, &params);
        }
        let t_bound = t_next.min(to_hour);
        let d_next = eval_h_prime(t_bound, &params);
        if d_prev != 0.0
            && d_next != 0.0
            && ((d_prev > 0.0 && d_next < 0.0) || (d_prev < 0.0 && d_next > 0.0))
        {
            let t_root = bisect(t_prev, t_bound, d_prev, &params);
            if t_root >= from_hour && t_root <= to_hour {
                let is_high = eval_h_double_prime(t_root, &params) < 0.0;
                results.push(Extreme {
                    time: prepared.start + duration_hours(t_root),
                    level: eval_h(t_root, &params),
                    high: is_high,
                });
            }
        }
        if t_bound >= to_hour {
            break;
        }
        t_prev = t_bound;
        d_prev = d_next;
        t_next += bracket;
    }

    filter_extremes(results, min_gap_h, prepared.prominence_threshold)
}

fn filter_extremes(
    results: Vec<Extreme>,
    min_gap_h: f64,
    prominence_threshold: f64,
) -> Vec<Extreme> {
    let n = results.len();
    if n <= 2 {
        return results;
    }
    let mut prv: Vec<i32> = (0..n as i32).map(|i| i - 1).collect();
    let mut nxt: Vec<i32> = (0..n as i32).map(|i| i + 1).collect();

    let eval_prom = |i: usize, prv: &[i32], nxt: &[i32]| -> (f64, bool) {
        let p = prv[i];
        let nx = nxt[i];
        if p < 0 || nx >= n as i32 {
            return (f64::INFINITY, false);
        }
        let left = (results[i].level - results[p as usize].level).abs();
        let right = (results[nx as usize].level - results[i].level).abs();
        let prom = left.min(right);
        let prev_gap =
            (results[i].time - results[p as usize].time).num_milliseconds() as f64 / 3_600_000.0;
        let next_gap =
            (results[nx as usize].time - results[i].time).num_milliseconds() as f64 / 3_600_000.0;
        let too_close = min_gap_h > 0.0
            && ((prev_gap < min_gap_h && results[i].high == results[p as usize].high)
                || (next_gap < min_gap_h && results[i].high == results[nx as usize].high));
        (prom, prom < prominence_threshold || too_close)
    };

    loop {
        let mut worst_idx = -1;
        let mut worst_prom = f64::INFINITY;
        let mut i = nxt[0];
        while i < n as i32 && nxt[i as usize] < n as i32 {
            let (prom, offending) = eval_prom(i as usize, &prv, &nxt);
            if offending && prom < worst_prom {
                worst_prom = prom;
                worst_idx = i;
            }
            i = nxt[i as usize];
        }
        if worst_idx == -1 {
            break;
        }
        let p = prv[worst_idx as usize];
        let nx = nxt[worst_idx as usize];
        nxt[p as usize] = nx;
        prv[nx as usize] = p;
    }

    let mut filtered = Vec::new();
    let mut i = 0usize;
    while i < n {
        filtered.push(results[i].clone());
        let next = nxt[i];
        if next <= i as i32 {
            break;
        }
        i = next as usize;
    }
    filtered
}

fn height_offset(is_high: bool, offsets: &ExtremeOffsets) -> f64 {
    let value = if is_high {
        offsets.height_high
    } else {
        offsets.height_low
    };
    value.unwrap_or(if offsets.height_fixed { 0.0 } else { 1.0 })
}

fn apply_extreme_offsets_exact(mut extreme: Extreme, offsets: Option<&ExtremeOffsets>) -> Extreme {
    let Some(offsets) = offsets else {
        return extreme;
    };
    let adj = height_offset(extreme.high, offsets);
    if offsets.height_fixed {
        extreme.level += adj;
    } else {
        extreme.level *= adj;
    }
    if extreme.high {
        if let Some(minutes) = offsets.time_high {
            extreme.time += Duration::milliseconds((minutes * 60.0 * 1000.0).round() as i64);
        }
    }
    if !extreme.high {
        if let Some(minutes) = offsets.time_low {
            extreme.time += Duration::milliseconds((minutes * 60.0 * 1000.0).round() as i64);
        }
    }
    extreme
}

pub fn predict(
    harmonic_constituents: &[HarmonicConstituent],
    offset: Option<f64>,
    start: DateTime<Utc>,
    end: DateTime<Utc>,
    time_fidelity: i64,
    offsets: Option<&ExtremeOffsets>,
) -> Result<(Vec<TimelinePoint>, Vec<Extreme>), String> {
    let catalog = catalog();
    let mut constituents = Vec::new();
    for constituent in harmonic_constituents {
        if catalog.contains(&constituent.name) {
            constituents.push(HarmonicConstituent {
                name: constituent.name.clone(),
                amplitude: constituent.amplitude,
                phase: d2r() * constituent.phase,
            });
        }
    }
    if let Some(offset) = offset {
        constituents.push(HarmonicConstituent {
            name: "Z0".into(),
            phase: 0.0,
            amplitude: offset,
        });
    }

    let (items, hours) = get_timeline(start, end, time_fidelity);
    let timeline_start = items.first().copied().unwrap_or(start);
    let end_hour = items
        .last()
        .map(|t| (*t - timeline_start).num_milliseconds() as f64 / 3_600_000.0)
        .unwrap_or(0.0);

    let m2 = harmonic_constituents
        .iter()
        .find(|c| c.name == "M2")
        .map(|c| c.amplitude)
        .unwrap_or(0.0);
    let m4 = harmonic_constituents
        .iter()
        .find(|c| c.name == "M4")
        .map(|c| c.amplitude)
        .unwrap_or(0.0);
    let ms4 = harmonic_constituents
        .iter()
        .find(|c| c.name == "MS4")
        .map(|c| c.amplitude)
        .unwrap_or(0.0);

    let prepared = Prepared {
        constituents,
        start: timeline_start,
        start_ms: timeline_start.timestamp_millis(),
        end_hour,
        is_double_tide: m2 > 0.0 && (m4 + ms4) / m2 > 0.25,
        prominence_threshold: 0.01,
    };

    let extremes = find_extremes(0.0, end_hour, &prepared)
        .into_iter()
        .map(|extreme| apply_extreme_offsets_exact(extreme, offsets))
        .collect::<Vec<_>>();

    let timeline = if let Some(offsets) = offsets {
        let ref_extremes = find_extremes(-BUFFER_HOURS, end_hour + BUFFER_HOURS, &prepared);
        if ref_extremes.len() < 2 {
            return Err("At least two extremes are required for interpolation with offsets".into());
        }
        let keyframes: Vec<_> = ref_extremes
            .iter()
            .map(|extreme| {
                let time_offset = if extreme.high {
                    offsets.time_high.unwrap_or(0.0)
                } else {
                    offsets.time_low.unwrap_or(0.0)
                };
                let height_adj = height_offset(extreme.high, offsets);
                (
                    extreme.time.timestamp_millis() + (time_offset * 60.0 * 1000.0) as i64,
                    extreme.time.timestamp_millis(),
                    extreme.level,
                    if offsets.height_fixed {
                        extreme.level + height_adj
                    } else {
                        extreme.level * height_adj
                    },
                )
            })
            .collect();
        let mut cache = ParamCache::new(&prepared);
        let mut kf_idx = 0;
        let mut results = Vec::new();
        for (time, hour) in items.iter().zip(hours.iter()) {
            let t_ms = time.timestamp_millis();
            while kf_idx < keyframes.len().saturating_sub(2) && keyframes[kf_idx + 1].0 < t_ms {
                kf_idx += 1;
            }
            let kf0 = keyframes[kf_idx];
            let kf1 = keyframes[kf_idx + 1];
            let interval = kf1.0 - kf0.0;
            let fraction = if interval > 0 {
                ((t_ms - kf0.0) as f64 / interval as f64).clamp(0.0, 1.0)
            } else {
                0.0
            };
            let mapped_hour = ((kf0.1 as f64 + fraction * (kf1.1 - kf0.1) as f64)
                - prepared.start_ms as f64)
                / 3_600_000.0;
            let params = prepared.params_at(mapped_hour, &mut cache);
            let ref_level = eval_h(mapped_hour, &params);
            let ref_range = kf1.2 - kf0.2;
            let level_fraction = if ref_range != 0.0 {
                (ref_level - kf0.2) / ref_range
            } else {
                fraction
            };
            results.push(TimelinePoint {
                time: *time,
                hour: *hour,
                level: kf0.3 + level_fraction * (kf1.3 - kf0.3),
            });
        }
        results
    } else {
        let mut cache = ParamCache::new(&prepared);
        items
            .iter()
            .zip(hours.iter())
            .map(|(time, hour)| {
                let params = prepared.params_at(*hour, &mut cache);
                TimelinePoint {
                    time: *time,
                    hour: *hour,
                    level: eval_h(*hour, &params),
                }
            })
            .collect()
    };

    Ok((timeline, extremes))
}

pub fn water_level_at(
    harmonic_constituents: &[HarmonicConstituent],
    offset: Option<f64>,
    time: DateTime<Utc>,
    offsets: Option<&ExtremeOffsets>,
) -> Result<f64, String> {
    let end = time + Duration::seconds(600);
    let (timeline, _) = predict(harmonic_constituents, offset, time, end, 600, offsets)?;
    timeline
        .first()
        .map(|point| point.level)
        .ok_or_else(|| "Unable to predict water level".into())
}
