// SPDX-License-Identifier: GPL-3.0-or-later
//! The thread that does everything. It sleeps until a socket, a command or its clock wakes it.

use std::io;
use std::net::{Ipv4Addr, SocketAddrV4, UdpSocket};
use std::os::fd::{AsFd, OwnedFd};
use std::sync::mpsc::{Receiver, TryRecvError};
use std::time::Duration;

use rustix::event::{PollFd, PollFlags, poll};
use rustix::io::Errno;
use rustix::rand::{GetRandomFlags, getrandom};
use rustix::time::{
    ClockId, Itimerspec, TimerfdClockId, TimerfdFlags, TimerfdTimerFlags, Timespec, clock_gettime,
    timerfd_create, timerfd_settime,
};
use zeroize::Zeroizing;

use crate::crypto::{self, Secret};
use crate::dhcp::{self, Client};
use crate::elements::{self, Bss, bars, shown};
use crate::handshake::{Refused, Step, Supplicant};
use crate::netlink::Netlink;
use crate::nl80211::{Event, Radio};
use crate::route::{self, Interface, Resolver, Routes};
use crate::sys;
use crate::time::Clock;
use crate::{Command, Link, Network, Problem, Security, Shared, State};

pub const INTERFACE: &str = "wlan0";

const SCAN_TIME: Duration = Duration::from_secs(15);
const ASSOCIATION_TIME: Duration = Duration::from_secs(12);
const HANDSHAKE_TIME: Duration = Duration::from_secs(10);
const ADDRESS_TIME: Duration = Duration::from_secs(20);
const SIGNAL_PAUSE: Duration = Duration::from_secs(15);
/// The kernel forgets access points after 30 seconds. To connect they must have been heard lately.
const FRESH: Duration = Duration::from_secs(15);
/// So often a network is tried before a problem is shown.
const TRIES: u32 = 3;

/// Since the start of the phone, sleep included: leases go on while it sleeps.
pub fn now() -> Duration {
    let now = clock_gettime(ClockId::Boottime);
    Duration::new(now.tv_sec.unsigned_abs(), now.tv_nsec.unsigned_abs() as u32)
}

fn random(bytes: &mut [u8; 32]) {
    // For 32 bytes it can only wait, not fail, and only before the kernel has collected enough.
    let got = getrandom(&mut bytes[..], GetRandomFlags::empty());
    assert_eq!(got, Ok(32), "no random numbers");
}

/// An address nobody else has, marked as made up: the second digit says so, and that it is one device.
fn made_up_address() -> [u8; 6] {
    let mut bytes = [0; 32];
    random(&mut bytes);
    let mut address = [0; 6];
    address.copy_from_slice(&bytes[..6]);
    address[0] = address[0] & !0b11 | 0b10;
    address
}

/// The network that the user wants.
struct Target {
    ssid: Vec<u8>,
    name: String,
    /// None for an open network.
    key: Option<Secret<32>>,
    /// It has worked, so the password is right and it is worth trying on.
    joined: bool,
    failures: u32,
    /// How often in a row it looked like a wrong password.
    refusals: u32,
}

/// What to do after a failure.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
enum Next {
    /// Without a word to the user.
    Again,
    TellAndAgain,
    GiveUp,
}

impl Target {
    fn failed(&mut self, problem: &Problem) -> Next {
        self.failures += 1;
        let wrong = *problem == Problem::WrongPassword;
        self.refusals = if wrong { self.refusals + 1 } else { 0 };
        let enough = self.failures >= TRIES;
        let hopeless = match problem {
            // Bad reception can look like it, so a password that was right gets more chances.
            Problem::WrongPassword => !self.joined || self.refusals >= TRIES,
            Problem::NoAddress => !self.joined,
            _ => enough && !self.joined,
        };
        match (hopeless, enough) {
            (true, _) => Next::GiveUp,
            (false, true) => Next::TellAndAgain,
            (false, false) => Next::Again,
        }
    }
}

