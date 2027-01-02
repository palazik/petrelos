// SPDX-License-Identifier: GPL-3.0-or-later
//! Files: folders, what is in them, and everything that can be done with it. What it shows was read
//! by somebody else, on another thread (`crate::files`), so it draws on while it waits.

use std::collections::{HashMap, HashSet};
use std::ffi::OsString;
use std::path::{Path, PathBuf};

use petrel_motion::Spring;
use petrel_render::{Align, Color, Icon, Look, Rect, rgb};

use crate::android::{AndroidCommand, AndroidFile, Picking};
use crate::apps::viewer::Viewer;
use crate::apps::{APPS, App, FILES};
use crate::files::{
    DOWNLOADS, Details, FileAnswer, FileCommand, FileEntry, FileKind, HOME, Listing, PICTURES,
    Sort, VIDEOS, Verb, Work, Zone, bytes, count, example, label, last,
};
use crate::system::System;
use crate::ui::{Feel, Id, Kind, Stack, Style, Ui, id, nth};
use crate::wifi::fit;
use crate::{
    BOLD, FOAM, HEAVY, HEIGHT, MARGIN, MEDIUM, REGULAR, WIDTH, faded, icons, lerp, part, time,
};

use super::line::{self, Set};
use super::notes::Writing;
use super::opens;
use crate::marking::Paper;

const ROW: f32 = 64.0;
const TOP: f32 = 148.0;
const SORTS: [(&str, Sort); 3] = [
    ("Name", Sort::Name),
    ("Date", Sort::Date),
    ("Size", Sort::Size),
];
/// How large a page writes its title.
pub(super) const TITLE: f32 = 38.0;
const FIELD: Id = id("file name");
/// How long good news stays, in seconds. Bad news stays until it is tapped.
const STAY: f64 = 5.0;

#[derive(Clone, Copy, PartialEq, Eq)]
enum Page {
    Folder(u64),
    File(u64),
    About(u64),
}

struct Folder {
    key: u64,
    path: PathBuf,
    listing: Option<Listing>,
    /// Why it cannot be shown.
    trouble: Option<String>,
    /// Name and details of each entry as they are written, once they were seen.
    written: Vec<Option<(String, String)>>,
    /// The day, the zone and the kind of clock that these were written for.
    written_for: (Option<i64>, i64, bool),
    /// The question whose answer it waits for.
    waits: Option<u64>,
    /// Something changed since it was read.
    stale: bool,
    before: Option<Before>,
}

struct About {
    key: u64,
    path: PathBuf,
    details: Option<Result<Details, String>>,
    waits: Option<u64>,
}

/// What a dialog is about.
#[derive(Clone, Default)]
enum Ask {
    #[default]
    Nothing,
    NewFolder(PathBuf),
    Rename(PathBuf),
    Delete(Vec<PathBuf>),
    /// A text was changed, and its page left.
    Save(u64),
}

/// It stays as it was while it goes away.
#[derive(Default)]
struct Dialog {
    open: bool,
    ask: Ask,
    name: Writing,
    trouble: Option<String>,
    waits: Option<u64>,
}

struct Message {
    text: String,
    bad: bool,
    since: f64,
    open: bool,
}

#[derive(Default)]
struct Last {
    work: Option<Work>,
    carried: Option<(Verb, Vec<PathBuf>)>,
    picking: Option<Picking>,
    can: [bool; 5],
}

pub(crate) struct Files {
    pages: Stack<Page>,
    folders: Vec<Folder>,
    files: Vec<Viewer>,
    abouts: Vec<About>,
    made: u64,
    sort: usize,
    /// The folder where things are chosen, and their names.
    chosen: Option<(u64, HashSet<OsString>)>,
    /// What waits for a folder to go to.
    carried: Option<(Verb, Vec<PathBuf>)>,
    dialog: Dialog,
    message: Option<Message>,
    /// What copies, moves or deletes, since when, and the question that began it.
    work: Option<Work>,
    since: f64,
    asked: Option<u64>,
    /// What the bars at the bottom show, also while they go away.
    last: Last,
    /// It was in front in the frame before.
    ready: bool,
    step: Option<Step>,
    /// Somebody outside wants to see this file.
    wanted: Option<PathBuf>,
    wants_folder: bool,
    /// An app for Android waits for a file, and the home folder was shown for that.
    picks: bool,
}

/// Where to go after a frame.
enum Step {
    To(Page),
    Instead(Page),
    Back(usize),
}

/// The colour and the sign of a kind.
fn look(kind: FileKind) -> (Icon, u32) {
    match kind {
        FileKind::Folder => (icons::FOLDER, 0x2C7F86),
        FileKind::Text => (icons::NOTES, 0xB08429),
        FileKind::Picture => (icons::PICTURE, 0xB9654B),
        FileKind::Film => (icons::FILM, 0xB4453A),
        FileKind::Package => (icons::PACKAGE, 0x3B7350),
        FileKind::Other => (icons::FILE, 0x5F7480),
        FileKind::Link { .. } => (icons::LINK, 0x6A5A8C),
        FileKind::Special => (icons::CODE, 0x47506B),
    }
}

fn kind_name(kind: FileKind) -> &'static str {
    match kind {
        FileKind::Folder => "Folder",
        FileKind::Text => "Text",
        FileKind::Picture => "PNG picture",
        FileKind::Film => "MP4 video",
        FileKind::Package => "App for Android",
        FileKind::Other => "File",
        FileKind::Link { folder: true } => "Link to a folder",
        FileKind::Link { folder: false } => "Link",
        FileKind::Special => "Device or connection",
    }
}

/// When it was changed, in local time.
fn when(system: &System, changed: Option<i64>) -> Option<String> {
    let local = changed? + system.zone * 60;
    let (day, month, year) = time::date(local);
    let this_year = system.wall.map(|wall| time::date(wall).2) == Some(year);
    if system.wall.map(|wall| wall.div_euclid(86_400)) == Some(local.div_euclid(86_400)) {
        return Some(format!("Today, {}", time::minute(local, system.long_hours)));
    }
    let month = time::month(month);
    Some(if this_year {
        format!("{day} {month}")
    } else {
        format!("{day} {month} {year}")
    })
}

/// The shadow of a round button over a page.
pub(super) fn float(ui: &mut Ui, (x, y): (f32, f32)) {
    let r = Rect::new(x - 32.0, y - 28.0, 64.0, 64.0);
    ui.p.shadow(r, 32.0, 14.0, rgb(0x04121A, 0.25));
}

/// A name in a sentence.
fn quoted(path: &Path) -> String {
    let mut name = last(path);
    if name.chars().count() > 32 {
        name = name.chars().take(31).collect::<String>() + "…";
    }
    format!("“{name}”")
}

/// "“a.txt”" or "3 items"
fn these(paths: &[PathBuf]) -> String {
    match paths {
        [only] => quoted(only),
        many => count(many.len(), "item", "items"),
    }
}

/// How a folder looked before something in it changed, so that its lines slide to their new places.
struct Before {
    places: HashMap<OsString, usize>,
    /// Those that are gone: where they were, and what was written there.
    gone: Vec<(usize, FileKind, (String, String))>,
    count: usize,
    /// From 1 to 0 on the way.
    way: Spring,
}

impl Before {
    /// None if all of them are where they were.
    fn new(old: &Listing, written: &[Option<(String, String)>], new: &Listing) -> Option<Self> {
        let same = |(a, b): (&FileEntry, &FileEntry)| a.name == b.name;
        let equal = old.entries.len() == new.entries.len()
            && old.entries.iter().zip(&new.entries).all(same);
        if equal || old.folder != new.folder || old.entries.is_empty() {
            return None;
        }
        let there: HashSet<&OsString> = new.entries.iter().map(|entry| &entry.name).collect();
        let gone = old.entries.iter().zip(written).enumerate();
        let gone = gone.filter(|(_, (entry, _))| !there.contains(&entry.name));
        let mut way = Spring::new(1.0, 0.36, 1.0);
        way.set_target(0.0);
        let names = old.entries.iter().enumerate();
        Some(Self {
            places: names.map(|(i, entry)| (entry.name.clone(), i)).collect(),
            gone: gone
                .filter_map(|(i, (entry, written))| Some((i, entry.kind, written.clone()?)))
                .collect(),
            count: old.entries.len(),
            way,
        })
    }
}

