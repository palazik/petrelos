// SPDX-License-Identifier: GPL-3.0-or-later
//! Asks a web server for one thing: HTTP/1.1, over TLS or open.
//!
//! Everything that comes back is from a stranger. So there is a limit to how long each part may take
//! and to how large it may be, and nothing is sent along that says who asks: no cookies, no referrer,
//! no password from an address.

use std::io::{self, BufRead, BufReader, Chain, Cursor, ErrorKind, Read, Write};
use std::net::{IpAddr, Ipv6Addr, SocketAddr, TcpStream, ToSocketAddrs};
use std::sync::Arc;
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::mpsc::{RecvTimeoutError, channel};
use std::thread;
use std::time::{Duration, Instant};

use flate2::bufread::MultiGzDecoder;
use rustls::pki_types::ServerName;
use rustls::{ClientConfig, ClientConnection, RootCertStore, StreamOwned};
use url::{Host, Url};

use crate::trouble::{Result, Trouble};

/// The same for everybody.
const WHO: &str = "PetrelOS/0.1";

/// From the question to the end of the answer's head, all redirects included.
const HEAD_TIME: Duration = Duration::from_secs(25);
/// For one address of a server. It may have another one that works.
const CONNECT_TIME: Duration = Duration::from_secs(6);
/// How long nothing may come while more is to come.
const SILENCE: Duration = Duration::from_secs(15);
/// How long to wait for the right time, without which no certificate can be checked.
const CLOCK_TIME: Duration = Duration::from_secs(8);
/// How often it looks whether it shall stop.
const BLINK: Duration = Duration::from_millis(150);
const MOST_HEAD: usize = 64 << 10;
const MOST_LINES: usize = 128;
const MOST_TURNS: usize = 8;
const MOST_ADDRESSES: usize = 6;

/// Stops something that runs on another thread.
#[derive(Clone, Debug, Default)]
pub struct Stop(Arc<AtomicBool>);

impl Stop {
    pub fn stop(&self) {
        self.0.store(true, Ordering::Relaxed);
    }

    pub fn is_stopped(&self) -> bool {
        self.0.load(Ordering::Relaxed)
    }

    pub fn check(&self) -> Result<()> {
        if self.is_stopped() {
            return Err(Trouble::Stopped);
        }
        Ok(())
    }
}

/// What may happen with one question.
#[derive(Clone, Copy, Debug)]
pub struct Rules {
    /// Which kinds of answers are of use.
    pub accept: &'static str,
    /// The answer may come packed. Then it is not known how long it is.
    pub packed: bool,
    /// How long all of the answer may take, if there is a limit.
    pub time: Option<Duration>,
    /// Devices in the network at home may be asked, too.
    pub local: bool,
    /// Only over TLS, also where it leads on.
    pub secure: bool,
}

pub struct Client {
    tls: Arc<ClientConfig>,
    /// Whether the time is known. Certificates are only valid at their time.
    clock: Arc<AtomicBool>,
}

/// The head of an answer, and the rest of it to read.
pub struct Answer {
    /// Where it came from in the end.
    pub url: Url,
    /// "text/html", in small letters and without what follows.
    pub kind: String,
    /// The character set, if it was told.
    pub letters: Option<String>,
    /// A name for the file, if the server wants it to be one.
    pub file: Option<String>,
    /// It is to be saved and not shown.
    pub attached: bool,
    /// How long it is, if that is known.
    pub length: Option<u64>,
    /// It came from a network at home.
    pub local: bool,
    pub body: Body,
}

impl Client {
    pub fn new(clock: Arc<AtomicBool>) -> std::result::Result<Self, rustls::Error> {
        let roots = RootCertStore {
            roots: webpki_roots::TLS_SERVER_ROOTS.to_vec(),
        };
        let provider = Arc::new(rustls_graviola::default_provider());
        let mut tls = ClientConfig::builder_with_provider(provider)
            .with_safe_default_protocol_versions()?
            .with_root_certificates(roots)
            .with_no_client_auth();
        tls.alpn_protocols = vec![b"http/1.1".to_vec()];
        Ok(Self {
            tls: Arc::new(tls),
            clock,
        })
    }