enum Phase {
    /// Nothing to do, or not possible now.
    Idle,
    Pause(Duration),
    /// Waits for the end of the scan.
    Seeking,
    Connected(Box<Connection>),
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
enum Stage {
    Associating,
    Keys,
    Address,
    Online,
}

struct Connection {
    bss: Bss,
    stage: Stage,
    /// When the stage must be over. Online: when to look at the signal.
    until: Duration,
    /// Packets that arrive before the driver says that it is connected wait in here.
    eapol: Option<OwnedFd>,
    supplicant: Option<Supplicant>,
    client: Client,
    /// Without an address.
    raw: Option<OwnedFd>,
    /// With an address.
    udp: Option<UdpSocket>,
    address: Option<Ipv4Addr>,
    /// Hundredths of a dBm.
    signal: i32,
}

struct Worker {
    routes: Routes,
    links: Netlink,
    resolver: Resolver,
    radio: Option<Radio>,
    interface: u32,
    hardware: [u8; 6],
    /// Ours, new at every start of the phone: there is no storage to keep one in.
    address: [u8; 6],
    on: bool,
    up: bool,
    /// Switching it on failed.
    retry: Option<(Duration, u32)>,
    /// When a running scan is given up.
    scan: Option<Duration>,
    scan_wanted: bool,
    found: Vec<Bss>,
    /// When that was. None if it is not to be relied on.
    found_at: Option<Duration>,
    target: Option<Target>,
    clock: Clock,
    phase: Phase,
    link: Link,
}

pub fn run(shared: &Shared, commands: &Receiver<Command>) -> io::Result<()> {
    let flags = TimerfdFlags::CLOEXEC | TimerfdFlags::NONBLOCK;
    let timer = timerfd_create(TimerfdClockId::Boottime, flags)?;
    let mut worker = Worker {
        routes: Routes::open()?,
        links: route::link_events()?,
        resolver: Resolver::default(),
        radio: None,
        interface: 0,
        hardware: [0; 6],
        address: made_up_address(),
        on: false,
        up: false,
        retry: None,
        scan: None,
        scan_wanted: false,
        found: Vec::new(),
        found_at: None,
        target: None,
        clock: Clock::new(shared.wake.try_clone()?),
        phase: Phase::Idle,
        link: Link::None,
    };
    worker.look_at_interface();
    loop {
        loop {
            match commands.try_recv() {
                Ok(command) => worker.obey(command),
                Err(TryRecvError::Empty) => break,
                Err(TryRecvError::Disconnected) => {
                    worker.disconnect(true);
                    return Ok(());
                }
            }
        }
        worker.work();
        shared.publish(worker.state());

        let next = worker.next().map_or(Timespec::default(), |next| Timespec {
            // 0 would switch the timer off.
            tv_sec: next.as_secs().try_into().unwrap_or(i64::MAX),
            tv_nsec: next.subsec_nanos().max(1).into(),
        });
        let value = Itimerspec {
            it_interval: Timespec::default(),
            it_value: next,
        };
        timerfd_settime(&timer, TimerfdTimerFlags::ABSTIME, &value)?;
        worker.wait(&shared.wake, &timer)?;
        crate::clear(&shared.wake);
        crate::clear(&timer);
    }
}

impl Worker {
    fn state(&self) -> State {
        State {
            present: self.radio.is_some(),
            on: self.on,
            scanning: self.scan.is_some(),
            networks: networks(&self.found),
            link: self.link.clone(),
            timed: self.clock.known,
        }
    }

    fn wait(&self, wake: &OwnedFd, timer: &OwnedFd) -> io::Result<()> {
        let mut fds = vec![wake.as_fd(), timer.as_fd(), self.links.as_fd()];
        fds.extend(self.radio.as_ref().map(|radio| radio.events.as_fd()));
        if let Phase::Connected(connection) = &self.phase {
            if connection.stage != Stage::Associating {
                fds.extend(connection.eapol.as_ref().map(AsFd::as_fd));
            }
            fds.extend(connection.raw.as_ref().map(AsFd::as_fd));
            fds.extend(connection.udp.as_ref().map(AsFd::as_fd));
        }
        let mut fds: Vec<_> = fds
            .into_iter()
            .map(|fd| PollFd::from_borrowed_fd(fd, PollFlags::IN))
            .collect();
        match poll(&mut fds, None) {
            Ok(_) | Err(Errno::INTR) => Ok(()),
            Err(error) => Err(error.into()),
        }
    }

    /// When something is to be done even if nothing happens.
    fn next(&self) -> Option<Duration> {
        let mut times = [self.retry.map(|(time, _)| time), self.scan].to_vec();
        match &self.phase {
            Phase::Idle | Phase::Seeking => {}
            Phase::Pause(until) => times.push(Some(*until)),
            Phase::Connected(connection) => {
                times.push(Some(connection.until));
                if connection.stage >= Stage::Address {
                    times
                        .push(Some(connection.client.next()).filter(|time| *time != Duration::MAX));
                }
            }
        }
        times.into_iter().flatten().min()
    }

