// SPDX-License-Identifier: GPL-3.0-or-later
//! Uses small apps as a finger would.
use petrel_dex::*;

struct Font;

impl Measure for Font {
    fn width(&self, text: &str, size: f32, _: bool) -> f32 {
        text.len() as f32 * size * 0.5
    }
}

/// An app, and what time it is for it.
struct Phone {
    app: App,
    now: u64,
}

impl Phone {
    fn new(apk: &[u8], store: Store) -> Self {
        fn send<T: Send>() {}
        send::<App>();
        let screen = Screen {
            width: 360.,
            height: 640.,
            density: 2.,
            dark: false,
        };
        let apk = Apk::read(apk.to_vec()).unwrap();
        let app = App::start(apk, screen, store, Box::new(Font)).unwrap();
        let mut phone = Self { app, now: 0 };
        phone.rest(0);
        phone
    }

    /// Lets time pass, with a frame every 8 ms.
    fn rest(&mut self, time: u64) {
        let end = self.now + time;
        loop {
            self.app.tick(self.now);
            if self.now >= end {
                break;
            }
            self.now = (self.now + 8).min(end);
        }
        assert_eq!(self.app.problems(), [""; 0]);
    }

    fn texts(&self) -> Vec<(f32, f32, &str)> {
        let texts = self.app.frame().iter().filter_map(|draw| match draw {
            Draw::Text {
                x, baseline, text, ..
            } => Some((x + 2., baseline - 4., text.as_str())),
            _ => None,
        });
        texts.collect()
    }

    fn has(&self, label: &str) {
        let texts = self.texts();
        assert!(
            texts.iter().any(|t| t.2 == label),
            "no {label} in {texts:?}"
        );
    }

    /// The finger stays as long as a real one does.
    fn tap(&mut self, x: f32, y: f32) {
        self.app.touch(Touch::Down, x, y);
        self.rest(32);
        self.app.touch(Touch::Up, x, y);
        // A list shows for 64 ms what was touched before it does anything.
        self.rest(80);
    }

    /// Taps what has this label. If there are several, the lowest one.
    fn press(&mut self, label: &str) {
        let texts = self.texts();
        let found = texts.iter().filter(|t| t.2 == label);
        let found = found.max_by(|a, b| a.1.total_cmp(&b.1));
        let &(x, y, _) = found.unwrap_or_else(|| panic!("no {label} in {texts:?}"));
        self.tap(x, y);
    }

    fn picture(&self) -> Picture {
        let mut all = self.app.frame().iter().filter_map(|draw| match draw {
            Draw::Picture { picture, .. } => Some(picture.clone()),
            _ => None,
        });
        all.next().unwrap()
    }
}

macro_rules! open {
    ($name:literal) => {
        Phone::new(
            include_bytes!(concat!("apps/", $name, ".apk")),
            Store::default(),
        )
    };
}

#[test]
fn counter() {
    let data = include_bytes!("apps/Counter.apk");
    let mut phone = Phone::new(data, Store::default());
    phone.has("Count 0");
    phone.press("Increment");
    phone.press("Increment");
    phone.has("Count 2");
    phone.app.pause();
    phone.app.resume();
    let mut next = Phone::new(data, phone.app.store());
    next.has("Count 2");
    assert!(!next.app.back());
    assert!(next.app.finished());
}

#[test]
fn calculator() {
    let mut phone = open!("Calculator");
    for key in ["7", "8", "C", "7", "+", "8", "="] {
        phone.press(key);
    }
    phone.has("15");
}

#[test]
fn todo() {
    let mut phone = open!("Todo");
    // The field is right below the bar.
    phone.tap(40., 100.);
    assert!(phone.app.wants_keyboard());
    phone.app.text("Buy teax");
    phone.app.backspace();
    phone.rest(16);
    phone.press("Add");
    phone.has("Buy tea");
    phone.has("Tasks 1");
    phone.press("Buy tea");
    phone.has("Done Buy tea");
    phone.has("Tasks 0");
    // The first way back puts the keyboard away.
    assert!(phone.app.back());
    assert!(!phone.app.wants_keyboard());
}

