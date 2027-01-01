// SPDX-License-Identifier: GPL-3.0-or-later
//! Reads the web: pages as text with pictures, and files to keep. It runs no scripts, keeps no cookies
//! and sends no forms. Each page that is opened is a page of this app, so the way back is the same as
//! everywhere else.

use std::ffi::OsStr;

use petrel_motion::Spring;
use petrel_render::{Align, Icon, Look, Rect, rgb};

use super::field::Field;
use super::reader::{Act, Goal, Pictures, Reader};
use super::rows::{card, part};
use crate::apps::{App, FILES, WEB};
use crate::files::{FileKind, bytes, count};
use crate::flow::{Flow, key};
use crate::net::{NetAnswer, NetCommand};
use crate::reading::{Found, Offer, WebPage};
use crate::ui::{Feel, Id, Kind, Stack, Style, Ui, id, nth};
use crate::wifi::{fit, plain};
use crate::{BOLD, HEIGHT, MARGIN, MEDIUM, REGULAR, WIDTH, faded, icons};

#[path = "web/address.rs"]
mod address;
use address::{Target, host, is_open, last_name, split, target};

pub(super) const ICON: Icon = icons::GLOBE;

const MARK: Icon = Icon {
    line: "M7 4h10a1 1 0 0 1 1 1v15l-6-4.400L6 20V5a1 1 0 0 1 1-1z",
    solid: "",
};
const MARKED: Icon = Icon {
    line: "M7 4h10a1 1 0 0 1 1 1v15l-6-4.400L6 20V5a1 1 0 0 1 1-1z",
    solid: "M7 4h10a1 1 0 0 1 1 1v15l-6-4.400L6 20V5a1 1 0 0 1 1-1z",
};
const SEARCH: Icon = Icon {
    line: "M10.500 4.500a6 6 0 1 0 0 12a6 6 0 1 0 0-12zM15 15l5 5",
    solid: "",
};

const FIELD: Id = id("address");
const START: Id = id("start of the web");
const LEFT: f32 = MARGIN - 4.0;
const WIDE: f32 = WIDTH - LEFT * 2.0;
const ROW: f32 = 60.0;
/// The bar at the top of a page.
const HEAD: f32 = 102.0;
/// So many pages keep their text. Older ones are loaded again when somebody goes back to them.
const MOST_KEPT: usize = 12;
const MOST_MARKS: usize = 200;
const MOST_PAST: usize = 200;
const MOST_ADDRESS: usize = 2000;
const HINT: &str = "Address, or what to search for";

#[derive(Clone, Copy, PartialEq, Eq)]
enum Page {
    Start,
    /// A page of the web, by its key.
    View(usize),
}

struct View {
    key: usize,
    url: String,
    /// Nobody said that the connection has to be encrypted.
    guess: bool,
    state: State,
    /// The question for the page.
    asked: Option<u64>,
    /// How far it was scrolled when its text was dropped.
    offset: f32,
    /// What was seen of it last, and from 0 to 1 how much of what it is now.
    seen: Option<u8>,
    come: Spring,
}

enum State {
    /// Not there, or not any more.
    Nothing,
    Page(Box<Reader>),
    File(Offer),
    Failed(String),
}

#[derive(Clone)]
struct Load {
    key: usize,
    name: String,
    url: String,
    state: Loading,
}

#[derive(Clone)]
enum Loading {
    Going {
        number: u64,
        done: u64,
        all: Option<u64>,
    },
    /// Where it is now.
    Saved(String),
    Failed(String),
}

/// Something that leads to a page.
#[derive(Clone)]
struct Entry {
    title: String,
    url: String,
}

/// What the page in front wants.
enum Step {
    Open(String, bool),
    Keep(String),
    Back,
    Forward,
    Home,
}

pub(crate) struct Web {
    pages: Stack<Page>,
    /// Pages that somebody came back from, the next one last.
    ahead: Vec<usize>,
    views: Vec<View>,
    made: usize,
    step: Option<Step>,
    field: Field,
    pictures: Pictures,
    loads: Vec<Load>,
    marks: Vec<Entry>,
    past: Vec<Entry>,
    load_rows: Flow<Load>,
    mark_rows: Flow<Entry>,
    past_rows: Flow<Entry>,
    /// A made-up page for a picture. It is laid out with the first frame.
    posed: Option<WebPage>,
}

impl Web {
    pub fn new() -> Self {
        Self {
            pages: Stack::new(Page::Start),
            ahead: Vec::new(),
            views: Vec::new(),
            made: 0,
            step: None,
            field: Field::default(),
            pictures: Pictures::default(),
            loads: Vec::new(),
            marks: Vec::new(),
            past: Vec::new(),
            load_rows: Flow::default(),
            mark_rows: Flow::default(),
            past_rows: Flow::default(),
            posed: None,
        }
    }

    fn view(&mut self, key: usize) -> Option<&mut View> {
        self.views.iter_mut().find(|view| view.key == key)
    }

