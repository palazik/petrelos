// SPDX-License-Identifier: GPL-3.0-or-later
//! The time from the internet (SNTP, RFC 4330). The phone's own clock cannot be set and counts from an
//! unknown start, so only the kernel's clock is set, in memory.
//!
//! The answer is not signed: whoever controls the network can give a wrong time. Nothing may trust it.

use std::io;
use std::net::{SocketAddr, ToSocketAddrs, UdpSocket};
use std::os::fd::OwnedFd;
use std::sync::Arc;
use std::sync::mpsc::{self, Receiver, TryRecvError};
use std::thread;
use std::time::{Duration, Instant, SystemTime, UNIX_EPOCH};

use rustix::rand::{GetRandomFlags, getrandom};
use rustix::time::{ClockId, Timespec, clock_settime};

const SERVERS: [&str; 2] = ["time.cloudflare.com:123", "time.google.com:123"];
/// From 1900, where NTP begins, to 1970.
const TO_1970: u64 = 2_208_988_800;
/// 2026-12-01. No time before this can be right.
const EARLIEST: u64 = 1_796_083_200;
const LIMIT: Duration = Duration::from_secs(3);
/// Smaller differences are left alone.
const CLOSE: Duration = Duration::from_millis(500);
const DAY: Duration = Duration::from_secs(24 * 3600);

/// Asks when Wi-Fi is up, and once a day after that.
pub struct Clock {
    due: Duration,
    failures: u32,
    /// Tells whether it worked.
    running: Option<Receiver<bool>>,
    /// Whether the clock was right at least once since the start, as far as the internet says.
    pub known: bool,
    /// Wakes the thread that calls `tick` when there is an answer.
    bell: Arc<OwnedFd>,
}

impl Clock {
    pub fn new(bell: OwnedFd) -> Self {
        Self {
            due: Duration::ZERO,
            failures: 0,
            running: None,
            known: false,
            bell: Arc::new(bell),
        }
    }

    /// To be called now and then while there is a connection.
    pub fn tick(&mut self, now: Duration) {
        let result = match self.running.as_ref().map(Receiver::try_recv) {
            None | Some(Err(TryRecvError::Empty)) => None,
            Some(result) => Some(result == Ok(true)),
        };
        if let Some(worked) = result {
            self.running = None;
            if worked {
                (self.due, self.failures) = (now + DAY, 0);
                self.known = true;
            } else {
                // 15 s, 30 s, and so on up to about an hour.
                self.due = now + Duration::from_secs(15 << self.failures.min(8));
                self.failures += 1;
            }
        }
        if self.running.is_none() && now >= self.due {
            // Looking up a name can take long.
            let thread = thread::Builder::new().name("time".into());
            let bell = Arc::clone(&self.bell);
            let (tell, running) = mpsc::channel();
            let started = thread.spawn(move || {
                // Nobody waits for it any more if Wi-Fi was stopped.
                let _ = tell.send(set().is_ok());
                crate::signal(&bell);
            });
            self.running = started.is_ok().then_some(running);
            self.due = now + LIMIT;
        }
    }
}

/// Sets the kernel's clock.
fn set() -> io::Result<()> {
    let asked = ask_any();
    let (time, server) = asked.inspect_err(|error| eprintln!("time: {error}"))?;
    let here = SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .unwrap_or_default();
    if here.abs_diff(time) < CLOSE {
        return Ok(());
    }
    let new = Timespec {
        tv_sec: time.as_secs().cast_signed(),
        tv_nsec: time.subsec_nanos().into(),
    };
    let set = clock_settime(ClockId::Realtime, new);
    set.inspect_err(|error| eprintln!("time: the clock cannot be set: {error}"))?;
    let off = here.abs_diff(time).as_secs_f64();
    eprintln!("time: set by {server}, it was {off:.1} s off");
    Ok(())
}

/// The time since 1970, and who said so.
pub fn ask_any() -> io::Result<(Duration, &'static str)> {
    let mut last = None;
    for server in SERVERS {
        let answer = server.to_socket_addrs().and_then(|mut places| {
            // The connection has an IPv4 address only.
            let place = places.find(SocketAddr::is_ipv4);
            ask(place.ok_or(io::ErrorKind::NotFound)?)
        });
        match answer {
            Ok(time) => return Ok((time, server)),
            Err(error) => last = Some(io::Error::other(format!("{server}: {error}"))),
        }
    }
    Err(last.expect("there are servers"))
}