#[test]
fn stopwatch() {
    let mut phone = open!("Stopwatch");
    phone.rest(500);
    phone.press("Start");
    phone.rest(900);
    phone.has("Seconds 0");
    phone.rest(100);
    phone.has("Seconds 1");
    phone.press("Stop");
    phone.rest(3000);
    phone.has("Seconds 1");
    // Nothing moves any more, so there is nothing to wake up for.
    assert_eq!(phone.app.next_wake(), None);
}

/// A film goes on by itself, as often as the app wants, and then nothing moves any more.
#[test]
fn films() {
    let mut phone = open!("Films");
    phone.rest(1000);
    for line in [
        "24 16 image/gif",
        "6 4",
        "240 true true true true",
        "24x16 true",
        "size true",
        "next after 40",
        "next after 160",
        "next after 240",
        "next after 280",
        "next after 400",
        "over false false",
    ] {
        phone.has(line);
    }
    assert_eq!(phone.app.next_wake(), None);
}

#[test]
fn target() {
    let mut phone = open!("Target");
    phone.has("Score 0");
    phone.tap(60., 176.);
    phone.has("Score 1");
    phone.tap(60., 176.);
    phone.has("Score 1");
    phone.tap(240., 336.);
    phone.has("Score 2");
}

#[test]
fn files() {
    let data = include_bytes!("apps/Files.apk");
    let mut phone = Phone::new(data, Store::default());
    phone.has("Empty");
    phone.press("Write");
    Phone::new(data, phone.app.store()).has("Read 42");
    Phone::new(data, Store::default()).has("Empty");
}

#[test]
fn countdown() {
    let mut phone = open!("Countdown");
    phone.rest(504);
    phone.has("Left 2000");
    phone.rest(496);
    phone.has("Left 1000");
    phone.rest(1000);
    phone.has("Finished");
    assert_eq!(phone.app.next_wake(), None)
}

#[test]
fn rows_scroll() {
    let mut phone = open!("Rows");
    phone.press("1");
    assert_eq!(phone.app.title(), "Row 1");
    phone.app.touch(Touch::Down, 50., 500.);
    for i in 1..=10 {
        phone.rest(8);
        phone.app.touch(Touch::Move, 50., 500. - 30. * i as f32);
    }
    phone.rest(8);
    phone.app.touch(Touch::Up, 50., 200.);
    phone.rest(3000);
    // The bar has the title, and the first row may be half below it.
    let (x, y, label) = phone.texts()[2];
    let row = format!("Row {label}");
    assert_ne!(row, "Row 1");
    phone.tap(x, y);
    assert_eq!(phone.app.title(), row);
}

#[test]
fn memory_is_used_again() {
    let mut phone = open!("Pressure");
    for _ in 0..100 {
        phone.press("Allocate");
    }
    phone.has("Round 100 null null own true");
}

#[test]
fn threads_wait_for_each_other() {
    let mut phone = open!("Workers");
    // One of them sleeps for 100 ms and keeps the others out.
    phone.rest(88);
    assert_eq!(phone.app.title(), "Workers");
    phone.rest(400);
    phone.has("Received 42");
    assert_eq!(phone.app.title(), "Done 25042");
    assert_eq!(phone.app.next_wake(), None);
}

#[test]
fn a_picture_that_changes_is_a_new_one() {
    let mut phone = open!("Surface");
    phone.rest(8);
    let red = phone.picture();
    phone.rest(100);
    let blue = phone.picture();
    assert_ne!(red.identity, blue.identity);
    assert_eq!(&red.rgba[..4], &[255, 0, 0, 255]);
    assert_eq!(&blue.rgba[..4], &[0, 0, 255, 255]);
}

/// A server that is not there: what an app asks for is answered in between its steps.
#[derive(Default)]
struct Server {
    /// What came on each line, and whether it was answered.
    heard: std::collections::HashMap<u32, (Vec<u8>, bool)>,
}

impl Server {
    /// Whether all of a question is there.
    fn is_whole(text: &str) -> bool {
        let Some((head, body)) = text.split_once("\r\n\r\n") else {
            return false;
        };
        let length = head
            .lines()
            .find_map(|line| line.strip_prefix("Content-Length: "));
        match length {
            Some(length) => body.len() >= length.parse().unwrap(),
            None => !head.contains("chunked") || body.ends_with("0\r\n\r\n"),
        }
    }