impl Folder {
    fn new(key: u64, path: PathBuf) -> Self {
        Self {
            key,
            path,
            listing: None,
            trouble: None,
            written: Vec::new(),
            written_for: (None, 0, true),
            waits: None,
            stale: true,
            before: None,
        }
    }

    fn zone(&self) -> Zone {
        self.listing.as_ref().map_or(Zone::System, |list| list.zone)
    }

    fn fill(&mut self, listing: Result<Listing, String>) {
        self.waits = None;
        match listing {
            Ok(listing) => {
                let old = self.listing.as_ref();
                self.before = old.and_then(|old| Before::new(old, &self.written, &listing));
                self.path.clone_from(&listing.folder);
                self.written = vec![None; listing.entries.len()];
                self.listing = Some(listing);
                self.trouble = None;
            }
            Err(why) => {
                self.listing = None;
                self.trouble = Some(why);
            }
        }
    }
}

impl Files {
    pub fn new() -> Self {
        Self {
            pages: Stack::new(Page::Folder(0)),
            folders: vec![Folder::new(0, HOME.into())],
            files: Vec::new(),
            abouts: Vec::new(),
            made: 0,
            sort: 0,
            chosen: None,
            carried: None,
            dialog: Dialog::default(),
            message: None,
            work: None,
            since: 0.0,
            asked: None,
            last: Last::default(),
            ready: false,
            step: None,
            wanted: None,
            wants_folder: false,
            picks: false,
        }
    }

    fn next(&mut self) -> u64 {
        self.made += 1;
        self.made
    }

    fn folder(&self, key: u64) -> Option<&Folder> {
        self.folders.iter().find(|folder| folder.key == key)
    }

    /// The folder in front, if it is one.
    fn here(&self) -> Option<&Folder> {
        match self.pages.front() {
            Page::Folder(key) => self.folder(key),
            _ => None,
        }
    }

    fn all_stale(&mut self) {
        for folder in &mut self.folders {
            folder.stale = true;
        }
    }

    fn say(&mut self, ui: &mut Ui, text: String, bad: bool) {
        if bad {
            ui.feel(Feel::Heavy);
        }
        self.message = Some(Message {
            text,
            bad,
            since: ui.now(),
            open: true,
        });
    }

    /// Takes in the answers to what was asked.
    fn listen(&mut self, ui: &mut Ui) {
        while let Some((number, answer)) = ui.system.file_answer(FILES) {
            let ours = |waits: &Option<u64>| *waits == Some(number);
            match answer {
                FileAnswer::Listing(listing) => {
                    if let Some(folder) = self.folders.iter_mut().find(|f| ours(&f.waits)) {
                        folder.fill(listing);
                        let key = folder.key;
                        // Something that is gone is not chosen any more.
                        if let Some((at, names)) = &mut self.chosen
                            && *at == key
                        {
                            let entries = folder.listing.iter().flat_map(|list| &list.entries);
                            let there: HashSet<_> = entries.map(|entry| &entry.name).collect();
                            names.retain(|name| there.contains(name));
                            if names.is_empty() {
                                self.chosen = None;
                            }
                        }
                    }
                }
                FileAnswer::Opened(opened) => {
                    let package = match &opened {
                        Ok(it) if matches!(it.view, crate::files::View::Package) => {
                            Some(it.path.clone())
                        }
                        _ => None,
                    };
                    if let Some(at) = self.files.iter().position(|f| ours(&f.waits)) {
                        let page = Page::File(self.files[at].key);
                        self.files[at].fill(opened);
                        if let Some(path) = package
                            && self.pages.front() == page
                        {
                            // A link led to it.
                            self.open_apk(ui, &path);
                            if let Some(Step::To(about)) = self.step.take() {
                                self.step = Some(Step::Instead(about));
                            }
                        }
                    }
                }
                FileAnswer::Details(details) => {
                    if let Some(about) = self.abouts.iter_mut().find(|a| ours(&a.waits)) {
                        about.waits = None;
                        about.details = Some(details);
                    }
                }
                FileAnswer::Done(result) => {
                    self.all_stale();
                    if self.dialog.waits == Some(number) {
                        self.dialog.waits = None;
                        match result {
                            Ok(_) => {
                                self.dialog.open = false;
                                self.chosen = None;
                                ui.unfocus();
                            }
                            Err(why) => {
                                ui.feel(Feel::Heavy);
                                self.dialog.trouble = Some(why);
                            }
                        }
                        continue;
                    }
                    let trouble = self
                        .files
                        .iter_mut()
                        .find_map(|file| Some((file.key, file.saved(number, &result)?)));
                    if let Some((key, why)) = trouble {
                        let page = Page::File(key);
                        if !self.pages.way().contains(&page) {
                            // It was left already. What was written comes back.
                            self.step = Some(Step::To(page));
                        }
                        self.say(ui, format!("Not saved. {why}"), true);
                    }
                }
                FileAnswer::Over(result) => {
                    self.asked = None;
                    self.all_stale();
                    match result {
                        Ok(Some(text)) => self.say(ui, text, false),
                        Ok(None) => {}
                        Err(why) => self.say(ui, why, true),
                    }
                }
            }
        }
    }

    /// Reads a folder again if it may have changed.
    fn refresh(&mut self, ui: &mut Ui, key: u64) {
        let sort = SORTS[self.sort].1;
        if let Some(folder) = self.folders.iter_mut().find(|folder| folder.key == key)
            && folder.stale
            && ui.system.has_files
        {
            folder.stale = false;
            let list = FileCommand::List {
                folder: folder.path.clone(),
                sort,
            };
            folder.waits = Some(ui.system.ask_files(FILES, list));
        }
    }

    // Ways to go

    fn go_to(&mut self, path: PathBuf) {
        let key = self.next();
        self.folders.push(Folder::new(key, path));
        self.step = Some(Step::To(Page::Folder(key)));
    }

    fn open_file(&mut self, ui: &mut Ui, path: PathBuf) {
        let kind = FileKind::of(path.file_name().unwrap_or_default());
        // Nothing here can play a film. What else has no page of its own is better off in an app.
        let other = kind == FileKind::Other && opens::can_open(ui.system, &path);
        if kind == FileKind::Film || other {
            return self.about(ui, path);
        }
        let key = self.next();
        self.files.push(Viewer::new(ui, key, path));
        self.step = Some(Step::To(Page::File(key)));
    }

    fn about(&mut self, ui: &mut Ui, path: PathBuf) {
        let key = self.next();
        let waits = ui
            .system
            .ask_files(FILES, FileCommand::Details(path.clone()));
        self.abouts.push(About {
            key,
            path,
            details: None,
            waits: Some(waits),
        });
        self.step = Some(Step::To(Page::About(key)));
    }

    /// Every way to open a file that ends in .apk leads here. It shows what the app is, and offers to
    /// run it.
    fn open_apk(&mut self, ui: &mut Ui, path: &Path) {
        ui.system.android.doubted = None;
        if ui.system.android.can_run {
            let look = AndroidCommand::Look(path.to_owned());
            ui.system.android.commands.push(look);
        }
        self.about(ui, path.to_owned());
    }