    fn hear(&mut self, ui: &mut Ui) {
        while let Some((number, answer)) = ui.system.net.answer(WEB) {
            let Some(answer) = self.pictures.hear(number, answer) else {
                continue;
            };
            match answer {
                NetAnswer::Page(result) => self.arrived(ui, number, result),
                NetAnswer::Saving(done, all) => {
                    self.load_is(number, |_| Loading::Going { number, done, all })
                }
                NetAnswer::Saved(Ok(path)) => {
                    self.load_is(number, |load| {
                        let name = path.file_name().unwrap_or_default();
                        load.name = plain(&name.to_string_lossy());
                        Loading::Saved(path.to_string_lossy().into_owned())
                    });
                }
                NetAnswer::Saved(Err(why)) => self.load_is(number, |_| Loading::Failed(why)),
                _ => {} // nobody asked for that here
            }
        }
    }

    fn load_is(&mut self, asked: u64, state: impl FnOnce(&mut Load) -> Loading) {
        let mine = |load: &&mut Load| matches!(load.state, Loading::Going { number, .. } if number == asked);
        if let Some(load) = self.loads.iter_mut().find(mine) {
            load.state = state(load);
        }
    }

    fn arrived(&mut self, ui: &mut Ui, number: u64, result: Result<Found, String>) {
        let Some(view) = self
            .views
            .iter_mut()
            .find(|view| view.asked == Some(number))
        else {
            return;
        };
        view.asked = None;
        view.come.jump(0.0);
        match result {
            Ok(Found::Page(page)) => {
                let (_, name) = split(&view.url);
                let name = name.to_owned();
                view.url.clone_from(&page.url);
                view.guess = false;
                let mut reader = Reader::new(*page, ui.p);
                if let State::Page(old) = &view.state {
                    reader.whole = old.whole;
                }
                reader.goal = if view.offset > 0.0 {
                    Some(Goal::Offset(view.offset))
                } else {
                    reader.anchor(&name)
                };
                let entry = Entry {
                    title: title(&reader.page.title, &view.url),
                    url: view.url.clone(),
                };
                view.state = State::Page(reader.into());
                view.offset = 0.0;
                self.past.retain(|old| old.url != entry.url);
                self.past.insert(0, entry);
                self.past.truncate(MOST_PAST);
            }
            Ok(Found::File(offer)) => {
                view.url.clone_from(&offer.url);
                view.state = State::File(offer);
            }
            // What was there before stays, and a word about it is enough.
            Err(why) => view.state = State::Failed(why),
        }
    }

    /// Makes a page for an address, and goes there.
    fn open(&mut self, ui: &mut Ui, url: String, guess: bool, state: State) {
        self.forget_ahead(ui);
        self.made += 1;
        let key = self.made;
        self.views.push(View {
            key,
            url,
            guess,
            state,
            asked: None,
            offset: 0.0,
            seen: None,
            come: Spring::new(1.0, 0.32, 1.0),
        });
        self.pages.push(Page::View(key));
    }

    fn forget_ahead(&mut self, ui: &mut Ui) {
        for key in std::mem::take(&mut self.ahead) {
            self.drop_view(ui, key);
        }
    }

    fn drop_view(&mut self, ui: &mut Ui, key: usize) {
        if let Some(at) = self.views.iter().position(|view| view.key == key) {
            if let Some(asked) = self.views.remove(at).asked {
                ui.system.net.cancel(asked);
            }
            ui.forget_scroll(nth(id("view"), key));
        }
    }

    /// Loads what the page in front needs, and lets go of what is far behind.
    fn load(&mut self, ui: &mut Ui) {
        let front = self.pages.front();
        let offline = ui.system.is_offline();
        if let Page::View(key) = front
            && let Some(view) = self.view(key)
            && matches!(view.state, State::Nothing)
            && view.asked.is_none()
            && !offline
        {
            view.asked = Some(ui.system.net.ask(WEB, NetCommand::Page(view.url.clone())));
        }
        let old = self.views.len().saturating_sub(MOST_KEPT);
        for view in &mut self.views[..old] {
            if matches!(view.state, State::Page(_)) && front != Page::View(view.key) {
                view.offset = ui.scrolled(nth(id("view"), view.key)).max(0.0);
                view.state = State::Nothing;
            }
        }
    }

    fn start(&mut self, ui: &mut Ui) {
        ui.page(START, "Web", false, |ui| {
            let r = Rect::new(LEFT, 148.0, WIDE, 54.0);
            self.field.show(ui, FIELD, r, SEARCH, HINT);
            ui.y = 206.0;
            let offline = ui.system.is_offline();
            part(ui, id("no connection"), offline, |ui| {
                ui.space(12.0);
                ui.note("There is no connection to the internet.");
            });
            self.list_loads(ui);
            self.list_marks(ui);
            self.list_past(ui);
            ui.space(6.0);
            ui.note("Pages are shown as text: without scripts, cookies and forms. What is no address is searched for with DuckDuckGo. Hold a link or a picture to save it. Bookmarks and history are kept until PetrelOS restarts.");
            ui.y + 20.0
        });
    }

