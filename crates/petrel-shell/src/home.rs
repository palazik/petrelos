// SPDX-License-Identifier: GPL-3.0-or-later
//! The home screen: a few pages side by side above a dock. Icons can be held and moved, and the others
//! make room. One that is dropped onto another makes a folder with it.

use petrel_motion::{Spring, project, rubber_band};
use petrel_render::{Align, Glass, Look, Rect, rgb};

use crate::apps::notes::Writing;
use crate::apps::{self, ALL, CALENDAR, WEATHER, line};
use crate::folder::{self, FOLDERS, Folder};
use crate::system::System;
use crate::ui::{Feel, Id, Kind, Theme, Ui, id, nth};
use crate::wifi::fit;
use crate::{
    BOLD, FOAM, HEAVY, HEIGHT, MARGIN, MEDIUM, Phase, WIDTH, ease, faded, icons, lerp, part, time,
};

const DOCK: Rect = Rect::new(MARGIN, 722.0, WIDTH - MARGIN * 2.0, 106.0);
const COLUMNS: usize = 4;
const ROWS: usize = 4;
const PAGES: usize = 3;
/// The places on a page. Those in the dock come before the ones of all pages.
const PAGE: usize = COLUMNS * ROWS;
const PLACES: usize = COLUMNS + PAGE * PAGES;
/// The middle of the lowest row, and how far apart they are.
const LOWEST: f32 = 644.0;
const ROW: f32 = 104.0;
/// How close to the side a finger with an icon turns the page, and how long it has to stay there.
const SIDE: f32 = 22.0;
const TURNS: f64 = 0.5;
const STEP: f32 = DOCK.w / COLUMNS as f32;
const ICON: Id = id("icon");
/// All that can be in a place: the apps, and then the folders.
const THINGS: usize = ALL + FOLDERS;
/// So close to the middle of another one, an icon goes into a folder with it. Farther away it takes
/// the place, after this time.
const ONTO: f32 = 25.0;
const NEAR: f32 = 44.0;
const WAITS: f64 = 0.16;
const NAME: Id = id("folder name");

/// How an app's icon is related to a folder.
struct Within {
    /// The folder that it is in, or was in last, and where in it.
    folder: usize,
    at: usize,
    /// 0 is a place of its own, 1 the folder.
    depth: Spring,
}

pub(crate) struct Home {
    /// The place of each app and folder. Those of things that are not there are free, and so are those
    /// of apps in folders.
    places: Vec<usize>,
    /// Where each icon is now, by its middle. All pages are beside each other. Icons in the dock and
    /// in a finger's hand are where the screen is, whatever page that shows.
    at: Vec<(Spring, Spring)>,
    still_on_screen: Vec<bool>,
    /// The page that the screen shows.
    page: Spring,
    /// Since when a finger with an icon is at a side, and at which.
    side: Option<(f64, f64)>,
    /// The icon in a finger's hand, and how far its middle is from the finger.
    held: Option<(usize, f32, f32)>,
    /// Where the finger took it, as long as it was not moved from there.
    still: Option<(f32, f32)>,
    /// Where the finger with the icon is, and the middle of the icon.
    held_at: (f32, f32, f32),
    within: Vec<Within>,
    folders: Vec<Option<Folder>>,
    /// What the icon in the hand goes into a folder with, if it is dropped now.
    onto: Option<usize>,
    /// The place that it takes, and since when it waits for that.
    takes: Option<(usize, f64)>,
    /// The folder whose name is written, and the name.
    naming: Option<usize>,
    name: Writing,
}

/// The page of a place, or none for the dock.
fn page_of(place: usize) -> Option<usize> {
    Some(place.checked_sub(COLUMNS)? / PAGE)
}

/// The middle of the icon in a place, on its page. The lowest row comes first, close to the thumb.
fn middle(place: usize) -> (f32, f32) {
    let x = DOCK.x + STEP * ((place % COLUMNS) as f32 + 0.5);
    let y = match place.checked_sub(COLUMNS) {
        None => DOCK.center().1,
        Some(place) => LOWEST - (place % PAGE / COLUMNS) as f32 * ROW,
    };
    (x, y)
}

/// The same with the pages side by side.
fn middle_of_all(place: usize) -> (f32, f32) {
    let (x, y) = middle(place);
    (x + page_of(place).unwrap_or(0) as f32 * WIDTH, y)
}

/// Moves the zero of a spring's scale.
fn shift(spring: &mut Spring, by: f64) {
    let (value, velocity, target) = (spring.value(), spring.velocity(), spring.target());
    spring.jump(value + by);
    spring.release(velocity);
    spring.set_target(target + by);
}

impl Home {
    pub fn new() -> Self {
        let places: Vec<usize> = (0..THINGS).collect();
        let at = places.iter().map(|&place| {
            let (x, y) = middle_of_all(place);
            let spring = |v: f32| Spring::new(f64::from(v), 0.34, 0.82);
            (spring(x), spring(y))
        });
        Self {
            at: at.collect(),
            still_on_screen: places.iter().map(|&p| page_of(p).is_none()).collect(),
            page: Spring::new(0.0, 0.34, 1.0),
            side: None,
            places,
            held: None,
            still: None,
            held_at: (0.0, 0.0, 0.0),
            within: (0..ALL)
                .map(|_| Within {
                    folder: 0,
                    at: 0,
                    depth: Spring::new(0.0, 0.34, 0.86),
                })
                .collect(),
            folders: (0..FOLDERS).map(|_| None).collect(),
            onto: None,
            takes: None,
            naming: None,
            name: Writing::default(),
        }
    }

    /// The place of each app.
    pub fn places(&self) -> impl Iterator<Item = usize> {
        (0..ALL).map(|app| {
            // The last one in a folder is about to get its place.
            let last = |f: &usize| {
                self.folders[*f]
                    .as_ref()
                    .is_some_and(|all| all.apps.len() == 1)
            };
            let thing = self.folder_of(app).filter(last).map_or(app, |f| ALL + f);
            self.places[thing]
        })
    }