    fn answer(text: &str) -> Vec<u8> {
        let (head, body) = text.split_once("\r\n\r\n").unwrap();
        let path = head.split(' ').nth(1).unwrap();
        let turn = |to: &str| format!("HTTP/1.1 302 Found\r\nLocation: {to}\r\n\r\n").into_bytes();
        let plain = |status: &str, text: &str| {
            let length = text.len();
            format!("HTTP/1.1 {status}\r\nContent-Type: text/plain\r\nContent-Length: {length}\r\n\r\n{text}")
                .into_bytes()
        };
        match path {
            "/plain?a=b" => {
                for line in ["Host: petrel.test", "X-Own: yes", "Accept-Encoding: gzip"] {
                    assert!(head.lines().any(|l| l == line), "{line} is not in {head}");
                }
                plain("200 OK", "It works.")
            }
            "/plain" => plain("200 OK", "It works."),
            "/pieces" => b"HTTP/1.1 200 OK\r\nTransfer-Encoding: chunked\r\n\r\n4\r\nIt c\r\nB;x=y\r\nomes slowly\r\n0\r\n\r\n".to_vec(),
            "/packed" => {
                // "It was packed." as gzip without compression.
                let text = b"It was packed.";
                let mut all = vec![0x1f, 0x8b, 8, 0, 0, 0, 0, 0, 0, 3, 1, 14, 0, 0xf1, 0xff];
                all.extend_from_slice(text);
                let mut sum = !0_u32;
                for &byte in text {
                    sum ^= u32::from(byte);
                    for _ in 0..8 {
                        sum = sum >> 1 ^ (0xedb8_8320 & (sum & 1).wrapping_neg());
                    }
                }
                all.extend_from_slice(&(!sum).to_le_bytes());
                all.extend_from_slice(&14_u32.to_le_bytes());
                let head = format!("HTTP/1.1 200 OK\r\nContent-Encoding: gzip\r\nContent-Length: {}\r\n\r\n", all.len());
                [head.into_bytes(), all].concat()
            }
            "/turn" => turn("plain"),
            _ if path.starts_with("/turn?") => plain("200 OK", "Nobody reads this."),
            "/circle" => turn("http://petrel.test/circle"),
            "/locked" if head.contains("\r\nAuthorization: Basic bWU6aG9tZXBldHJlbC50ZXN0") => {
                plain("200 OK", "It is open.")
            }
            "/locked" => {
                b"HTTP/1.1 401 Unauthorized\r\nWWW-Authenticate: Basic realm=\"home\"\r\nContent-Length: 0\r\n\r\n".to_vec()
            }
            "/echo" => plain("200 OK", &body.replace("\r\n", "|")),
            "/missing" => plain("404 Not Found", "Nothing here."),
            "/cut" => b"HTTP/1.1 200 OK\r\nContent-Length: 50\r\n\r\nhalf".to_vec(),
            "/slow" => Vec::new(),
            _ => panic!("{path}"),
        }
    }

    fn hear(&mut self, ask: NetAsk) -> Vec<NetNews> {
        let failed = |line, why, text: &str| {
            let text = text.to_owned();
            vec![NetNews::Failed { line, why, text }]
        };
        match ask {
            NetAsk::Find { line, name } => match name.as_str() {
                "nobody.test" => failed(line, NetFailure::NoName, "nobody.test was not found"),
                "refused.test" => {
                    let addresses = vec!["192.0.2.9".to_owned()];
                    vec![NetNews::Found { line, addresses }]
                }
                _ => {
                    let addresses = vec!["192.0.2.1".to_owned(), "2001:db8::1".to_owned()];
                    vec![NetNews::Found { line, addresses }]
                }
            },
            NetAsk::Open { line, address, .. } if address == "192.0.2.9" => {
                failed(line, NetFailure::Refused, "Connection refused")
            }
            NetAsk::Open { line, .. } => vec![NetNews::Opened { line, port: 40_000 }],
            NetAsk::Secure { line, name } if name == "petrel.test" => {
                let text = include_str!("apps/test/Web.java");
                let lines = text
                    .lines()
                    .skip_while(|l| !l.contains("-----BEGIN"))
                    .skip(1);
                let lines = lines.map_while(|l| l.split('"').nth(1)?.strip_suffix("\\n"));
                let coded: String = lines.collect::<String>();
                let coded = coded.split("\\n").next().unwrap();
                vec![NetNews::Secured {
                    line,
                    protocol: "TLSv1.3".to_owned(),
                    cipher: "TLS_AES_128_GCM_SHA256".to_owned(),
                    certificates: vec![decode(coded)],
                }]
            }
            NetAsk::Secure { line, .. } => failed(line, NetFailure::Insecure, "not safe"),
            NetAsk::Send { line, bytes } => {
                let count = bytes.len() as u32;
                let (heard, answered) = self.heard.entry(line).or_default();
                heard.extend_from_slice(&bytes);
                let mut news = vec![NetNews::Sent { line, count }];
                let text = String::from_utf8(heard.clone()).unwrap();
                if !*answered && Self::is_whole(&text) {
                    *answered = true;
                    let answer = Self::answer(&text);
                    // It comes in small parts.
                    let parts = answer.chunks(7).map(<[u8]>::to_vec);
                    news.extend(parts.map(|bytes| NetNews::Data { line, bytes }));
                    if !answer.is_empty() {
                        news.push(NetNews::End { line });
                    }
                }
                news
            }
            NetAsk::Close { line } => {
                self.heard.remove(&line);
                Vec::new()
            }
            NetAsk::Took { .. } | NetAsk::Done { .. } => Vec::new(),
        }
    }
}