fn ask(server: SocketAddr) -> io::Result<Duration> {
    let socket = UdpSocket::bind(("0.0.0.0", 0))?;
    // Then the kernel drops what others send.
    socket.connect(server)?;
    socket.set_read_timeout(Some(LIMIT))?;
    let mut question = [0; 48];
    question[0] = 0x23; // version 4, a client
    // The server only repeats this. Our own time in here would tell more than it needs to know.
    getrandom(&mut question[40..], GetRandomFlags::empty())?;
    let start = Instant::now();
    socket.send(&question)?;
    let mut answer = [0; 128];
    let length = socket.recv(&mut answer)?;
    let way = start.elapsed();
    let time = read(&answer[..length], &question[40..])?;
    Ok(time + way / 2)
}

fn read(answer: &[u8], mark: &[u8]) -> io::Result<Duration> {
    let bad = |what: &str| Err(io::Error::other(format!("a useless answer: {what}")));
    if answer.len() < 48 || answer[0] & 7 != 4 || &answer[24..32] != mark {
        return bad("not to this question");
    }
    // The server's own clock is not set, or it wants to be left alone.
    if answer[0] >> 6 == 3 || !(1..=15).contains(&answer[1]) {
        return bad("no time");
    }
    let part = |at: usize| {
        let bytes = answer[at..at + 4].try_into().expect("four bytes");
        u64::from(u32::from_be_bytes(bytes))
    };
    let mut seconds = part(40);
    // The count begins again in 2036. As in RFC 4330, the first bit tells which one it is.
    if seconds < 1 << 31 {
        seconds += 1 << 32;
    }
    let seconds = seconds.saturating_sub(TO_1970);
    if seconds < EARLIEST {
        return bad("long ago");
    }
    let nanoseconds = (part(44) * 1_000_000_000) >> 32;
    Ok(Duration::new(seconds, nanoseconds as u32))
}

#[cfg(test)]
mod tests {
    use super::*;

    const MARK: [u8; 8] = [1, 2, 3, 4, 5, 6, 7, 8];

    fn answer(seconds: u32) -> [u8; 48] {
        let mut answer = [0; 48];
        answer[..2].copy_from_slice(&[0x24, 2]);
        answer[24..32].copy_from_slice(&MARK);
        answer[40..44].copy_from_slice(&seconds.to_be_bytes());
        answer[44] = 0x80; // half a second
        answer
    }

    fn since_1900(seconds: u64) -> u32 {
        ((seconds + TO_1970) % (1 << 32)) as u32
    }

    #[test]
    fn reads_the_time() {
        for seconds in [EARLIEST, 1_900_000_000, 2_085_978_496, 2_500_000_000] {
            let time = read(&answer(since_1900(seconds)), &MARK).unwrap();
            assert_eq!(time, Duration::from_millis(seconds * 1000 + 500));
        }
    }

    #[test]
    fn refuses_useless_answers() {
        let good = answer(since_1900(EARLIEST));
        assert!(read(&good, &[0; 8]).is_err(), "another question");
        assert!(read(&good[..47], &MARK).is_err());
        assert!(read(&answer(since_1900(1_000_000_000)), &MARK).is_err());
        assert!(read(&answer(0x8000_0000), &MARK).is_err());
        for (at, value) in [(0, 0x23), (0, 0xe4), (1, 0), (1, 16)] {
            let mut wrong = good;
            wrong[at] = value;
            assert!(read(&wrong, &MARK).is_err(), "{at} {value}");
        }
    }

    #[test]
    fn asks_a_server() {
        let server = UdpSocket::bind("127.0.0.1:0").unwrap();
        let place = server.local_addr().unwrap();
        let serving = thread::spawn(move || {
            let mut question = [0; 100];
            let (length, from) = server.recv_from(&mut question).unwrap();
            assert_eq!((length, question[0]), (48, 0x23));
            assert!(question[1..40].iter().all(|&byte| byte == 0));
            let mut answer = answer(since_1900(1_900_000_000));
            answer[24..32].copy_from_slice(&question[40..48]);
            server.send_to(&answer, from).unwrap();
        });
        let time = ask(place).unwrap();
        serving.join().unwrap();
        assert_eq!(time.as_secs(), 1_900_000_000);
    }
}