    /// Opens what was tapped in a folder.
    fn enter(&mut self, ui: &mut Ui, folder: PathBuf, zone: Zone, entry: &FileEntry) {
        let path = folder.join(&entry.name);
        if let Some(picking) = &ui.system.android.picking
            && !entry.kind.is_folder()
        {
            if picking.takes(entry.kind) {
                let (slot, writes) = (picking.slot, zone == Zone::Home);
                self.give(ui, slot, Some(AndroidFile::There { path, writes }));
            }
            return;
        }
        match entry.kind {
            kind if kind.is_folder() => self.go_to(path),
            FileKind::Package => self.open_apk(ui, &path),
            _ if zone == Zone::Names => self.about(ui, path),
            FileKind::Special => self.about(ui, path),
            _ => self.open_file(ui, path),
        }
    }

    /// Gives an app the file that was chosen, and goes back to it.
    fn give(&mut self, ui: &mut Ui, slot: usize, file: Option<AndroidFile>) {
        ui.system.android.give(slot, file);
        ui.system.visit = Some((APPS.len() + slot, None));
    }

    // Pages

    fn list(&mut self, ui: &mut Ui, key: u64) {
        self.refresh(ui, key);
        let Some(at) = self.folders.iter().position(|folder| folder.key == key) else {
            return;
        };
        // Taken out, so that the rows can change everything else.
        let mut folder = std::mem::replace(&mut self.folders[at], Folder::new(key, PathBuf::new()));
        self.folders[at].stale = false;
        let now = &*ui.system;
        let day = now.wall.map(|wall| wall.div_euclid(86_400));
        let times = (day, now.zone, now.long_hours);
        if std::mem::replace(&mut folder.written_for, times) != times {
            folder.written.fill(None);
        }
        let root = folder.path == Path::new(HOME) && key == 0;
        let chooses = self.chosen.as_ref().is_some_and(|chosen| chosen.0 == key);
        let title = match &self.chosen {
            Some((at, names)) if *at == key => format!("{} selected", names.len()),
            _ => last(&folder.path),
        };
        let room = WIDTH - if root && !chooses { 46.0 } else { 84.0 };
        let title = fit(ui.p, &title, TITLE, HEAVY, room);
        let page = nth(id("folder"), key as usize);
        let went = ui.page(page, &title, !root || chooses, |ui| {
            ui.y = TOP;
            if root {
                self.space(ui, &folder);
            } else {
                self.crumbs(ui, &folder.path);
            }
            self.entries(ui, page, &mut folder);
            if root && !chooses && self.carried.is_none() && ui.system.has_files {
                ui.space(14.0);
                ui.card(1);
                let sign = Some((icons::PHONE, rgb(0x47506B, 1.0)));
                if ui.link(id("system"), sign, "System", "Read only") {
                    self.go_to("/".into());
                }
            }
            ui.y + 124.0
        });
        if went {
            if chooses {
                self.chosen = None;
            } else {
                self.step = Some(Step::Back(1));
            }
        }
        // A new folder can be made wherever nothing else is going on.
        let free = folder.zone() == Zone::Home
            && folder.listing.is_some()
            && self.chosen.is_none()
            && !self.bar_is_up(ui);
        let come = ui.to(nth(page, 1), f32::from(u8::from(free)), 0.3, 1.0);
        if come > 0.01 {
            let (at, deaf) = ((WIDTH - 62.0, HEIGHT - 86.0), ui.deaf);
            ui.deaf |= !free;
            let mut new = false;
            ui.group((0.0, 0.0), lerp(0.6, 1.0, come), at, come.min(1.0), |ui| {
                float(ui, at);
                new = ui.round(nth(page, 2), at, 64.0, icons::NEW_FOLDER, Style::Accent);
            });
            ui.deaf = deaf;
            if new {
                self.ask(ui, Ask::NewFolder(folder.path.clone()), "");
            }
        }
        // Meanwhile another order may have been chosen.
        folder.stale |= self.folders[at].stale;
        if folder.stale && ui.system.has_files {
            ui.keep_moving();
        }
        self.folders[at] = folder;
    }

    /// How much room there is, and how long it all lasts.
    fn space(&mut self, ui: &mut Ui, folder: &Folder) {
        let t = ui.theme;
        let Some(space) = folder.listing.as_ref().and_then(|list| list.space) else {
            return;
        };
        let x = MARGIN + 6.0;
        let text = format!("{} free", bytes(space.free));
        let y = ui.y + 6.0;
        ui.p.text(x, y, &text, 17.0, BOLD, t.ink, Align::Left);
        ui.space(22.0);
        if space.in_memory {
            let text = "Files are kept in memory. They are gone after a restart.";
            let y = ui.y + 6.0;
            ui.p.text(x, y, text, 13.5, REGULAR, t.soft, Align::Left);
            ui.space(20.0);
        }
        ui.space(8.0);
    }

    /// The way from the first folder to this one. Each part leads there.
    fn crumbs(&mut self, ui: &mut Ui, path: &Path) {
        let t = ui.theme;
        let mut parts: Vec<PathBuf> = path.ancestors().map(Path::to_owned).collect();
        if path.starts_with(HOME) {
            parts.retain(|part| part.starts_with(HOME));
        }
        parts.reverse();
        let names: Vec<String> = parts
            .iter()
            .map(|part| fit(ui.p, &last(part), 14.5, MEDIUM, 130.0))
            .collect();
        let wides: Vec<f32> = names
            .iter()
            .map(|name| ui.p.width(name, 14.5, MEDIUM) + 22.0)
            .collect();
        // The end matters most, so what does not fit is left out at the beginning.
        let mut first = 0;
        let mut long: f32 = wides.iter().sum();
        while first + 1 < parts.len() && long > WIDTH - MARGIN * 2.0 - 24.0 {
            long -= wides[first];
            first += 1;
        }
        let y = ui.y + 5.0;
        let mut x = MARGIN + 6.0;
        if first > 0 {
            ui.p.text(x, y, "…", 14.5, MEDIUM, t.soft, Align::Left);
            x += 16.0;
        }
        for i in first..parts.len() {
            let here = i + 1 == parts.len();
            let key = nth(id("crumb"), i);
            let area = Rect::new(x - 8.0, y - 27.0, wides[i].max(44.0), 44.0);
            if !here && ui.tap(key, area) {
                self.back_to(&parts[i]);
            }
            let down = if here { 0.0 } else { ui.pressed(key) };
            let color = if here {
                t.ink
            } else {
                faded(t.accent, 1.0 - down * 0.5)
            };
            ui.p.text(x, y, &names[i], 14.5, MEDIUM, color, Align::Left);
            x += wides[i];
            if !here {
                ui.p.icon(x - 10.5, y - 5.0, icons::FORWARD, 13.0, faded(t.ink, 0.4));
            }
        }
        ui.space(28.0);
    }

    /// Goes back to a folder on the way here, or to it if a link was taken instead.
    fn back_to(&mut self, path: &Path) {
        let way = self.pages.way();
        let pages = &way[..way.len() - 1];
        let there = pages.iter().rposition(|page| match page {
            Page::Folder(key) => self.folder(*key).is_some_and(|f| f.path == path),
            _ => false,
        });
        self.chosen = None;
        match there {
            Some(at) => self.step = Some(Step::Back(pages.len() - at)),
            None => self.go_to(path.to_owned()),
        }
    }