    /// The same trust, for those that speak something else than HTTP.
    pub(crate) fn tls(&self) -> Arc<ClientConfig> {
        let mut tls = ClientConfig::clone(&self.tls);
        tls.alpn_protocols.clear();
        Arc::new(tls)
    }

    /// Asks, and follows where the answer leads. Only an answer that has something comes back.
    pub fn get(&self, url: &Url, rules: Rules, stop: &Stop) -> Result<Answer> {
        let until = Instant::now() + HEAD_TIME;
        let mut url = clean(url.clone())?;
        for _ in 0..=MOST_TURNS {
            if rules.secure && url.scheme() != "https" {
                return Err(Trouble::Downgrade);
            }
            let (head, body, local) = self.ask(&url, rules, stop, until)?;
            match head.status {
                301 | 302 | 303 | 307 | 308 => {
                    let to = head.place.ok_or(Trouble::Nonsense("it leads nowhere"))?;
                    let mut next = url.join(&to).map_err(|_| Trouble::BadAddress)?;
                    if next.fragment().is_none() {
                        next.set_fragment(url.fragment());
                    }
                    url = clean(next)?;
                }
                200 | 203 => {
                    return Ok(Answer {
                        url,
                        kind: head.kind,
                        letters: head.letters,
                        file: head.file,
                        attached: head.attached,
                        length: head.length.filter(|_| !head.packed),
                        local,
                        body,
                    });
                }
                status => return Err(Trouble::Status(status)),
            }
        }
        Err(Trouble::TooManyTurns)
    }

    fn ask(
        &self,
        url: &Url,
        rules: Rules,
        stop: &Stop,
        until: Instant,
    ) -> Result<(Head, Body, bool)> {
        let socket = connect(url, rules.local, stop, until)?;
        let local = is_local(socket.peer_addr()?.ip());
        // Both only so long that it notices when it shall stop.
        socket.set_read_timeout(Some(BLINK))?;
        socket.set_write_timeout(Some(BLINK))?;
        socket.set_nodelay(true)?;
        let pipe = if url.scheme() == "https" {
            wait_for_time(&self.clock, stop)?;
            Pipe::Safe(Box::new(self.greet(url, socket)?))
        } else {
            Pipe::Open(socket)
        };
        let mut line = Line {
            pipe,
            stop: stop.clone(),
            until: Some(until),
        };
        line.say(question(url, rules).as_bytes())?;
        let (head, rest) = read_head(&mut line)?;
        line.until = rules.time.map(|time| Instant::now() + time);
        let from = BufReader::with_capacity(16 << 10, Cursor::new(rest).chain(line));
        let plain = Plain {
            from,
            frame: head.frame(),
            cut: false,
        };
        let body = if head.packed {
            Body::Packed(Box::new(MultiGzDecoder::new(BufReader::new(plain))))
        } else {
            Body::Plain(Box::new(plain))
        };
        Ok((head, body, local))
    }

    fn greet(
        &self,
        url: &Url,
        socket: TcpStream,
    ) -> Result<StreamOwned<ClientConnection, TcpStream>> {
        let name = match url.host() {
            Some(Host::Domain(name)) => ServerName::try_from(name.to_owned()),
            Some(Host::Ipv4(address)) => Ok(ServerName::from(IpAddr::from(address))),
            Some(Host::Ipv6(address)) => Ok(ServerName::from(IpAddr::from(address))),
            None => return Err(Trouble::BadAddress),
        };
        let name = name.map_err(|_| Trouble::BadAddress)?;
        let connection = ClientConnection::new(Arc::clone(&self.tls), name)?;
        Ok(StreamOwned::new(connection, socket))
    }
}

/// After Wi-Fi has joined, the time comes a moment later.
pub(crate) fn wait_for_time(clock: &AtomicBool, stop: &Stop) -> Result<()> {
    let start = Instant::now();
    while !clock.load(Ordering::Relaxed) && start.elapsed() < CLOCK_TIME {
        stop.check()?;
        thread::sleep(BLINK / 3);
    }
    Ok(()) // the clock may be right all the same
}

