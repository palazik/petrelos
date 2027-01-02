// SPDX-License-Identifier: GPL-3.0-or-later
//! Connections for Android apps. An app's own process has none: it asks, and here is what answers.
//! Each connection has a thread, which also does the encryption, so that an app cannot leave out the
//! check of who is on the other side.

use std::collections::HashMap;
use std::io::{self, ErrorKind, Read, Write};
use std::net::{IpAddr, Shutdown, SocketAddr, TcpStream};
use std::os::fd::OwnedFd;
use std::sync::Arc;
use std::sync::atomic::{AtomicBool, AtomicUsize, Ordering};
use std::sync::mpsc::{Receiver, Sender, TryRecvError, channel};
use std::thread;
use std::time::{Duration, Instant};

use petrel_android::{Lines, NET_WINDOW, NetAsk, NetFailure, NetNews, Tell};
use rustix::event::{EventfdFlags, PollFd, PollFlags, eventfd, poll};
use rustls::pki_types::ServerName;
use rustls::{ClientConfig, ClientConnection, ProtocolVersion};

use crate::http::{Stop, look_up, wait_for_time};
use crate::trouble::Trouble;

/// One app may have so many threads here, those that end included.
const MOST: usize = 96;
/// How long the question for a name may take.
const FIND_TIME: Duration = Duration::from_secs(20);
/// The most that one message to an app has.
const PART: usize = 64 << 10;

pub struct AppLines {
    tls: Arc<ClientConfig>,
    clock: Arc<AtomicBool>,
    tell: Tell,
    links: HashMap<u32, Link>,
    threads: Arc<AtomicUsize>,
    /// Apps may call this phone itself. Only tests do.
    own: bool,
}

/// The way to the thread of a connection. The thread ends with it.
struct Link {
    say: Sender<NetAsk>,
    bell: Arc<OwnedFd>,
}

impl Link {
    fn ring(&self) {
        // It fails only if it rings already.
        let _ = rustix::io::write(&*self.bell, &1_u64.to_ne_bytes());
    }
}

impl Drop for AppLines {
    fn drop(&mut self) {
        self.links.drain().for_each(|(_, link)| close(link));
    }
}

fn close(link: Link) {
    let Link { say, bell } = link;
    drop(say);
    let _ = rustix::io::write(&*bell, &1_u64.to_ne_bytes());
}

/// Counts a thread for as long as it runs.
struct Counted(Arc<AtomicUsize>);

impl Drop for Counted {
    fn drop(&mut self) {
        self.0.fetch_sub(1, Ordering::Relaxed);
    }
}

fn failed(line: u32, why: NetFailure, text: impl ToString) -> NetNews {
    let text = text.to_string();
    NetNews::Failed { line, why, text }
}

impl AppLines {
    pub(crate) fn new(tls: Arc<ClientConfig>, clock: Arc<AtomicBool>, tell: Tell) -> Self {
        Self {
            tls,
            clock,
            tell,
            links: HashMap::new(),
            threads: Arc::default(),
            own: false,
        }
    }

    /// Runs something in a thread of its own, if there are not too many already.
    fn start(&self, line: u32, work: impl FnOnce() + Send + 'static) {
        let counted = Counted(Arc::clone(&self.threads));
        let count = self.threads.fetch_add(1, Ordering::Relaxed);
        let thread = thread::Builder::new().name("app net".into());
        let started = count < MOST
            && thread
                .spawn(move || {
                    let _counted = counted;
                    work();
                })
                .is_ok();
        if !started {
            (self.tell)(failed(line, NetFailure::Lost, "Too many open files"));
        }
    }

    fn find(&self, line: u32, name: String) {
        let tell = Arc::clone(&self.tell);
        self.start(line, move || {
            let until = Instant::now() + FIND_TIME;
            let found = look_up(&name, 0, &Stop::default(), until);
            tell(match found {
                Ok(mut found) => {
                    // The phone's Wi-Fi has only the old kind of address.
                    found.sort_by_key(SocketAddr::is_ipv6);
                    let mut addresses: Vec<String> = Vec::new();
                    for place in found {
                        let address = place.ip().to_string();
                        if !addresses.contains(&address) {
                            addresses.push(address);
                        }
                    }
                    NetNews::Found { line, addresses }
                }
                Err(trouble) => failed(line, NetFailure::NoName, trouble),
            });
        });
    }

