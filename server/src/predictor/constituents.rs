use super::astronomy::{d2r, r2d, AstroData};
use serde::Deserialize;
use std::collections::HashMap;
use std::sync::LazyLock;

#[derive(Debug, Clone, Deserialize)]
struct ConstituentDef {
    name: String,
    speed: f64,
    aliases: Vec<String>,
    coefficients: Option<[f64; 7]>,
    members: Vec<(String, f64)>,
}

#[derive(Clone, Copy, Debug)]
pub struct NodalCorrection {
    pub f: f64,
    pub u: f64,
}

pub struct ConstituentCatalog {
    items: Vec<ConstituentDef>,
    index: HashMap<String, usize>,
}

impl ConstituentCatalog {
    fn load() -> Self {
        let raw = include_str!("../../../data/constituents.json");
        let items: Vec<ConstituentDef> = serde_json::from_str(raw).expect("constituents.json");
        let mut index = HashMap::new();
        for (i, item) in items.iter().enumerate() {
            index.insert(item.name.clone(), i);
            for alias in &item.aliases {
                index.insert(alias.clone(), i);
            }
        }
        Self { items, index }
    }

    pub fn contains(&self, name: &str) -> bool {
        self.index.contains_key(name)
    }

    fn get(&self, name: &str) -> Option<&ConstituentDef> {
        self.index.get(name).map(|i| &self.items[*i])
    }

    pub fn speed(&self, name: &str) -> Option<f64> {
        self.get(name).map(|c| c.speed)
    }

    pub fn value(&self, name: &str, astro: &AstroData) -> Option<f64> {
        let constituent = self.get(name)?;
        Some(self.value_inner(constituent, astro))
    }

    fn value_inner(&self, constituent: &ConstituentDef, astro: &AstroData) -> f64 {
        if let Some(coefficients) = constituent.coefficients {
            compute_v0(&coefficients, astro)
        } else {
            constituent
                .members
                .iter()
                .filter_map(|(member, factor)| self.value(member, astro).map(|v| v * factor))
                .sum()
        }
    }

    pub fn correction(&self, name: &str, astro: &AstroData) -> NodalCorrection {
        if let Some(fundamental) = iho_fundamental(name, astro) {
            return fundamental;
        }
        let Some(constituent) = self.get(name) else {
            return NodalCorrection { f: 1.0, u: 0.0 };
        };
        let mut f = 1.0;
        let mut u = 0.0;
        for (member, factor) in &constituent.members {
            let corr = self.correction(member, astro);
            u += factor * corr.u;
            f *= corr.f.powf(factor.abs());
        }
        NodalCorrection { f, u }
    }
}

fn compute_v0(coefficients: &[f64; 7], astro: &AstroData) -> f64 {
    let values = [
        astro.t_h_s.value,
        astro.s.value,
        astro.h.value,
        astro.p.value,
        -astro.n.value,
        astro.pp.value,
        90.0,
    ];
    coefficients
        .iter()
        .zip(values)
        .map(|(coefficient, value)| coefficient * value)
        .sum()
}

fn from_sin_cos(fsin_u: f64, fcos_u: f64) -> NodalCorrection {
    NodalCorrection {
        f: (fsin_u * fsin_u + fcos_u * fcos_u).sqrt(),
        u: r2d() * fsin_u.atan2(fcos_u),
    }
}

