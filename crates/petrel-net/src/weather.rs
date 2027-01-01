// SPDX-License-Identifier: GPL-3.0-or-later
//! The weather from Open-Meteo, which needs no key and no name of who asks. It learns which place it
//! is about, and nothing else.

use petrel_shell::{Day, Hour, Now, Spot, Weather};
use serde_json::Value;
use url::Url;

use crate::trouble::{Result, Trouble};

const PLACES: &str = "https://geocoding-api.open-meteo.com/v1/search";
const FORECAST: &str = "https://api.open-meteo.com/v1/forecast";
/// Answers are far smaller than this.
pub const MOST: u64 = 512 << 10;
const HOURS: usize = 24;
const DAYS: usize = 7;

const ODD: Trouble = Trouble::Nonsense("there is no weather in it");

fn address(base: &str, parts: &[(&str, &str)]) -> Result<Url> {
    Url::parse_with_params(base, parts).map_err(|_| Trouble::BadAddress)
}

pub fn ask_places(name: &str) -> Result<Url> {
    let parts = [
        ("name", name),
        ("count", "10"),
        ("language", "en"),
        ("format", "json"),
    ];
    address(PLACES, &parts)
}

pub fn ask_weather(latitude: f64, longitude: f64) -> Result<Url> {
    // To about a kilometre, which is finer than the forecast.
    let (latitude, longitude) = (format!("{latitude:.2}"), format!("{longitude:.2}"));
    let parts = [
        ("latitude", latitude.as_str()),
        ("longitude", &longitude),
        (
            "current",
            "temperature_2m,apparent_temperature,relative_humidity_2m,is_day,weather_code,wind_speed_10m,wind_direction_10m",
        ),
        (
            "hourly",
            "temperature_2m,precipitation_probability,weather_code,is_day",
        ),
        (
            "daily",
            "weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,sunrise,sunset",
        ),
        ("timezone", "auto"),
        ("timeformat", "unixtime"),
        ("forecast_hours", "24"),
        ("forecast_days", "7"),
    ];
    address(FORECAST, &parts)
}

fn parse(bytes: &[u8]) -> Result<Value> {
    // It gives up by itself where things are too deep in each other.
    serde_json::from_slice(bytes).map_err(|_| ODD)
}

fn text(value: &Value, key: &str) -> String {
    let text = value[key].as_str().unwrap_or_default();
    text.chars().take(80).collect()
}

fn number(value: &Value) -> Option<f32> {
    let number = value.as_f64()? as f32;
    number.is_finite().then_some(number)
}

fn time(value: &Value) -> Option<i64> {
    // 0 stands for a sun that does not rise.
    value.as_i64().filter(|time| (1..1 << 40).contains(time))
}

fn sky(value: &Value) -> Option<u8> {
    u8::try_from(value.as_u64()?).ok()
}

/// From percent.
fn share(value: &Value) -> Option<f32> {
    number(value).map(|percent| (percent / 100.0).clamp(0.0, 1.0))
}

pub fn read_places(bytes: &[u8]) -> Result<Vec<Spot>> {
    let all = parse(bytes)?;
    // Without a match there is no list.
    let found = all["results"].as_array().map_or(&[][..], Vec::as_slice);
    let spot = |value: &Value| {
        let name = text(value, "name");
        let (latitude, longitude) = (value["latitude"].as_f64()?, value["longitude"].as_f64()?);
        let real = latitude.abs() <= 90.0 && longitude.abs() <= 180.0 && !name.is_empty();
        let mut around = [text(value, "admin1"), text(value, "country")].to_vec();
        around.retain(|region| !region.is_empty() && *region != name);
        real.then(|| Spot {
            name,
            region: around.join(", "),
            latitude,
            longitude,
        })
    };
    Ok(found.iter().take(20).filter_map(spot).collect())
}

