// SPDX-License-Identifier: GPL-3.0-or-later
//! The process of one app. It is locked in before it reads anything.

use std::cell::RefCell;
use std::collections::HashSet;
use std::io::{self, Read, Stdin, Stdout, stdin, stdout};
use std::os::fd::OwnedFd;
use std::sync::Arc;
use std::time::{Instant, SystemTime, UNIX_EPOCH};

use petrel_dex::{
    Apk, App, Bridge, Clock, Document, Draw, Measure, Opened, Outline, Picture, Screen, Store,
    Touch, Wish,
};
use petrel_native::Native;
use petrel_render::{Stamp, Text};
use petrel_shell::android_face;
use rustix::event::{EventfdFlags, PollFd, PollFlags, Timespec, eventfd, poll};

use crate::jail;
use crate::net::{read_news, write_ask};
use crate::wire::{MOST_IN, Message, Parts, draw, from, receive, to};

/// More pictures than this are not kept on the other side, in bytes.
const KEPT: usize = 24 << 20;
/// More things than this are not drawn, and longer texts are cut.
const MOST_DRAWN: usize = 6000;
const LONGEST: usize = 600;
/// How many steps an app may take for one touch or one tick. After that it counts as stuck.
const STEPS: usize = 300_000_000;

/// How wide letters are, with the shell's own font.
struct Letters(RefCell<Text>);

impl Measure for Letters {
    fn width(&self, text: &str, size: f32, bold: bool) -> f32 {
        let mut letters = self.0.borrow_mut();
        letters.begin();
        letters.drawn_width(android_face(bold), size, text)
    }

    fn outline(&self, text: &str, size: f32, bold: bool) -> Vec<Outline> {
        self.0.borrow_mut().shapes(android_face(bold), size, text)
    }
}

/// The messages. Rust's own reader takes more than it is asked for, and then waiting for the next
/// message would miss one that is already there.
struct Input(Stdin);

impl Read for Input {
    fn read(&mut self, bytes: &mut [u8]) -> io::Result<usize> {
        Ok(rustix::io::read(&self.0, bytes)?)
    }
}

/// Runs until the app is over or nobody listens any more. Returns what the process ends with.
pub fn run(locked: Result<(), String>) -> i32 {
    let mut line = stdout();
    let result = match locked {
        Ok(()) => talk(&mut Input(stdin()), &mut line),
        Err(why) => {
            let why = format!("it could not be locked in ({why}), so it was not started");
            over(&mut line, Some(&why))
        }
    };
    i32::from(result.is_err())
}

fn over(line: &mut Stdout, why: Option<&str>) -> io::Result<()> {
    let why = why.map(plain).unwrap_or_default();
    Message::new(from::OVER).bytes(why.as_bytes()).send(line)
}