    fn open(&mut self, line: u32, address: &str, port: u16, millis: u32) {
        let place = match address.parse::<IpAddr>() {
            Ok(address) if self.own || !is_this_phone(address) => SocketAddr::new(address, port),
            _ => {
                let why = "Connection refused: apps cannot call the phone itself";
                (self.tell)(failed(line, NetFailure::Refused, why));
                return;
            }
        };
        let bell = match eventfd(0, EventfdFlags::CLOEXEC | EventfdFlags::NONBLOCK) {
            Ok(bell) => Arc::new(bell),
            Err(error) => {
                (self.tell)(failed(line, NetFailure::Lost, error));
                return;
            }
        };
        let (say, said) = channel();
        let time = Duration::from_millis(u64::from(millis.clamp(1, 120_000)));
        let mut talk = Talk {
            line,
            said,
            bell: Arc::clone(&bell),
            tell: Arc::clone(&self.tell),
            tls: Arc::clone(&self.tls),
            clock: Arc::clone(&self.clock),
            pending: Vec::new(),
            room: NET_WINDOW,
            done: false,
            ended: false,
        };
        let own = self.own;
        self.start(line, move || {
            let result = connect(place, time, own).and_then(|socket| talk.run(socket));
            if let Err((why, text)) = result {
                (talk.tell)(failed(line, why, text));
            }
        });
        // One with the same number has to go.
        if let Some(old) = self.links.insert(line, Link { say, bell }) {
            close(old);
        }
    }
}

impl Lines for AppLines {
    fn ask(&mut self, ask: NetAsk) {
        let line = match ask {
            NetAsk::Find { line, name } => return self.find(line, name),
            NetAsk::Open {
                line,
                address,
                port,
                millis,
            } => return self.open(line, &address, port, millis),
            NetAsk::Close { line } => {
                if let Some(link) = self.links.remove(&line) {
                    close(link);
                }
                return;
            }
            NetAsk::Secure { line, .. }
            | NetAsk::Send { line, .. }
            | NetAsk::Took { line, .. }
            | NetAsk::Done { line } => line,
        };
        if let Some(link) = self.links.get(&line) {
            // If the thread has ended, the app knows why.
            let _ = link.say.send(ask);
            link.ring();
        }
    }
}

/// Addresses that lead back to this phone, or to everybody at once.
fn is_this_phone(address: IpAddr) -> bool {
    let address = address.to_canonical();
    let all = IpAddr::from([255, 255, 255, 255]);
    address.is_loopback() || address.is_unspecified() || address.is_multicast() || address == all
}

type Why = (NetFailure, String);

fn why(error: io::Error) -> Why {
    let kind = match error.kind() {
        ErrorKind::ConnectionRefused
        | ErrorKind::HostUnreachable
        | ErrorKind::NetworkUnreachable
        | ErrorKind::NetworkDown => NetFailure::Refused,
        ErrorKind::TimedOut | ErrorKind::WouldBlock => NetFailure::TooSlow,
        _ => NetFailure::Lost,
    };
    (kind, error.to_string())
}

fn connect(place: SocketAddr, time: Duration, own: bool) -> Result<TcpStream, Why> {
    let socket = TcpStream::connect_timeout(&place, time).map_err(why)?;
    // The phone has other addresses than those that everybody knows.
    let here = socket.local_addr().map_err(why)?.ip();
    if here == place.ip() && !own {
        let text = "Connection refused: apps cannot call the phone itself";
        return Err((NetFailure::Refused, text.to_owned()));
    }
    let _ = socket.set_nodelay(true);
    socket.set_nonblocking(true).map_err(why)?;
    Ok(socket)
}