    fn obey(&mut self, command: Command) {
        match command {
            Command::On(on) if on == self.on => {}
            Command::On(true) => {
                self.on = true;
                self.look_at_interface();
            }
            Command::On(false) => {
                self.disconnect(true);
                self.on = false;
                self.halt();
                self.link = Link::None;
                if self.radio.is_some()
                    && let Err(error) = self.routes.set_up(self.interface, false)
                {
                    eprintln!("wifi: cannot switch it off: {error}");
                }
            }
            Command::Scan => self.scan_wanted = true,
            Command::Join { name, password } => self.join(name, password.map(Zeroizing::new)),
            Command::Leave => {
                self.disconnect(true);
                self.target = None;
                self.link = Link::None;
            }
        }
    }

    fn join(&mut self, name: String, password: Option<Zeroizing<String>>) {
        self.disconnect(true);
        self.target = None;
        let same = self.found.iter().find(|bss| shown(&bss.ssid) == name);
        let ssid = same.map_or(name.as_bytes(), |bss| &bss.ssid).to_vec();
        if ssid.is_empty() || ssid.len() > 32 {
            let problem = Problem::Failed("no network can have this name".into());
            self.link = Link::Problem { name, problem };
            return;
        }
        let key = match password {
            None => None,
            Some(password) => match crypto::pairwise_master_key(&password, &ssid) {
                Some(key) => Some(key),
                None => {
                    let problem = Problem::WrongPassword;
                    self.link = Link::Problem { name, problem };
                    return;
                }
            },
        };
        self.link = Link::Joining(name.clone());
        self.target = Some(Target {
            ssid,
            name,
            key,
            joined: false,
            failures: 0,
            refusals: 0,
        });
        if self.up {
            self.phase = Phase::Pause(now());
        }
    }

    /// The device is gone or off.
    fn halt(&mut self) {
        self.phase = Phase::Idle;
        self.up = false;
        self.scan = None;
        self.scan_wanted = false;
        self.retry = None;
        self.found.clear();
    }

    /// Notices when the device appears or vanishes, and keeps it switched on.
    fn look_at_interface(&mut self) {
        let interface = self.routes.interface(INTERFACE);
        if self.radio.is_some() && interface.is_none_or(|now| now.index != self.interface) {
            self.disconnect(false);
            self.halt();
            self.radio = None;
            self.waiting();
        }
        let Some(interface) = interface else {
            return;
        };
        if self.radio.is_none() {
            match Radio::open(interface.index) {
                Ok(radio) => self.radio = Some(radio),
                Err(error) => return self.try_again("no answer from the driver", &error),
            }
            self.interface = interface.index;
        }
        self.hardware = interface.address;
        if !self.on || (interface.up && self.up) {
            return;
        }
        if self.up {
            // Somebody else switched it off.
            self.disconnect(false);
            self.up = false;
            self.waiting();
        }
        if let Err(error) = self.switch_on(&interface) {
            return self.try_again("cannot switch it on", &error);
        }
        // Whatever a program that died has left.
        if let Err(error) = self.routes.remove_addresses(self.interface) {
            eprintln!("wifi: old addresses stay: {error}");
        }
        // Drivers may choose the address only when they start.
        if let Some(now) = self.routes.interface(INTERFACE) {
            self.hardware = now.address;
        }
        self.up = true;
        self.retry = None;
        if self.target.is_some() {
            self.phase = Phase::Pause(now());
        } else {
            self.scan_wanted = true;
        }
    }

    /// Under our own address: the driver's is the same on every phone, or follows its owner around.
    fn switch_on(&mut self, interface: &Interface) -> io::Result<()> {
        if interface.address != self.address {
            if interface.up {
                self.routes.set_up(self.interface, false)?;
            }
            let set =
                |routes: &mut Routes| routes.set_hardware_address(self.interface, self.address);
            if set(&mut self.routes).is_err() {
                // Some drivers only listen while their chip is awake, and going off again leaves it
                // awake for a while.
                self.routes.set_up(self.interface, true)?;
                self.routes.set_up(self.interface, false)?;
                if let Err(error) = set(&mut self.routes) {
                    eprintln!("wifi: the driver keeps its own address: {error}");
                }
            }
        }
        self.routes.set_up(self.interface, true)
    }