fn decode(text: &str) -> Vec<u8> {
    let (mut out, mut sum, mut bits) = (Vec::new(), 0_u32, 0);
    for c in text.bytes().filter(|&c| c != b'=') {
        let digit = match c {
            b'A'..=b'Z' => c - b'A',
            b'a'..=b'z' => c - b'a' + 26,
            b'0'..=b'9' => c - b'0' + 52,
            b'+' => 62,
            _ => 63,
        };
        sum = sum << 6 | u32::from(digit);
        bits += 6;
        if bits >= 8 {
            bits -= 8;
            out.push((sum >> bits) as u8);
        }
    }
    out
}

impl Phone {
    /// Presses a button of `Fetch` and gives what is there in the end.
    fn fetch(&mut self, server: &mut Server, label: &str) -> String {
        self.press(label);
        for round in 0..2000 {
            if round > 4 && self.texts()[1].2 != "…" {
                break;
            }
            for ask in self.app.net_asks() {
                for news in server.hear(ask) {
                    self.app.net_news(news);
                }
            }
            self.rest(8);
        }
        self.texts()[1].2.to_owned()
    }
}

#[test]
fn a_server_is_asked() {
    let mut phone = open!("Fetch");
    let mut server = Server::default();
    assert_eq!(phone.fetch(&mut server, "Get"), "UnknownHostException");
    assert_eq!(phone.app.title(), "Offline");
    phone.app.set_online(true);
    phone.rest(8);
    assert_eq!(phone.app.title(), "Online");
    for (label, said) in [
        ("Get", "200 OK text/plain 9 It works."),
        ("Pieces", "It comes slowly"),
        ("Packed", "It was packed."),
        ("Turn", "It works. http://petrel.test/plain"),
        ("Stay", "302 plain"),
        ("Forget", "All 20000"),
        ("Circle", "ProtocolException"),
        ("Post", "POST näme=Petrel"),
        ("Stream", "3|one|3|two|0||"),
        ("Missing", "404 Nothing here."),
        ("Cut", "ProtocolException"),
        ("Slow", "SocketTimeoutException"),
        ("Nobody", "UnknownHostException"),
        ("Refused", "ConnectException"),
        ("Safe", "It works. 22 CN=petrel.test"),
        ("Unsafe", "SSLHandshakeException"),
        ("Socket", "HTTP/1.1 200 OK petrel.test/192.0.2.1 7"),
        ("Login", "It is open. 401"),
        ("Main", "NetworkOnMainThreadException"),
    ] {
        assert_eq!(phone.fetch(&mut server, label), said, "{label}");
    }
    // What the app closed is closed, and what it forgot does not grow.
    assert!(server.heard.len() < 32, "{:?}", server.heard.keys());
    // The internet goes away while somebody waits for an answer.
    phone.press("Slow");
    phone.rest(100);
    phone.app.set_online(false);
    phone.rest(100);
    assert_eq!(phone.app.title(), "Offline");
    assert_eq!(phone.texts()[1].2, "UnknownHostException");
}