/// Only web addresses, and without a name and a password in them.
fn clean(mut url: Url) -> Result<Url> {
    if !matches!(url.scheme(), "http" | "https") || url.host().is_none() {
        return Err(Trouble::BadAddress);
    }
    if !url.username().is_empty() || url.password().is_some() {
        let cleared = url.set_username("").and_then(|()| url.set_password(None));
        cleared.map_err(|()| Trouble::BadAddress)?;
    }
    Ok(url)
}

fn question(url: &Url, rules: Rules) -> String {
    let mut host = url.host_str().unwrap_or_default().to_owned();
    if let Some(port) = url.port() {
        host += &format!(":{port}");
    }
    let mut path = url.path().to_owned();
    if let Some(query) = url.query() {
        path += &format!("?{query}");
    }
    let packing = if rules.packed { "gzip" } else { "identity" };
    let accept = rules.accept;
    // `Url` keeps spaces and line ends out of all its parts.
    format!(
        "GET {path} HTTP/1.1\r\nHost: {host}\r\nUser-Agent: {WHO}\r\nAccept: {accept}\r\n\
         Accept-Language: en\r\nAccept-Encoding: {packing}\r\nConnection: close\r\n\r\n"
    )
}

/// Whether an address is not out in the internet.
pub fn is_local(address: IpAddr) -> bool {
    match address {
        IpAddr::V4(v4) => {
            let [a, b, ..] = v4.octets();
            v4.is_private()
                || v4.is_loopback()
                || v4.is_link_local()
                || v4.is_multicast()
                || a == 0
                || a >= 240
                || a == 100 && (64..128).contains(&b) // behind a provider's own router
        }
        IpAddr::V6(v6) => {
            let first = v6.segments()[0];
            // Those that stand for an old address.
            let old = v6.to_ipv4_mapped().or_else(|| translated(v6));
            old.is_some_and(|v4| is_local(v4.into()))
                || v6.is_loopback()
                || v6.is_unspecified()
                || v6.is_multicast()
                || first & 0xFE00 == 0xFC00
                || first & 0xFFC0 == 0xFE80
        }
    }
}

/// The address inside one for NAT64 (64:ff9b::/96).
fn translated(v6: Ipv6Addr) -> Option<std::net::Ipv4Addr> {
    let [a, b, c, d, e, f, g, h] = v6.segments();
    let [g, g2] = g.to_be_bytes();
    let [h, h2] = h.to_be_bytes();
    ([a, b, c, d, e, f] == [0x64, 0xFF9B, 0, 0, 0, 0]).then(|| [g, g2, h, h2].into())
}

/// Asks for the addresses of a name. The system's own way to do it cannot be stopped, so it gets a
/// thread, which ends by itself when that gives up.
pub(crate) fn look_up(
    name: &str,
    port: u16,
    stop: &Stop,
    until: Instant,
) -> Result<Vec<SocketAddr>> {
    let (tell, told) = channel();
    let wanted = name.to_owned();
    let thread = thread::Builder::new().name("names".into());
    thread.spawn(move || {
        let found = (wanted.as_str(), port).to_socket_addrs();
        let _ = tell.send(found.map(|found| found.take(32).collect::<Vec<_>>()));
    })?;
    loop {
        stop.check()?;
        match told.recv_timeout(BLINK) {
            Ok(Ok(found)) if !found.is_empty() => return Ok(found),
            Err(RecvTimeoutError::Timeout) if Instant::now() < until => {}
            Err(RecvTimeoutError::Timeout) => return Err(Trouble::TooSlow),
            _ => return Err(Trouble::NoName(name.to_owned())),
        }
    }
}

fn connect(url: &Url, local: bool, stop: &Stop, until: Instant) -> Result<TcpStream> {
    let port = url.port_or_known_default().ok_or(Trouble::BadAddress)?;
    let mut found = match url.host().ok_or(Trouble::BadAddress)? {
        Host::Ipv4(address) => vec![SocketAddr::new(address.into(), port)],
        Host::Ipv6(address) => vec![SocketAddr::new(address.into(), port)],
        Host::Domain(name) => look_up(name, port, stop, until)?,
    };
    if !local {
        // Checked here and not by name: a name can lead anywhere.
        found.retain(|place| !is_local(place.ip()));
        if found.is_empty() {
            return Err(Trouble::Local);
        }
    }
    // The phone's Wi-Fi has only the old kind of address.
    found.sort_by_key(SocketAddr::is_ipv6);
    let mut last = Trouble::NoAnswer;
    for place in found.into_iter().take(MOST_ADDRESSES) {
        stop.check()?;
        let left = until.saturating_duration_since(Instant::now());
        if left.is_zero() {
            return Err(Trouble::TooSlow);
        }
        match TcpStream::connect_timeout(&place, left.min(CONNECT_TIME)) {
            Ok(socket) => return Ok(socket),
            Err(error) => last = error.into(),
        }
    }
    Err(last)
}

