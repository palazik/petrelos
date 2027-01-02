// SPDX-License-Identifier: GPL-3.0-or-later
#![forbid(unsafe_code)]
use petrel_dex::*;
use std::fs::File;
type Result<T> = std::result::Result<T, Box<dyn std::error::Error>>;
const W: usize = 412;
const H: usize = 892;
struct Font;
impl Measure for Font {
    fn width(&self, t: &str, size: f32, _: bool) -> f32 {
        t.chars().count() as f32 * size * 0.75
    }
}
// Rows run from the high bit on the left to the low bit on the right.
fn glyph(c: char) -> [u8; 7] {
    match c.to_ascii_uppercase() {
        'A' => [14, 17, 17, 31, 17, 17, 17],
        'B' => [30, 17, 17, 30, 17, 17, 30],
        'C' => [15, 16, 16, 16, 16, 16, 15],
        'D' => [30, 17, 17, 17, 17, 17, 30],
        'E' => [31, 16, 16, 30, 16, 16, 31],
        'F' => [31, 16, 16, 30, 16, 16, 16],
        'G' => [14, 17, 16, 23, 17, 17, 14],
        'H' => [17, 17, 17, 31, 17, 17, 17],
        'I' => [14, 4, 4, 4, 4, 4, 14],
        'J' => [7, 2, 2, 2, 2, 18, 12],
        'K' => [17, 18, 20, 24, 20, 18, 17],
        'L' => [16, 16, 16, 16, 16, 16, 31],
        'M' => [17, 27, 21, 21, 17, 17, 17],
        'N' => [17, 25, 25, 21, 19, 19, 17],
        'O' => [14, 17, 17, 17, 17, 17, 14],
        'P' => [30, 17, 17, 30, 16, 16, 16],
        'Q' => [14, 17, 17, 17, 21, 18, 13],
        'R' => [30, 17, 17, 30, 20, 18, 17],
        'S' => [15, 16, 16, 14, 1, 1, 30],
        'T' => [31, 4, 4, 4, 4, 4, 4],
        'U' => [17, 17, 17, 17, 17, 17, 14],
        'V' => [17, 17, 17, 17, 10, 10, 4],
        'W' => [17, 17, 17, 21, 21, 21, 10],
        'X' => [17, 17, 10, 4, 10, 17, 17],
        'Y' => [17, 17, 10, 4, 4, 4, 4],
        'Z' => [31, 1, 2, 4, 8, 16, 31],
        '0' => [14, 17, 19, 21, 25, 17, 14],
        '1' => [4, 12, 4, 4, 4, 4, 14],
        '2' => [14, 17, 1, 2, 4, 8, 31],
        '3' => [30, 1, 1, 14, 1, 1, 30],
        '4' => [2, 6, 10, 18, 31, 2, 2],
        '5' => [31, 16, 16, 30, 1, 1, 30],
        '6' => [14, 16, 16, 30, 17, 17, 14],
        '7' => [31, 1, 2, 4, 8, 8, 8],
        '8' => [14, 17, 17, 14, 17, 17, 14],
        '9' => [14, 17, 17, 15, 1, 1, 14],
        ' ' => [0; 7],
        '.' => [0, 0, 0, 0, 0, 6, 6],
        ':' => [0, 6, 6, 0, 6, 6, 0],
        '+' => [0, 4, 4, 31, 4, 4, 0],
        '-' => [0, 0, 0, 31, 0, 0, 0],
        '*' => [0, 17, 10, 31, 10, 17, 0],
        '/' => [1, 2, 2, 4, 8, 8, 16],
        '=' => [0, 0, 31, 0, 31, 0, 0],
        '[' => [14, 8, 8, 8, 8, 8, 14],
        ']' => [14, 2, 2, 2, 2, 2, 14],
        _ => [14, 17, 1, 2, 4, 0, 4],
    }
}
#[derive(Clone, Copy)]
struct Bounds(f32, f32, f32, f32);
impl Bounds {
    fn intersect(self, b: Self) -> Self {
        Self(
            self.0.max(b.0),
            self.1.max(b.1),
            self.2.min(b.2),
            self.3.min(b.3),
        )
    }
}
struct Painter {
    rgb: Vec<u8>,
    size: (usize, usize),
    clip: Bounds,
    left: usize,
}
impl Painter {
    fn fill(&mut self, area: Bounds, paint: impl Fn(f32, f32) -> u32) -> Result<()> {
        let Bounds(l, t, r, b) = self.clip.intersect(area);
        let (l, t, r, b) = (
            l as usize,
            t as usize,
            (r.ceil() as usize).min(self.size.0),
            (b.ceil() as usize).min(self.size.1),
        );
        self.left = self
            .left
            .checked_sub(1 + r.saturating_sub(l) * b.saturating_sub(t))
            .ok_or("paint budget exceeded")?;
        for y in t..b {
            for x in l..r {
                let color = paint(x as f32 + 0.5, y as f32 + 0.5);
                let a = color >> 24;
                for (k, shift) in [16, 8, 0].into_iter().enumerate() {
                    let dst = &mut self.rgb[(y * self.size.0 + x) * 3 + k];
                    *dst = (((*dst as u32) * (255 - a) + ((color >> shift) & 255) * a) / 255) as u8;
                }
            }
        }
        Ok(())
    }
    fn frame(&mut self, list: &[Draw]) -> Result<()> {
        let mut stack = vec![];
        for d in list {
            match *d {
                Draw::Clip { x, y, w, h } => {
                    stack.push(self.clip);
                    self.clip = self.clip.intersect(Bounds(x, y, x + w, y + h))
                }
                Draw::Pop => self.clip = stack.pop().ok_or("unbalanced clip")?,
                Draw::Rect {
                    x,
                    y,
                    w,
                    h,
                    radius,
                    color,
                }
                | Draw::Outline {
                    x,
                    y,
                    w,
                    h,
                    radius,
                    color,
                    ..
                } => {
                    let stroke = if let Draw::Outline { width, .. } = d {
                        *width
                    } else {
                        f32::INFINITY
                    };
                    self.fill(Bounds(x, y, x + w, y + h), |u, v| {
                        let dx = (u - x - w / 2.).abs() - w / 2. + radius;
                        let dy = (v - y - h / 2.).abs() - h / 2. + radius;
                        let dist = dx.max(0.).hypot(dy.max(0.)) + dx.max(dy).min(0.) - radius;
                        if dist <= 0. && dist >= -stroke {
                            color
                        } else {
                            0
                        }
                    })?
                }
                Draw::Shadow {
                    x,
                    y,
                    w,
                    h,
                    radius,
                    soft,
                    color,
                } => self.fill(
                    Bounds(x - soft, y - soft, x + w + soft, y + h + soft),
                    |u, v| {
                        let radius = radius.min(w / 2.).min(h / 2.);
                        let dx = (u - x - w / 2.).abs() - w / 2. + radius;
                        let dy = (v - y - h / 2.).abs() - h / 2. + radius;
                        let d = dx.max(0.).hypot(dy.max(0.)) + dx.max(dy).min(0.) - radius;
                        let k = ((d + soft) / (2. * soft)).clamp(0., 1.);
                        let seen = 1. - k * k * (3. - 2. * k);
                        (((color >> 24) as f32 * seen + 0.5) as u32) << 24 | color & 0xff_ffff
                    },
                )?,
                Draw::Circle {
                    x,
                    y,
                    radius: r,
                    color,
                } => self.fill(Bounds(x - r, y - r, x + r, y + r), |u, v| {
                    if (u - x).hypot(v - y) <= r { color } else { 0 }
                })?,
                Draw::Line {
                    x,
                    y,
                    x2,
                    y2,
                    width,
                    color,
                } => {
                    let (dx, dy) = (x2 - x, y2 - y);
                    let r = width.max(1.) / 2.;
                    self.fill(
                        Bounds(x.min(x2) - r, y.min(y2) - r, x.max(x2) + r, y.max(y2) + r),
                        |u, v| {
                            let t = (((u - x) * dx + (v - y) * dy)
                                / (dx * dx + dy * dy).max(0.001))
                            .clamp(0., 1.);
                            if (u - x - t * dx).hypot(v - y - t * dy) <= r {
                                color
                            } else {
                                0
                            }
                        },
                    )?
                }
                Draw::Text {
                    x,
                    baseline,
                    size,
                    bold,
                    spacing,
                    color,
                    ref text,
                } => {
                    let scale = size.clamp(8., 512.) / 8.;
                    let mut left = x;
                    for c in text.chars().take(4096) {
                        if left > self.size.0 as f32 {
                            break;
                        }
                        for (row, mask) in glyph(c).into_iter().enumerate() {
                            for col in 0..5 {
                                if mask & (16 >> col) == 0 {
                                    continue;
                                }
                                let u = left + col as f32 * scale;
                                let v = baseline + (row as f32 - 7.) * scale;
                                self.fill(
                                    Bounds(
                                        u,
                                        v,
                                        u + scale + if bold { 0.5 } else { 0. },
                                        v + scale,
                                    ),
                                    |_, _| color,
                                )?;
                            }
                        }
                        left += 6. * scale + spacing
                    }
                }
                Draw::Picture {
                    x,
                    y,
                    w,
                    h,
                    alpha,
                    ref picture,
                } => self.fill(Bounds(x, y, x + w, y + h), |u, v| {
                    let px = ((u - x) / w * picture.width as f32) as u32;
                    let py = ((v - y) / h * picture.height as f32) as u32;
                    if px >= picture.width || py >= picture.height {
                        return 0;
                    }
                    let i = (py as usize * picture.width as usize + px as usize) * 4;
                    let Some(p) = picture.rgba.get(i..i + 4) else {
                        return 0;
                    };
                    let a = (f32::from(p[3]) * alpha + 0.5) as u8;
                    u32::from_be_bytes([a, p[0], p[1], p[2]])
                })?,
            }
        }
        Ok(())
    }
}
fn save(picture: &petrel_dex::Picture, output: &str) -> Result<()> {
    let file = File::create(output)?;
    let mut encoder = png::Encoder::new(file, picture.width, picture.height);
    encoder.set_color(png::ColorType::Rgba);
    encoder.write_header()?.write_image_data(&picture.rgba)?;
    Ok(())
}

