// SPDX-License-Identifier: GPL-3.0-or-later

use std::net::TcpListener;

use super::*;
use crate::chance::Chance;

const RULES: Rules = Rules {
    accept: "*/*",
    packed: true,
    time: Some(Duration::from_secs(5)),
    local: true,
    secure: false,
};

pub(crate) fn client() -> Client {
    Client::new(Arc::new(AtomicBool::new(true))).unwrap()
}

/// Gives one answer after the other, and then what it was asked.
pub(crate) fn serve(answers: Vec<Vec<u8>>) -> (Url, thread::JoinHandle<Vec<String>>) {
    let listener = TcpListener::bind("127.0.0.1:0").unwrap();
    let address = format!("http://{}/first?a=b c", listener.local_addr().unwrap());
    let serving = thread::spawn(move || {
        let mut asked = Vec::new();
        for answer in answers {
            let (mut socket, _) = listener.accept().unwrap();
            let mut question = Vec::new();
            let mut buffer = [0; 1000];
            while !question.ends_with(b"\r\n\r\n") {
                let count = socket.read(&mut buffer).unwrap();
                question.extend_from_slice(&buffer[..count]);
            }
            asked.push(String::from_utf8(question).unwrap());
            // Whoever heard enough hangs up.
            let _ = socket.write_all(&answer);
        }
        asked
    });
    (Url::parse(&address).unwrap(), serving)
}

fn get(answer: &[u8]) -> Result<(Answer, Vec<u8>)> {
    let (url, _) = serve(vec![answer.to_vec()]);
    let mut answer = client().get(&url, RULES, &Stop::default())?;
    let (bytes, _) = answer.body.read_all(1000)?;
    Ok((answer, bytes))
}

fn pack(text: &[u8]) -> Vec<u8> {
    let mut packed = Vec::new();
    let level = flate2::Compression::default();
    let mut writer = flate2::write::GzEncoder::new(&mut packed, level);
    writer.write_all(text).unwrap();
    writer.finish().unwrap();
    packed
}

#[test]
fn asks_without_telling_who_asks() {
    let (mut url, serving) = serve(vec![b"HTTP/1.1 200 OK\r\n\r\nhello".to_vec()]);
    url.set_username("me").unwrap();
    url.set_password(Some("secret")).unwrap();
    let mut answer = client().get(&url, RULES, &Stop::default()).unwrap();
    assert_eq!(
        answer.body.read_all(99).unwrap(),
        (b"hello".to_vec(), false)
    );
    let asked = serving.join().unwrap().remove(0);
    let host = url.port().unwrap();
    let wanted = format!(
        "GET /first?a=b%20c HTTP/1.1\r\nHost: 127.0.0.1:{host}\r\nUser-Agent: PetrelOS/0.1\r\n\
         Accept: */*\r\nAccept-Language: en\r\nAccept-Encoding: gzip\r\nConnection: close\r\n\r\n"
    );
    assert_eq!(asked, wanted);
}

#[test]
fn reads_all_kinds_of_answers() {
    let text = b"The quick brown fox".to_vec();
    let mut packed = b"HTTP/1.1 200 OK\r\nContent-Encoding: gzip\r\nContent-Length: ".to_vec();
    let small = pack(&text);
    packed.extend(format!("{}\r\n\r\n", small.len()).bytes());
    packed.extend(small);
    let answers: [&[u8]; 5] = [
        b"HTTP/1.0 200 OK\r\n\r\nThe quick brown fox",
        b"HTTP/1.1 200 OK\r\nContent-Length: 19\r\n\r\nThe quick brown foxes",
        b"HTTP/1.1 200\r\nTransfer-Encoding: chunked\r\n\r\n4\r\nThe \r\nF;a=b\r\nquick brown fox\r\n0\r\n\r\n",
        b"HTTP/1.1 100 Continue\r\n\r\nHTTP/1.1 200 OK\n\nThe quick brown fox",
        &packed,
    ];
    for (i, answer) in answers.into_iter().enumerate() {
        let (_, bytes) = get(answer).unwrap_or_else(|why| panic!("{i}: {why}"));
        assert_eq!(bytes, text, "{i}");
    }
}