/// One connection, from its beginning to its end.
struct Talk {
    line: u32,
    said: Receiver<NetAsk>,
    bell: Arc<OwnedFd>,
    tell: Tell,
    tls: Arc<ClientConfig>,
    clock: Arc<AtomicBool>,
    /// What the app wants to send and what has not gone yet.
    pending: Vec<u8>,
    /// How much more the app has room for.
    room: usize,
    /// The app sends nothing more, and neither does the other side.
    done: bool,
    ended: bool,
}

/// Encryption, and whether it was agreed on.
struct Safe {
    talk: ClientConnection,
    told: bool,
}

/// Something that would have to wait has done nothing.
fn now(result: io::Result<usize>) -> io::Result<Option<usize>> {
    match result {
        Ok(count) => Ok(Some(count)),
        Err(error) if matches!(error.kind(), ErrorKind::WouldBlock | ErrorKind::Interrupted) => {
            Ok(None)
        }
        Err(error) => Err(error),
    }
}

impl Talk {
    fn run(&mut self, mut socket: TcpStream) -> Result<(), Why> {
        let line = self.line;
        let port = socket.local_addr().map_err(why)?.port();
        (self.tell)(NetNews::Opened { line, port });
        let mut safe: Option<Safe> = None;
        let mut buffer = vec![0; PART];
        let mut shut = false;
        loop {
            loop {
                match self.said.try_recv() {
                    Ok(NetAsk::Secure { name, .. }) if safe.is_none() => {
                        safe = Some(self.greet(name)?);
                    }
                    // More than it may have on its way.
                    Ok(NetAsk::Send { bytes, .. }) => {
                        if self.pending.len() + bytes.len() > 2 * NET_WINDOW {
                            return Err((NetFailure::Lost, "too much at once".to_owned()));
                        }
                        self.pending.extend(bytes);
                    }
                    Ok(NetAsk::Took { count, .. }) => {
                        self.room = (self.room + count as usize).min(NET_WINDOW);
                    }
                    Ok(NetAsk::Done { .. }) => self.done = true,
                    Ok(_) => {}
                    Err(TryRecvError::Empty) => break,
                    // The app has closed it.
                    Err(TryRecvError::Disconnected) => {
                        if let Some(safe) = &mut safe {
                            safe.talk.send_close_notify();
                            let _ = safe.talk.write_tls(&mut socket);
                        }
                        return Ok(());
                    }
                }
            }
            match &mut safe {
                Some(safe) => self.move_safe(safe, &mut socket, &mut buffer)?,
                None => self.move_open(&mut socket, &mut buffer)?,
            }
            let all_gone = self.pending.is_empty();
            let wants = match &mut safe {
                Some(safe) => safe.talk.wants_write(),
                None => !all_gone,
            };
            if self.done && all_gone && !wants && !shut {
                shut = true;
                let _ = socket.shutdown(Shutdown::Write);
            }
            let greets = safe.as_ref().is_some_and(|safe| safe.talk.is_handshaking());
            let mut flags = PollFlags::empty();
            flags.set(PollFlags::IN, !self.ended && (self.room > 0 || greets));
            flags.set(PollFlags::OUT, wants);
            let mut sources = [
                PollFd::new(&*self.bell, PollFlags::IN),
                PollFd::new(&socket, flags),
            ];
            // A connection that is gone says so again and again, whatever it was asked.
            let count = if flags.is_empty() { 1 } else { 2 };
            match poll(&mut sources[..count], None) {
                Ok(_) | Err(rustix::io::Errno::INTR) => {}
                Err(error) => return Err(why(error.into())),
            }
            let _ = rustix::io::read(&*self.bell, &mut [0_u8; 8]);
        }
    }