    fn list_marks(&mut self, ui: &mut Ui) {
        let some = !self.marks.is_empty();
        part(ui, id("marks"), some, |ui| ui.heading("Bookmarks"));
        let all = self.marks.iter().map(|mark| (key(&mark.url), mark.clone()));
        self.mark_rows.set(ui, all);
        let mut gone = None;
        card(ui, &mut self.mark_rows, ROW, |ui, mark, at, r| {
            let row = nth(id("mark"), key(&mark.url) as usize);
            if entry(ui, row, mark, r, 52.0) {
                self.step = Some(Step::Open(mark.url.clone(), false));
            }
            let place = (r.x + r.w - 28.0, r.center().1);
            if ui.round(nth(row, 1), place, 32.0, icons::CLOSE, Style::Quiet) {
                gone = at;
            }
        });
        if let Some(i) = gone {
            self.marks.remove(i);
            ui.feel(Feel::Click);
        }
    }

    fn list_past(&mut self, ui: &mut Ui) {
        let some = !self.past.is_empty();
        part(ui, id("past"), some, |ui| ui.heading("Visited before"));
        let all = self.past.iter().take(30);
        self.past_rows
            .set(ui, all.map(|old| (key(&old.url), old.clone())));
        card(ui, &mut self.past_rows, ROW, |ui, old, _, r| {
            let row = nth(id("past"), key(&old.url) as usize);
            if entry(ui, row, old, r, 0.0) {
                self.step = Some(Step::Open(old.url.clone(), false));
            }
        });
        part(ui, id("can clear"), some, |ui| {
            let r = Rect::new(LEFT, ui.y + 12.0, WIDE, 46.0);
            if ui.button(id("clear"), r, "Forget all of these", Style::Quiet) {
                self.past.clear();
            }
            ui.space(62.0);
        });
    }

    fn list_loads(&mut self, ui: &mut Ui) {
        let some = !self.loads.is_empty();
        part(ui, id("loads"), some, |ui| ui.heading("Downloads"));
        let all = self.loads.iter();
        self.load_rows
            .set(ui, all.map(|load| (load.key as u64, load.clone())));
        let mut gone = None;
        card(ui, &mut self.load_rows, 72.0, |ui, load, at, r| {
            let key = nth(id("load"), load.key);
            // Without the bar there is less to put in the middle.
            let bar = matches!(load.state, Loading::Going { all: Some(_), .. });
            let down = ui.to(nth(key, 3), if bar { 9.0 } else { 14.0 }, 0.3, 1.0);
            let inside = Rect::new(r.x + 18.0, r.y + down, r.w - 74.0, 52.0);
            if let Loading::Saved(path) = &load.state {
                let area = Rect::new(r.x, r.y, r.w - 52.0, r.h);
                if ui.tap(key, area) {
                    ui.system.visit = Some((FILES, Some(path.clone())));
                }
                ui.row_light(key, area);
            }
            show_load(ui, key, inside, load);
            let place = (r.x + r.w - 28.0, r.center().1);
            if ui.round(nth(key, 1), place, 32.0, icons::CLOSE, Style::Quiet) {
                gone = at;
            }
        });
        if let Some(i) = gone {
            self.stop_load(ui, i);
        }
    }

    /// Takes it off the list. What is saved stays.
    fn stop_load(&mut self, ui: &mut Ui, i: usize) {
        if let Loading::Going { number, .. } = self.loads.remove(i).state {
            ui.system.net.cancel(number);
            ui.feel(Feel::Click);
        }
    }

    fn save(&mut self, ui: &mut Ui, offer: &Offer) {
        // The list shows how each address went the last time.
        if let Some(i) = self.loads.iter().position(|load| load.url == offer.url) {
            self.stop_load(ui, i);
        }
        let number = ui.system.net.ask(WEB, NetCommand::Save(offer.url.clone()));
        self.made += 1;
        let load = Load {
            key: self.made,
            name: plain(&offer.name),
            url: offer.url.clone(),
            state: Loading::Going {
                number,
                done: 0,
                all: offer.size,
            },
        };
        self.loads.insert(0, load);
    }

    fn show_view(&mut self, ui: &mut Ui, key: usize) {
        let page = nth(id("view"), key);
        let paper = Look::paint(ui.theme.paper, 0.0);
        ui.p.shape(Rect::new(0.0, 0.0, WIDTH, HEIGHT), paper);
        let Some(at) = self.views.iter().position(|view| view.key == key) else {
            return;
        };
        let come = self.views[at].comes(ui);
        let area = Rect::new(0.0, 0.0, WIDTH, HEIGHT);
        ui.scroll(page, area, |ui, offset| {
            let mut end = 0.0;
            // It is never quite away, or nobody would know how long the page is.
            ui.group((0.0, 0.0), 1.0, (0.0, 0.0), come.max(0.004), |ui| {
                end = self.content(ui, page, at, offset);
            });
            end
        });
        self.head(ui, page, at);
        self.foot(ui, page, at);
    }