    fn try_again(&mut self, what: &str, error: &io::Error) {
        let tries = self.retry.map_or(0, |(_, tries)| tries);
        if tries == 0 {
            eprintln!("wifi: {what}: {error}");
        }
        self.retry = Some((now() + pause(tries), tries + 1));
    }

    fn waiting(&mut self) {
        if let Some(target) = &self.target {
            self.link = Link::Joining(target.name.clone());
        }
    }

    /// Looks at everything that may have happened.
    fn work(&mut self) {
        let links = self.links.events();
        let due = self.retry.is_some_and(|(time, _)| now() >= time);
        if due || links.is_err() || links.is_ok_and(|links| !links.is_empty()) {
            self.look_at_interface();
        }
        let events = self.radio.as_mut().map(Radio::events);
        match events {
            None => return,
            Some(Ok(events)) => {
                for event in events {
                    self.happened(event);
                }
            }
            Some(Err(error)) => {
                eprintln!("wifi: events are lost: {error}");
                if matches!(self.phase, Phase::Connected(_)) {
                    self.lost();
                }
            }
        }
        if !self.up {
            return;
        }
        if self.scan.is_some_and(|until| now() >= until) {
            self.scanned();
        }
        if let Phase::Connected(_) = self.phase {
            self.read_eapol();
            self.read_dhcp();
            self.check_time();
        }
        if let Phase::Pause(until) = self.phase
            && now() >= until
        {
            self.phase = Phase::Seeking;
            // Not if somebody has just looked.
            let first = self
                .target
                .as_ref()
                .is_some_and(|target| target.failures == 0);
            if first && self.scan.is_none() && self.candidate().is_ok() {
                self.connect();
            } else {
                self.scan_wanted = true;
            }
        }
        if let Phase::Connected(connection) = &self.phase
            && connection.stage == Stage::Online
        {
            self.clock.tick(now());
        }
        // While it connects, the radio has to stay on one channel.
        let free = match &self.phase {
            Phase::Connected(connection) => connection.stage == Stage::Online,
            _ => true,
        };
        if self.scan_wanted && free {
            self.start_scan();
        }
    }

    fn start_scan(&mut self) {
        self.scan_wanted = false;
        let Some(radio) = self.radio.as_mut().filter(|_| self.scan.is_none()) else {
            return;
        };
        let hidden = match (&self.phase, &self.target) {
            // Everybody can hear the question, so only while it is wanted.
            (Phase::Seeking, Some(target)) => Some(&target.ssid[..]),
            _ => None,
        };
        match radio.scan(hidden) {
            Ok(()) => self.scan = Some(now() + SCAN_TIME),
            // Another scan is running, and its end is good enough.
            Err(error) if error.raw_os_error() == Some(Errno::BUSY.raw_os_error()) => {
                self.scan = Some(now() + SCAN_TIME);
            }
            Err(error) => {
                eprintln!("wifi: cannot scan: {error}");
                if let Phase::Seeking = self.phase {
                    self.fail(Problem::Failed(format!("cannot scan: {error}")));
                }
            }
        }
    }

    fn scanned(&mut self) {
        self.scan = None;
        if let Some(radio) = &mut self.radio {
            match radio.found() {
                Ok(found) => {
                    self.found = found;
                    self.found_at = Some(now());
                }
                Err(error) => eprintln!("wifi: no scan results: {error}"),
            }
        }
        if let Phase::Seeking = self.phase {
            self.connect();
        }
    }

    /// The best access point of the wanted network.
    fn candidate(&self) -> Result<Bss, Problem> {
        let target = self.target.as_ref().ok_or(Problem::NoAnswer)?;
        let wanted = match target.key {
            Some(_) => Security::Personal,
            None => Security::Open,
        };
        let since = self.found_at.ok_or(Problem::NoAnswer)?;
        let since = now().saturating_sub(since);
        let same = || {
            let fresh =
                |bss: &Bss| since + Duration::from_millis(bss.age_milliseconds.into()) < FRESH;
            let same = move |bss: &&Bss| bss.ssid == target.ssid && fresh(bss);
            self.found.iter().filter(same)
        };
        let usable = same().filter(|bss| bss.security == wanted);
        if let Some(best) = usable.max_by_key(|bss| bss.signal) {
            return Ok(best.clone());
        }
        let mut others = same().map(|bss| bss.security);
        Err(match (others.next(), wanted) {
            (None, _) => Problem::NoAnswer,
            (Some(Security::Personal), _) => Problem::WrongPassword, // it needs one
            (Some(Security::Open), _) => {
                Problem::Failed("this network is not protected by a password".into())
            }
            (Some(Security::Unsupported), _) => {
                Problem::Failed("its kind of protection is not supported".into())
            }
        })
    }