    fn entries(&mut self, ui: &mut Ui, page: Id, folder: &mut Folder) {
        let t = ui.theme;
        let left = MARGIN + 16.0;
        let say = |ui: &mut Ui, title: &str, text: &str| {
            let y = ui.y + 34.0;
            ui.p.text(left, y, title, 19.0, BOLD, t.ink, Align::Left);
            let wide = WIDTH - left * 2.0;
            let tall = ui.paragraph(left, y + 25.0, wide, text, 14.5, REGULAR, t.soft);
            ui.y = y + 25.0 + tall;
        };
        let Some(listing) = &folder.listing else {
            if let Some(why) = &folder.trouble {
                say(ui, "This folder can't be shown", why);
            } else if !ui.system.has_files {
                say(ui, "No files here", "Nothing that keeps files is running.");
            }
            return;
        };
        if listing.entries.is_empty() {
            let text = match listing.zone {
                Zone::Home => "Copy something here, or make a folder in it.",
                _ => "There is nothing in it.",
            };
            say(ui, "This folder is empty", text);
            return;
        }
        if listing.zone == Zone::Names {
            ui.space(-6.0);
            ui.note("These belong to the system itself. Only their names are shown, because reading some of them has effects.");
            ui.space(4.0);
        }
        let chooses = self.chosen.as_ref().is_some_and(|c| c.0 == folder.key);
        self.sorts(ui, page, folder, chooses);
        let Some(listing) = &folder.listing else {
            return;
        };

        let (dt, before) = (ui.dt(), &mut folder.before);
        let left = before.as_mut().map_or(0.0, |before| {
            before.way.advance(dt);
            before.way.value().clamp(0.0, 1.0) as f32
        });
        if left > 0.001 {
            ui.keep_moving();
        } else {
            *before = None;
        }
        let count = listing.entries.len();
        let was = before.as_ref().map_or(count, |before| before.count);
        let all = lerp(count as f32, was as f32, left) * ROW;
        let card = Rect::new(MARGIN - 4.0, ui.y, WIDTH - MARGIN * 2.0 + 8.0, all);
        ui.p.shape(card, Look::paint(t.card, 24.0));
        // Only what is seen is drawn, however many there are.
        let offset = ui.scrolled(page);
        let first = ((offset - card.y) / ROW).max(0.0) as usize;
        let seen = (HEIGHT / ROW) as usize + 2;
        let mut tapped = None;
        let mut held = None;
        for (i, kind, (name, detail)) in before.iter().flat_map(|before| &before.gone) {
            let r = Rect::new(card.x, card.y + *i as f32 * ROW, card.w, ROW);
            if *i < first || *i > first + seen {
                continue;
            }
            let row = Row {
                name,
                detail,
                kind: *kind,
                chosen: None,
                dim: false,
                line: false,
            };
            let deaf = std::mem::replace(&mut ui.deaf, true);
            let opacity = (left * 2.0 - 1.0).max(0.0);
            ui.group((0.0, 0.0), 1.0, (0.0, 0.0), opacity, |ui| {
                row.show(ui, nth(nth(page, 6), *i), r);
            });
            ui.deaf = deaf;
        }
        for (i, entry) in listing.entries.iter().enumerate().skip(first).take(seen) {
            let place = before.as_ref().map(|before| before.places.get(&entry.name));
            let (by, seen) = match place {
                // From far away it starts close by.
                Some(Some(&was)) => ((was as f32 - i as f32).clamp(-12.0, 12.0) * left, 1.0),
                Some(None) => (0.0, 1.0 - left),
                None => (0.0, 1.0),
            };
            let r = Rect::new(card.x, card.y + (i as f32 + by) * ROW, card.w, ROW);
            let key = nth(nth(page, 5), crate::flow::key(&entry.name) as usize);
            let chosen = match &self.chosen {
                Some((_, names)) if chooses => Some(names.contains(&entry.name)),
                _ => None,
            };
            let written = &mut folder.written[i];
            if written.is_none() {
                let name = fit(ui.p, &label(&entry.name), 17.0, MEDIUM, r.w - 112.0);
                *written = Some((name, describe(ui.system, entry)));
            }
            let Some((name, detail)) = written else {
                continue;
            };
            // Something can only be put into a folder.
            let picking = ui.system.android.picking.as_ref();
            let unfit = picking.is_some_and(|picking| !picking.takes(entry.kind));
            let dim = (self.carried.is_some() || unfit) && !entry.kind.is_folder();
            let row = Row {
                name,
                detail,
                kind: entry.kind,
                chosen,
                dim,
                line: i > 0,
            };
            let names_only = listing.zone == Zone::Names;
            let (mut tap, mut long) = (false, false);
            ui.group((0.0, 0.0), 1.0, (0.0, 0.0), seen, |ui| {
                (tap, long) = row.show(ui, key, r);
            });
            if tap && !dim {
                tapped = Some(i);
            }
            if long && self.carried.is_none() && !self.picks && !names_only && self.work.is_none() {
                held = Some(i);
            }
        }
        ui.y = card.y + card.h;
        if listing.more {
            ui.space(12.0);
            ui.note(&format!(
                "There are more. Only {} are shown.",
                listing.entries.len()
            ));
        }
        if let Some(i) = held {
            let name = listing.entries[i].name.clone();
            match &mut self.chosen {
                Some((at, names)) if *at == folder.key => {
                    names.insert(name);
                }
                chosen => *chosen = Some((folder.key, HashSet::from([name]))),
            }
            return;
        }
        let Some(i) = tapped else {
            return;
        };
        let entry = listing.entries[i].clone();
        match &mut self.chosen {
            Some((at, names)) if *at == folder.key => {
                ui.feel(Feel::Tick);
                if !names.remove(&entry.name) {
                    names.insert(entry.name);
                }
                if names.is_empty() {
                    self.chosen = None;
                }
            }
            _ => {
                let zone = listing.zone;
                self.enter(ui, folder.path.clone(), zone, &entry);
            }
        }
    }

    /// The order of what follows, or a way to choose all of it.
    fn sorts(&mut self, ui: &mut Ui, page: Id, folder: &Folder, chooses: bool) {
        let entries = folder.listing.iter().flat_map(|list| &list.entries);
        let bar = Rect::new(MARGIN - 4.0, ui.y, WIDTH - MARGIN * 2.0 + 8.0, 42.0);
        if chooses {
            if ui.button(nth(page, 3), bar, "Select all", Style::Quiet) {
                let names = entries.map(|entry| entry.name.clone()).collect();
                self.chosen = Some((folder.key, names));
            }
        } else if folder.zone() == Zone::Names || entries.count() < 2 {
            return; // there is nothing to put in order
        } else {
            let names = SORTS.map(|sort| sort.0);
            if let Some(new) = ui.segments(nth(page, 4), bar, &names, self.sort) {
                self.sort = new;
                self.all_stale();
                ui.scroll_to_start(page);
            }
        }
        ui.space(54.0);
    }

    fn details(&mut self, ui: &mut Ui, key: u64) {
        let Some(about) = self.abouts.iter().find(|about| about.key == key) else {
            return;
        };
        let page = nth(id("about"), key as usize);
        let name = last(&about.path);
        let title = fit(ui.p, &name, TITLE, HEAVY, WIDTH - 84.0);
        let cut = title != name;
        let package =
            matches!(&about.details, Some(Ok(details)) if details.kind == FileKind::Package);
        let package = (package && ui.system.android.can_run).then(|| about.path.clone());
        let come = f32::from(u8::from(about.details.is_some()));
        let come = ui.to(nth(page, 1), come, 0.18, 1.0).clamp(0.0, 1.0);
        let went = ui.page(page, &title, true, |ui| {
            ui.y = TOP;
            let details = match &about.details {
                Some(Ok(details)) => details,
                Some(Err(why)) => {
                    ui.note(why);
                    return ui.y;
                }
                None => return ui.y,
            };
            ui.group((0.0, 0.0), 1.0, (0.0, 0.0), come, |ui| {
                if let Some(path) = &package {
                    super::package::show(ui, path);
                }
                let file = !details.kind.is_folder()
                    && !matches!(details.kind, FileKind::Package | FileKind::Special)
                    && details.zone != Zone::Names;
                if file {
                    opens::show(ui, &details.path, details.zone == Zone::Home);
                }
                let mut rows = vec![("Kind", kind_name(details.kind).to_owned())];
                let more = if details.more { "More than " } else { "" };
                rows.extend(details.size.map(|size| ("Size", format!("{more}{}", bytes(size)))));
                if details.kind == FileKind::Folder && details.zone != Zone::Names {
                    let files = count(details.files, "file", "files");
                    let folders = count(details.folders, "folder", "folders");
                    rows.push(("In it", format!("{files}, {folders}")));
                }
                rows.extend(when(ui.system, details.changed).map(|when| ("Changed", when)));
                if details.zone != Zone::Home {
                    rows.push(("Access", "Read only".to_owned()));
                }
                ui.card_of(rows.len() as f32 * 52.0);
                for (name, value) in rows {
                    ui.info(name, &value);
                }
                ui.space(10.0);
                if cut {
                    lines(ui, "Name", &name);
                }
                let place = details.path.parent().unwrap_or(Path::new("/"));
                lines(ui, "Where", &place.to_string_lossy());
                if let Some(to) = &details.leads_to {
                    lines(ui, "Leads to", &to.to_string_lossy());
                }
                if details.kind == FileKind::Film {
                    ui.space(12.0);
                    ui.note("PetrelOS can't play videos yet. A computer can.");
                }
                if details.zone == Zone::Names {
                    ui.space(12.0);
                    ui.note("It belongs to the system itself. Reading it may have effects, so PetrelOS leaves it closed.");
                }
            });
            ui.y + 40.0
        });
        if went {
            self.step = Some(Step::Back(1));
        }
    }