    /// Returns where it ends.
    fn content(&mut self, ui: &mut Ui, page: Id, at: usize, offset: f32) -> f32 {
        let view = &mut self.views[at];
        let problem = match &mut view.state {
            State::Page(reader) => {
                let end = read(ui, page, offset, reader, &mut self.pictures, &mut self.step);
                return end + 126.0;
            }
            State::File(offer) => {
                let offer = offer.clone();
                self.offer(ui, page, &offer);
                return HEIGHT - 120.0;
            }
            State::Nothing if ui.system.is_offline() => "There is no connection to the internet.",
            State::Nothing => {
                let t = ui.theme;
                let (x, y) = (WIDTH / 2.0, 320.0);
                ui.p.icon(x, y, ICON, 44.0, faded(t.ink, 0.25));
                let host = fit(ui.p, &host(&view.url), 16.0, MEDIUM, WIDE - 40.0);
                ui.p.text(x, y + 52.0, &host, 16.0, MEDIUM, t.soft, Align::Center);
                let text = "Loading…";
                ui.p.text(x, y + 76.0, text, 14.0, REGULAR, t.soft, Align::Center);
                return HEIGHT - 120.0;
            }
            State::Failed(why) => why,
        };
        let problem = problem.to_owned();
        self.trouble(ui, page, at, &problem);
        HEIGHT - 120.0
    }

    fn trouble(&mut self, ui: &mut Ui, page: Id, at: usize, why: &str) {
        let t = ui.theme;
        let view = &mut self.views[at];
        ui.p.text(
            MARGIN,
            160.0,
            "This page did not come",
            23.0,
            BOLD,
            t.ink,
            Align::Left,
        );
        let tall = ui.paragraph(
            MARGIN,
            190.0,
            WIDTH - MARGIN * 2.0,
            why,
            16.0,
            REGULAR,
            t.soft,
        );
        if ui.system.is_offline() {
            return;
        }
        let y = 190.0 + tall + 6.0;
        if ui.button(
            nth(page, 1),
            Rect::new(LEFT, y, WIDE, 50.0),
            "Try again",
            Style::Accent,
        ) {
            view.state = State::Nothing;
        }
        if !view.guess {
            return;
        }
        let open = view.url.replacen("https://", "http://", 1);
        let r = Rect::new(LEFT, y + 60.0, WIDE, 50.0);
        if ui.button(nth(page, 2), r, "Try without encryption", Style::Quiet) {
            (view.url, view.guess, view.state) = (open, false, State::Nothing);
        }
        let hint = "Then others on the way can read and change what you see there.";
        ui.y = y + 116.0;
        ui.note(hint);
    }

    /// Something that is no page.
    fn offer(&mut self, ui: &mut Ui, page: Id, offer: &Offer) {
        let t = ui.theme;
        let r = Rect::new(LEFT, 124.0, WIDE, 236.0);
        ui.p.shape(r, Look::paint(t.card, 24.0));
        let (x, wide) = (WIDTH / 2.0, WIDE - 48.0);
        let icon = match FileKind::of(OsStr::new(&offer.name)) {
            FileKind::Picture => icons::PICTURE,
            FileKind::Film => icons::FILM,
            FileKind::Package => icons::PACKAGE,
            FileKind::Text => icons::NOTES,
            _ => icons::FILE,
        };
        ui.p.icon(x, r.y + 50.0, icon, 42.0, t.accent);
        let name = fit(ui.p, &plain(&offer.name), 19.0, BOLD, wide);
        ui.p.text(x, r.y + 104.0, &name, 19.0, BOLD, t.ink, Align::Center);
        let size = offer
            .size
            .map_or(String::new(), |size| format!("{}, ", bytes(size)));
        let about = format!("{size}from {}", host(&offer.url));
        let about = fit(ui.p, &about, 14.5, REGULAR, wide);
        ui.p.text(x, r.y + 128.0, &about, 14.5, REGULAR, t.soft, Align::Center);
        let load = self.loads.iter().position(|load| load.url == offer.url);
        let sort = load.map_or(0, |i| match self.loads[i].state {
            Loading::Going { .. } => 1,
            Loading::Saved(_) => 2,
            Loading::Failed(_) => 3,
        });
        let come = ui.from(nth(nth(page, 7), sort), 0.0, 1.0, 0.3, 1.0);
        ui.group((0.0, 0.0), 1.0, (0.0, 0.0), come, |ui| {
            self.offer_way(ui, page, offer, load, r);
        });
    }