pub fn read_weather(bytes: &[u8]) -> Result<Weather> {
    let all = parse(bytes)?;
    let (now, hourly, daily) = (&all["current"], &all["hourly"], &all["daily"]);
    let offset = all["utc_offset_seconds"].as_i64().ok_or(ODD)?;
    let hour = |i: usize| {
        Some(Hour {
            time: time(&hourly["time"][i])?,
            heat: number(&hourly["temperature_2m"][i])?,
            sky: sky(&hourly["weather_code"][i])?,
            day: hourly["is_day"][i].as_u64() != Some(0),
            rain: share(&hourly["precipitation_probability"][i]),
        })
    };
    let day = |i: usize| {
        Some(Day {
            time: time(&daily["time"][i])?,
            low: number(&daily["temperature_2m_min"][i])?,
            high: number(&daily["temperature_2m_max"][i])?,
            sky: sky(&daily["weather_code"][i])?,
            rain: share(&daily["precipitation_probability_max"][i]),
            sunrise: time(&daily["sunrise"][i]),
            sunset: time(&daily["sunset"][i]),
        })
    };
    let wind = number(&now["wind_speed_10m"]).zip(number(&now["wind_direction_10m"]));
    let weather = Weather {
        offset: Some(offset).filter(|by| by.abs() <= 86_400).ok_or(ODD)?,
        now: Now {
            heat: number(&now["temperature_2m"]).ok_or(ODD)?,
            sky: sky(&now["weather_code"]).ok_or(ODD)?,
            day: now["is_day"].as_u64() != Some(0),
            feels: number(&now["apparent_temperature"]),
            humid: share(&now["relative_humidity_2m"]),
            wind,
        },
        hours: (0..HOURS).map_while(hour).collect(),
        days: (0..DAYS).map_while(day).collect(),
    };
    if weather.hours.is_empty() || weather.days.is_empty() {
        return Err(ODD);
    }
    Ok(weather)
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::chance::Chance;

    /// As the service answers, but shorter.
    const WEATHER: &str = r#"{"latitude":10.0,"longitude":20.0,"utc_offset_seconds":7200,
        "current":{"time":1798789500,"interval":900,"temperature_2m":5.9,"relative_humidity_2m":92,
        "apparent_temperature":2.3,"is_day":1,"weather_code":53,"wind_speed_10m":16.2,
        "wind_direction_10m":185},"hourly":{"time":[1798786800,1798790400,1798794000],
        "temperature_2m":[5.9,-5.9,null],"precipitation_probability":[84,null,73],
        "weather_code":[51,53,53],"is_day":[0,1,1]},"daily":{"time":[1798754400,1798840800],
        "weather_code":[53,3],"temperature_2m_max":[6.1,3.1],"temperature_2m_min":[3.1,1.4],
        "sunrise":[1798786872,0],"sunset":[1798811566,0],"precipitation_probability_max":[84,92]}}"#;
    const PLACES: &str = r#"{"results":[{"id":1,"name":"Example","latitude":56.9,"longitude":24.1,
        "country":"Example Land","admin1":"Example"},{"name":"","latitude":1,"longitude":1},
        {"name":"Nowhere","latitude":100,"longitude":1},{"name":"Plain","latitude":1,"longitude":1}]}"#;

    #[test]
    fn asks_for_what_it_shows() {
        let url = ask_places("São João & co").unwrap();
        assert!(
            url.as_str().contains("name=S%C3%A3o+Jo%C3%A3o+%26+co&"),
            "{url}"
        );
        let url = ask_weather(-33.868_82, 151.209_3).unwrap();
        assert!(
            url.as_str().contains("latitude=-33.87&longitude=151.21&"),
            "{url}"
        );
    }

    #[test]
    fn reads_the_weather() {
        let weather = read_weather(WEATHER.as_bytes()).unwrap();
        assert_eq!(weather.offset, 7200);
        assert_eq!((weather.now.heat, weather.now.sky), (5.9, 53));
        assert_eq!(weather.now.wind, Some((16.2, 185.0)));
        assert_eq!(weather.hours.len(), 2, "up to the first gap");
        assert!(!weather.hours[0].day);
        assert_eq!(weather.hours[1].rain, None);
        assert_eq!((weather.days[0].low, weather.days[0].high), (3.1, 6.1));
        assert_eq!(weather.days[1].sunrise, None);
    }

    #[test]
    fn reads_places() {
        let places = read_places(PLACES.as_bytes()).unwrap();
        let shown: Vec<_> = places
            .iter()
            .map(|spot| (&*spot.name, &*spot.region))
            .collect();
        assert_eq!(shown, [("Example", "Example Land"), ("Plain", "")]);
        assert_eq!(read_places(br#"{"generationtime_ms":0.5}"#), Ok(Vec::new()));
    }

    #[test]
    fn anything_at_all_can_come() {
        for odd in ["", "null", "[]", "{}", "7", "{\"current\":[]}", "\u{0}"] {
            assert_eq!(read_weather(odd.as_bytes()), Err(ODD), "{odd}");
        }
        assert!(read_places("[".repeat(100_000).as_bytes()).is_err());
        let mut chance = Chance::new(3);
        for _ in 0..4000 {
            for text in [WEATHER, PLACES] {
                let mut bytes = text.as_bytes().to_vec();
                for _ in 0..=chance.below(5) {
                    if bytes.is_empty() {
                        break;
                    }
                    let at = chance.below(bytes.len());
                    match chance.below(3) {
                        0 => bytes[at] = b"0123456789-e.\"[]{},:n"[chance.below(21)],
                        1 => drop(bytes.drain(at..(at + chance.below(30)).min(bytes.len()))),
                        _ => bytes.truncate(at.max(1)),
                    }
                }
                if let Ok(weather) = read_weather(&bytes) {
                    assert!(weather.hours.iter().all(|hour| hour.heat.is_finite()));
                }
                let _ = read_places(&bytes);
            }
        }
    }
}