    // In front of the pages

    fn ask(&mut self, ui: &mut Ui, ask: Ask, name: &str) {
        let types = matches!(ask, Ask::NewFolder(_) | Ask::Rename(_));
        self.dialog = Dialog {
            open: true,
            ask,
            name: Writing::of(name),
            trouble: None,
            waits: None,
        };
        if types {
            ui.focus(FIELD);
        }
    }

    /// Whether something goes on for so long that it is worth showing.
    fn is_busy(&self, ui: &Ui) -> bool {
        self.work.is_some() && ui.now() - self.since > 0.25
    }

    /// Whether something at the bottom needs the place of the round button.
    fn bar_is_up(&self, ui: &Ui) -> bool {
        self.is_busy(ui)
            || self.carried.is_some()
            || self.picks
            || self.message.as_ref().is_some_and(|message| message.open)
    }

    /// One bar at a time: what goes on, what there is to say, where to put things, and what to do
    /// with those that are chosen.
    fn bars(&mut self, ui: &mut Ui) {
        let work = ui.system.work;
        if self.work.is_none() {
            self.since = ui.now();
        }
        self.work = work.or(self.work.filter(|_| self.asked.is_some()));
        self.last.work = self.work.or(self.last.work);
        if let Some(message) = &mut self.message
            && message.open
            && !message.bad
        {
            ui.each_second();
            message.open = ui.now() - message.since < STAY;
        }
        let in_folder = matches!(self.pages.front(), Page::Folder(_));
        // Most work is over before anybody could read about it.
        let busy = self.is_busy(ui);
        if self.work.is_some() && !busy {
            ui.keep_moving();
        }
        let says = !busy && self.message.as_ref().is_some_and(|message| message.open);
        let picks = !busy && !says && in_folder && self.picks;
        let carries = !busy && !says && !picks && in_folder && self.carried.is_some();
        let chooses = !busy && !says && !picks && !carries && in_folder && self.chosen.is_some();
        self.work_bar(ui, busy);
        self.message_bar(ui, says);
        self.pick_bar(ui, picks);
        self.carry_bar(ui, carries);
        self.choice_bar(ui, chooses);
    }

    fn work_bar(&mut self, ui: &mut Ui, open: bool) {
        let (work, asked) = (self.last.work, self.asked.is_some());
        bar(ui, id("work"), 82.0, open, |ui, r| {
            let t = ui.theme;
            let Some(work) = work else {
                return;
            };
            let verb = match work.verb {
                Verb::Copy => "Copying",
                Verb::Move => "Moving",
                Verb::Delete => "Deleting",
            };
            let now = (work.done + 1).min(work.all);
            let text = if work.all > 1 {
                format!("{verb} {now} of {}", work.all)
            } else {
                verb.to_owned()
            };
            let x = r.x + 22.0;
            ui.p.text(x, r.y + 36.0, &text, 17.0, BOLD, t.ink, Align::Left);
            let track = Rect::new(x, r.y + 52.0, r.w - 104.0, 6.0);
            ui.p.shape(track, Look::paint(faded(t.ink, 0.12), 3.0));
            let part = ui.to(id("work part"), work.part, 0.2, 1.0).clamp(0.0, 1.0);
            let done = Rect::new(track.x, track.y, (track.w * part).max(6.0), 6.0);
            ui.p.shape(done, Look::paint(t.accent, 3.0));
            let at = (r.x + r.w - 42.0, r.center().1);
            if ui.round(id("work stop"), at, 44.0, icons::CLOSE, Style::Quiet) && asked {
                ui.system.ask_files(FILES, FileCommand::Cancel);
            }
        });
    }

    fn message_bar(&mut self, ui: &mut Ui, open: bool) {
        let Some(message) = &mut self.message else {
            return;
        };
        let (text, bad) = (message.text.clone(), message.bad);
        let wide = WIDTH - 28.0 - 78.0;
        let face = MEDIUM;
        let tall = split(ui, &text, 15.0, wide).len() as f32 * 21.0 + 36.0;
        let mut tapped = false;
        bar(ui, id("message"), tall.max(64.0), open, |ui, r| {
            let t = ui.theme;
            tapped = ui.tap(id("message ok"), r);
            let (icon, color) = if bad {
                (icons::INFO, t.alert)
            } else {
                (icons::CHECK, t.accent)
            };
            ui.p.icon(r.x + 32.0, r.center().1, icon, 24.0, color);
            let lines = split(ui, &text, 15.0, wide);
            let first = r.center().1 - lines.len() as f32 * 10.5 + 15.5;
            for (i, line) in lines.iter().enumerate() {
                let y = first + i as f32 * 21.0;
                ui.p.text(r.x + 56.0, y, line, 15.0, face, t.ink, Align::Left);
            }
        });
        message.open &= !tapped;
    }

    fn carry_bar(&mut self, ui: &mut Ui, open: bool) {
        let Some((verb, paths)) = self.last.carried.clone() else {
            return;
        };
        let here = self.here().map(|folder| {
            let ready = folder.zone() == Zone::Home && folder.listing.is_some();
            (folder.path.clone(), ready)
        });
        let (mut cancel, mut put) = (false, false);
        bar(ui, id("carry"), 112.0, open, |ui, r| {
            let t = ui.theme;
            let (word, label) = match verb {
                Verb::Move => ("Move", "Move here"),
                _ => ("Copy", "Copy here"),
            };
            let ready = here.as_ref().is_some_and(|here| here.1);
            let text = if ready {
                format!("{word} {}", these(&paths))
            } else {
                "Choose a folder in Files".to_owned()
            };
            let text = fit(ui.p, &text, 16.0, BOLD, r.w - 40.0);
            let x = r.x + 20.0;
            ui.p.text(x, r.y + 33.0, &text, 16.0, BOLD, t.ink, Align::Left);
            let half = (r.w - 38.0) / 2.0;
            let left = Rect::new(r.x + 14.0, r.y + 50.0, half, 48.0);
            let right = Rect::new(left.x + half + 10.0, left.y, half, 48.0);
            cancel = ui.button(id("carry cancel"), left, "Cancel", Style::Quiet);
            let deaf = ui.deaf;
            ui.deaf |= !ready;
            let lit = ui.to(id("carry ready"), f32::from(u8::from(ready)), 0.24, 1.0);
            ui.group(
                (0.0, 0.0),
                1.0,
                right.center(),
                lerp(0.42, 1.0, lit),
                |ui| {
                    put = ui.button(id("carry put"), right, label, Style::Accent);
                },
            );
            ui.deaf = deaf;
        });
        if put && let Some((to, _)) = here {
            let command = match verb {
                Verb::Move => FileCommand::Move { paths, to },
                _ => FileCommand::Copy { paths, to },
            };
            self.asked = Some(ui.system.ask_files(FILES, command));
        }
        if cancel || put {
            self.carried = None;
        }
    }