    /// The place of each folder, its name, and the apps in it.
    pub fn folders(&self) -> impl Iterator<Item = (usize, &str, &[usize])> {
        let all = self.folders.iter().zip(&self.places[ALL..]);
        all.filter_map(|(folder, &place)| {
            let folder = folder.as_ref().filter(|folder| folder.apps.len() > 1)?;
            Some((place, folder.name.as_str(), folder.apps.as_slice()))
        })
    }

    /// Makes folders anew, each with its place, its name and the apps in it.
    pub fn restore_folders(&mut self, wanted: Vec<(usize, String, Vec<usize>)>) {
        let mut places = Vec::new();
        self.folders.fill_with(|| None);
        for (app, within) in self.within.iter_mut().enumerate() {
            within.depth.jump(0.0);
            places.push((app, self.places[app]));
        }
        let mut f = 0;
        for (place, name, mut apps) in wanted {
            let free = |app: &usize| *app < ALL && self.folder_of(*app).is_none();
            apps.retain(free);
            let mut seen = Vec::new();
            apps.retain(|app| {
                !seen.contains(app) && {
                    seen.push(*app);
                    true
                }
            });
            apps.truncate(folder::MOST);
            if apps.len() < 2 || f == FOLDERS {
                continue;
            }
            for (at, &app) in apps.iter().enumerate() {
                let within = &mut self.within[app];
                (within.folder, within.at) = (f, at);
                within.depth.jump(1.0);
            }
            self.folders[f] = Some(Folder::new(name, apps));
            // Folders come first: whoever had the place may be in it.
            places.insert(f, (ALL + f, place));
            f += 1;
        }
        self.restore(&places);
    }

    /// Puts apps into places. All others keep theirs, or get free ones.
    pub fn restore(&mut self, wanted: &[(usize, usize)]) {
        let mut taken = [false; PLACES];
        let mut places = vec![None; self.places.len()];
        for &(app, place) in wanted {
            if place < PLACES && places[app].is_none() && !taken[place] {
                (places[app], taken[place]) = (Some(place), true);
            }
        }
        for (app, place) in places.iter_mut().enumerate() {
            let own = self.places[app];
            if place.is_none() {
                let free = || (COLUMNS..PLACES).chain(0..COLUMNS).find(|&p| !taken[p]);
                let new = Some(own).filter(|&own| !taken[own]).or_else(free);
                let new = new.expect("there are more places than apps");
                (*place, taken[new]) = (Some(new), true);
            }
        }
        self.places = places.into_iter().flatten().collect();
        for (app, &place) in self.places.iter().enumerate() {
            let (x, y) = middle_of_all(place);
            self.at[app].0.jump(f64::from(x));
            self.at[app].1.jump(f64::from(y));
            self.still_on_screen[app] = page_of(place).is_none();
        }
        (self.held, self.still, self.side) = (None, None, None);
        (self.onto, self.takes, self.naming) = (None, None, None);
        self.page.jump(0.0);
    }

    /// Where an icon is on the screen, which may be beside it. Within a folder it is smaller.
    pub fn icon(&self, i: usize, size: f32) -> Rect {
        let (x, y) = self.middle_now(i);
        let own = Rect::new(x - size / 2.0, y - size / 2.0, size, size);
        let deep = self.depth(i);
        if deep == 0.0 {
            return own;
        }
        let within = &self.within[i];
        let Some(folder) = &self.folders[within.folder] else {
            return own;
        };
        let small = folder.small(self.icon(ALL + within.folder, size), within.at);
        Rect::new(
            lerp(own.x, small.x, deep),
            lerp(own.y, small.y, deep),
            lerp(own.w, small.w, deep),
            lerp(own.h, small.h, deep),
        )
    }

    /// How far an app's icon is within a closed folder.
    fn depth(&self, i: usize) -> f32 {
        let Some(within) = self.within.get(i) else {
            return 0.0; // a folder
        };
        let depth = within.depth.value() as f32;
        match &self.folders[within.folder] {
            Some(folder) if folder.apps.contains(&i) => depth * (1.0 - folder.openness()),
            _ => depth,
        }
    }

    /// The folder that an app is in.
    fn folder_of(&self, app: usize) -> Option<usize> {
        let has = |folder: &Option<Folder>| {
            let folder = folder.as_ref();
            folder.is_some_and(|folder| folder.apps.contains(&app))
        };
        self.folders.iter().position(has)
    }

    /// Whether something has an icon of its own on the home screen.
    fn is_there(&self, system: &System, i: usize) -> bool {
        match i.checked_sub(ALL) {
            None => apps::face(system, i).is_some() && self.folder_of(i).is_none(),
            Some(f) => self.folders[f]
                .as_ref()
                .is_some_and(|folder| !folder.is_gone()),
        }
    }

    /// The apps in a folder that can be seen.
    fn members(&self, system: &System, f: usize) -> Vec<usize> {
        let apps = self.folders[f].iter().flat_map(|folder| &folder.apps);
        let there = apps
            .copied()
            .filter(|&app| apps::face(system, app).is_some());
        there.collect()
    }

    fn middle_now(&self, i: usize) -> (f32, f32) {
        let (x, y) = (self.at[i].0.value(), self.at[i].1.value());
        let by = if self.still_on_screen[i] {
            0.0
        } else {
            self.page.value() * f64::from(WIDTH)
        };
        ((x - by) as f32, y as f32)
    }

    /// Whether an icon stays where it is while the pages move.
    fn keep_on_screen(&mut self, app: usize, still: bool) {
        if std::mem::replace(&mut self.still_on_screen[app], still) != still {
            let by = self.page.value() * f64::from(WIDTH);
            shift(&mut self.at[app].0, if still { -by } else { by });
        }
    }

    // Pages