enum Pipe {
    Open(TcpStream),
    Safe(Box<StreamOwned<ClientConnection, TcpStream>>),
}

/// The connection. It waits in short steps, so that it can be stopped.
struct Line {
    pipe: Pipe,
    stop: Stop,
    until: Option<Instant>,
}

impl Line {
    fn patiently<T>(&mut self, mut step: impl FnMut(&mut Pipe) -> io::Result<T>) -> io::Result<T> {
        let start = Instant::now();
        loop {
            self.stop.check()?;
            let late = self.until.is_some_and(|until| Instant::now() >= until);
            if late || start.elapsed() >= SILENCE {
                return Err(Trouble::TooSlow.into());
            }
            match step(&mut self.pipe) {
                Err(error)
                    if matches!(
                        error.kind(),
                        ErrorKind::WouldBlock | ErrorKind::TimedOut | ErrorKind::Interrupted
                    ) => {}
                result => return result,
            }
        }
    }

    fn say(&mut self, mut text: &[u8]) -> io::Result<()> {
        while !text.is_empty() {
            let sent = self.patiently(|pipe| match pipe {
                Pipe::Open(socket) => socket.write(text),
                Pipe::Safe(stream) => stream.write(text),
            })?;
            if sent == 0 {
                return Err(ErrorKind::WriteZero.into());
            }
            text = &text[sent..];
        }
        self.patiently(|pipe| match pipe {
            Pipe::Open(socket) => socket.flush(),
            Pipe::Safe(stream) => stream.flush(),
        })
    }
}

impl Read for Line {
    fn read(&mut self, buffer: &mut [u8]) -> io::Result<usize> {
        self.patiently(|pipe| match pipe {
            Pipe::Open(socket) => socket.read(buffer),
            Pipe::Safe(stream) => stream.read(buffer),
        })
    }
}

#[derive(Debug, Default, PartialEq)]
struct Head {
    status: u16,
    place: Option<String>,
    kind: String,
    letters: Option<String>,
    file: Option<String>,
    attached: bool,
    length: Option<u64>,
    pieces: bool,
    packed: bool,
}

impl Head {
    fn frame(&self) -> Frame {
        match (self.pieces, self.length) {
            (true, _) => Frame::Pieces {
                left: 0,
                first: true,
            },
            (false, Some(length)) => Frame::Exactly(length),
            (false, None) => Frame::ToTheEnd,
        }
    }
}

/// Reads up to the empty line. Also returns what came after it already.
fn read_head(line: &mut impl Read) -> Result<(Head, Vec<u8>)> {
    const TOO_MUCH: Trouble = Trouble::Nonsense("it says too much before it begins");
    let (mut all, mut looked, mut early) = (Vec::new(), 0, 0);
    let mut buffer = [0; 4096];
    loop {
        // Read only when it is whole, so that a slow one costs nothing.
        if let Some(end) = head_end(&all, looked) {
            let (head, used) = parse(&all[..end])?;
            all.drain(..used);
            if head.status >= 200 {
                return Ok((head, all));
            }
            // 100 and the like announce the real answer.
            (looked, early) = (0, early + 1);
            if early > 4 {
                return Err(TOO_MUCH);
            }
            continue;
        }
        if all.len() > MOST_HEAD {
            return Err(TOO_MUCH);
        }
        looked = all.len().saturating_sub(3);
        let count = line.read(&mut buffer)?;
        if count == 0 {
            return Err(Trouble::Lost);
        }
        all.extend_from_slice(&buffer[..count]);
    }
}

/// Where the first empty line ends.
fn head_end(all: &[u8], from: usize) -> Option<usize> {
    (from..all.len()).find_map(|at| {
        let rest = &all[at..];
        let ends = [&b"\n\r\n"[..], b"\n\n"];
        let end = ends.into_iter().find(|end| rest.starts_with(end))?;
        Some(at + end.len())
    })
}

