// SPDX-License-Identifier: GPL-3.0-or-later
//! What the shell and whoever has the internet say to each other. The shell never waits for it: it
//! asks, goes on drawing, and hears about it later, or never.
//!
//! Problems are said in plain words, and everything else that comes back is only data: the other side
//! has looked at it already, and nothing in it is trusted to be short, true or well-meant.

use std::path::PathBuf;
use std::sync::Arc;

use crate::apps::{APPS, FILES, WEB};
use crate::files::{Asker, label};
use crate::icons;
use crate::notices::Notice;
use crate::reading::{Found, WebPicture};
use crate::system::{Link, System};
use crate::wifi::plain;

/// A place on a map that people have a name for.
#[derive(Clone, Debug, PartialEq)]
pub struct Spot {
    pub name: String,
    /// What is around it: "Example County, Example Land".
    pub region: String,
    pub latitude: f64,
    pub longitude: f64,
}

/// Times are in seconds since 1970 in UTC, temperatures in degrees Celsius, chances from 0 to 1. The
/// codes for the sky are those of the World Meteorological Organization.
#[derive(Clone, Debug, PartialEq)]
pub struct Weather {
    /// Local time there, in seconds from UTC.
    pub offset: i64,
    pub now: Now,
    pub hours: Vec<Hour>,
    pub days: Vec<Day>,
}

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct Now {
    pub heat: f32,
    pub sky: u8,
    /// The sun is up.
    pub day: bool,
    pub feels: Option<f32>,
    /// From 0 to 1.
    pub humid: Option<f32>,
    /// Kilometres an hour, and where it comes from in degrees: 90 is east.
    pub wind: Option<(f32, f32)>,
}

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct Hour {
    pub time: i64,
    pub heat: f32,
    pub sky: u8,
    pub day: bool,
    pub rain: Option<f32>,
}

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct Day {
    /// When it begins there.
    pub time: i64,
    pub low: f32,
    pub high: f32,
    pub sky: u8,
    pub rain: Option<f32>,
    /// Not everywhere on every day.
    pub sunrise: Option<i64>,
    pub sunset: Option<i64>,
}

/// The weather in a few words.
#[derive(Clone, Debug, PartialEq)]
pub(crate) struct Sky {
    /// With the sign of the unit that somebody chose.
    pub heat: String,
    /// The code for the sky, and whether it is day there.
    pub sky: u8,
    pub day: bool,
    /// How the weather app knows the place.
    pub page: String,
}

/// What the shell asks for.
#[derive(Clone, Debug, PartialEq)]
pub enum NetCommand {
    /// Places that are called this.
    Places(String),
    /// The weather at a place, by its latitude and longitude.
    Weather(f64, f64),
    /// What is at this address.
    Page(String),
    /// A picture on a page, and whether that page is from a network at home.
    Picture(String, bool),
    /// Something to keep. It goes to the downloads.
    Save(String),
    /// The answer to this question is not wanted any more.
    Cancel(u64),
}

/// What came of it.
#[derive(Clone, Debug)]
pub enum NetAnswer {
    Places(Result<Vec<Spot>, String>),
    Weather(Result<Arc<Weather>, String>),
    Page(Result<Found, String>),
    Picture(Result<WebPicture, String>),
    /// It is not over: so many bytes are there, of so many.
    Saving(u64, Option<u64>),
    /// It is saved, and this is where.
    Saved(Result<PathBuf, String>),
}

/// What there is to say to somebody who is not looking at a download.
pub(crate) fn notice(answer: &NetAnswer) -> Option<Notice> {
    let NetAnswer::Saved(result) = answer else {
        return None;
    };
    let (title, text, goal) = match result {
        Ok(path) => (
            label(path.file_name().unwrap_or_default()),
            "Saved in Downloads".to_owned(),
            (FILES, Some(path.to_string_lossy().into_owned())),
        ),
        Err(why) => ("A download failed".to_owned(), plain(why), (WEB, None)),
    };
    Some(Notice {
        about: "download".into(),
        icon: icons::SAVE,
        color: APPS[WEB].color,
        title,
        text,
        goal: Some(goal),
    })
}

/// What apps asked for and did not hear about yet.
#[derive(Default)]
pub(crate) struct Net {
    /// Whether there is somebody who answers.
    pub there: bool,
    commands: Vec<(Asker, NetCommand)>,
    answers: Vec<(Asker, NetAnswer)>,
    asked: u64,
}

impl Net {
    /// The answer comes later, with this number.
    pub fn ask(&mut self, app: usize, command: NetCommand) -> u64 {
        self.asked += 1;
        let number = self.asked;
        self.commands.push((Asker { app, number }, command));
        number
    }

    /// The answer to a question is not wanted any more, and will not come.
    pub fn cancel(&mut self, number: u64) {
        self.answers.retain(|(asker, _)| asker.number != number);
        let asker = Asker { app: 0, number };
        self.commands.push((asker, NetCommand::Cancel(number)));
    }

    /// The next answer for an app, and the number of its question.
    pub fn answer(&mut self, app: usize) -> Option<(u64, NetAnswer)> {
        let at = self
            .answers
            .iter()
            .position(|(asker, _)| asker.app == app)?;
        let (asker, answer) = self.answers.remove(at);
        Some((asker.number, answer))
    }

    pub fn take(&mut self) -> Vec<(Asker, NetCommand)> {
        std::mem::take(&mut self.commands)
    }

    /// True if there is something new.
    pub fn tell(&mut self, answers: Vec<(Asker, NetAnswer)>) -> bool {
        let new = !answers.is_empty() || !self.there;
        self.there = true;
        self.answers.extend(answers);
        new
    }
}

impl System {
    /// Whether the phone has a connection, as far as it knows. A PC has other ways into the internet
    /// than the one that is shown here.
    pub fn is_offline(&self) -> bool {
        let wifi = &self.wifi;
        !self.net.there || wifi.present && !matches!(wifi.link, Link::Joined { .. })
    }

    /// Certificates can be checked: the time is right, or there is nobody who could set it.
    pub fn is_time_good(&self) -> bool {
        !self.wifi.present || self.wifi.timed
    }
}