#[test]
fn an_app_talks_to_the_phone_around_it() {
    let mut phone = open!("Talks");
    let notice = |title: &str, text: &str, quiet| Wish::Notice {
        key: if title == "Beat" { "7|null" } else { "1|null" }.to_owned(),
        title: title.to_owned(),
        text: text.to_owned(),
        quiet,
    };
    let gone = |key: &str| Wish::Withdraw {
        key: key.to_owned(),
    };
    phone.press("Notify");
    assert_eq!(phone.app.wishes(), [notice("Hello", "It is me", false)]);
    // The same once more is nothing new.
    phone.press("Notify");
    assert_eq!(phone.app.wishes(), []);
    phone.app.open_notice("1|null");
    phone.rest(100);
    phone.has("From a notice");
    assert_eq!(phone.app.wishes(), [gone("1|null")]);
    phone.app.open_notice("1|null");
    phone.press("Cancel");
    assert_eq!(phone.app.wishes(), []);

    phone.press("Paste");
    phone.has("Clip false null");
    assert_eq!(phone.app.wishes(), []);
    let text = "from the app".to_owned();
    phone.press("Copy");
    assert_eq!(phone.app.wishes(), [Wish::Copy { text }]);
    phone.press("Paste");
    assert_eq!(phone.app.wishes(), [Wish::Paste]);
    phone.app.set_clip(Some("from outside".to_owned()));
    phone.rest(8);
    phone.has("Clip true from outside");
    // Nobody answers, so the app goes on with what it knows.
    phone.press("Paste");
    phone.rest(600);
    assert_eq!(phone.app.wishes(), [Wish::Paste]);
    phone.has("Clip true from outside");
    phone.app.set_clip(Some("too late".to_owned()));

    phone.press("Link");
    phone.has("Link true");
    let url = "https://petrel.test/page?a=b".to_owned();
    assert_eq!(phone.app.wishes(), [Wish::Browse { url }]);
    phone.press("Share");
    let text = "shared".to_owned();
    assert_eq!(phone.app.wishes(), [Wish::Copy { text }]);
    assert!(phone.app.toast().is_some());

    phone.app.pause();
    assert_eq!(phone.app.next_wake(), None);
    phone.app.resume();
    phone.press("Serve");
    phone.app.pause();
    assert!(phone.app.goes_on());
    phone.rest(5000);
    let wishes = phone.app.wishes();
    let beats = ["0", "1", "2", "3"].map(|n| notice("Beat", n, n != "0"));
    assert_eq!(wishes[..4], beats);
    assert_eq!(wishes[4..], [gone("7|null")]);
    assert!(!phone.app.goes_on());
    assert_eq!(phone.app.next_wake(), None);
}

#[test]
fn a_dialog_that_closes_in_a_frame_is_gone() {
    let mut phone = open!("Talks");
    phone.press("Ask");
    phone.has("Really?");
    phone.rest(1000);
    assert!(phone.texts().iter().all(|text| text.2 != "Really?"));
}

#[test]
fn a_file_is_chosen_read_and_written() {
    let mut phone = open!("Talks");
    let pick = |types: &str, name: Option<&str>| Wish::Pick {
        types: types.to_owned(),
        name: name.map(str::to_owned),
    };
    let file = |id| Document {
        id,
        name: "a.txt".to_owned(),
    };
    phone.press("Open");
    assert_eq!(phone.app.wishes(), [pick("text/*", None)]);
    phone.app.pause();
    phone.app.give(None);
    phone.app.resume();
    phone.rest(8);
    phone.has("Nothing for 1");

    phone.press("Open");
    phone.app.wishes();
    phone.app.pause();
    phone.app.give(Some(file(7)));
    assert_eq!(phone.app.wishes(), [], "it hears that when it is back");
    phone.app.resume();
    let good = |text: &str| Ok(("a.txt".to_owned(), text.as_bytes().to_vec()));
    let mut wrote = None;
    for _ in 0..8 {
        for wish in phone.app.wishes() {
            match wish {
                Wish::Read { ask, id: 7 } => phone.app.answer_document(ask, good("old")),
                Wish::Write { ask, id: 7, bytes } => {
                    wrote = Some(String::from_utf8(bytes).unwrap());
                    phone.app.answer_document(ask, good(""));
                }
                other => panic!("{other:?}"),
            }
        }
    }
    assert_eq!(wrote.as_deref(), Some("old+ours"));
    phone.rest(8);
    phone.has("a.txt text/plain: old");

    phone.press("Create");
    assert_eq!(phone.app.wishes(), [pick("text/plain", Some("new.txt"))]);
    phone.app.give(Some(file(8)));
    // First how large it is.
    let [Wish::Read { ask, id: 8 }] = phone.app.wishes()[..] else {
        panic!("it reads");
    };
    phone.app.answer_document(ask, good(""));
    let [Wish::Write { ask, id: 8, .. }] = phone.app.wishes()[..] else {
        panic!("it writes");
    };
    phone
        .app
        .answer_document(ask, Err("The phone is full".to_owned()));
    phone.rest(8);
    phone.has("a.txt text/plain:  but The phone is full");
    // An answer that nobody waits for.
    phone.app.answer_document(ask, good(""));
}