    /// What an app wants, and a way out. For a new file it also has the way to put it here.
    fn pick_bar(&mut self, ui: &mut Ui, open: bool) {
        let Some(picking) = self.last.picking.clone() else {
            return;
        };
        let folder = self.here().map(|folder| {
            let ready = folder.zone() == Zone::Home && folder.listing.is_some();
            (folder.path.clone(), ready)
        });
        let (mut cancel, mut put) = (false, false);
        bar(ui, id("pick"), 112.0, open, |ui, r| {
            let t = ui.theme;
            let text = match &picking.saves {
                Some(name) => format!("{} saves {name}", picking.app),
                None => format!("Choose a file for {}", picking.app),
            };
            let text = fit(ui.p, &text, 16.0, BOLD, r.w - 40.0);
            let x = r.x + 20.0;
            ui.p.text(x, r.y + 33.0, &text, 16.0, BOLD, t.ink, Align::Left);
            let wide = r.w - 28.0;
            let (half, y) = ((wide - 10.0) / 2.0, r.y + 50.0);
            let left = match picking.saves {
                Some(_) => half,
                None => wide,
            };
            let left = Rect::new(r.x + 14.0, y, left, 48.0);
            cancel = ui.button(id("pick cancel"), left, "Cancel", Style::Quiet);
            if picking.saves.is_none() {
                return;
            }
            let ready = folder.as_ref().is_some_and(|folder| folder.1);
            let right = Rect::new(left.x + half + 10.0, y, half, 48.0);
            let deaf = ui.deaf;
            ui.deaf |= !ready;
            let lit = ui.to(id("pick ready"), f32::from(u8::from(ready)), 0.24, 1.0);
            let lit = lerp(0.42, 1.0, lit);
            ui.group((0.0, 0.0), 1.0, right.center(), lit, |ui| {
                put = ui.button(id("pick put"), right, "Save here", Style::Accent);
            });
            ui.deaf = deaf;
        });
        if ui.system.android.picking.is_none() {
            return;
        }
        if cancel {
            self.give(ui, picking.slot, None);
        } else if put && let Some(((folder, _), name)) = folder.zip(picking.saves) {
            self.give(ui, picking.slot, Some(AndroidFile::New { folder, name }));
        }
    }

    fn choice_bar(&mut self, ui: &mut Ui, open: bool) {
        let folder = self
            .chosen
            .as_ref()
            .and_then(|chosen| self.folder(chosen.0));
        let own = folder.is_some_and(|folder| folder.zone() == Zone::Home);
        let paths: Vec<PathBuf> = match (&self.chosen, folder) {
            (Some((_, names)), Some(folder)) => {
                // In the order in which they are seen.
                let entries = folder.listing.iter().flat_map(|list| &list.entries);
                let chosen = entries.filter(|entry| names.contains(&entry.name));
                chosen.map(|entry| folder.path.join(&entry.name)).collect()
            }
            _ => Vec::new(),
        };
        let one = paths.len() == 1;
        if open {
            self.last.can = [true, own, own && one, own, one];
        }
        let can = self.last.can;
        let all = [
            ("Copy", icons::COPY),
            ("Move", icons::MOVE),
            ("Rename", icons::DRAW),
            ("Delete", icons::TRASH),
            ("Details", icons::INFO),
        ];
        let mut picked = None;
        bar(ui, id("choice"), 84.0, open, |ui, r| {
            let t = ui.theme;
            let step = (r.w - 16.0) / all.len() as f32;
            for (i, ((name, icon), can)) in all.into_iter().zip(can).enumerate() {
                let key = nth(id("choice"), 20 + i);
                let area = Rect::new(r.x + 8.0 + i as f32 * step, r.y + 6.0, step, r.h - 12.0);
                let lit = ui.to(nth(key, 1), f32::from(u8::from(can)), 0.22, 1.0);
                if can && ui.tap(key, area) {
                    picked = Some(i);
                    ui.feel(Feel::Tick);
                }
                let down = ui.pressed(key);
                ui.p.shape(area, Look::paint(faded(t.ink, 0.08 * down), 22.0));
                let color = if name == "Delete" { t.alert } else { t.ink };
                let color = faded(color, lerp(0.28, 1.0, lit));
                let x = area.center().0;
                ui.p.icon(x, r.y + 33.0, icon, 25.0, color);
                ui.p.text(x, r.y + 65.0, name, 12.5, MEDIUM, color, Align::Center);
            }
        });
        let Some(picked) = picked else {
            return;
        };
        match (picked, paths.first().cloned()) {
            (0, _) => self.carry(Verb::Copy, paths),
            (1, _) => self.carry(Verb::Move, paths),
            (2, Some(path)) => {
                let name = label(path.file_name().unwrap_or_default());
                self.ask(ui, Ask::Rename(path), &name);
            }
            (3, _) => self.ask(ui, Ask::Delete(paths), ""),
            (4, Some(path)) => {
                self.chosen = None;
                self.about(ui, path);
            }
            _ => {}
        }
    }

    fn carry(&mut self, verb: Verb, paths: Vec<PathBuf>) {
        self.chosen = None;
        self.carried = Some((verb, paths));
        self.last.carried.clone_from(&self.carried);
    }