    /// How many pages there are to see. While an icon is in the hand, there is an empty one for it.
    fn pages(&self, system: &System) -> usize {
        let there = (0..THINGS).filter(|&i| self.is_there(system, i));
        let last = there.filter_map(|i| page_of(self.places[i])).max();
        let more = usize::from(self.held.is_some());
        (last.unwrap_or(0) + 1 + more).min(PAGES)
    }

    pub fn page(&self) -> f64 {
        self.page.value()
    }

    /// Follows a finger that has moved by `by` points since the pages were at `from`.
    pub fn swipe(&mut self, system: &System, from: f64, by: f64) {
        let last = (self.pages(system) - 1) as f64;
        let to = from - by / f64::from(WIDTH);
        let within = to.clamp(0.0, last);
        self.page.hold(within + rubber_band(to - within, 0.5));
    }

    /// Goes to the page where a finger's speed leads, but never farther than to the next one.
    pub fn let_go(&mut self, system: &System, from: f64, velocity: f64) {
        let speed = -velocity / f64::from(WIDTH);
        let last = (self.pages(system) - 1) as f64;
        let goes = self.page.value() + project(speed, 0.99);
        let from = from.round();
        let to = goes.round().clamp(from - 1.0, from + 1.0).clamp(0.0, last);
        self.page.release(speed);
        self.page.set_target(to);
    }

    /// Nothing holds the pages any more.
    pub fn settle(&mut self) {
        self.page.release(0.0);
    }

    /// Ends whatever a finger did here, at once: nobody sees it any more.
    pub fn finish(&mut self, system: &System) {
        if let Some((i, ..)) = self.held.take() {
            self.at[i].0.release(0.0);
            self.at[i].1.release(0.0);
        }
        (self.still, self.side, self.onto, self.takes) = (None, None, None, None);
        for f in 0..FOLDERS {
            let folder = self.folders[f].as_ref();
            if folder.is_some_and(|folder| folder.apps.len() == 1) {
                self.dissolve(f);
            }
        }
        self.arrange();
        self.shut(true);
        self.stay_on_pages(system);
    }

    /// The page that there was for an icon in the hand is gone without it.
    fn stay_on_pages(&mut self, system: &System) {
        let last = (self.pages(system) - 1) as f64;
        if self.page.target() > last {
            self.page.set_target(last);
        }
    }

    /// Shows the page with an app's icon, because the app goes there. At once if nobody can see it.
    pub fn turn_to(&mut self, app: usize, hidden: bool) {
        let thing = self.folder_of(app).map_or(app, |f| ALL + f);
        let Some(page) = page_of(self.places[thing]) else {
            return;
        };
        if hidden {
            self.page.jump(page as f64);
        } else {
            self.page.set_target(page as f64);
        }
    }

    /// A finger that stays at a side with an icon turns the page.
    fn turn(&mut self, ui: &mut Ui, x: f32) {
        let way = match x {
            x if x < SIDE => -1.0,
            x if x > WIDTH - SIDE => 1.0,
            _ => 0.0,
        };
        let now = ui.now();
        match self.side {
            _ if way == 0.0 => self.side = None,
            Some((since, before)) if before == way => {
                ui.keep_moving(); // it has to notice when the time is up
                if now - since > TURNS {
                    self.side = Some((now, way));
                    let last = (self.pages(ui.system) - 1) as f64;
                    let to = (self.page.target() + way).clamp(0.0, last);
                    if to != self.page.target() {
                        self.page.set_target(to);
                        ui.feel(Feel::Tick);
                    }
                }
            }
            _ => {
                self.side = Some((now, way));
                ui.keep_moving();
            }
        }
    }

    fn dots(&self, ui: &mut Ui, arrived: f32) {
        let count = self.pages(ui.system);
        let come = ui.to(id("dots"), f32::from(u8::from(count > 1)), 0.3, 1.0);
        let come = come.clamp(0.0, 1.0) * part(arrived, 0.5, 1.0);
        if come < 0.01 {
            return;
        }
        let y = DOCK.y - 13.0;
        let all = PAGES.min(count.max(2));
        let left = WIDTH / 2.0 - (all - 1) as f32 * 7.0;
        for i in 0..all {
            let near = 1.0 - (self.page.value() as f32 - i as f32).abs().min(1.0);
            let wide = lerp(5.0, 14.0, near);
            let x = left + i as f32 * 14.0;
            let r = Rect::new(x - wide / 2.0, y - 2.5, wide, 5.0);
            let color = faded(FOAM, lerp(0.38, 0.95, near) * come);
            ui.p.shape(r, Look::paint(color, 2.5));
        }
    }

    fn arrange(&mut self) {
        for i in 0..self.places.len() {
            let free = self.held.is_none_or(|held| held.0 != i);
            // A folder that goes stays where it is, and its last app grows out of it.
            let goes = i >= ALL && self.folders[i - ALL].as_ref().is_none_or(Folder::is_gone);
            if free && !goes && self.folder_of(i).is_none() {
                let place = self.places[i];
                self.keep_on_screen(i, page_of(place).is_none());
                let (x, y) = middle_of_all(place);
                self.at[i].0.set_target(f64::from(x));
                self.at[i].1.set_target(f64::from(y));
            }
        }
    }

    // Folders

    pub fn is_open(&self) -> bool {
        let mut folders = self.folders.iter().flatten();
        folders.any(|folder| folder.open.target() == 1.0)
    }

    /// Whether the keyboard writes a folder's name.
    pub fn is_naming(&self) -> bool {
        self.naming.is_some()
    }

    /// Closes the folder that is open. At once if nobody can see it.
    pub fn shut(&mut self, hidden: bool) {
        for folder in self.folders.iter_mut().flatten() {
            if hidden {
                folder.open.jump(0.0);
            } else {
                folder.open.set_target(0.0);
            }
        }
    }

