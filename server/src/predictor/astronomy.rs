use chrono::{Datelike, Timelike, Utc};

const D2R: f64 = std::f64::consts::PI / 180.0;
const R2D: f64 = 180.0 / std::f64::consts::PI;

#[derive(Clone, Copy, Debug)]
pub struct AstroValue {
    pub value: f64,
}

#[derive(Clone, Copy, Debug)]
pub struct AstroData {
    pub s: AstroValue,
    pub h: AstroValue,
    pub p: AstroValue,
    pub n: AstroValue,
    pub pp: AstroValue,
    pub t_h_s: AstroValue,
}

fn sexagesimal(degrees: f64, arcmins: f64, arcsecs: f64) -> f64 {
    degrees + arcmins / 60.0 + arcsecs / 3600.0
}

fn polynomial(coefficients: &[f64], argument: f64) -> f64 {
    coefficients
        .iter()
        .enumerate()
        .map(|(index, coefficient)| coefficient * argument.powi(index as i32))
        .sum()
}

fn julian_date(time: chrono::DateTime<Utc>) -> f64 {
    let mut year = time.year();
    let mut month = time.month() as i32;
    let day = time.day() as f64
        + time.hour() as f64 / 24.0
        + time.minute() as f64 / 1440.0
        + time.second() as f64 / 86400.0
        + f64::from(time.timestamp_subsec_millis()) / 86_400_000.0;
    if month <= 2 {
        year -= 1;
        month += 12;
    }
    let a = (year as f64 / 100.0).floor();
    let b = 2.0 - a + (a / 4.0).floor();
    (365.25 * (year as f64 + 4716.0)).floor() + (30.6001 * (month as f64 + 1.0)).floor() + day + b
        - 1524.5
}

fn centuries(time: chrono::DateTime<Utc>) -> f64 {
    (julian_date(time) - 2_451_545.0) / 36525.0
}

fn modulus(a: f64, b: f64) -> f64 {
    (a % b + b) % b
}

fn i_angle(n: f64, i: f64, omega: f64) -> f64 {
    let n = D2R * n;
    let i = D2R * i;
    let omega = D2R * omega;
    let cos_i = i.cos() * omega.cos() - i.sin() * omega.sin() * n.cos();
    R2D * cos_i.acos()
}

fn xi_angle(n: f64, i: f64, omega: f64) -> f64 {
    let n = D2R * n;
    let i = D2R * i;
    let omega = D2R * omega;
    let mut e1 = ((0.5 * (omega - i)).cos() / (0.5 * (omega + i)).cos()) * (0.5 * n).tan();
    let mut e2 = ((0.5 * (omega - i)).sin() / (0.5 * (omega + i)).sin()) * (0.5 * n).tan();
    e1 = e1.atan() - 0.5 * n;
    e2 = e2.atan() - 0.5 * n;
    -(e1 + e2) * R2D
}

pub fn astro(time: chrono::DateTime<Utc>) -> AstroData {
    let t = centuries(time);
    let terrestrial_obliquity: Vec<f64> = [
        sexagesimal(23.0, 26.0, 21.448),
        -sexagesimal(0.0, 0.0, 4680.93),
        -sexagesimal(0.0, 0.0, 1.55),
        sexagesimal(0.0, 0.0, 1999.25),
        -sexagesimal(0.0, 0.0, 51.38),
        -sexagesimal(0.0, 0.0, 249.67),
        -sexagesimal(0.0, 0.0, 39.05),
        sexagesimal(0.0, 0.0, 7.12),
        sexagesimal(0.0, 0.0, 27.87),
        sexagesimal(0.0, 0.0, 5.79),
        sexagesimal(0.0, 0.0, 2.45),
    ]
    .iter()
    .enumerate()
    .map(|(index, number)| number * 0.01_f64.powi(index as i32))
    .collect();

    let s = modulus(
        polynomial(
            &[
                218.3164591,
                481267.88134236,
                -0.0013268,
                1.0 / 538841.0 - 1.0 / 65194000.0,
            ],
            t,
        ),
        360.0,
    );
    let h = modulus(polynomial(&[280.46645, 36000.76983, 0.0003032], t), 360.0);
    let p = modulus(
        polynomial(
            &[
                83.353243,
                4069.0137111,
                -0.0103238,
                -1.0 / 80053.0,
                1.0 / 18999000.0,
            ],
            t,
        ),
        360.0,
    );
    let n = modulus(
        polynomial(
            &[
                125.044555,
                -1934.1361849,
                0.0020762,
                1.0 / 467410.0,
                -1.0 / 60616000.0,
            ],
            t,
        ),
        360.0,
    );
    let pp = modulus(
        polynomial(
            &[
                -77.06265000000002,
                1.7190199999968172,
                0.0004591,
                0.00000048,
            ],
            t,
        ),
        360.0,
    );
    let omega = modulus(polynomial(&terrestrial_obliquity, t), 360.0);
    let i = modulus(polynomial(&[5.145], t), 360.0);
    let _ = xi_angle(n, i, omega);
    let _ = i_angle(n, i, omega);

    let jd = julian_date(time);
    let hour = (jd - jd.floor()) * 360.0;
    AstroData {
        s: AstroValue { value: s },
        h: AstroValue { value: h },
        p: AstroValue { value: p },
        n: AstroValue { value: n },
        pp: AstroValue { value: pp },
        t_h_s: AstroValue {
            value: hour + h - s,
        },
    }
}

pub fn d2r() -> f64 {
    D2R
}

pub fn r2d() -> f64 {
    R2D
}