#[test]
fn reads_what_the_head_says() {
    let (answer, _) = get(
        b"HTTP/1.1 200 OK\r\nContent-Type: Text/HTML; charset=\"Windows-1252\"\r\n\
          Content-Disposition: attachment; filename=\"a;\\\"b.txt\"; filename*=UTF-8''na%C3%AFve.txt\r\n\
          Content-Length: 0\r\n\r\n",
    )
    .unwrap();
    assert_eq!(answer.kind, "text/html");
    assert_eq!(answer.letters.as_deref(), Some("Windows-1252"));
    assert_eq!(answer.file.as_deref(), Some("naïve.txt"));
    assert!(answer.attached);
    assert_eq!(answer.length, Some(0));
    assert_eq!(
        parameter("filename=\"a;\\\"b.txt\"", "filename").unwrap(),
        "a;\"b.txt"
    );
    assert_eq!(parameter("x; filename = plain name ;y=z", "filename"), None);
}

#[test]
fn refuses_answers_that_make_no_sense() {
    let long = format!("HTTP/1.1 200 OK\r\nA: {}\r\n\r\n", "x".repeat(100_000));
    let answers: [(&[u8], bool); 9] = [
        (b"SSH-2.0-Example\r\n\r\n", true),
        (b"", false),
        (b"HTTP/1.1 200 OK\r\n", false),
        (long.as_bytes(), true),
        (b"HTTP/1.1 200 OK\r\nContent-Length: -1\r\n\r\n", true),
        (
            b"HTTP/1.1 200 OK\r\nContent-Length: 1\r\nContent-Length: 2\r\n\r\nab",
            true,
        ),
        (b"HTTP/1.1 200 OK\r\nContent-Encoding: br\r\n\r\nab", true),
        (
            b"HTTP/1.1 200 OK\r\nTransfer-Encoding: chunked\r\n\r\nxyz\r\n",
            true,
        ),
        (b"HTTP/1.1 200 OK\r\nContent-Length: 9\r\n\r\nshort", false),
    ];
    for (i, (answer, nonsense)) in answers.into_iter().enumerate() {
        let why = get(answer).err().unwrap_or_else(|| panic!("{i} was taken"));
        assert_eq!(matches!(why, Trouble::Nonsense(_)), nonsense, "{i}: {why}");
    }
    let why = get(b"HTTP/1.1 404 Not Found\r\n\r\n").err();
    assert_eq!(why, Some(Trouble::Status(404)));
}

#[test]
fn follows_where_it_leads_but_not_forever() {
    let turn = |to: &str| format!("HTTP/1.1 302 Found\r\nLocation: {to}\r\n\r\n").into_bytes();
    let (url, serving) = serve(vec![
        turn("/second#there"),
        turn("third"),
        b"HTTP/1.1 200 OK\r\n\r\n".to_vec(),
    ]);
    let answer = client().get(&url, RULES, &Stop::default()).unwrap();
    assert_eq!(answer.url.path(), "/third");
    assert_eq!(answer.url.fragment(), Some("there"));
    assert!(serving.join().unwrap()[2].starts_with("GET /third HTTP/1.1\r\n"));

    let (url, _) = serve(vec![turn("/again"); 20]);
    let why = client().get(&url, RULES, &Stop::default()).err();
    assert_eq!(why, Some(Trouble::TooManyTurns));
    for to in ["file:///etc/passwd", "javascript:1", "data:text/html,x"] {
        let (url, _) = serve(vec![turn(to)]);
        let why = client().get(&url, RULES, &Stop::default()).err();
        assert_eq!(why, Some(Trouble::BadAddress), "{to}");
    }
}

#[test]
fn a_stranger_does_not_reach_the_network_at_home() {
    let (url, _) = serve(vec![]);
    let rules = Rules {
        local: false,
        ..RULES
    };
    let why = client().get(&url, rules, &Stop::default()).err();
    assert_eq!(why, Some(Trouble::Local));
    let local = [
        "0.0.0.0",
        "10.1.2.3",
        "100.64.0.1",
        "127.0.0.1",
        "169.254.1.1",
        "172.20.0.1",
        "192.168.1.1",
        "224.0.0.1",
        "255.255.255.255",
        "::",
        "::1",
        "::ffff:192.168.1.1",
        "64:ff9b::192.168.1.1",
        "fd00::1",
        "fe80::1",
    ];
    for address in local {
        assert!(is_local(address.parse().unwrap()), "{address}");
    }
    for address in ["192.0.2.1", "100.128.0.1", "172.32.0.1", "2001:db8::1"] {
        assert!(!is_local(address.parse().unwrap()), "{address}");
    }
    let rules = Rules {
        secure: true,
        ..RULES
    };
    let why = client().get(&url, rules, &Stop::default()).err();
    assert_eq!(why, Some(Trouble::Downgrade));
}