    fn connect(&mut self) {
        let bss = match self.candidate() {
            Ok(bss) => bss,
            Err(problem) => return self.fail(problem),
        };
        if let Err(error) = self.try_connect(bss) {
            self.fail(Problem::Failed(format!("cannot connect: {error}")));
        }
    }

    fn try_connect(&mut self, bss: Bss) -> io::Result<()> {
        let radio = self.radio.as_mut().ok_or(io::ErrorKind::NotFound)?;
        let eapol = match bss.protection {
            Some(_) => Some(sys::packets(sys::ETH_EAPOL, self.interface)?),
            None => None,
        };
        radio.connect(&bss)?;
        let mut transaction = [0; 32];
        random(&mut transaction);
        let [a, b, c, d, ..] = transaction;
        let transaction = u32::from_ne_bytes([a, b, c, d]);
        self.phase = Phase::Connected(Box::new(Connection {
            signal: bss.signal,
            bss,
            stage: Stage::Associating,
            until: now() + ASSOCIATION_TIME,
            eapol,
            supplicant: None,
            client: Client::new(self.hardware, transaction, now()),
            raw: None,
            udp: None,
            address: None,
        }));
        Ok(())
    }

    fn happened(&mut self, event: Event) {
        match (event, &mut self.phase) {
            (Event::Scanned | Event::ScanAborted, _) => self.scanned(),
            (Event::Connected { bssid, element }, Phase::Connected(connection))
                if connection.stage == Stage::Associating =>
            {
                if bssid != connection.bss.bssid {
                    return self.fail(Problem::Failed("the driver chose another one".into()));
                }
                let target = self.target.as_ref();
                let key = target.and_then(|target| target.key.clone());
                let theirs = connection.bss.rsn.clone();
                match (connection.bss.protection, key, theirs) {
                    (Some(protection), Some(key), Some(theirs)) => {
                        // The handshake repeats the element of the association, which the driver
                        // may have written anew.
                        let same = |e: &Vec<u8>| elements::protection(&e[2..]) == Some(protection);
                        let ours = element.filter(same);
                        connection.supplicant = Some(Supplicant::new(
                            key,
                            self.hardware,
                            bssid,
                            protection,
                            ours.unwrap_or_else(|| protection.element()),
                            theirs,
                            random,
                        ));
                        connection.stage = Stage::Keys;
                        connection.until = now() + HANDSHAKE_TIME;
                    }
                    (None, None, _) => self.ask_for_address(),
                    _ => self.fail(Problem::Failed("the network has changed".into())),
                }
            }
            (Event::Refused { status }, Phase::Connected(connection))
                if connection.stage == Stage::Associating =>
            {
                self.fail(match status {
                    None => Problem::NoAnswer,
                    Some(status) => Problem::Failed(format!("refused with code {status}")),
                });
            }
            // An event of the connection before this one can still come while it associates.
            (Event::Disconnected { by_ap, reason }, Phase::Connected(connection))
                if connection.stage != Stage::Associating =>
            {
                eprintln!("wifi: disconnected, by the access point: {by_ap}, reason {reason}");
                if connection.stage == Stage::Keys {
                    let replies = connection.replies();
                    // It says nothing about a wrong password, but it breaks off.
                    let wrong = replies >= 2 || by_ap && replies >= 1;
                    self.fail(if wrong {
                        Problem::WrongPassword
                    } else {
                        Problem::NoAnswer
                    });
                } else {
                    self.lost();
                }
            }
            // The driver was given one access point, so this is not expected. The new one wants a
            // handshake of its own.
            (Event::Roamed(_), Phase::Connected(_)) => self.lost(),
            _ => {}
        }
    }