fn talk(input: &mut Input, line: &mut Stdout) -> io::Result<()> {
    let Some((to::PACKAGE, bytes)) = receive(input, MOST_IN)? else {
        return Ok(());
    };
    let apk = match Apk::read(bytes) {
        Ok(apk) => apk,
        Err(why) => return over(line, Some(&why)),
    };
    let info = apk.info();
    let mut message = Message::new(from::INFO)
        .bytes(info.package.as_bytes())
        .bytes(info.label.as_bytes())
        .bytes(info.version_name.as_bytes())
        .number(info.permissions.len() as u32);
    for permission in &info.permissions {
        message = message.bytes(permission.as_bytes());
    }
    for types in [&info.opens, &info.takes] {
        message = message.number(types.len() as u32);
        for kind in types {
            message = message.bytes(kind.as_bytes());
        }
    }
    message.send(line)?;

    let (looks, parts) = match receive(input, MOST_IN)? {
        Some((to::START, parts)) => (false, parts),
        Some((to::LOOK, _)) => (true, vec![]),
        _ => return Ok(()),
    };
    // Nothing of the app has run until here. Its libraries are laid out, and then the lock closes.
    let files = if looks {
        vec![]
    } else {
        match apk.libraries(petrel_native::FOLDER) {
            Ok(files) => files,
            Err(why) => return over(line, Some(&why)),
        }
    };
    let native = (!files.is_empty()).then(|| petrel_native::load(files));
    let news = native.as_ref().map(wake).transpose()?;
    if let Err(why) = jail::seal(native.is_some()) {
        let why = format!("it could not be locked in ({why}), so it was not started");
        return over(line, Some(&why));
    }
    if looks {
        return icon(apk).send(line);
    }
    let mut parts = Parts(&parts);
    let broken = || io::Error::from(io::ErrorKind::InvalidData);
    let [width, height, density] = parts.numbers().ok_or_else(broken)?;
    let dark = parts.byte().ok_or_else(broken)? != 0;
    let bold = parts.byte().ok_or_else(broken)? != 0;
    let online = parts.byte().ok_or_else(broken)? != 0;
    let ahead = parts.number().ok_or_else(broken)? as i32;
    // What was saved by another version of PetrelOS may be written differently. Then it begins anew.
    let store = parts
        .bytes()
        .and_then(|bytes| Store::from_bytes(bytes).ok());
    let opens = opened(&mut parts);
    let screen = Screen {
        width,
        height,
        density,
        dark,
    };
    let since = SystemTime::now().duration_since(UNIX_EPOCH);
    let clock = Clock {
        epoch_ms: since.map_or(0, |since| since.as_millis() as i64),
        ahead,
    };
    let mut text = Text::new();
    text.set_bold(bold);
    let letters = Box::new(Letters(RefCell::new(text)));
    let began = Instant::now();
    let bridge = native.map(|native| Box::new(native) as Box<dyn Bridge>);
    let mut app = match App::start_with(
        apk,
        screen,
        store.unwrap_or_default(),
        letters,
        clock,
        online,
        opens,
        bridge,
    ) {
        Ok(app) => app,
        Err(why) => return over(line, Some(&why)),
    };
    app.set_step_budget(STEPS);
    let (vibrate, vibrates) = std::sync::mpsc::channel();
    app.set_vibrator(Box::new(move |time| {
        let _ = vibrate.send(time);
    }));
    let mut running = Running {
        app,
        began,
        seen: true,
        moved: 0,
        waits: false,
        news,
        last: Vec::new(),
        kept: HashSet::new(),
        kept_bytes: 0,
        saved: Vec::new(),
    };
    running.save(line)?;
    loop {
        running.app_moves();
        while let Ok(time) = vibrates.try_recv() {
            let long = u8::from(time >= 40);
            Message::new(from::VIBRATES).byte(long).send(line)?;
        }
        for ask in running.app.net_asks() {
            write_ask(&ask).send(line)?;
        }
        for wish in running.app.wishes() {
            write_wish(&wish).send(line)?;
        }
        if let Some(text) = running.app.toast() {
            let text = plain(&text);
            Message::new(from::SAYS).bytes(text.as_bytes()).send(line)?;
        }
        running.draw(line)?;
        if running.app.finished() {
            running.save(line)?;
            // An app that ends after something went wrong did not mean to.
            let problem = running.app.problems().last().cloned();
            return over(line, problem.as_deref());
        }
        if !running.wait(input)? {
            continue;
        }
        let Some((kind, parts)) = receive(input, MOST_IN)? else {
            return Ok(());
        };
        if !running.answer(line, kind, &mut Parts(&parts))? {
            return Ok(());
        }
    }
}

/// Something to wait for, which the threads of libraries make ready.
fn wake(native: &Native) -> io::Result<Arc<OwnedFd>> {
    let news = Arc::new(eventfd(0, EventfdFlags::NONBLOCK)?);
    let other = news.clone();
    native.wake_with(Box::new(move || {
        let _ = rustix::io::write(&*other, &1_u64.to_ne_bytes());
    }));
    Ok(news)
}