    /// What can be done with it now, at the end of its card.
    fn offer_way(&mut self, ui: &mut Ui, page: Id, offer: &Offer, load: Option<usize>, r: Rect) {
        let t = ui.theme;
        let button = Rect::new(r.x + 18.0, r.y + 168.0, r.w - 36.0, 50.0);
        let Some(i) = load else {
            if ui.button(nth(page, 3), button, "Save to Downloads", Style::Accent) {
                self.save(ui, offer);
            }
            return;
        };
        let inside = Rect::new(r.x + 24.0, r.y + 148.0, r.w - 48.0, 52.0);
        let load = &self.loads[i];
        match &load.state {
            Loading::Going { .. } => {
                let inside = Rect::new(inside.x, inside.y + 10.0, inside.w - 46.0, 52.0);
                show_load(ui, nth(page, 4), inside, load);
                let at = (r.x + r.w - 38.0, inside.y + 26.0);
                if ui.round(nth(page, 5), at, 36.0, icons::CLOSE, Style::Quiet) {
                    self.stop_load(ui, i);
                }
            }
            Loading::Saved(path) => {
                if ui.button(nth(page, 6), button, "Show in Files", Style::Accent) {
                    ui.system.visit = Some((FILES, Some(path.clone())));
                }
            }
            Loading::Failed(why) => {
                if ui.button(nth(page, 3), button, "Try again", Style::Accent) {
                    return self.save(ui, offer);
                }
                ui.paragraph(
                    r.x + 16.0,
                    r.y + r.h + 28.0,
                    WIDE - 32.0,
                    why,
                    15.0,
                    MEDIUM,
                    t.alert,
                );
            }
        }
    }

    /// The bar with the address.
    fn head(&mut self, ui: &mut Ui, page: Id, at: usize) {
        let t = ui.theme;
        let offset = ui.scrolled(page);
        let bar = Rect::new(0.0, 0.0, WIDTH, HEAD);
        ui.hot(nth(page, 10), bar, Kind::Tap); // what is behind it cannot be tapped
        ui.p.shape(bar, Look::paint(faded(t.paper, 0.97), 0.0));
        if offset > 2.0 {
            let line = Rect::new(0.0, HEAD - 0.5, WIDTH, 0.7);
            ui.p.shape(line, Look::paint(faded(t.ink, 0.10), 0.0));
        }
        let r = Rect::new(LEFT, 50.0, WIDE, 44.0);
        if ui.focused(FIELD) {
            // Nothing else can be touched while an address is written.
            let rest = Rect::new(0.0, HEAD, WIDTH, HEIGHT - HEAD);
            ui.p.shape(rest, Look::paint(faded(t.paper, 0.86), 0.0));
            ui.hot(nth(page, 11), rest, Kind::Wall);
            let away = ui.tap(nth(page, 12), rest);
            self.field.show(ui, FIELD, r, SEARCH, HINT);
            if away {
                ui.unfocus();
            }
            return;
        }
        let view = &mut self.views[at];
        let key = nth(page, 13);
        let down = ui.pressed(key);
        ui.p.shape(r, Look::paint(t.card, 22.0));
        ui.p.shape(r, Look::paint(faded(t.ink, 0.06 * down), 22.0));
        let (x, y) = (r.x + 22.0, r.center().1);
        let wide = r.w - 92.0;
        let host = host(&view.url);
        if is_open(&view.url) {
            let sign = "Not encrypted";
            ui.p.text(x - 6.0, y + 5.0, sign, 14.0, MEDIUM, t.alert, Align::Left);
            let used = ui.p.spread(sign, 14.0, MEDIUM) + 4.0;
            let host = fit(ui.p, &host, 16.0, MEDIUM, wide - used + 12.0);
            ui.p.text(x + used, y + 5.6, &host, 16.0, MEDIUM, t.ink, Align::Left);
        } else {
            ui.p.icon(x, y, icons::LOCK, 17.0, t.soft);
            let host = fit(ui.p, &host, 16.0, MEDIUM, wide);
            ui.p.text(x + 16.0, y + 5.6, &host, 16.0, MEDIUM, t.ink, Align::Left);
        }
        if ui.tap(key, Rect::new(r.x, r.y - 4.0, r.w - 52.0, r.h + 8.0)) {
            self.field.set(&view.url);
            ui.focus(FIELD);
        }
        let place = (r.x + r.w - 23.0, y);
        if let Some(asked) = view.asked {
            if ui.round(nth(page, 14), place, 34.0, icons::CLOSE, Style::Quiet) {
                ui.system.net.cancel(asked);
                view.asked = None;
                if matches!(view.state, State::Nothing) {
                    view.state = State::Failed("It was stopped.".to_owned());
                }
            }
        } else if !ui.system.is_offline()
            && ui.round(nth(page, 15), place, 34.0, icons::RESTART, Style::Quiet)
        {
            self.pictures.try_again();
            view.offset = offset.max(0.0);
            // Its text stays until the new one is here.
            view.asked = Some(ui.system.net.ask(WEB, NetCommand::Page(view.url.clone())));
        }
    }