    /// Opens a folder for a picture.
    pub fn pose(&mut self, memory: &mut crate::ui::Memory, f: usize, naming: bool) {
        if let Some(folder) = &mut self.folders[f] {
            folder.open.jump(1.0);
            self.name.text.clone_from(&folder.name);
            self.name.cursor = folder.name.len();
        }
        if naming {
            self.naming = Some(f);
            memory.focus = Some(NAME ^ id("stage"));
        }
    }

    /// Moves everything on by a frame, and puts the apps of folders where they belong.
    fn step(&mut self, ui: &mut Ui) {
        for (x, y) in &mut self.at {
            ui.spring(x, 0.05);
            ui.spring(y, 0.05);
        }
        ui.spring(&mut self.page, 0.0005);
        for within in &mut self.within {
            ui.spring(&mut within.depth, 0.002);
        }
        let keyboard = ui.memory.board.value() as f32;
        for f in 0..FOLDERS {
            let members = self.members(ui.system, f);
            let Some(folder) = &mut self.folders[f] else {
                continue;
            };
            let onto = self.onto == Some(ALL + f);
            folder.swells.set_target(f64::from(u8::from(onto)));
            for (spring, close) in folder.springs(members.len()) {
                ui.spring(spring, close);
            }
            // An app that was uninstalled leaves it, and somebody else may get its slot.
            let guests = &ui.system.android;
            let stays = |app: &usize| apps::slot(*app).is_none_or(|slot| guests.is_kept(slot));
            let gone: Vec<usize> = (folder.apps.iter().copied())
                .filter(|app| !stays(app))
                .collect();
            folder.apps.retain(stays);
            let (open, left) = (folder.openness(), folder.apps.len());
            for app in gone {
                let (x, y) = middle_of_all(self.places[app]);
                self.within[app].depth.jump(0.0);
                self.at[app].0.jump(f64::from(x));
                self.at[app].1.jump(f64::from(y));
                self.still_on_screen[app] = page_of(self.places[app]).is_none();
            }
            let panel = folder::panel(members.len(), keyboard * open);
            for (at, &app) in members.iter().enumerate() {
                self.within[app].at = at;
                if self.held.is_some_and(|held| held.0 == app) {
                    continue;
                }
                self.keep_on_screen(app, true);
                let (x, y) = folder::slot(panel, at);
                let (own, hidden) = (&mut self.at[app], open.abs() < 0.001);
                // Nobody sees where its own place is while the folder is closed.
                if hidden && self.within[app].depth.value() == 1.0 {
                    own.0.jump(f64::from(x));
                    own.1.jump(f64::from(y));
                } else if !hidden {
                    own.0.set_target(f64::from(x));
                    own.1.set_target(f64::from(y));
                }
            }
            if left == 1 && open < 0.02 && self.held.is_none() {
                self.dissolve(f);
                self.stay_on_pages(ui.system);
            }
            let used = |within: &Within| within.folder == f && within.depth.value() > 0.0;
            let used = self.within.iter().any(used);
            let folder = self.folders[f].as_mut().filter(|folder| folder.is_gone());
            if let Some(folder) = folder {
                folder.there.set_target(0.0);
                folder.open.set_target(0.0);
                if folder.there.value() == 0.0 && !used {
                    self.folders[f] = None;
                }
            }
        }
    }

    /// The last app gets the folder's place, and grows out of it.
    fn dissolve(&mut self, f: usize) {
        let Some(folder) = &mut self.folders[f] else {
            return;
        };
        for app in std::mem::take(&mut folder.apps) {
            self.places.swap(app, ALL + f);
            let place = self.places[app];
            let (x, y) = middle_of_all(place);
            self.at[app].0.jump(f64::from(x));
            self.at[app].1.jump(f64::from(y));
            self.still_on_screen[app] = page_of(place).is_none();
            self.within[app].depth.set_target(0.0);
        }
    }

    /// The icon in the hand leaves the folder, which closes behind it.
    fn leave(&mut self, system: &System, app: usize, x: f32, y: f32) {
        let Some(f) = self.folder_of(app) else {
            return;
        };
        let deep = f64::from(self.depth(app));
        self.within[app].depth.jump(deep);
        self.within[app].depth.set_target(0.0);
        if let Some(folder) = &mut self.folders[f] {
            folder.apps.retain(|&other| other != app);
        }
        self.shut(false);
        // It needs a place that nobody sees anything in, as close as there is one.
        let taken = |place| {
            let mut others = (0..THINGS).filter(|&i| i != app && self.is_there(system, i));
            others.any(|i| self.places[i] == place)
        };
        let far = |place: &usize| {
            let (px, py) = middle(*place);
            (px - x).hypot(py - y)
        };
        let page = COLUMNS + self.page.target() as usize * PAGE;
        let here = (page..(page + PAGE).min(PLACES)).filter(|&place| !taken(place));
        let free = here.min_by(|a, b| far(a).total_cmp(&far(b)));
        if let Some(place) = free.or_else(|| (COLUMNS..PLACES).find(|&place| !taken(place))) {
            self.take(app, place);
        }
    }

    /// Gives something a place. Whoever is there gets the one that it had.
    fn take(&mut self, i: usize, place: usize) {
        if let Some(other) = self.places.iter().position(|&taken| taken == place) {
            self.places.swap(i, other);
        }
    }

    /// Whether an app can go into a folder with what is in a place.
    fn fits(&self, i: usize, other: usize) -> bool {
        i < ALL
            && match other.checked_sub(ALL) {
                None => self.folders.iter().any(Option::is_none),
                Some(f) => {
                    let folder = self.folders[f].as_ref();
                    folder.is_some_and(|folder| folder.apps.len() < folder::MOST)
                }
            }
    }