    fn read_eapol(&mut self) {
        let mut buffer = [0; 2048];
        loop {
            let Phase::Connected(connection) = &mut self.phase else {
                return;
            };
            let (Some(eapol), Some(supplicant), Some(radio)) = (
                &connection.eapol,
                &mut connection.supplicant,
                &mut self.radio,
            ) else {
                return;
            };
            let bssid = connection.bss.bssid;
            let frame = match sys::receive_packet(eapol, &mut buffer) {
                Ok((frame, from)) if from == bssid => frame,
                Ok(_) => continue,
                Err(error) if error.kind() == io::ErrorKind::WouldBlock => return,
                Err(_) => return, // too long, or the device is off, which is told elsewhere
            };
            let steps = match supplicant.receive(frame) {
                Ok(steps) => steps,
                Err(Refused::Ignored(_)) => continue,
                Err(Refused::Different) => {
                    let what = "the access point does not keep what it promised";
                    return self.fail(Problem::Failed(what.into()));
                }
            };
            // Asked for the fourth time: it does not like our answers.
            if connection.stage == Stage::Keys && supplicant.replies() > 3 {
                return self.fail(Problem::WrongPassword);
            }
            for step in steps {
                let done = match step {
                    Step::Send(frame) => {
                        sys::send_packet(eapol, sys::ETH_EAPOL, self.interface, bssid, &frame)
                    }
                    Step::Install(key) => radio.install(&key, bssid),
                    Step::Done if connection.stage == Stage::Keys => {
                        if let Err(error) = radio.authorize(bssid) {
                            // Some drivers find out by themselves.
                            eprintln!("wifi: not authorized: {error}");
                        }
                        return self.ask_for_address();
                    }
                    Step::Done => Ok(()),
                };
                if let Err(error) = done {
                    return self.fail(Problem::Failed(format!("handshake: {error}")));
                }
            }
        }
    }

    fn ask_for_address(&mut self) {
        let Phase::Connected(connection) = &mut self.phase else {
            return;
        };
        match sys::packets(sys::ETH_IP, self.interface) {
            Ok(raw) => connection.raw = Some(raw),
            Err(error) => return self.fail(Problem::Failed(format!("no socket: {error}"))),
        }
        connection.stage = Stage::Address;
        connection.until = now() + ADDRESS_TIME;
        let events = connection.client.tick(now());
        self.dhcp_events(events);
    }

    fn read_dhcp(&mut self) {
        let mut buffer = [0; 2048];
        loop {
            let Phase::Connected(connection) = &mut self.phase else {
                return;
            };
            let data = if let Some(raw) = &connection.raw {
                match sys::receive_packet(raw, &mut buffer) {
                    Ok((packet, _)) => dhcp::unpack(packet),
                    Err(_) => return,
                }
            } else if let Some(udp) = &connection.udp {
                match udp.recv(&mut buffer) {
                    Ok(length) => Some(&buffer[..length]),
                    Err(_) => return,
                }
            } else {
                return;
            };
            let events = data.map(|data| connection.client.receive(data, now()));
            self.dhcp_events(events.unwrap_or_default());
        }
    }

    fn dhcp_events(&mut self, events: Vec<dhcp::Event>) {
        for event in events {
            let Phase::Connected(connection) = &mut self.phase else {
                return;
            };
            let done = match event {
                dhcp::Event::Send(to, packet) => {
                    // The next try comes by itself.
                    let _ = connection.send_dhcp(self.interface, to, &packet);
                    Ok(())
                }
                dhcp::Event::Leased(lease) => {
                    // Known first: if only a part of it works, that is taken back with it.
                    connection.address = Some(lease.address);
                    let applied = self
                        .routes
                        .apply(self.interface, &lease, now())
                        .and_then(|()| connection.bind());
                    if applied.is_ok()
                        && let Err(error) = self.resolver.apply(&lease.servers)
                    {
                        eprintln!("wifi: name servers: {error}");
                    }
                    if applied.is_ok() && connection.stage != Stage::Online {
                        connection.stage = Stage::Online;
                        connection.until = now() + SIGNAL_PAUSE;
                        if let Some(target) = &mut self.target {
                            target.joined = true;
                            (target.failures, target.refusals) = (0, 0);
                        }
                    }
                    applied
                }
                dhcp::Event::Lost => {
                    self.forget_address();
                    self.waiting();
                    self.wait_for_address()
                }
            };
            if let Err(error) = done {
                return self.fail(Problem::Failed(format!("address: {error}")));
            }
            self.show_joined();
        }
    }