    /// The bar with the ways to other pages.
    fn foot(&mut self, ui: &mut Ui, page: Id, at: usize) {
        if ui.focused(FIELD) {
            return;
        }
        let t = ui.theme;
        let r = Rect::new(WIDTH / 2.0 - 122.0, HEIGHT - 94.0, 244.0, 56.0);
        ui.p.shadow(r, 28.0, 16.0, rgb(0x04121A, 0.2));
        ui.p.shape(r, Look::paint(t.card, 28.0));
        ui.hot(nth(page, 20), r, Kind::Wall);
        let view = &self.views[at];
        let marked = self.marks.iter().position(|mark| mark.url == view.url);
        let readable = matches!(view.state, State::Page(_));
        let all = [
            (icons::BACK, true),
            (icons::FORWARD, !self.ahead.is_empty()),
            (if marked.is_some() { MARKED } else { MARK }, readable),
            (icons::HOME, true),
        ];
        for (i, (icon, works)) in all.into_iter().enumerate() {
            let place = Rect::new(r.x + 8.0 + i as f32 * 57.0, r.y, 57.0, r.h);
            let (x, y) = place.center();
            let key = nth(nth(page, 21), i);
            let color = match (works, i == 2 && marked.is_some()) {
                (false, _) => faded(t.ink, 0.2),
                (true, true) => t.accent,
                (true, false) => t.ink,
            };
            let down = if works { ui.pressed(key) } else { 0.0 };
            let around = Rect::new(x - 22.0, y - 22.0, 44.0, 44.0);
            ui.p.shape(around, Look::paint(faded(t.ink, 0.08 * down), 22.0));
            ui.p.icon(x, y, icon, 24.0 - down * 2.0, color);
            if !works || !ui.tap(key, place) {
                continue;
            }
            match i {
                0 => self.step = Some(Step::Back),
                1 => self.step = Some(Step::Forward),
                2 => self.mark(at, marked),
                _ => self.step = Some(Step::Home),
            }
            ui.feel(Feel::Click);
        }
    }

    fn mark(&mut self, at: usize, marked: Option<usize>) {
        if let Some(i) = marked {
            self.marks.remove(i);
        } else if let State::Page(reader) = &self.views[at].state
            && self.marks.len() < MOST_MARKS
        {
            let url = self.views[at].url.clone();
            let title = title(&reader.page.title, &url);
            self.marks.insert(0, Entry { title, url });
        }
    }

    fn take(&mut self, ui: &mut Ui, step: Step) {
        match step {
            Step::Open(url, guess) => {
                ui.unfocus();
                // Another place on the same page.
                let (to, name) = split(&url);
                if let Page::View(key) = self.pages.front()
                    && !name.is_empty()
                    && let Some(view) = self.view(key)
                    && split(&view.url).0 == to
                    && let State::Page(reader) = &mut view.state
                {
                    reader.goal = reader.anchor(name);
                    ui.keep_moving();
                    return;
                }
                self.open(ui, url, guess, State::Nothing);
            }
            Step::Keep(url) => {
                ui.feel(Feel::Heavy);
                let offer = Offer {
                    name: last_name(&url),
                    size: None,
                    url: url.clone(),
                };
                self.open(ui, url, false, State::File(offer));
            }
            Step::Back => self.pages.pop(),
            Step::Forward => {
                if let Some(key) = self.ahead.pop() {
                    self.pages.push(Page::View(key));
                }
            }
            Step::Home => {
                self.pages.jump(&[Page::Start]);
                self.ahead.clear();
                let keys: Vec<_> = self.views.iter().map(|view| view.key).collect();
                for key in keys {
                    self.drop_view(ui, key);
                }
            }
        }
    }
}

impl View {
    /// How much there is of what it shows now. Something new comes softly, but a page that somebody goes
    /// back to is there at once.
    fn comes(&mut self, ui: &mut Ui) -> f32 {
        let now = match self.state {
            State::Nothing if ui.system.is_offline() => 0,
            State::Nothing => 1,
            State::Page(_) => 2,
            State::File(_) => 3,
            State::Failed(_) => 4,
        };
        if self.seen.replace(now).is_some_and(|before| before != now) {
            self.come.jump(0.0);
        }
        self.come.set_target(1.0);
        self.come.advance(ui.dt());
        if !self.come.settled(0.002) {
            ui.keep_moving();
        }
        self.come.value().clamp(0.0, 1.0) as f32
    }
}

/// A row that leads to a page, with some space at its end. True if somebody wants to go there.
fn entry(ui: &mut Ui, row: Id, entry: &Entry, r: Rect, end: f32) -> bool {
    let t = ui.theme;
    let area = Rect::new(r.x, r.y, r.w - end, r.h);
    let tapped = ui.tap(row, area);
    ui.row_light(row, area);
    let (x, y, wide) = (r.x + 18.0, r.center().1, r.w - 18.0 - end.max(18.0));
    let name = fit(ui.p, &entry.title, 16.0, MEDIUM, wide);
    ui.p.text(x, y - 3.0, &name, 16.0, MEDIUM, t.ink, Align::Left);
    let host = fit(ui.p, &host(&entry.url), 13.5, REGULAR, wide);
    ui.p.text(x, y + 16.0, &host, 13.5, REGULAR, t.soft, Align::Left);
    tapped
}