fn icon(apk: Apk) -> Message {
    let simple = apk.info().icon;
    let drawn = petrel_dex::draw_icon(apk);
    let whole = drawn.as_ref().filter(|drawn| drawn.1);
    let edge = whole.map_or(0, |drawn| edge(&drawn.0));
    let picture = drawn.map(|drawn| drawn.0).or(simple);
    let (w, h, pixels) = picture.as_ref().map(fitting).unwrap_or_default();
    let message = Message::new(from::ICON).number(edge);
    message.number(w).number(h).bytes(&pixels)
}

/// What the edge of a picture looks like from far away, as Android writes colours.
fn edge(picture: &Picture) -> u32 {
    let (w, h) = (picture.width as usize, picture.height as usize);
    let (mut sum, mut count) = ([0_u32; 3], 0);
    for (at, pixel) in picture.rgba.chunks_exact(4).enumerate() {
        let (x, y) = (at % w, at / w);
        if (x == 0 || y == 0 || x + 1 == w || y + 1 == h) && pixel[3] == 255 {
            for (sum, value) in sum.iter_mut().zip(pixel) {
                *sum += u32::from(*value);
            }
            count += 1;
        }
    }
    let [r, g, b] = sum.map(|sum| sum / u32::max(count, 1));
    if count == 0 {
        0
    } else {
        255 << 24 | r << 16 | g << 8 | b
    }
}

/// A file that it was started for or is opened with it, if there is one.
fn opened(parts: &mut Parts) -> Option<Opened> {
    let sent = parts.byte()? != 0;
    let (id, name, kind) = (parts.long()?, parts.text()?, parts.text()?);
    let file = Document { id, name };
    Some(Opened { file, kind, sent })
}

/// What a message or a problem of an app says to people.
fn plain(text: &str) -> String {
    let lacks = text.contains("not supported") || text.contains("unsupported");
    let limit = |name: &str| text.contains(name) && text.contains("limit");
    let words = if limit("heap") {
        "It needs more memory than an app may have.".to_owned()
    } else if limit("step") {
        "It did not answer for too long.".to_owned()
    } else if lacks && !text.starts_with("This needs another app") {
        let part = part(text);
        if part.is_empty() {
            "It needs a part of Android that PetrelOS does not have yet.".to_owned()
        } else {
            format!("It needs a part of Android that PetrelOS does not have yet: {part}.")
        }
    } else {
        // The rest says where it was, which is only of use to whoever made the app.
        text.lines().next().unwrap_or_default().to_owned()
    };
    words.chars().take(LONGEST).collect()
}

/// The name of what is missing: `Window.getDecorView` out of
/// `android/view/Window.getDecorView()Landroid/view/View; is not supported`.
fn part(text: &str) -> String {
    let long = text
        .split(' ')
        .find(|word| word.contains('/'))
        .unwrap_or_default();
    let name = long.split(['(', ';']).next().unwrap_or_default();
    let name = name.rsplit('/').next().unwrap_or_default();
    name.replace('$', ".").replace(".<init>", "")
}

/// What it wants from the phone.
fn write_wish(wish: &Wish) -> Message {
    match wish {
        Wish::Notice {
            key,
            title,
            text,
            quiet,
        } => Message::new(from::NOTICE)
            .byte(u8::from(*quiet))
            .bytes(key.as_bytes())
            .bytes(title.as_bytes())
            .bytes(text.as_bytes()),
        Wish::Withdraw { key } => Message::new(from::WITHDRAW).bytes(key.as_bytes()),
        Wish::Copy { text } => Message::new(from::COPY).bytes(text.as_bytes()),
        Wish::Paste => Message::new(from::PASTE),
        Wish::Pick { types, name } => Message::new(from::PICK)
            .byte(u8::from(name.is_some()))
            .bytes(types.as_bytes())
            .bytes(name.as_deref().unwrap_or_default().as_bytes()),
        Wish::Read { ask, id } => Message::new(from::READ).long(*ask).long(*id),
        Wish::Write { ask, id, bytes } => {
            Message::new(from::WRITE).long(*ask).long(*id).bytes(bytes)
        }
        Wish::Browse { url } => Message::new(from::BROWSE).bytes(url.as_bytes()),
    }
}