    fn wait_for_address(&mut self) -> io::Result<()> {
        let Phase::Connected(connection) = &mut self.phase else {
            return Ok(());
        };
        connection.stage = Stage::Address;
        connection.until = now() + ADDRESS_TIME;
        connection.address = None;
        connection.udp = None;
        connection.raw = Some(sys::packets(sys::ETH_IP, self.interface)?);
        Ok(())
    }

    fn show_joined(&mut self) {
        if let (Phase::Connected(connection), Some(target)) = (&self.phase, &self.target)
            && let Some(address) = connection.address
        {
            self.link = Link::Joined {
                name: target.name.clone(),
                bars: bars(connection.signal),
                address: address.to_string(),
            };
        }
    }

    fn check_time(&mut self) {
        let Phase::Connected(connection) = &mut self.phase else {
            return;
        };
        if now() >= connection.until {
            match connection.stage {
                Stage::Associating => return self.fail(Problem::NoAnswer),
                Stage::Keys if connection.replies() > 0 => {
                    return self.fail(Problem::WrongPassword);
                }
                Stage::Keys => return self.fail(Problem::NoAnswer),
                Stage::Address => return self.fail(Problem::NoAddress),
                Stage::Online => {
                    connection.until = now() + SIGNAL_PAUSE;
                    if let Some(signal) = self
                        .radio
                        .as_mut()
                        .and_then(|radio| radio.signal(connection.bss.bssid))
                    {
                        // Calm, so that the bars do not flicker.
                        connection.signal = (connection.signal + i32::from(signal) * 100) / 2;
                    }
                    self.show_joined();
                }
            }
        }
        if let Phase::Connected(connection) = &mut self.phase
            && connection.stage >= Stage::Address
        {
            let events = connection.client.tick(now());
            self.dhcp_events(events);
        }
    }

    fn forget_address(&mut self) {
        // It fails if the device is gone, and the address with it.
        let _ = self.routes.remove_addresses(self.interface);
        if let Err(error) = self.resolver.undo() {
            eprintln!("wifi: name servers: {error}");
        }
    }

    /// Ends the connection, and takes back all that came with it. `polite`: the link still works.
    fn disconnect(&mut self, polite: bool) {
        let before = std::mem::replace(&mut self.phase, Phase::Idle);
        let Phase::Connected(mut connection) = before else {
            return;
        };
        if polite && let Some(dhcp::Event::Send(to, packet)) = connection.client.release(now()) {
            // Nobody answers, and without it the lease ends later.
            let _ = connection.send_dhcp(self.interface, to, &packet);
        }
        if connection.address.is_some() {
            self.forget_address();
        }
        if let Some(radio) = &mut self.radio {
            // It fails if there is no connection any more.
            let _ = radio.disconnect();
        }
    }

    /// It was connected, and is not any more.
    fn lost(&mut self) {
        self.disconnect(false);
        self.waiting();
        // What was found before is no proof that it is still there.
        self.found_at = None;
        if self.target.is_some() {
            self.phase = Phase::Pause(now() + Duration::from_secs(1));
        }
    }

    fn fail(&mut self, problem: Problem) {
        self.disconnect(true);
        let Some(target) = &mut self.target else {
            return;
        };
        let next = target.failed(&problem);
        let name = target.name.clone();
        if next == Next::GiveUp {
            self.phase = Phase::Idle;
            self.target = None;
        } else {
            self.phase = Phase::Pause(now() + pause(target.failures - 1));
        }
        self.link = if next == Next::Again {
            Link::Joining(name)
        } else {
            Link::Problem { name, problem }
        };
    }
}

impl Connection {
    fn replies(&self) -> u32 {
        self.supplicant.as_ref().map_or(0, Supplicant::replies)
    }

    fn send_dhcp(&self, interface: u32, to: Option<Ipv4Addr>, packet: &[u8]) -> io::Result<()> {
        if let Some(raw) = &self.raw {
            let packet = dhcp::broadcast(packet);
            sys::send_packet(raw, sys::ETH_IP, interface, [0xff; 6], &packet)?;
        } else if let Some(udp) = &self.udp {
            let to = SocketAddrV4::new(to.unwrap_or(Ipv4Addr::BROADCAST), 67);
            udp.send_to(packet, to)?;
        }
        Ok(())
    }