/// Draws a page, and what there is to say about it. Returns where it ends.
fn read(
    ui: &mut Ui,
    page: Id,
    offset: f32,
    reader: &mut Reader,
    pictures: &mut Pictures,
    step: &mut Option<Step>,
) -> f32 {
    let (mut y, act) = reader.show(ui, page, offset, pictures);
    match act {
        Some(Act::Go(url)) => *step = Some(Step::Open(url, false)),
        Some(Act::Keep(url)) => *step = Some(Step::Keep(url)),
        None => {}
    }
    let words = if reader.page.empty {
        "There may be more on this page, but it needs scripts to show it. PetrelOS does not run any."
    } else if reader.page.blocks.is_empty() {
        "There is nothing to read on this page."
    } else if reader.foreign {
        "Much of this page is in letters that PetrelOS has no shapes for yet."
    } else if reader.page.cut {
        "The page goes on, but this is as much as PetrelOS reads of one."
    } else {
        ""
    };
    if !words.is_empty() {
        let t = ui.theme;
        let wide = WIDE - 36.0;
        // Its height is known only after it is drawn, and it is drawn on the card.
        let tall = measure(ui, words, wide);
        let r = Rect::new(LEFT, y + 22.0, WIDE, tall + 24.0);
        ui.p.shape(r, Look::paint(t.card, 20.0));
        ui.paragraph(r.x + 18.0, r.y + 26.0, wide, words, 15.0, MEDIUM, t.soft);
        y += r.h + 22.0;
    }
    let rest = reader.page.blocks.len().saturating_sub(reader.page.front);
    if rest > 0 && !reader.whole {
        let label = format!("Menus and the rest, {}", count(rest, "part", "parts"));
        if ui.button(
            nth(page, 30),
            Rect::new(LEFT, y + 24.0, WIDE, 48.0),
            &label,
            Style::Quiet,
        ) {
            reader.show_all();
        }
        y += 72.0;
    }
    y
}

/// How tall a paragraph of size 15 is.
fn measure(ui: &mut Ui, text: &str, wide: f32) -> f32 {
    let mut lines = 1;
    let mut line = String::new();
    for word in text.split(' ') {
        let longer = format!("{line} {word}");
        if ui.p.width(longer.trim_start(), 15.0, MEDIUM) > wide {
            lines += 1;
            word.clone_into(&mut line);
        } else {
            line = longer;
        }
    }
    lines as f32 * 15.0 * 1.38
}

/// The name of a download, and how far it is.
fn show_load(ui: &mut Ui, key: Id, r: Rect, load: &Load) {
    let t = ui.theme;
    let name = fit(ui.p, &load.name, 16.0, MEDIUM, r.w);
    ui.p.text(r.x, r.y + 17.0, &name, 16.0, MEDIUM, t.ink, Align::Left);
    let (text, color) = match &load.state {
        Loading::Going { done, all, .. } => {
            let text = match all {
                Some(all) => format!("{} of {}", bytes(*done), bytes(*all)),
                None if *done > 0 => format!("{} so far", bytes(*done)),
                None => "Waiting for the server…".to_owned(),
            };
            (text, t.soft)
        }
        Loading::Saved(_) => ("Saved in Downloads".to_owned(), t.soft),
        Loading::Failed(why) => (why.clone(), t.alert),
    };
    let text = fit(ui.p, &text, 14.0, REGULAR, r.w);
    ui.p.text(r.x, r.y + 37.0, &text, 14.0, REGULAR, color, Align::Left);
    let part = match load.state {
        Loading::Going {
            done,
            all: Some(all),
            ..
        } => Some((done as f64 / all.max(1) as f64).min(1.0) as f32),
        _ => None,
    };
    let shown = ui.to(nth(key, 4), f32::from(u8::from(part.is_some())), 0.3, 1.0);
    ui.group((0.0, 0.0), 1.0, (0.0, 0.0), shown, |ui| {
        let part = part.unwrap_or(1.0);
        let part = ui.to(nth(key, 2), part, 0.3, 1.0).clamp(0.0, 1.0);
        let bar = Rect::new(r.x, r.y + 46.0, r.w, 5.0);
        ui.p.shape(bar, Look::paint(faded(t.ink, 0.1), 2.5));
        let lit = Rect::new(bar.x, bar.y, (bar.w * part).max(5.0), bar.h);
        ui.p.shape(lit, Look::paint(t.accent, 2.5));
    });
}

/// What a page is called in a list.
fn title(title: &str, url: &str) -> String {
    let title = plain(title);
    if title.trim().is_empty() {
        host(url)
    } else {
        title
    }
}