    /// Puts an app into a folder, or makes one with another app.
    fn join(&mut self, app: usize, other: usize) {
        let f = match other.checked_sub(ALL) {
            Some(f) => f,
            None => {
                let Some(f) = self.folders.iter().position(Option::is_none) else {
                    return;
                };
                let mut folder = Folder::new(folder::NAME.to_owned(), Vec::new());
                // As large as the plate that is below the app already.
                folder.swells.jump(1.0);
                self.folders[f] = Some(folder);
                self.places.swap(other, ALL + f);
                self.still_on_screen[ALL + f] = self.still_on_screen[other];
                let (x, y) = (self.at[other].0.value(), self.at[other].1.value());
                self.at[ALL + f].0.jump(x);
                self.at[ALL + f].1.jump(y);
                self.put(f, other);
                f
            }
        };
        self.put(f, app);
        let (x, y) = self.middle_now(ALL + f);
        self.keep_on_screen(app, true);
        self.at[app].0.set_target(f64::from(x));
        self.at[app].1.set_target(f64::from(y));
    }

    fn put(&mut self, f: usize, app: usize) {
        let Some(folder) = &mut self.folders[f] else {
            return;
        };
        let within = &mut self.within[app];
        (within.folder, within.at) = (f, folder.apps.len());
        within.depth.jump(0.0);
        within.depth.set_target(1.0);
        folder.apps.push(app);
    }

    /// Draws everything. `arrived` is how far the home screen has come in from the lock screen, `front`
    /// the app that opens or closes and how open it is, and `written` how much is seen of the large
    /// writing. Returns an app that was tapped.
    pub fn show(
        &mut self,
        ui: &mut Ui,
        arrived: f32,
        written: f32,
        front: Option<(usize, f32)>,
        away: impl Fn(usize) -> bool,
    ) -> Option<usize> {
        for i in 0..THINGS {
            self.carry(ui, i);
        }
        self.step(ui);
        let open = self.folders.iter().flatten().map(Folder::openness);
        let open = open.fold(0.0, f32::max);
        let scene = Scene {
            open,
            size: ui.system.taste.tile(),
            arrived,
            front,
        };
        let deaf = ui.deaf;
        ui.deaf |= self.is_open();
        let center = (WIDTH / 2.0, HEIGHT / 2.0);
        let least = 1.0 - open.clamp(0.0, 1.0) * 0.86;
        let held = self.held.map(|held| held.0);
        let mut opened = None;
        ui.group((0.0, 0.0), 1.0 - open * 0.05, center, least, |ui| {
            self.writing(ui, arrived, written);
            let rise = (1.0 - ease(part(arrived, 0.2, 1.0))) * 90.0;
            let dock = Rect::new(DOCK.x, DOCK.y + rise, DOCK.w, DOCK.h);
            ui.p.shape(
                dock,
                Look::glass(rgb(0x062029, 0.36), 38.0, Glass::Own(5.0)),
            );
            self.dots(ui, arrived);
            for i in (0..ALL).filter(|&i| Some(i) != held) {
                if self.folder_of(i).is_none() && self.tile(ui, i, &scene, away(i)) {
                    opened = Some(i);
                }
            }
            for f in (0..FOLDERS).filter(|&f| Some(ALL + f) != held) {
                self.folder(ui, f, &scene, &away);
            }
        });
        ui.deaf = deaf;
        for f in 0..FOLDERS {
            if let Some(app) = self.panel(ui, f, &scene, &away) {
                opened = Some(app);
            }
        }
        match held {
            Some(i) if i >= ALL => self.folder(ui, i - ALL, &scene, &away),
            Some(i) => drop(self.tile(ui, i, &scene, away(i))),
            None => {}
        }
        opened
    }

    /// The day, and what is next.
    fn writing(&mut self, ui: &mut Ui, arrived: f32, written: f32) {
        let Some(wall) = ui.system.wall else {
            return;
        };
        let come = (1.0 - ease(part(arrived, 0.0, 0.8))) * 40.0;
        let weekday = time::weekday(wall);
        let color = faded(FOAM, written);
        ui.p.text(28.0, 132.0 + come, weekday, 44.0, HEAVY, color, Align::Left);
        let day = time::day(wall);
        let y = 166.0 + come * 1.4;
        ui.p.text(29.0, y, &day, 20.0, MEDIUM, color, Align::Left);
        let sky = ui.system.sky.clone();
        let shown = f32::from(u8::from(sky.is_some()));
        let shown = ui.to(id("sky"), shown, 0.4, 1.0) * written;
        if let Some(sky) = sky {
            let key = id("weather");
            let soft = shown * (1.0 - 0.3 * ui.pressed(key));
            let x = 29.0 + ui.p.width(&day, 20.0, MEDIUM) + 18.0;
            apps::sky::small(ui.p, (x + 13.0, y - 7.0), 30.0, sky.sky, sky.day, soft);
            let color = faded(FOAM, soft);
            ui.p.text(x + 33.0, y, &sky.heat, 20.0, MEDIUM, color, Align::Left);
            let wide = 44.0 + ui.p.width(&sky.heat, 20.0, MEDIUM);
            if arrived > 0.9 && ui.tap(key, Rect::new(x - 8.0, y - 24.0, wide + 8.0, 32.0)) {
                ui.system.visit = Some((WEATHER, Some(sky.page)));
            }
        }
        let long = ui.system.long_hours;
        if let Some((text, day)) = ui.system.events.next_text(wall, long) {
            let y = 194.0 + come * 1.8;
            let key = id("next event");
            let soft = faded(FOAM, written * (0.85 - 0.3 * ui.pressed(key)));
            ui.p.icon(38.0, y - 5.5, icons::CALENDAR, 17.0, soft);
            let text = fit(ui.p, &text, 16.0, MEDIUM, WIDTH - 90.0);
            ui.p.text(54.0, y, &text, 16.0, MEDIUM, soft, Align::Left);
            let wide = 44.0 + ui.p.width(&text, 16.0, MEDIUM);
            if arrived > 0.9 && ui.tap(key, Rect::new(20.0, 174.0, wide, 32.0)) {
                ui.system.visit = Some((CALENDAR, Some(day.to_string())));
            }
        }
    }