    /// From now on DHCP goes through a normal socket.
    fn bind(&mut self) -> io::Result<()> {
        if self.udp.is_none() {
            let udp = UdpSocket::bind((Ipv4Addr::UNSPECIFIED, 68))?;
            let name = [INTERFACE.as_bytes(), &[0]].concat();
            sys::set_option(&udp, libc::SOL_SOCKET, libc::SO_BINDTODEVICE, &name)?;
            udp.set_broadcast(true)?;
            udp.set_nonblocking(true)?;
            self.udp = Some(udp);
        }
        self.raw = None;
        Ok(())
    }
}

impl PartialOrd for Stage {
    fn partial_cmp(&self, other: &Self) -> Option<std::cmp::Ordering> {
        (*self as u8).partial_cmp(&(*other as u8))
    }
}

/// 1, 2, 4, ... 60 seconds
fn pause(failures: u32) -> Duration {
    Duration::from_secs((1 << failures.min(6)).min(60))
}

/// What the user sees: each name once, the strongest first, without those that hide.
fn networks(found: &[Bss]) -> Vec<Network> {
    let mut found: Vec<_> = found.iter().filter(|bss| !bss.ssid.is_empty()).collect();
    found.sort_by_key(|bss| std::cmp::Reverse(bss.signal));
    let mut networks: Vec<Network> = Vec::new();
    for bss in found {
        let name = shown(&bss.ssid);
        let known = |old: &Network| old.name == name && old.security == bss.security;
        if !networks.iter().any(known) {
            networks.push(Network {
                name,
                bars: bars(bss.signal),
                security: bss.security,
            });
        }
    }
    // Among equals by name, or the list would jump with each scan.
    networks.sort_by(|a, b| b.bars.cmp(&a.bars).then_with(|| a.name.cmp(&b.name)));
    networks
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn addresses_are_made_up() {
        let addresses = [made_up_address(), made_up_address()];
        assert_ne!(addresses[0], addresses[1]);
        for address in addresses {
            assert_eq!(address[0] & 0b11, 0b10, "{address:x?}");
        }
    }

    fn target(joined: bool) -> Target {
        Target {
            ssid: b"a".to_vec(),
            name: "a".into(),
            key: None,
            joined,
            failures: 0,
            refusals: 0,
        }
    }

    #[test]
    fn a_network_out_of_reach_does_not_make_its_password_wrong() {
        let mut known = target(true);
        for problem in [
            Problem::NoAnswer,
            Problem::NoAnswer,
            Problem::WrongPassword,
            Problem::WrongPassword,
            Problem::NoAnswer,
            Problem::NoAddress,
            Problem::WrongPassword,
            Problem::WrongPassword,
        ] {
            assert_ne!(known.failed(&problem), Next::GiveUp);
        }
        assert_eq!(known.failed(&Problem::WrongPassword), Next::GiveUp);
    }

    #[test]
    fn a_network_that_never_worked_is_given_up_soon() {
        for problem in [Problem::WrongPassword, Problem::NoAddress] {
            assert_eq!(target(false).failed(&problem), Next::GiveUp);
        }
        let mut new = target(false);
        let tries = [(); 3].map(|()| new.failed(&Problem::NoAnswer));
        assert_eq!(tries, [Next::Again, Next::Again, Next::GiveUp]);
        let mut known = target(true);
        let tries = [(); 3].map(|()| known.failed(&Problem::NoAnswer));
        assert_eq!(tries, [Next::Again, Next::Again, Next::TellAndAgain]);
    }

    #[test]
    fn networks_are_merged_and_sorted() {
        let bss = |name: &str, signal, private| {
            let elements = [&[0, name.len() as u8], name.as_bytes()].concat();
            let mut bss = elements::bss(private, &elements);
            bss.signal = signal;
            bss
        };
        let found = [
            bss("b", -8000, false),
            bss("c", -5000, false),
            bss("b", -4000, false),
            bss("b", -9500, true),
            bss("", -1000, false),
        ];
        let list: Vec<_> = networks(&found)
            .into_iter()
            .map(|network| (network.name, network.bars, network.security))
            .collect();
        let expected = [
            ("b".into(), 4, Security::Open),
            ("c".into(), 4, Security::Open),
            ("b".into(), 0, Security::Unsupported),
        ];
        assert_eq!(list, expected);
    }

    #[test]
    fn pauses_grow() {
        let seconds: Vec<_> = (0..9).map(|failures| pause(failures).as_secs()).collect();
        assert_eq!(seconds, [1, 2, 4, 8, 16, 32, 60, 60, 60]);
    }
}