fn main() -> Result<()> {
    let mut args = std::env::args().skip(1);
    let usage = "apk info FILE [ICON.png] | apk run FILE [X Y | text=WORDS | give=FILE | opens=TYPE:FILE | sends=TYPE:FILE | wait=MS | back | swipe X Y X Y ...] [--out FILE.png]";
    let command = args.next().ok_or(usage)?;
    let path = args.next().ok_or(usage)?;
    let apk = Apk::read(std::fs::read(path)?)?;
    if command == "info" {
        let i = apk.info();
        println!(
            "{} ({})\nVersion {}\nMinimum SDK {}\nActivity {}\nPermissions {}\nOpens {}\nTakes {}",
            i.label,
            i.package,
            i.version_name,
            i.min_sdk,
            i.main_activity,
            i.permissions.join(", "),
            i.opens.join(", "),
            i.takes.join(", "),
        );
        if let Some(icon) = i.icon {
            println!("Icon {}x{}", icon.width, icon.height)
        }
        for p in apk.problems() {
            eprintln!("{p}")
        }
        // With a third word, a picture of the icon goes into that file.
        if let Some(file) = args.next() {
            match petrel_dex::draw_icon(apk) {
                Some((icon, whole)) => {
                    println!("Drawn {}x{} {whole}", icon.width, icon.height);
                    save(&icon, &file)?;
                }
                None => println!("Nothing to draw"),
            }
        }
        return Ok(());
    }
    if command != "run" {
        return Err(usage.into());
    }
    let mut app = App::start(
        apk,
        Screen {
            width: W as f32,
            height: H as f32,
            density: 2.,
            dark: false,
        },
        Store::default(),
        Box::new(Font),
    )?;
    for line in app.log() {
        eprintln!("log {line}");
    }
    let mut output = "frame.png".to_string();
    let mut now = 0;
    // How long the frames took that changed something, in milliseconds.
    let times = std::cell::RefCell::new(Vec::new());
    let mut go = |app: &mut App, until: u64| {
        // As a phone does it: a frame every 8 ms while something moves.
        while now < until {
            now += 8;
            let begun = std::time::Instant::now();
            if app.tick(now) {
                times
                    .borrow_mut()
                    .push(begun.elapsed().as_secs_f32() * 1000.);
            }
            // The rest of the time is for what the app does in the background.
            for _ in 0..3 {
                app.work(now);
            }
        }
        now
    };
    let places = std::env::var_os("PLACES").is_some();
    if places {
        app.count_places();
    }
    let begun = std::time::Instant::now();
    app.tick(0);
    eprintln!(
        "first frame after {} ms, {} M steps",
        begun.elapsed().as_millis(),
        app.instructions() / 1_000_000
    );
    let mut until = go(&mut app, 600);
    while let Some(arg) = args.next() {
        if arg == "--out" {
            output = args.next().ok_or(usage)?;
            continue;
        }
        if let Some(text) = arg.strip_prefix("text=") {
            app.text(text);
            until = go(&mut app, until + 400);
            continue;
        }
        // Chooses a file for an app that wants one, and answers it from then on.
        // `opens=` and `sends=` do so with a type and a file, as in opens=text/plain:a.txt
        let gives = arg.strip_prefix("give=").map(|file| (file, None));
        let typed = |start: &str| arg.strip_prefix(start)?.split_once(':');
        let opens = typed("opens=").map(|(kind, file)| (file, Some((kind, false))));
        let sends = typed("sends=").map(|(kind, file)| (file, Some((kind, true))));
        if let Some((file, way)) = gives.or(opens).or(sends) {
            eprintln!("it wants {:?}", app.wishes());
            let name = file.rsplit('/').next().unwrap_or(file).to_owned();
            let document = Document {
                id: 1,
                name: name.clone(),
            };
            match way {
                None => app.give(Some(document)),
                Some((kind, sent)) => app.open(Opened {
                    file: document,
                    kind: kind.to_owned(),
                    sent,
                }),
            }
            for _ in 0..20 {
                until = go(&mut app, until + 50);
                for wish in app.wishes() {
                    match wish {
                        Wish::Read { ask, .. } => {
                            eprintln!("it reads");
                            app.answer_document(ask, Ok((name.clone(), std::fs::read(file)?)));
                        }
                        Wish::Write { ask, bytes, .. } => {
                            eprintln!("it writes {} bytes", bytes.len());
                            app.answer_document(ask, Ok((name.clone(), Vec::new())));
                        }
                        other => eprintln!("it wants {other:?}"),
                    }
                }
            }
            continue;
        }
        if let Some(time) = arg.strip_prefix("wait=") {
            until = go(&mut app, until + time.parse::<u64>()?);
            continue;
        }
        if arg == "back" {
            app.back();
            until = go(&mut app, until + 600);
            continue;
        }
        if arg == "swipe" {
            let mut p = [0.0f32; 4];
            for p in &mut p {
                *p = args.next().ok_or(usage)?.parse()?;
            }
            app.touch(Touch::Down, p[0], p[1]);
            for i in 1..=10 {
                let t = i as f32 / 10.0;
                app.touch(
                    Touch::Move,
                    p[0] + (p[2] - p[0]) * t,
                    p[1] + (p[3] - p[1]) * t,
                );
                until = go(&mut app, until + 8);
            }
            app.touch(Touch::Up, p[2], p[3]);
            until = go(&mut app, until + 800);
            continue;
        }
        let x = arg.parse()?;
        let y = args.next().ok_or(usage)?.parse()?;
        app.touch(Touch::Down, x, y);
        until = go(&mut app, until + 40);
        app.touch(Touch::Up, x, y);
        until = go(&mut app, until + 600);
    }
    let mut times = times.into_inner();
    times.sort_by(f32::total_cmp);
    if let Some(longest) = times.last() {
        let at = |part: f32| times[(times.len() as f32 * part) as usize];
        eprintln!(
            "{} frames: half took {:.1} ms, 95 of 100 {:.1} ms, the longest {longest:.1} ms",
            times.len(),
            at(0.5),
            at(0.95),
        );
    }
    if std::env::var_os("LOG").is_some() {
        for line in app.log() {
            eprintln!("log {line}");
        }
    }
    for problem in app.problems() {
        eprintln!("{problem}")
    }
    if places {
        // How often each method was running, itself or through others.
        let all = app.places();
        let mut own = std::collections::HashMap::new();
        for (n, path) in &all {
            let mut seen = std::collections::HashSet::new();
            for (i, name) in path.iter().enumerate() {
                let count: &mut (u64, u64) = own.entry(name.clone()).or_default();
                count.0 += if i == 0 { *n } else { 0 };
                count.1 += if seen.insert(name) { *n } else { 0 };
            }
        }
        let mut own: Vec<_> = own.into_iter().collect();
        own.sort_by_key(|(_, n)| std::cmp::Reverse(*n));
        for (name, (n, with)) in own.iter().take(25) {
            eprintln!("{n:6} {with:6}  {name}");
        }
        own.sort_by_key(|(_, n)| std::cmp::Reverse(n.1));
        eprintln!("--- with what they call");
        for (name, (n, with)) in own.iter().take(40) {
            eprintln!("{n:6} {with:6}  {name}");
        }
    }
    println!("{}", app.title());
    for d in app.frame() {
        if let Draw::Text { text, .. } = d {
            println!("{text}")
        }
    }
    if std::env::var_os("DRAWS").is_some() {
        for d in app.frame() {
            eprintln!("{:.160}", format!("{d:?}"));
        }
    }
    let (w, h) = if app.frame_turned() { (H, W) } else { (W, H) };
    let mut painter = Painter {
        rgb: vec![0; w * h * 3],
        size: (w, h),
        clip: Bounds(0., 0., w as f32, h as f32),
        left: 64 << 20,
    };
    painter.frame(app.frame())?;
    let mut enc = png::Encoder::new(File::create(output)?, w as u32, h as u32);
    enc.set_color(png::ColorType::Rgb);
    enc.write_header()?.write_image_data(&painter.rgb)?;
    Ok(())
}