/// An app that goes on while nobody sees it does so at most every 100 ms.
const HIDDEN_PAUSE: u64 = 100;

struct Running {
    app: App,
    began: Instant,
    seen: bool,
    /// When it did something for the last time, while nobody saw it.
    moved: u64,
    /// A frame is on its way to the screen. Until it is there, no other one is made.
    waits: bool,
    /// Here a library says that something has happened.
    news: Option<Arc<OwnedFd>>,
    /// The last frame, as it was sent.
    last: Vec<u8>,
    /// The pictures that the other side has.
    kept: HashSet<u64>,
    kept_bytes: usize,
    saved: Vec<u8>,
}

impl Running {
    fn now(&self) -> u64 {
        self.began.elapsed().as_millis() as u64
    }

    /// When it is time for the app, if it goes on at all. While nobody sees it, that is not often.
    fn next(&self) -> Option<u64> {
        let next = self.app.next_wake()?;
        match self.seen {
            true => (!self.waits).then_some(next),
            false => self
                .app
                .goes_on()
                .then(|| next.max(self.moved + HIDDEN_PAUSE)),
        }
    }

    /// Lets the app do what it is time for.
    fn app_moves(&mut self) {
        if self.next().is_some_and(|at| at <= self.now()) {
            self.app.tick(self.now());
            self.moved = self.now();
        } else if self.seen && self.waits {
            self.app.work(self.now());
        }
    }

    /// True if there is a message. False if it is time for the app.
    fn wait(&self, input: &Input) -> io::Result<bool> {
        let next = self.next();
        let left = if self.seen && self.waits && self.app.works() {
            Some(0)
        } else {
            next.map(|at| at.saturating_sub(self.now()))
        };
        let left = left.map(|left| Timespec {
            tv_sec: (left / 1000) as i64,
            tv_nsec: (left % 1000 * 1_000_000) as _,
        });
        let mut sources = vec![PollFd::new(&input.0, PollFlags::IN)];
        sources.extend(
            self.news
                .iter()
                .map(|news| PollFd::new(&**news, PollFlags::IN)),
        );
        match poll(&mut sources, left.as_ref()) {
            Ok(_) => {
                if let Some(news) = &self.news
                    && !sources[1].revents().is_empty()
                {
                    rustix::io::read(news, &mut [0; 8])?;
                }
                Ok(!sources[0].revents().is_empty())
            }
            Err(rustix::io::Errno::INTR) => Ok(false),
            Err(error) => Err(error.into()),
        }
    }