fn parse(bytes: &[u8]) -> Result<(Head, usize)> {
    let mut lines = [httparse::EMPTY_HEADER; MOST_LINES];
    let mut response = httparse::Response::new(&mut lines);
    let bad = Trouble::Nonsense("this is not how web servers speak");
    let Ok(httparse::Status::Complete(used)) = response.parse(bytes) else {
        return Err(bad);
    };
    let mut head = Head {
        status: response.code.ok_or(bad)?,
        ..Head::default()
    };
    for line in response.headers.iter() {
        let value = String::from_utf8_lossy(line.value);
        let value = value.trim();
        match line.name.to_ascii_lowercase().as_str() {
            "location" => head.place = Some(value.to_owned()),
            "content-type" => {
                let (kind, rest) = value.split_once(';').unwrap_or((value, ""));
                head.kind = kind.trim().to_ascii_lowercase();
                head.letters = parameter(rest, "charset");
            }
            "content-disposition" => {
                let (how, rest) = value.split_once(';').unwrap_or((value, ""));
                head.attached = how.trim().eq_ignore_ascii_case("attachment");
                head.file = parameter(rest, "filename*")
                    .and_then(|name| extended(&name))
                    .or_else(|| parameter(rest, "filename"));
            }
            "content-length" => {
                let length = value.parse().ok().filter(|_| !value.starts_with('+'));
                let length: u64 = length.ok_or(Trouble::Nonsense("its length is no number"))?;
                if head.length.is_some_and(|before| before != length) {
                    return Err(Trouble::Nonsense("it has two lengths"));
                }
                head.length = Some(length);
            }
            "transfer-encoding" => match value.to_ascii_lowercase().as_str() {
                "chunked" => head.pieces = true,
                "identity" | "" => {}
                _ => return Err(Trouble::Nonsense("it is packed in an unknown way")),
            },
            "content-encoding" => match value.to_ascii_lowercase().as_str() {
                "gzip" | "x-gzip" => head.packed = true,
                "identity" | "" => {}
                _ => return Err(Trouble::Nonsense("it is packed in an unknown way")),
            },
            _ => {}
        }
    }
    Ok((head, used))
}

/// The value of `name` in "a=b; name=\"value\"".
fn parameter(text: &str, name: &str) -> Option<String> {
    let mut rest = text;
    while !rest.is_empty() {
        let (key, after) = rest.split_once('=')?;
        let key = key.trim_matches([' ', ';', '\t']);
        let after = after.trim_start();
        let value;
        if let Some(quoted) = after.strip_prefix('"') {
            let mut found = String::new();
            let mut letters = quoted.char_indices();
            let mut end = quoted.len();
            while let Some((at, letter)) = letters.next() {
                match letter {
                    '"' => {
                        end = at + 1;
                        break;
                    }
                    '\\' => found.extend(letters.next().map(|next| next.1)),
                    letter => found.push(letter),
                }
            }
            value = found;
            rest = &quoted[end..];
        } else {
            let (plain, after) = after.split_once(';').unwrap_or((after, ""));
            value = plain.trim().to_owned();
            rest = after;
        }
        if key.eq_ignore_ascii_case(name) {
            return Some(value);
        }
    }
    None
}

/// "UTF-8''na%C3%AFve.txt"
fn extended(value: &str) -> Option<String> {
    let (letters, rest) = value.split_once('\'')?;
    let (_, name) = rest.split_once('\'')?;
    letters
        .eq_ignore_ascii_case("utf-8")
        .then(|| unescape(name))
}

/// Without "%20" and the like.
pub fn unescape(text: &str) -> String {
    let bytes = text.as_bytes();
    let mut out = Vec::with_capacity(bytes.len());
    let mut at = 0;
    while at < bytes.len() {
        let digit = |at: usize| (*bytes.get(at)? as char).to_digit(16);
        match (bytes[at], digit(at + 1), digit(at + 2)) {
            (b'%', Some(high), Some(low)) => {
                out.push((high * 16 + low) as u8);
                at += 3;
            }
            (byte, ..) => {
                out.push(byte);
                at += 1;
            }
        }
    }
    String::from_utf8_lossy(&out).into_owned()
}