    /// Follows a finger that holds an icon.
    fn carry(&mut self, ui: &mut Ui, i: usize) {
        let key = nth(ICON, i);
        // A second finger waits until the first one has let go.
        if ui.long(key) && self.held.is_none() {
            let (x, y) = self.middle_now(i);
            self.held = Some((i, 0.0, 0.0));
            self.keep_on_screen(i, true);
            self.held_at = (x, x, y);
            (self.onto, self.takes) = (None, None);
        }
        for s in ui.samples(key) {
            if !matches!(self.held, Some((held, ..)) if held == i) {
                continue;
            }
            match s.phase {
                Phase::Down | Phase::Move => {
                    if s.phase == Phase::Down {
                        let (x, y) = self.middle_now(i);
                        self.held = Some((i, x - s.x, y - s.y));
                        self.still = Some((s.x, s.y));
                    }
                    let near = |&(x, y): &(f32, f32)| (s.x - x).hypot(s.y - y) < 12.0;
                    self.still = self.still.filter(near);
                    let (_, dx, dy) = self.held.unwrap_or((i, 0.0, 0.0));
                    let (x, y) = (s.x + dx, s.y + dy);
                    self.at[i].0.hold(f64::from(x));
                    self.at[i].1.hold(f64::from(y));
                    self.held_at = (s.x, x, y);
                    self.move_to(ui, i, x, y);
                }
                Phase::Up | Phase::Cancel => {
                    self.at[i].0.release(f64::from(s.vx));
                    self.at[i].1.release(f64::from(s.vy));
                    self.held = None;
                    self.side = None;
                    let dropped = s.phase == Phase::Up;
                    match (self.onto.take(), self.takes.take()) {
                        (Some(other), _) if dropped => self.join(i, other),
                        (_, Some((place, _))) if dropped => self.take(i, place),
                        _ => {}
                    }
                    self.arrange();
                    self.stay_on_pages(ui.system);
                    ui.feel(Feel::Tick);
                    // An Android app that was held and not moved shows what it is, and can go.
                    let still = self.still.take().is_some() && dropped;
                    ui.system.android.about = apps::slot(i).filter(|_| still);
                }
            }
        }
        if self.held.is_some_and(|held| held.0 == i) {
            let (finger, x, y) = self.held_at;
            if self.folder_of(i).is_none() {
                self.turn(ui, finger);
            }
            // The page below it may be another one now, or it has waited long enough.
            if self.side.is_some() || self.takes.is_some() {
                self.move_to(ui, i, x, y);
            }
        }
    }

    /// Draws a folder's own icon, and the small ones in it.
    fn folder(&mut self, ui: &mut Ui, f: usize, scene: &Scene, away: &impl Fn(usize) -> bool) {
        let Some(folder) = &self.folders[f] else {
            return;
        };
        let (i, gone) = (ALL + f, folder.is_gone());
        let (open, there) = (folder.openness(), folder.there.value() as f32);
        let swells = folder.swells.value() as f32;
        let key = nth(ICON, i);
        let r = self.icon(i, scene.size);
        if r.x > WIDTH + 24.0 || r.x + r.w < -24.0 {
            return; // on another page
        }
        if !gone {
            ui.hot_unseen(key, r.grow(43.0 - scene.size / 2.0), Kind::Long);
            if ui.tapped(key).is_some()
                && !self.is_open()
                && let Some(folder) = &mut self.folders[f]
            {
                folder.open.set_target(1.0);
            }
        }
        let held = self.held.is_some_and(|held| held.0 == i);
        let (by, size, come, lifted) = self.stance(ui, i, r, scene, held);
        let members = self.members(ui.system, f);
        ui.group(by, size, r.center(), come, |ui| {
            self.plate(ui, r, swells, there, lifted);
            for (at, app) in members.into_iter().enumerate() {
                let seen = if folder::is_seen(at) {
                    1.0
                } else {
                    self.near(app)
                };
                let held = self.held.is_some_and(|held| held.0 == app);
                if open.abs() < 0.001 && !away(app) && !held && seen > 0.0 {
                    self.face(ui, app, seen);
                }
            }
            let Some(folder) = &self.folders[f] else {
                return;
            };
            let named = there * (1.0 - lifted.clamp(0.0, 1.0)) * (1.0 - part(scene.open, 0.0, 0.5));
            name(ui, &folder.name, r, named);
        });
    }

    /// How far an app's icon is outside a folder.
    fn near(&self, app: usize) -> f32 {
        1.0 - self.depth(app).clamp(0.0, 1.0)
    }

    /// The glass behind the icons of a folder, or behind an app that becomes one.
    fn plate(&self, ui: &mut Ui, r: Rect, swells: f32, there: f32, lifted: f32) {
        let grown = r.grow(r.w * 0.12 * swells);
        let radius = ui.system.taste.radius(grown.w);
        if lifted > 0.01 {
            let shade = rgb(0x02090D, 0.42 * lifted.min(1.0));
            ui.p.shadow(grown, radius, 18.0, shade);
        }
        ui.group((0.0, 0.0), 1.0, (0.0, 0.0), there.clamp(0.0, 1.0), |ui| {
            ui.p.shape(grown, Look::paint(faded(FOAM, 0.24), radius));
        });
    }