    /// False if it shall end.
    fn answer(&mut self, line: &mut Stdout, kind: u8, parts: &mut Parts) -> io::Result<bool> {
        match kind {
            to::TOUCH => {
                if let (Some(phase), Some([x, y])) = (parts.byte(), parts.numbers()) {
                    let phase = match phase {
                        0 => Touch::Down,
                        1 => Touch::Move,
                        2 => Touch::Up,
                        _ => Touch::Cancel,
                    };
                    self.app.touch(phase, x, y);
                }
            }
            to::TYPE => {
                if let Some(text) = parts.text() {
                    self.app.text(&text);
                }
            }
            to::DELETE => self.app.backspace(),
            to::BACK => {
                self.app.back();
            }
            to::SHOW => {
                self.seen = parts.byte() == Some(1);
                self.app.set_has_clip(parts.byte() == Some(1));
                if self.seen {
                    self.app.resume();
                } else {
                    self.app.pause();
                    self.save(line)?;
                }
            }
            to::NET => {
                if let Some(news) = read_news(parts) {
                    self.app.net_news(news);
                }
            }
            to::NOTICE => {
                if let Some(key) = parts.text() {
                    self.app.open_notice(&key);
                }
            }
            to::GIVEN => {
                let id = parts.long();
                let name = parts.text();
                let file = id.zip(name).map(|(id, name)| Document { id, name });
                self.app.give(file);
            }
            to::OPENS => {
                if let Some(opened) = opened(parts) {
                    self.app.open(opened);
                }
            }
            to::DOCUMENT => {
                let (ask, good) = (parts.long(), parts.byte() == Some(1));
                let (words, bytes) = (parts.text(), parts.bytes());
                if let (Some(ask), Some(words), Some(bytes)) = (ask, words, bytes) {
                    let answer = if good {
                        Ok((words, bytes.to_vec()))
                    } else {
                        Err(words)
                    };
                    self.app.answer_document(ask, answer);
                }
            }
            to::CLIP => {
                let text = (parts.byte() == Some(1)).then(|| parts.text()).flatten();
                self.app.set_clip(text);
            }
            to::ONLINE => self.app.set_online(parts.byte() == Some(1)),
            to::NEXT => self.waits = false,
            to::PING => Message::new(from::PONG).send(line)?,
            to::QUIT => {
                self.app.pause();
                self.save(line)?;
                return Ok(false);
            }
            _ => {}
        }
        Ok(true)
    }

    fn save(&mut self, line: &mut Stdout) -> io::Result<()> {
        let store = self.app.store().to_bytes();
        if store != self.saved {
            Message::new(from::SAVED).bytes(&store).send(line)?;
            self.saved = store;
        }
        Ok(())
    }

    /// Sends the picture if it is another one.
    fn draw(&mut self, line: &mut Stdout) -> io::Result<()> {
        if self.waits || !self.seen {
            return Ok(());
        }
        let types = u8::from(self.app.wants_keyboard()) | u8::from(self.app.frame_turned()) << 1;
        let things = &self.app.frame()[..self.app.frame().len().min(MOST_DRAWN)];
        let mut message = Message::new(from::FRAME)
            .byte(types)
            .number(things.len() as u32);
        for thing in things {
            message = encode(message, thing);
        }
        let frame = message.finish();
        if frame == self.last {
            return Ok(());
        }
        let pictures = things.iter().filter_map(|thing| match thing {
            Draw::Picture { picture, .. } => Some(picture),
            _ => None,
        });
        if self.kept_bytes > KEPT {
            Message::new(from::FORGET).send(line)?;
            self.kept.clear();
            self.kept_bytes = 0;
        }
        for picture in pictures {
            if self.kept.insert(picture.identity) {
                let (w, h, pixels) = fitting(picture);
                self.kept_bytes += pixels.len();
                Message::new(from::PICTURE)
                    .long(picture.identity)
                    .number(w)
                    .number(h)
                    .bytes(&pixels)
                    .send(line)?;
            }
        }
        use io::Write;
        line.write_all(&frame)?;
        line.flush()?;
        self.last = frame;
        self.waits = true;
        Ok(())
    }
}