#[test]
fn stops_at_once_and_does_not_wait_forever() {
    // It takes the question and says nothing.
    let listener = TcpListener::bind("127.0.0.1:0").unwrap();
    let url = Url::parse(&format!("http://{}", listener.local_addr().unwrap())).unwrap();
    let stop = Stop::default();
    let other = stop.clone();
    thread::spawn(move || {
        thread::sleep(Duration::from_millis(100));
        other.stop();
    });
    let start = Instant::now();
    let why = client().get(&url, RULES, &stop).err();
    assert_eq!(why, Some(Trouble::Stopped));
    assert!(start.elapsed() < Duration::from_secs(2));

    // One that begins and then falls silent.
    let (url, _) = serve(vec![]);
    let _ = url;
    let listener = TcpListener::bind("127.0.0.1:0").unwrap();
    let url = Url::parse(&format!("http://{}", listener.local_addr().unwrap())).unwrap();
    let serving = thread::spawn(move || {
        let (mut socket, _) = listener.accept().unwrap();
        socket.write_all(b"HTTP/1.1 200 OK\r\n\r\nabc").unwrap();
        thread::sleep(Duration::from_secs(2));
    });
    let rules = Rules {
        time: Some(Duration::from_millis(400)),
        ..RULES
    };
    let mut answer = client().get(&url, rules, &Stop::default()).unwrap();
    assert_eq!(answer.body.read_all(99).err(), Some(Trouble::TooSlow));
    serving.join().unwrap();
}

#[test]
fn a_bomb_stays_small() {
    let bomb = pack(&vec![0; 30_000_000]);
    let mut answer = b"HTTP/1.1 200 OK\r\nContent-Encoding: gzip\r\n\r\n".to_vec();
    answer.extend(bomb);
    let (url, _) = serve(vec![answer]);
    let mut answer = client().get(&url, RULES, &Stop::default()).unwrap();
    let (bytes, more) = answer.body.read_all(5000).unwrap();
    assert_eq!((bytes.len(), more), (5000, true));
}

#[test]
fn a_server_without_tls_is_not_safe() {
    let (mut url, _) = serve(vec![b"HTTP/1.1 400 Bad Request\r\n\r\n".to_vec()]);
    url.set_scheme("https").unwrap();
    // The server waits for a line that never comes, and then hangs up or is given up.
    let listener = TcpListener::bind("127.0.0.1:0").unwrap();
    url.set_port(Some(listener.local_addr().unwrap().port()))
        .unwrap();
    let serving = thread::spawn(move || {
        let (mut socket, _) = listener.accept().unwrap();
        socket
            .write_all(b"HTTP/1.1 400 Bad Request\r\n\r\n")
            .unwrap();
    });
    let why = client().get(&url, RULES, &Stop::default()).err().unwrap();
    assert!(matches!(why, Trouble::Insecure(_) | Trouble::Lost), "{why}");
    serving.join().unwrap();
}

#[test]
fn anything_at_all_can_come() {
    let mut chance = Chance::new(7);
    let parts: [&[u8]; 12] = [
        b"HTTP/1.1 200 OK\r\n",
        b"HTTP/1.1 100 \r\n\r\n",
        b"Content-Length: 5\r\n",
        b"Transfer-Encoding: chunked\r\n",
        b"Content-Encoding: gzip\r\n",
        b"Content-Disposition: a; filename*=\"'\\",
        b"Content-Type: ;charset=\r\n",
        b"\r\n",
        b"5\r\n",
        b"ffffffffffffffff\r\n",
        b"\x1F\x8B\x08\0\0\0\0\0",
        b"0\r\n\r\n",
    ];
    for _ in 0..3000 {
        let mut all = Vec::new();
        for _ in 0..chance.below(9) {
            if chance.below(4) == 0 {
                all.extend((0..chance.below(40)).map(|_| chance.below(256) as u8));
            } else {
                all.extend_from_slice(parts[chance.below(parts.len())]);
            }
        }
        let mut from = Cursor::new(all);
        if let Ok((head, rest)) = read_head(&mut from) {
            let mut frame = head.frame();
            let (mut rest, mut cut) = (Cursor::new(rest), false);
            let mut buffer = [0; 7];
            while let Ok(1..) = read_frame(&mut rest, &mut frame, &mut cut, &mut buffer) {}
        }
    }
    for text in ["%", "%2", "%zz", "%C3%28", "ä%E2%82%AC"] {
        unescape(text);
    }
    assert_eq!(unescape("a%20b%2Fc%E2%82%AC"), "a b/c€");
}