    fn show_dialog(&mut self, ui: &mut Ui) {
        let open = self.dialog.open;
        let come = ui.to(id("dialog"), f32::from(u8::from(open)), 0.3, 1.0);
        if come < 0.004 {
            return;
        }
        let t = ui.theme;
        let deaf = ui.deaf;
        ui.deaf |= !open;
        let mut enter = false;
        let mut cancel = ui.tap(id("dialog behind"), Rect::new(0.0, 0.0, WIDTH, HEIGHT));
        let shade = rgb(0x02090D, 0.42 * come.clamp(0.0, 1.0));
        let all = Rect::new(0.0, 0.0, WIDTH, HEIGHT);
        ui.p.shape(all, Look::paint(shade, 0.0));

        let types = matches!(self.dialog.ask, Ask::NewFolder(_) | Ask::Rename(_));
        let typed = ui.write(FIELD, &mut self.dialog.name, Paper::line(254));
        enter |= typed.enter;
        if typed.changed {
            self.dialog.trouble = None;
        }
        let (title, text, yes, style) = match &self.dialog.ask {
            Ask::Nothing => (String::new(), "", "", Style::Quiet),
            Ask::NewFolder(_) => ("New folder".to_owned(), "", "Create", Style::Accent),
            Ask::Rename(_) => ("Rename".to_owned(), "", "Rename", Style::Accent),
            Ask::Delete(paths) => (
                format!("Delete {}?", these(paths)),
                "This can't be undone.",
                "Delete",
                Style::Alert,
            ),
            Ask::Save(_) => (
                "Save the changes?".to_owned(),
                "The text was changed.",
                "Save",
                Style::Accent,
            ),
        };
        let wide = WIDTH - 40.0;
        let inner = wide - 44.0;
        let titles = split(ui, &title, 20.0, inner);
        let trouble = self.dialog.trouble.clone().unwrap_or_default();
        let troubles = split(ui, &trouble, 14.0, inner);
        let mut tall = 34.0 + titles.len() as f32 * 26.0 + 70.0;
        tall += if types { 66.0 } else { 26.0 };
        if !trouble.is_empty() {
            tall += troubles.len() as f32 * 20.0 + 2.0;
        }
        let tall = ui.to(id("dialog tall"), tall, 0.26, 1.0);
        let top = ((ui.bottom() - tall) * 0.5).max(60.0);
        let card = Rect::new(20.0, top, wide, tall);
        let (mut yes_tapped, mut no) = (false, false);
        ui.hot(id("dialog card"), card, Kind::Tap); // a tap on it is not one beside it
        let scale = lerp(0.92, 1.0, come);
        ui.group((0.0, 0.0), scale, card.center(), come.min(1.0), |ui| {
            ui.p.shadow(card, 30.0, 24.0, rgb(0x02090D, 0.35));
            ui.p.shape(card, Look::paint(t.card, 30.0));
            let x = card.x + 22.0;
            let mut y = card.y + 40.0;
            for line in &titles {
                ui.p.text(x, y, line, 20.0, BOLD, t.ink, Align::Left);
                y += 26.0;
            }
            if types {
                let field = Rect::new(card.x + 14.0, y - 10.0, wide - 28.0, 54.0);
                self.field(ui, field);
                y += 66.0;
            } else {
                ui.p.text(x, y, text, 15.5, REGULAR, t.soft, Align::Left);
                y += 26.0;
            }
            if !trouble.is_empty() {
                for line in &troubles {
                    ui.p.text(x, y, line, 14.0, MEDIUM, t.alert, Align::Left);
                    y += 20.0;
                }
            }
            let half = (wide - 38.0) / 2.0;
            let left = Rect::new(card.x + 14.0, card.y + card.h - 64.0, half, 50.0);
            let right = Rect::new(left.x + half + 10.0, left.y, half, 50.0);
            let other = match self.dialog.ask {
                Ask::Save(_) => "Discard",
                _ => "Cancel",
            };
            no = ui.button(id("dialog no"), left, other, Style::Quiet);
            yes_tapped = ui.button(id("dialog yes"), right, yes, style);
        });
        ui.deaf = deaf;
        if !open || self.dialog.waits.is_some() {
            return; // it goes, or is being done
        }
        cancel |= no;
        if yes_tapped || enter {
            self.agreed(ui);
        } else if cancel {
            if no && let Ask::Save(key) = self.dialog.ask {
                if let Some(file) = self.files.iter_mut().find(|file| file.key == key) {
                    file.drop_changes();
                }
                self.step = Some(Step::Back(1));
            }
            self.dialog.open = false;
            ui.unfocus();
        }
    }

    /// Does what the dialog asked about.
    fn agreed(&mut self, ui: &mut Ui) {
        let name = OsString::from(self.dialog.name.text.trim());
        match self.dialog.ask.clone() {
            Ask::Nothing => {}
            Ask::NewFolder(folder) => {
                let make = FileCommand::Make { folder, name };
                self.dialog.waits = Some(ui.system.ask_files(FILES, make));
            }
            Ask::Rename(path) => {
                let old = path.file_name().unwrap_or_default();
                if name.to_str() == Some(label(old).as_str()) {
                    // Nothing was changed, also if the name cannot be written as it is.
                    self.dialog.open = false;
                    ui.unfocus();
                    return;
                }
                let rename = FileCommand::Rename { path, name };
                self.dialog.waits = Some(ui.system.ask_files(FILES, rename));
            }
            Ask::Delete(paths) => {
                self.asked = Some(ui.system.ask_files(FILES, FileCommand::Delete(paths)));
                self.chosen = None;
                self.dialog.open = false;
            }
            Ask::Save(key) => {
                if let Some(file) = self.files.iter_mut().find(|file| file.key == key) {
                    file.save(ui);
                }
                self.dialog.open = false;
                self.step = Some(Step::Back(1));
            }
        }
    }

    /// Where a name is typed.
    fn field(&mut self, ui: &mut Ui, r: Rect) {
        const SIZE: f32 = 18.0;
        let t = ui.theme;
        ui.p.shape(r, Look::paint(faded(t.ink, 0.07), 16.0));
        let area = Rect::new(r.x + 14.0, r.y, r.w - 28.0, r.h);
        let name = &mut self.dialog.name;
        if name.text.is_empty() {
            let (y, color) = (r.center().1 + 6.0, faded(t.ink, 0.35));
            ui.p.text(area.x + 3.0, y, "Name", SIZE, REGULAR, color, Align::Left);
        }
        line::show(ui, FIELD, (r, area), name, Set::plain(SIZE));
    }

    fn follow(&mut self) {
        match self.step.take() {
            Some(Step::To(page)) => self.pages.push(page),
            Some(Step::Instead(page)) => {
                self.pages.pop();
                self.pages.push(page);
            }
            Some(Step::Back(count)) => (0..count).for_each(|_| self.pages.pop()),
            None => {}
        }
    }

    /// Forgets the pages that are gone, and tells which these were. A file stays until it is saved.
    fn tidy(&mut self) -> Vec<Id> {
        let pages = &self.pages;
        let mut gone = Vec::new();
        let mut keep = |stays: bool, name: &str, key: u64| {
            if !stays {
                gone.push(nth(id(name), key as usize));
            }
            stays
        };
        self.folders
            .retain(|f| keep(pages.contains(Page::Folder(f.key)), "folder", f.key));
        self.files.retain(|f| {
            let stays = pages.contains(Page::File(f.key)) || f.saves();
            keep(stays, "file", f.key)
        });
        self.abouts
            .retain(|a| keep(pages.contains(Page::About(a.key)), "about", a.key));
        gone
    }
}

/// What is written under a name.
fn describe(system: &System, entry: &FileEntry) -> String {
    let first = match entry.kind {
        FileKind::Folder => entry.items.map(|items| match items {
            0 => "Empty".to_owned(),
            items => count(items, "item", "items"),
        }),
        FileKind::Link { .. } | FileKind::Special => Some(kind_name(entry.kind).to_owned()),
        _ => entry.size.map(bytes),
    };
    let parts = [first, when(system, entry.changed)];
    let parts: Vec<String> = parts.into_iter().flatten().collect();
    parts.join(" · ")
}

/// Breaks a text into lines. Words that are too long break anywhere.
fn split(ui: &mut Ui, text: &str, size: f32, wide: f32) -> Vec<String> {
    let mut lines = vec![String::new()];
    let long = |ui: &mut Ui, text: &str| {
        ui.p.width(text, size, BOLD) + text.chars().count() as f32 * 0.004 * size
    };
    for word in text.split_inclusive([' ', '/']) {
        let line = lines.last_mut().expect("there is always one");
        let longer = format!("{line}{word}");
        if long(ui, longer.trim_end()) <= wide {
            *line = longer;
            continue;
        }
        if !line.is_empty() {
            lines.push(String::new());
        }
        for c in word.chars() {
            let line = lines.last_mut().expect("there is always one");
            let longer = format!("{line}{c}");
            if long(ui, longer.trim_end()) <= wide {
                *line = longer;
            } else {
                lines.push(c.to_string());
            }
        }
    }
    lines
}

/// A text on as many lines as it needs, on a card.
fn lines(ui: &mut Ui, title: &str, text: &str) {
    let t = ui.theme;
    let text = crate::wifi::readable(text, 4096);
    let lines = split(ui, &text, 15.0, WIDTH - MARGIN * 2.0 - 28.0);
    ui.heading(title);
    ui.card_of(lines.len() as f32 * 21.0 + 31.0);
    let mut y = ui.y + 31.0;
    for line in &lines {
        ui.p.text(MARGIN + 14.0, y, line, 15.0, MEDIUM, t.ink, Align::Left);
        y += 21.0;
    }
    ui.y = y;
}