fn encode(message: Message, thing: &Draw) -> Message {
    match thing {
        Draw::Rect {
            x,
            y,
            w,
            h,
            radius,
            color,
        } => message
            .byte(draw::SHAPE)
            .numbers(&[*x, *y, *w, *h, *radius])
            .number(*color),
        Draw::Circle {
            x,
            y,
            radius,
            color,
        } => message
            .byte(draw::SHAPE)
            .numbers(&[x - radius, y - radius, radius * 2.0, radius * 2.0, *radius])
            .number(*color),
        Draw::Outline {
            x,
            y,
            w,
            h,
            radius,
            width,
            color,
        } => message
            .byte(draw::OUTLINE)
            .numbers(&[*x, *y, *w, *h, *radius, *width])
            .number(*color),
        Draw::Shadow {
            x,
            y,
            w,
            h,
            radius,
            soft,
            color,
        } => message
            .byte(draw::SHADOW)
            .numbers(&[*x, *y, *w, *h, *radius, *soft])
            .number(*color),
        Draw::Text {
            x,
            baseline,
            size,
            bold,
            spacing,
            color,
            text,
        } => {
            let end = text.char_indices().nth(LONGEST).map(|(at, _)| at);
            message
                .byte(draw::TEXT)
                .numbers(&[*x, *baseline, *size, *spacing])
                .byte(u8::from(*bold))
                .number(*color)
                .bytes(&text.as_bytes()[..end.unwrap_or(text.len())])
        }
        Draw::Picture {
            x,
            y,
            w,
            h,
            alpha,
            picture,
        } => message
            .byte(draw::PICTURE)
            .numbers(&[*x, *y, *w, *h, *alpha])
            .long(picture.identity),
        Draw::Clip { x, y, w, h } => message.byte(draw::CLIP).numbers(&[*x, *y, *w, *h]),
        Draw::Pop => message.byte(draw::POP),
        Draw::Line {
            x,
            y,
            x2,
            y2,
            width,
            color,
        } => message
            .byte(draw::LINE)
            .numbers(&[*x, *y, *x2, *y2, *width])
            .number(*color),
    }
}

/// A picture with at most as many pixels as the shell's renderer takes. Larger ones are made smaller,
/// and each pixel is then the middle of those that it stands for.
fn fitting(picture: &Picture) -> (u32, u32, Vec<u8>) {
    let (w, h) = (picture.width, picture.height);
    let most = Stamp::MOST;
    if w <= most && h <= most {
        return (w, h, picture.rgba.to_vec());
    }
    let large = f64::from(w.max(h)) / f64::from(most);
    let small = |side: u32| ((f64::from(side) / large).round() as u32).clamp(1, most);
    let (to_w, to_h) = (small(w), small(h));
    let range = |at: u32, of: u32, from: u32| {
        let first = u64::from(at) * u64::from(from) / u64::from(of);
        let end = (u64::from(at) + 1) * u64::from(from) / u64::from(of);
        first as usize..(end as usize).max(first as usize + 1)
    };
    let mut pixels = Vec::with_capacity(to_w as usize * to_h as usize * 4);
    for y in 0..to_h {
        for x in 0..to_w {
            let (mut sum, mut count) = ([0_u32; 4], 0);
            for row in range(y, to_h, h) {
                for column in range(x, to_w, w) {
                    let at = (row * w as usize + column) * 4;
                    let opacity = u32::from(picture.rgba[at + 3]);
                    for (sum, value) in sum.iter_mut().zip(&picture.rgba[at..at + 3]) {
                        *sum += u32::from(*value) * opacity;
                    }
                    sum[3] += opacity;
                    count += 1;
                }
            }
            let whole = sum[3].max(1);
            pixels.extend(sum[..3].iter().map(|sum| (sum / whole) as u8));
            pixels.push((sum[3] / count) as u8);
        }
    }
    (to_w, to_h, pixels)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn a_large_picture_gets_smaller_and_keeps_its_colours() {
        let (w, h) = (2500, 1100);
        let row = (0..w).flat_map(|x| {
            if x < w / 2 {
                [200, 0, 0, 255]
            } else {
                [9, 9, 9, 0]
            }
        });
        let row: Vec<u8> = row.collect();
        let picture = Picture {
            identity: 1,
            width: w,
            height: h,
            rgba: row.repeat(h as usize).into(),
        };
        let (to_w, to_h, pixels) = fitting(&picture);
        assert_eq!((to_w, to_h), (Stamp::MOST, 450));
        assert_eq!(pixels.len(), (to_w * to_h * 4) as usize);
        assert_eq!(pixels[..4], [200, 0, 0, 255]);
        assert_eq!(pixels[pixels.len() - 1], 0);
    }
}