#[test]
fn files_are_opened_with_an_app_and_sent_to_it() {
    let opened = |id, kind: &str, sent| Opened {
        file: Document {
            id,
            name: "a.txt".to_owned(),
        },
        kind: kind.to_owned(),
        sent,
    };
    let mut phone = open!("Talks");
    let info = Apk::read(include_bytes!("apps/Talks.apk").to_vec())
        .unwrap()
        .info();
    assert_eq!(info.opens, ["text/*"]);
    assert_eq!(info.takes, ["image/png"]);

    phone.app.open(opened(5, "text/plain", false));
    for _ in 0..8 {
        for wish in phone.app.wishes() {
            let (ask, text) = match wish {
                Wish::Read { ask, id: 5 } => (ask, "old"),
                Wish::Write { ask, id: 5, .. } => (ask, ""),
                other => panic!("{other:?}"),
            };
            let answer = Ok(("a.txt".to_owned(), text.as_bytes().to_vec()));
            phone.app.answer_document(ask, answer);
        }
    }
    phone.rest(400);
    phone.has("a.txt text/plain: old");

    phone.app.open(opened(6, "image/png", true));
    phone.rest(400);
    phone.has("Sent image/png content://");
    phone.has("org.petrelos.documents/document/6");
    assert!(phone.app.back());
    phone.rest(400);
    phone.has("a.txt text/plain: old");

    // It has no use for this, and stays as it was.
    phone.app.open(opened(7, "video/mp4", false));
    phone.rest(400);
    phone.has("a.txt text/plain: old");
    let says = phone.app.toast();
    assert_eq!(says.as_deref(), Some("The app has no use for this file"));
}

#[test]
fn shadows_blurs_and_reveals_are_drawn() {
    let mut phone = Phone::new(include_bytes!("apps/Shades.apk"), Store::default());
    // Only what can be seen has a shadow: a dim one around it, and one below it.
    let frame = phone.app.frame();
    let shadows = frame.iter().filter_map(|draw| match *draw {
        Draw::Shadow { x, y, w, h, .. } => Some((x, y, w, h)),
        _ => None,
    });
    let shadows: Vec<_> = shadows.collect();
    let [(x, y, w, h), (_, low, wide, _)] = shadows[..] else {
        panic!("{shadows:?}");
    };
    assert_eq!((x, y, w, h), (48., 154., 54., 54.));
    assert!(low > 156. && wide > 50.);
    // What is blurred reaches over its edges.
    let wide = |phone: &Phone| {
        let pictures = phone.app.frame().iter().filter_map(|draw| match draw {
            Draw::Picture { w, x, .. } => Some((*x, *w)),
            _ => None,
        });
        pictures.collect::<Vec<_>>()
    };
    let [(x, w)] = wide(&phone)[..] else {
        panic!("{:?}", wide(&phone));
    };
    assert!(x < 50. && w > 50.);
    // The last one appears in a circle, and is a plain box in the end.
    let green = |phone: &Phone| {
        let mut all = phone.app.frame().iter();
        all.any(|d| matches!(d, Draw::Rect { color, .. } if *color == 0xff00aa00))
    };
    phone.tap(300., 80.);
    assert_eq!(wide(&phone).len(), 2);
    assert!(!green(&phone));
    phone.rest(300);
    assert!(green(&phone));
    phone.tap(225., 331.);
    for line in [
        "NORMAL soft soft full",
        "SOLID soft 255 full",
        "OUTER soft 0 0",
        "INNER 0 soft full",
        "shadow ff00ff00 0 red",
    ] {
        phone.has(line);
    }
}