/// How the end of an answer is known.
#[derive(Clone, Copy, Debug, PartialEq)]
enum Frame {
    Exactly(u64),
    /// Each with its length before it.
    Pieces {
        left: u64,
        first: bool,
    },
    ToTheEnd,
    Over,
}

/// The answer as it was sent.
pub struct Plain {
    from: BufReader<Chain<Cursor<Vec<u8>>, Line>>,
    frame: Frame,
    cut: bool,
}

impl Read for Plain {
    fn read(&mut self, buffer: &mut [u8]) -> io::Result<usize> {
        read_frame(&mut self.from, &mut self.frame, &mut self.cut, buffer)
    }
}

/// `cut`: nobody said whether this is really the end.
fn read_frame(
    from: &mut impl BufRead,
    frame: &mut Frame,
    cut: &mut bool,
    buffer: &mut [u8],
) -> io::Result<usize> {
    if buffer.is_empty() {
        return Ok(0);
    }
    if let Frame::Pieces { left: 0, first } = *frame {
        let length = next_piece(from, first)?;
        *frame = Frame::Pieces {
            left: length,
            first: false,
        };
        if length == 0 {
            *frame = Frame::Over;
        }
    }
    let most =
        |left: u64| usize::try_from(left).map_or(buffer.len(), |left| left.min(buffer.len()));
    match frame {
        Frame::Over | Frame::Exactly(0) => Ok(0),
        Frame::Exactly(left) | Frame::Pieces { left, .. } => {
            let most = most(*left);
            let count = from.read(&mut buffer[..most])?;
            if count == 0 {
                return Err(ErrorKind::UnexpectedEof.into());
            }
            *left -= count as u64;
            Ok(count)
        }
        Frame::ToTheEnd => match from.read(buffer) {
            // Many servers hang up without a word.
            Err(error) if error.kind() == ErrorKind::UnexpectedEof => {
                *cut = true;
                *frame = Frame::Over;
                Ok(0)
            }
            result => result,
        },
    }
}

fn next_piece(from: &mut impl BufRead, first: bool) -> io::Result<u64> {
    const LONGEST: u64 = 512;
    let mut read = |line: &mut Vec<u8>| -> io::Result<()> {
        line.clear();
        from.by_ref().take(LONGEST).read_until(b'\n', line)?;
        if line.last() != Some(&b'\n') {
            return Err(Trouble::Lost.into());
        }
        Ok(())
    };
    let mut line = Vec::new();
    let bad = || io::Error::from(Trouble::Nonsense("its pieces do not fit together"));
    if !first {
        read(&mut line)?;
        if !line.trim_ascii().is_empty() {
            return Err(bad());
        }
    }
    read(&mut line)?;
    let digits = line.split(|&byte| byte == b';').next().unwrap_or_default();
    let digits = std::str::from_utf8(digits.trim_ascii()).map_err(|_| bad())?;
    if digits.starts_with('+') {
        return Err(bad());
    }
    u64::from_str_radix(digits, 16).map_err(|_| bad())
}

pub enum Body {
    Plain(Box<Plain>),
    Packed(Box<MultiGzDecoder<BufReader<Plain>>>),
}

impl Body {
    /// All of it, but not more than `most`. Also tells whether there is more.
    pub fn read_all(&mut self, most: u64) -> Result<(Vec<u8>, bool)> {
        let mut all = Vec::new();
        self.by_ref().take(most + 1).read_to_end(&mut all)?;
        let more = all.len() as u64 > most;
        all.truncate(most as usize);
        Ok((all, more))
    }

    /// Whether the connection ended without saying that this is all.
    pub fn is_cut(&self) -> bool {
        match self {
            Self::Plain(plain) => plain.cut,
            Self::Packed(packed) => packed.get_ref().get_ref().cut,
        }
    }
}

impl Read for Body {
    fn read(&mut self, buffer: &mut [u8]) -> io::Result<usize> {
        match self {
            Self::Plain(plain) => plain.read(buffer),
            Self::Packed(packed) => packed.read(buffer),
        }
    }
}

#[cfg(test)]
pub(crate) mod tests;