/// Something that comes up at the bottom. `draw` gets the place for it.
fn bar(ui: &mut Ui, key: Id, tall: f32, open: bool, draw: impl FnOnce(&mut Ui, Rect)) {
    let come = ui.from(key, 0.0, f32::from(u8::from(open)), 0.34, 0.9);
    if come < 0.004 {
        return;
    }
    let r = Rect::new(14.0, HEIGHT - 40.0 - tall, WIDTH - 28.0, tall);
    let t = ui.theme;
    let deaf = ui.deaf;
    ui.deaf |= !open;
    let by = (0.0, (1.0 - come) * (tall + 60.0));
    ui.group(by, 1.0, r.center(), part(come, 0.0, 0.5), |ui| {
        ui.p.shadow(r, 30.0, 18.0, rgb(0x04121A, 0.24));
        ui.p.shape(r, Look::paint(t.card, 30.0));
        ui.hot(nth(key, 1), r, Kind::Wall);
        draw(ui, r);
    });
    ui.deaf = deaf;
}

/// One line of a folder.
struct Row<'a> {
    name: &'a str,
    detail: &'a str,
    kind: FileKind,
    /// Whether it is chosen, while some are.
    chosen: Option<bool>,
    dim: bool,
    line: bool,
}

impl Row<'_> {
    /// Whether it was tapped, and whether it was held.
    fn show(&self, ui: &mut Ui, key: Id, r: Rect) -> (bool, bool) {
        let t = ui.theme;
        if self.line {
            let line = Rect::new(r.x + 64.0, r.y, r.w - 80.0, 0.8);
            ui.p.shape(line, Look::paint(t.line, 0.0));
        }
        ui.hot(key, r, Kind::Long);
        let long = ui.long(key);
        ui.samples(key); // a finger that goes on after that does nothing
        let tapped = ui.tapped(key).is_some();
        if !self.dim {
            ui.row_light(key, r);
        }
        let lit = if self.dim { 0.4 } else { 1.0 };
        let y = r.center().1;
        ui.group((0.0, 0.0), 1.0, (0.0, 0.0), lit, |ui| {
            let (icon, color) = look(self.kind);
            let tile = Rect::new(r.x + 14.0, y - 19.0, 38.0, 38.0);
            let color: Color = rgb(color, 1.0);
            ui.p.shape(tile, Look::paint(color, 12.5));
            let (cx, cy) = tile.center();
            ui.p.icon(cx, cy, icon, 22.0, FOAM);
            let x = r.x + 66.0;
            let base = if self.detail.is_empty() {
                y + 6.0
            } else {
                y - 3.0
            };
            ui.p.text(x, base, self.name, 17.0, MEDIUM, t.ink, Align::Left);
            ui.p.text(x, y + 16.5, self.detail, 13.5, REGULAR, t.soft, Align::Left);
        });
        let right = (r.x + r.w - 26.0, y);
        let chooses = f32::from(u8::from(self.chosen.is_some()));
        let chooses = ui.to(nth(key, 1), chooses, 0.24, 1.0).clamp(0.0, 1.0);
        if self.kind.is_folder() && chooses < 1.0 {
            let color = faded(t.ink, 0.35 * (1.0 - chooses));
            ui.p.icon(right.0 + 4.0, y, icons::FORWARD, 19.0, color);
        }
        if chooses > 0.0 {
            let on = f32::from(u8::from(self.chosen == Some(true)));
            let on = ui.to(nth(key, 2), on, 0.24, 0.8);
            ui.group((0.0, 0.0), 1.0, right, chooses, |ui| {
                let ring = Rect::new(right.0 - 12.0, y - 12.0, 24.0, 24.0);
                ui.p.shape(ring, Look::paint(faded(t.ink, 0.16), 12.0));
                let inner = ring.grow(-2.0);
                ui.p.shape(inner, Look::paint(t.card, 10.0));
                let half = 12.0 * on.max(0.0);
                let dot = Rect::new(right.0 - half, y - half, half * 2.0, half * 2.0);
                ui.p.shape(dot, Look::paint(t.accent, half));
                let color = faded(t.on_accent, on.clamp(0.0, 1.0));
                ui.p.icon(right.0, y, icons::CHECK, 16.0, color);
            });
        }
        (tapped, long)
    }
}

impl App for Files {
    fn visit(&mut self, page: &str) {
        self.wanted = Some(page.into());
        self.wants_folder = [PICTURES, DOWNLOADS, VIDEOS].contains(&page);
    }

    fn show(&mut self, ui: &mut Ui) {
        self.listen(ui);
        // A text that could not be saved comes back first.
        if !self.dialog.open
            && self.step.is_none()
            && let Some(path) = self.wanted.take()
        {
            if std::mem::take(&mut self.wants_folder) {
                self.closed();
                self.go_to(path);
            } else {
                self.open_file(ui, path);
            }
        }
        let picks = ui.system.android.picking.clone();
        if picks.is_some() && !self.picks {
            self.closed();
        }
        self.picks = picks.is_some();
        self.last.picking = picks.or(self.last.picking.take());
        // Whatever happened while it was not in front.
        let ready = !ui.deaf;
        if ready && !self.ready {
            self.all_stale();
        }
        self.ready = ready;
        let before = self.pages.front();
        self.follow();
        let deaf = ui.deaf;
        ui.deaf |= self.dialog.open;
        let first = Stack::new(Page::Folder(0));
        let mut pages = std::mem::replace(&mut self.pages, first);
        // The pages look at where they are.
        self.pages.jump(pages.way());
        pages.show(ui, |ui, page| match page {
            Page::Folder(key) => self.list(ui, key),
            Page::File(key) => {
                let file = self.files.iter_mut().find(|file| file.key == key);
                let Some(file) = file else {
                    return;
                };
                let went = file.show(ui);
                let asks = std::mem::take(&mut file.asks).then(|| file.path.clone());
                if went {
                    self.step = Some(Step::Back(1));
                } else if let Some(path) = asks {
                    self.about(ui, path);
                }
            }
            Page::About(key) => self.details(ui, key),
        });
        self.pages = pages;
        ui.deaf = deaf;
        self.follow();
        if self.pages.front() != before {
            ui.keep_moving();
            // What was chosen belongs to the folder that was left.
            self.chosen = None;
            if !self.dialog.open {
                ui.unfocus();
            }
            // Nothing that was written is lost by leaving.
            if let Page::File(key) = before
                && !self.pages.way().contains(&before)
                && self
                    .files
                    .iter()
                    .any(|file| file.key == key && file.changed)
            {
                self.pages.push(before);
                self.ask(ui, Ask::Save(key), "");
            }
        }
        ui.deaf |= self.dialog.open;
        self.bars(ui);
        ui.deaf = deaf;
        self.show_dialog(ui);
        self.follow();
        for page in self.tidy() {
            ui.forget_scroll(page);
        }
    }

    fn closed(&mut self) {
        self.chosen = None;
        self.carried = None;
        if self.files.iter().any(|file| file.changed || file.saves()) {
            return; // somebody wrote something, and it is still there
        }
        self.dialog.open = false;
        self.message = None;
        self.pages.jump(&[Page::Folder(0)]);
        self.tidy().clear(); // the stage forgets all of them
    }

    fn pose(&mut self, _name: &str) {
        // Real ones take its place as soon as there are some.
        if let Some(home) = self.folders.first_mut() {
            home.fill(Ok(example()));
        }
    }

    #[cfg(test)]
    fn text(&self) -> String {
        match self.pages.front() {
            Page::Folder(key) => {
                let folder = self.folder(key).unwrap();
                let entries = folder.listing.iter().flat_map(|list| &list.entries);
                let names: Vec<String> = entries.map(|entry| label(&entry.name)).collect();
                format!("{}: {}", folder.path.display(), names.join(", "))
            }
            Page::File(key) => {
                let file = self.files.iter().find(|file| file.key == key).unwrap();
                format!("{}: {}", file.path.display(), file.text())
            }
            Page::About(key) => {
                let about = self.abouts.iter().find(|about| about.key == key).unwrap();
                format!("about {}", about.path.display())
            }
        }
    }
}