    fn greet(&self, name: String) -> Result<Safe, Why> {
        // Certificates are only good at their time.
        let _ = wait_for_time(&self.clock, &Stop::default());
        let insecure = |text: String| (NetFailure::Insecure, text);
        let name = ServerName::try_from(name).map_err(|error| insecure(error.to_string()))?;
        let talk = ClientConnection::new(Arc::clone(&self.tls), name);
        let talk = talk.map_err(|error| insecure(Trouble::from(error).to_string()))?;
        Ok(Safe { talk, told: false })
    }

    fn sent(&mut self, count: usize) {
        self.pending.drain(..count);
        if count > 0 {
            let (line, count) = (self.line, count as u32);
            (self.tell)(NetNews::Sent { line, count });
        }
    }

    /// Passes on what came. True if the other side sends nothing more.
    fn heard(&mut self, part: &[u8]) {
        let line = self.line;
        if part.is_empty() {
            self.ended = true;
            (self.tell)(NetNews::End { line });
            return;
        }
        self.room -= part.len();
        let bytes = part.to_vec();
        (self.tell)(NetNews::Data { line, bytes });
    }

    fn move_open(&mut self, socket: &mut TcpStream, buffer: &mut [u8]) -> Result<(), Why> {
        while !self.pending.is_empty() {
            let Some(count) = now(socket.write(&self.pending)).map_err(why)? else {
                break;
            };
            self.sent(count);
        }
        while !self.ended && self.room > 0 {
            let most = self.room.min(buffer.len());
            let Some(count) = now(socket.read(&mut buffer[..most])).map_err(why)? else {
                break;
            };
            self.heard(&buffer[..count]);
        }
        Ok(())
    }

    fn move_safe(
        &mut self,
        safe: &mut Safe,
        socket: &mut TcpStream,
        buffer: &mut [u8],
    ) -> Result<(), Why> {
        let talk = &mut safe.talk;
        loop {
            let mut moved = false;
            if !self.pending.is_empty() && !talk.is_handshaking() {
                let count = talk.writer().write(&self.pending).map_err(why)?;
                self.sent(count);
                moved |= count > 0;
            }
            if self.done && self.pending.is_empty() && !talk.is_handshaking() {
                talk.send_close_notify();
            }
            while talk.wants_write() {
                match now(talk.write_tls(socket)).map_err(why)? {
                    Some(count) => moved |= count > 0,
                    None => break,
                }
            }
            if !self.ended && talk.wants_read() && (self.room > 0 || talk.is_handshaking()) {
                match now(talk.read_tls(socket)).map_err(why)? {
                    Some(0) if talk.is_handshaking() => {
                        let text = "Connection closed by peer".to_owned();
                        return Err((NetFailure::Insecure, text));
                    }
                    Some(_) => moved = true,
                    None => {}
                }
                if let Err(error) = talk.process_new_packets() {
                    // The other side is told why, if it still listens.
                    let _ = talk.write_tls(socket);
                    let text = Trouble::from(error).to_string();
                    return Err((NetFailure::Insecure, text));
                }
            }
            if !safe.told && !talk.is_handshaking() {
                safe.told = true;
                let protocol = match talk.protocol_version() {
                    Some(ProtocolVersion::TLSv1_3) => "TLSv1.3",
                    _ => "TLSv1.2",
                };
                let cipher = talk.negotiated_cipher_suite();
                let cipher = cipher.map(|suite| format!("{:?}", suite.suite()));
                let cipher = cipher.unwrap_or_default();
                let certificates = talk.peer_certificates().unwrap_or_default();
                (self.tell)(NetNews::Secured {
                    line: self.line,
                    protocol: protocol.to_owned(),
                    // The library's name has one thing that the standard's has not.
                    cipher: cipher.replace("TLS13_", "TLS_"),
                    certificates: certificates.iter().map(|one| one.to_vec()).collect(),
                });
            }
            while !self.ended && self.room > 0 {
                let most = self.room.min(buffer.len());
                let Some(count) = now(talk.reader().read(&mut buffer[..most])).map_err(why)? else {
                    break;
                };
                self.heard(&buffer[..count]);
                moved = true;
            }
            if !moved {
                return Ok(());
            }
        }
    }
}

#[cfg(test)]
mod tests;