    /// The panel that a folder opens into. Returns an app that was tapped.
    fn panel(
        &mut self,
        ui: &mut Ui,
        f: usize,
        scene: &Scene,
        away: &impl Fn(usize) -> bool,
    ) -> Option<usize> {
        let folder = self.folders[f].as_ref()?;
        let (open, wanted) = (folder.openness(), folder.open.target() == 1.0);
        if open.abs() < 0.001 {
            return None;
        }
        let a = open.clamp(0.0, 1.0);
        let members = self.members(ui.system, f);
        let small = self.icon(ALL + f, scene.size);
        let large = folder::panel(members.len(), ui.memory.board.value() as f32 * a);
        let r = Rect::new(
            lerp(small.x, large.x, open),
            lerp(small.y, large.y, open),
            lerp(small.w, large.w, open),
            lerp(small.h, large.h, open),
        );
        let deaf = ui.deaf;
        ui.deaf |= !wanted;
        let all = id("folder");
        let screen = Rect::new(0.0, 0.0, WIDTH, HEIGHT);
        ui.hot_unseen(nth(all, 0), screen, Kind::Wall);
        let beside = ui.tap(nth(all, 1), screen);
        ui.hot_unseen(nth(all, 2), r, Kind::Wall);
        ui.group((0.0, 0.0), 1.0, (0.0, 0.0), part(a, 0.0, 0.3), |ui| {
            let radius = lerp(ui.system.taste.radius(small.w), 36.0, a);
            ui.p.shadow(r, radius, 24.0, rgb(0x02090D, 0.30 * a));
            ui.p.shape(r, Look::glass(rgb(0x0B2D38, 0.58), radius, Glass::Own(5.0)));
        });
        let head = Rect::new(r.center().0 - large.w / 2.0, r.y, large.w, large.h);
        self.title(ui, f, head, part(a, 0.45, 1.0), wanted);
        let mut opened = None;
        for (at, app) in members.into_iter().enumerate() {
            let held = self.held.is_some_and(|held| held.0 == app);
            let seen = if folder::is_seen(at) { 1.0 } else { a };
            if !held && self.member(ui, app, scene, away(app), seen) {
                opened = Some(app);
            }
        }
        ui.deaf = deaf;
        if beside {
            // The first tap ends the writing, and the next one closes it.
            if self.naming.is_none() {
                self.shut(false);
            }
            ui.unfocus();
        }
        opened
    }

    /// The name above the icons. A tap on it lets one write another.
    fn title(&mut self, ui: &mut Ui, f: usize, panel: Rect, come: f32, open: bool) {
        let Some(folder) = &mut self.folders[f] else {
            return;
        };
        if self.naming == Some(f) && !(open && ui.focused(NAME)) {
            self.naming = None;
            ui.memory.focus.take_if(|_| !open);
        }
        let writes = self.naming == Some(f);
        let field = Rect::new(panel.x + 52.0, panel.y + 15.0, panel.w - 104.0, 44.0);
        let shown = ui.to(id("writes name"), f32::from(u8::from(writes)), 0.24, 1.0);
        let accent = ui.theme.accent;
        let theme = std::mem::replace(&mut ui.theme, Theme::new(1.0, accent));
        ui.group((0.0, 0.0), 1.0, (0.0, 0.0), come, |ui| {
            let down = ui.pressed(nth(NAME, 1));
            let light = 0.10 * shown + 0.08 * down;
            ui.p.shape(field, Look::paint(faded(FOAM, light), 16.0));
            if writes {
                let inner = Rect::new(field.x + 14.0, field.y, field.w - 28.0, field.h);
                let line = (&mut self.name, "Name", folder::LONGEST);
                if line::field(ui, NAME, inner, line) {
                    ui.unfocus();
                }
                let name = self.name.text.trim();
                name.clone_into(&mut folder.name);
                if name.is_empty() {
                    folder::NAME.clone_into(&mut folder.name);
                }
            } else {
                let text = fit(ui.p, &folder.name, 20.0, BOLD, field.w - 20.0);
                let (x, y) = field.center();
                let color = faded(FOAM, 1.0 - shown);
                ui.p.text(x, y + 7.0, &text, 20.0, BOLD, color, Align::Center);
                if ui.tap(nth(NAME, 1), field) {
                    self.name = Writing {
                        cursor: folder.name.len(),
                        text: folder.name.clone(),
                    };
                    self.naming = Some(f);
                    ui.focus(NAME);
                }
            }
        });
        ui.theme = theme;
    }

    /// An app in an open folder. True if it was tapped.
    fn member(&mut self, ui: &mut Ui, app: usize, scene: &Scene, away: bool, seen: f32) -> bool {
        let key = nth(ICON, app);
        let r = self.icon(app, scene.size);
        ui.hot_unseen(key, r.grow(43.0 - scene.size / 2.0), Kind::Long);
        let tapped = ui.tapped(key).is_some();
        if !away {
            let size = 1.0 - ui.pressed(key) * 0.08;
            ui.group((0.0, 0.0), size, r.center(), 1.0, |ui| {
                self.face(ui, app, seen);
            });
        }
        tapped
    }

    /// The icon of an app where it is now, with its name if it is large.
    fn face(&self, ui: &mut Ui, app: usize, seen: f32) {
        let Some(face) = apps::face(ui.system, app) else {
            return;
        };
        let r = self.icon(app, ui.system.taste.tile());
        let skin = apps::skin(ui.system, &face, r.w, true);
        apps::tile(ui.p, &face, r, skin, seen);
        name(ui, &face.name, r, part(self.near(app), 0.5, 1.0) * seen);
    }

    /// How an icon stands: moved by how much, how large, how much of it is there, and how far it is
    /// lifted.
    fn stance(
        &self,
        ui: &mut Ui,
        i: usize,
        r: Rect,
        scene: &Scene,
        held: bool,
    ) -> ((f32, f32), f32, f32, f32) {
        let key = nth(ICON, i);
        let down = ui.pressed(key);
        let lifted = ui.to(nth(key, 1), f32::from(u8::from(held)), 0.28, 0.7);
        // Each icon comes in a little after the one to its left and below.
        let place = self.places[i];
        let late = (place % COLUMNS) as f32 * 0.07 + (place / COLUMNS) as f32 * 0.09;
        let come = ease(part(scene.arrived, late, 0.62 + late));
        // The others make room for an app that opens.
        let (cx, cy) = r.center();
        let (mut dx, mut dy, mut size) = (0.0, (1.0 - come) * 90.0, lerp(0.8, 1.0, come));
        let own = |app: usize| app == i || self.folder_of(app).is_some_and(|f| ALL + f == i);
        if let Some((app, open)) = scene.front
            && !own(app)
        {
            let from = self.icon(app, scene.size).center();
            let (ax, ay) = (cx - from.0, cy - from.1);
            let long = ax.hypot(ay).max(1.0);
            let push = open.clamp(-0.2, 1.0) * 5200.0 / (long + 60.0);
            dx += ax / long * push;
            dy += ay / long * push;
            size *= 1.0 - open.clamp(0.0, 1.0) * 0.12;
        }
        let grown = size * (1.0 - down * 0.08 * (1.0 - lifted) + lifted * 0.14);
        ((dx, dy), grown, come, lifted)
    }