impl App for Web {
    fn show(&mut self, ui: &mut Ui) {
        if let Some(page) = self.posed.take()
            && let Some(view) = self.views.last_mut()
        {
            view.state = State::Page(Reader::new(page, ui.p).into());
        }
        self.hear(ui);
        let typed = self.field.typed(ui, FIELD, true, MOST_ADDRESS);
        if typed.enter
            && let Some(Target { url, guess }) = target(self.field.text())
        {
            self.step = Some(Step::Open(url, guess));
        }
        self.load(ui);
        let before = self.pages.way().to_vec();
        let mut pages = std::mem::replace(&mut self.pages, Stack::new(Page::Start));
        pages.show(ui, |ui, page| match page {
            Page::Start => self.start(ui),
            Page::View(key) => self.show_view(ui, key),
        });
        self.pages = pages;
        if let Some(step) = self.step.take() {
            self.take(ui, step);
        }
        // Whatever led back, a finger from the edge or the arrow: the page is ahead now.
        let way = self.pages.way();
        for page in before.iter().skip(way.len()).rev() {
            if let Page::View(key) = *page
                && self.views.iter().any(|view| view.key == key)
            {
                self.ahead.push(key);
            }
        }
        if way.len() < before.len() {
            ui.unfocus();
        }
        if self.pages.front() == Page::Start && before.len() > 1 {
            self.field.set("");
        }
        self.pictures.tidy(ui);
    }

    fn closed(&mut self) {
        self.pages.jump(&[Page::Start]);
        // They are dropped with the next address that is opened.
        self.ahead = self.views.iter().map(|view| view.key).rev().collect();
        self.field.set("");
    }

    fn visit(&mut self, page: &str) {
        self.step = Some(Step::Open(page.to_owned(), false));
    }

    /// Only bookmarks: where somebody was is nobody's business.
    fn find(&self, words: &str) -> Vec<(String, String, String)> {
        let fits = |entry: &&Entry| {
            let text = format!("{} {}", entry.title, entry.url).to_lowercase();
            words.split_whitespace().all(|word| text.contains(word))
        };
        let found = self.marks.iter().filter(fits);
        found
            .map(|entry| (entry.title.clone(), host(&entry.url), entry.url.clone()))
            .collect()
    }

    fn keep(&self) -> String {
        let line = |sort, entry: &Entry| format!("{sort}\t{}\t{}\n", entry.url, entry.title);
        let marks = self.marks.iter().map(|entry| line("mark", entry));
        marks
            .chain(self.past.iter().map(|entry| line("past", entry)))
            .collect()
    }

    fn restore(&mut self, kept: &str) {
        for line in kept.lines() {
            let mut parts = line.splitn(3, '\t');
            let (Some(sort), Some(url), Some(title)) = (parts.next(), parts.next(), parts.next())
            else {
                continue;
            };
            let (list, most) = match sort {
                "mark" => (&mut self.marks, MOST_MARKS),
                "past" => (&mut self.past, MOST_PAST),
                _ => continue,
            };
            if list.len() < most && url.starts_with("http") {
                list.push(Entry {
                    title: title.to_owned(),
                    url: url.to_owned(),
                });
            }
        }
    }

    fn pose(&mut self, name: &str) {
        poses::pose(self, name);
    }

    #[cfg(test)]
    fn text(&self) -> String {
        let view = |view: &View| match &view.state {
            State::Nothing => format!("{}…", view.url),
            State::Page(reader) => format!("{} ({})", view.url, reader.page.title),
            State::File(offer) => format!("file {}", offer.name),
            State::Failed(why) => format!("{}: {why}", view.url),
        };
        let front = match self.pages.front() {
            Page::Start => "start".to_owned(),
            Page::View(key) => view(self.views.iter().find(|view| view.key == key).unwrap()),
        };
        let loads = self.loads.iter().map(|load| match &load.state {
            Loading::Going { done, .. } => format!(", {} {done}", load.name),
            Loading::Saved(path) => format!(", {path}"),
            Loading::Failed(why) => format!(", {}: {why}", load.name),
        });
        front + &loads.collect::<String>()
    }
}

#[path = "web/poses.rs"]
mod poses;
#[cfg(test)]
pub(crate) use poses::example;

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn bookmarks_and_history_are_taken_over() {
        let mut web = Web::new();
        web.pose("web");
        let mut next = Web::new();
        next.restore(&(web.keep() + "mark\tjavascript:x\ta\nmark\nodd\t\t\n"));
        assert_eq!((next.marks.len(), next.past.len()), (2, 2));
        assert_eq!(next.keep(), web.keep());
        // Search finds a bookmark by any words of it, and leads there.
        let found = next.find("sea example.com");
        assert_eq!(found.len(), 1);
        next.visit(&found[0].2);
        assert!(matches!(next.step, Some(Step::Open(url, false)) if url == web.marks[0].url));
    }
}