fn iho_fundamental(name: &str, astro: &AstroData) -> Option<NodalCorrection> {
    let n = d2r() * astro.n.value;
    let p = d2r() * astro.p.value;
    let pp = d2r() * astro.pp.value;
    Some(match name {
        "Mm" => NodalCorrection {
            f: 1.0 - 0.1311 * n.cos() + 0.0538 * (2.0 * p).cos() + 0.0205 * (2.0 * p - n).cos(),
            u: 0.0,
        },
        "Mf" => NodalCorrection {
            f: 1.084 + 0.415 * n.cos() + 0.039 * (2.0 * n).cos(),
            u: -23.7 * n.sin() + 2.7 * (2.0 * n).sin() - 0.4 * (3.0 * n).sin(),
        },
        "O1" => NodalCorrection {
            f: 1.0176 + 0.1871 * n.cos() - 0.0147 * (2.0 * n).cos(),
            u: 10.8 * n.sin() - 1.34 * (2.0 * n).sin() + 0.19 * (3.0 * n).sin(),
        },
        "K1" => NodalCorrection {
            f: 1.006 + 0.115 * n.cos() - 0.0088 * (2.0 * n).cos() + 0.0006 * (3.0 * n).cos(),
            u: -8.86 * n.sin() + 0.68 * (2.0 * n).sin() - 0.07 * (3.0 * n).sin(),
        },
        "J1" => NodalCorrection {
            f: 1.1029 + 0.1676 * n.cos() - 0.017 * (2.0 * n).cos() + 0.0016 * (3.0 * n).cos(),
            u: -12.94 * n.sin() + 1.34 * (2.0 * n).sin() - 0.19 * (3.0 * n).sin(),
        },
        "M1B" => from_sin_cos(
            2.783 * (2.0 * p).sin() + 0.558 * (2.0 * p - n).sin() + 0.184 * n.sin(),
            1.0 + 2.783 * (2.0 * p).cos() + 0.558 * (2.0 * p - n).cos() + 0.184 * n.cos(),
        ),
        "M1C" | "M1" => from_sin_cos(
            p.sin() + 0.2 * (p - n).sin(),
            2.0 * (p.cos() + 0.2 * (p - n).cos()),
        ),
        "M1A" => from_sin_cos(
            -0.3593 * (2.0 * p).sin() - 0.2 * n.sin() - 0.066 * (2.0 * p - n).sin(),
            1.0 + 0.3593 * (2.0 * p).cos() + 0.2 * n.cos() + 0.066 * (2.0 * p - n).cos(),
        ),
        "M2" => NodalCorrection {
            f: 1.0007 - 0.0373 * n.cos() + 0.0002 * (2.0 * n).cos(),
            u: -2.14 * n.sin(),
        },
        "K2" => NodalCorrection {
            f: 1.0246 + 0.2863 * n.cos() + 0.0083 * (2.0 * n).cos() - 0.0015 * (3.0 * n).cos(),
            u: -17.74 * n.sin() + 0.68 * (2.0 * n).sin() - 0.04 * (3.0 * n).sin(),
        },
        "M3" => {
            let m2 = iho_fundamental("M2", astro).expect("M2");
            NodalCorrection {
                f: m2.f.sqrt().powi(3),
                u: -3.21 * n.sin(),
            }
        }
        "L2" => from_sin_cos(
            -0.2505 * (2.0 * p).sin()
                - 0.1102 * (2.0 * p - n).sin()
                - 0.0156 * (2.0 * p - 2.0 * n).sin()
                - 0.037 * n.sin(),
            1.0 - 0.2505 * (2.0 * p).cos()
                - 0.1102 * (2.0 * p - n).cos()
                - 0.0156 * (2.0 * p - 2.0 * n).cos()
                - 0.037 * n.cos(),
        ),
        "gamma2" => from_sin_cos(
            0.147 * (2.0 * (n - p)).sin(),
            1.0 + 0.147 * (2.0 * (n - p)).cos(),
        ),
        "alpha2" => from_sin_cos(-0.0446 * (p - pp).sin(), 1.0 - 0.0446 * (p - pp).cos()),
        "delta2" => from_sin_cos(0.477 * n.sin(), 1.0 - 0.477 * n.cos()),
        "xi2" | "eta2" => from_sin_cos(-0.439 * n.sin(), 1.0 + 0.439 * n.cos()),
        _ => return None,
    })
}

pub fn catalog() -> &'static ConstituentCatalog {
    static CATALOG: LazyLock<ConstituentCatalog> = LazyLock::new(ConstituentCatalog::load);
    &CATALOG
}