    /// Draws an app's icon that is in no folder. True if it was tapped.
    fn tile(&mut self, ui: &mut Ui, i: usize, scene: &Scene, away: bool) -> bool {
        let Some(app) = apps::face(ui.system, i) else {
            return false;
        };
        let key = nth(ICON, i);
        let r = self.icon(i, scene.size);
        if r.x > WIDTH + 24.0 || r.x + r.w < -24.0 {
            return false; // on another page
        }
        ui.hot_unseen(key, r.grow(43.0 - scene.size / 2.0), Kind::Long);
        let tapped = ui.tapped(key).is_some();
        if away {
            return tapped; // the icon is the app now
        }
        let held = self.held.is_some_and(|held| held.0 == i);
        let (by, size, come, lifted) = self.stance(ui, i, r, scene, held);
        // Another icon above it makes a folder with it.
        let onto = f32::from(u8::from(self.onto == Some(i)));
        let swells = ui.to(nth(key, 2), onto, 0.26, 0.8);
        ui.group(by, size, r.center(), come, |ui| {
            let radius = ui.system.taste.radius(r.w);
            if swells > 0.004 {
                self.plate(ui, r, swells, swells, 0.0);
            }
            if lifted > 0.01 {
                let shade = rgb(0x02090D, 0.42 * lifted.min(1.0));
                ui.p.shadow(r, radius, 18.0, shade);
            }
            let skin = apps::skin(ui.system, &app, r.w, true);
            apps::tile(ui.p, &app, r, skin, 1.0);
            let named = (1.0 - lifted.clamp(0.0, 1.0)) * part(self.near(i), 0.5, 1.0);
            let named = named * (1.0 - swells.clamp(0.0, 1.0)) * (1.0 - part(scene.open, 0.0, 0.5));
            name(ui, &app.name, r, named);
        });
        tapped
    }

    /// The icon in the hand is above a place now. In a folder's panel it moves among the others. If
    /// somebody has the place, it goes onto it, or takes it after a moment.
    fn move_to(&mut self, ui: &mut Ui, i: usize, x: f32, y: f32) {
        if let Some(f) = self.folder_of(i) {
            let members = self.members(ui.system, f);
            let panel = folder::panel(members.len(), ui.memory.board.value() as f32);
            if panel.grow(14.0).contains(x, y) {
                let far = |&at: &usize| {
                    let (px, py) = folder::slot(panel, at);
                    (px - x).hypot(py - y)
                };
                let places = (0..members.len()).filter(|at| far(at) < NEAR);
                let to = places.min_by(|a, b| far(a).total_cmp(&far(b)));
                let own = members.iter().position(|&app| app == i);
                if let (Some(to), Some(folder)) = (to, &mut self.folders[f])
                    && Some(to) != own
                {
                    // Apps that cannot be seen yet may be between them.
                    let before = folder.apps.iter().position(|&app| app == members[to]);
                    folder.apps.retain(|&app| app != i);
                    let end = folder.apps.len();
                    folder.apps.insert(before.unwrap_or(end).min(end), i);
                    ui.feel(Feel::Tick);
                }
                return;
            }
            self.leave(ui.system, i, x, y);
            ui.unfocus();
            ui.feel(Feel::Tick);
        }
        let near = |place: &usize| {
            let (px, py) = middle(*place);
            (px - x).hypot(py - y)
        };
        let page = COLUMNS + self.page.target() as usize * PAGE;
        let here = (0..COLUMNS).chain(page..(page + PAGE).min(PLACES));
        let here = here.min_by(|a, b| near(a).total_cmp(&near(b)));
        let place = here.filter(|place| *place != self.places[i] && near(place) <= NEAR);
        let Some(place) = place else {
            (self.onto, self.takes) = (None, None);
            return;
        };
        let other = (0..THINGS).find(|&other| {
            other != i && self.places[other] == place && self.is_there(ui.system, other)
        });
        if let Some(other) = other {
            if near(&place) < ONTO && self.fits(i, other) {
                if self.onto.replace(other) != Some(other) {
                    ui.feel(Feel::Tick);
                }
                self.takes = None;
                return;
            }
            self.onto = None;
            let now = ui.now();
            let since = match self.takes {
                Some((before, since)) if before == place => since,
                _ => now,
            };
            if now - since < WAITS {
                self.takes = Some((place, since));
                ui.keep_moving();
                return;
            }
        }
        (self.onto, self.takes) = (None, None);
        self.take(i, place);
        self.arrange();
        ui.feel(Feel::Tick);
    }
}

/// What all icons have to know.
struct Scene {
    /// How open the most open folder is.
    open: f32,
    /// How large an icon is.
    size: f32,
    arrived: f32,
    front: Option<(usize, f32)>,
}

/// The name below an icon. The dock needs none, and it fades while its icon is on the way there.
fn name(ui: &mut Ui, text: &str, r: Rect, named: f32) {
    let (x, y) = r.center();
    let named = named * part(DOCK.y - 8.0 - y, 0.0, 30.0);
    if named <= 0.0 || !ui.system.taste.names {
        return;
    }
    let y = y + r.h / 2.0 + lerp(21.0, 17.0, part(r.h, 56.0, 72.0));
    let text = fit(ui.p, text, 13.0, MEDIUM, STEP - 6.0);
    ui.p.text(x, y, &text, 13.0, MEDIUM, faded(FOAM, named), Align::Center);
}
