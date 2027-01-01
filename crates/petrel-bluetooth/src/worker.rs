// SPDX-License-Identifier: GPL-3.0-or-later
//! The thread that does everything. It sleeps until the kernel, a command or a device wakes it.

use std::io;
use std::os::fd::{AsFd, OwnedFd};
use std::sync::Arc;
use std::sync::mpsc::{self, Receiver, Sender, TryRecvError};
use std::time::Duration;

use rustix::event::{PollFd, PollFlags, poll};
use rustix::io::Errno;
use rustix::rand::{GetRandomFlags, getrandom};
use zeroize::Zeroizing;

use crate::address::{Address, Kind as AddressKind};
use crate::chip::Chip;
use crate::details::{Details, Kind};
use crate::input::{Connection as Link, Job, News, Start, classic};
use crate::mgmt::{self, Event, IdentityKey, LinkKey, LongTermKey, Manager, Status, command};
use crate::sys::{self, Input};
use crate::{
    Answer, Ask, Command, Connection, Device, DeviceId, Pairing, Power, Problem, Shared, Source,
    State,
};

/// So many are kept. Whoever sends made-up addresses all the time must not fill the memory.
const MOST: usize = 200;

/// Classic, and Low Energy with both kinds of addresses.
const EVERYTHING: u8 = 0b111;

fn random<const N: usize>() -> [u8; N] {
    let mut bytes = [0; N];
    // For few bytes it can only wait, not fail, and only before the kernel has collected enough.
    let got = getrandom(&mut bytes[..], GetRandomFlags::empty());
    assert_eq!(got, Ok(N), "no random numbers");
    bytes
}

/// An address nobody else has, marked as made up, as for Wi-Fi. The last byte comes first.
fn made_up_address() -> [u8; 6] {
    let mut address = random();
    address[5] = address[5] & !0b11 | 0b10;
    // Some of the lower halves are for calling everybody.
    if address[1..3] == [0x8b, 0x9e] {
        address[2] = 0;
    }
    address
}

/// A number for the user to type, each with the same chance.
fn made_up_code(digits: usize) -> String {
    let mut code = String::new();
    while code.len() < digits {
        let [byte] = random();
        // Above 250 the small digits would come more often.
        if byte < 250 {
            code.push(char::from(b'0' + byte % 10));
        }
    }
    code
}

#[derive(Default)]
struct Keys {
    link: Option<LinkKey>,
    long_term: Vec<LongTermKey>,
    identity: Option<IdentityKey>,
}

/// What became of a device's connection while its link had not ended yet.
#[derive(Debug, Clone, Copy, Default, PartialEq, Eq)]
enum Meanwhile {
    #[default]
    Nothing,
    Lost,
    /// Lost, and then there again. The link that ends knows nothing of that.
    Back,
}

struct Known {
    id: DeviceId,
    address: Address,
    details: Details,
    /// From the last scan, in dBm.
    signal: Option<i8>,
    /// It was heard since the last scan began.
    heard: bool,
    keys: Keys,
    paired: bool,
    /// It shall be connected whenever it is there.
    wanted: bool,
    input: Option<Input>,
    link: Option<Link>,
    /// Counts the links, because news of an old one can come late.
    links: u64,
    up: bool,
    meanwhile: Meanwhile,
    /// The first of the two connections that a Classic device makes.
    called: Option<OwnedFd>,
    problem: Option<Problem>,
}

impl Known {
    fn new(id: u32, address: Address) -> Self {
        Self {
            id: DeviceId(id),
            address,
            details: Details::default(),
            signal: None,
            heard: true,
            keys: Keys::default(),
            paired: false,
            wanted: false,
            input: None,
            link: None,
            links: 0,
            up: false,
            meanwhile: Meanwhile::Nothing,
            called: None,
            problem: None,
        }
    }

    /// The kernel has connected it. True if it needs a link now.
    fn came(&mut self) -> bool {
        if self.link.is_some() && self.meanwhile == Meanwhile::Lost {
            self.meanwhile = Meanwhile::Back;
        }
        // Classic devices call by themselves; the kernel connects the others for us.
        self.address.low_energy() && self.paired && self.wanted && self.link.is_none()
    }

    fn went(&mut self) {
        if self.link.is_some() {
            self.meanwhile = Meanwhile::Lost;
        }
    }

    /// Its link has ended. True if it needs another one, because it is there again.
    fn ended(&mut self) -> bool {
        self.link = None;
        std::mem::take(&mut self.meanwhile) == Meanwhile::Back && self.came()
    }

    fn usable(&self) -> bool {
        self.details.kind().is_input()
    }

    fn shown(&self) -> Device {
        let connection = match (&self.link, self.up) {
            (None, _) => Connection::None,
            (Some(_), false) => Connection::Connecting,
            (Some(_), true) => Connection::Connected,
        };
        Device {
            id: self.id,
            address: self.address,
            name: self.details.name.clone(),
            kind: self.details.kind(),
            bars: self.signal.filter(|_| self.heard).map(bars),
            paired: self.paired,
            usable: self.usable(),
            connection,
            problem: self.problem.clone(),
        }
    }
}

fn bars(signal: i8) -> u8 {
    match signal {
        -55.. => 4,
        -67.. => 3,
        -78.. => 2,
        -88.. => 1,
        _ => 0,
    }
}

/// What can be shown: most Low Energy senders are no devices that anybody would look for.
fn shown(all: &[Known]) -> Vec<Device> {
    let mut devices: Vec<_> = all
        .iter()
        .filter(|known| {
            let worth = known.details.name.is_some() || known.details.kind() != Kind::Unknown;
            // Some devices are both Classic and Low Energy, with one address.
            let twice = known.address.kind == AddressKind::Public
                && all.iter().any(|other| {
                    other.address.bytes == known.address.bytes
                        && other.address.kind == AddressKind::Classic
                });
            known.paired || worth && !twice
        })
        .map(Known::shown)
        .collect();
    devices.sort_by_key(|device| {
        let strength = std::cmp::Reverse(device.bars);
        (!device.paired, !device.usable, strength, device.id)
    });
    devices
}

struct Current {
    device: DeviceId,
    ask: Option<Ask>,
    /// The user did not want it any more, so that it fails is no problem.
    denied: bool,
}

/// The controller while it is on.
struct Running {
    manager: Manager,
    own: Address,
    /// Classic devices that come back call here.
    listeners: Option<[OwnedFd; 2]>,
    /// The kinds of devices that it can look for.
    finds: u8,
    /// Last, so that the kernel lets go of it before it is switched off.
    _chip: Option<Chip>,
}

type Note = (DeviceId, u64, News);

struct Worker<'a> {
    shared: &'a Arc<Shared>,
    source: Source,
    name: String,
    /// Ours, new at every start of the phone: there is no storage to keep one in.
    address: [u8; 6],
    power: Power,
    running: Option<Running>,
    scanning: bool,
    known: Vec<Known>,
    last_id: u32,
    pairing: Option<Current>,
    notes: Sender<Note>,
}

pub fn run(shared: &Arc<Shared>, commands: &Receiver<Command>, source: Source) -> io::Result<()> {
    let (notes, news) = mpsc::channel();
    let mut worker = Worker {
        shared,
        source,
        name: "PetrelOS".into(),
        address: made_up_address(),
        power: Power::Off,
        running: None,
        scanning: false,
        known: Vec::new(),
        last_id: 0,
        pairing: None,
        notes,
    };
    loop {
        loop {
            match commands.try_recv() {
                Ok(command) => worker.obey(command),
                Err(TryRecvError::Empty) => break,
                Err(TryRecvError::Disconnected) => {
                    worker.switch_off(Power::Off);
                    return Ok(());
                }
            }
        }
        while let Ok(note) = news.try_recv() {
            worker.heard_from(note);
        }
        worker.look_at_events();
        worker.look_at_listeners();
        shared.publish(worker.state());
        worker.wait()?;
        crate::clear(&shared.wake);
    }
}

impl Worker<'_> {
    fn state(&self) -> State {
        State {
            power: self.power.clone(),
            scanning: self.scanning,
            devices: shown(&self.known),
            pairing: self.pairing.as_ref().map(|current| Pairing {
                device: current.device,
                ask: current.ask.clone(),
            }),
        }
    }

    fn wait(&self) -> io::Result<()> {
        let mut fds = vec![self.shared.wake.as_fd()];
        if let Some(running) = &self.running {
            fds.push(running.manager.as_fd());
            fds.extend(running.listeners.iter().flatten().map(AsFd::as_fd));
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

    /// Tells the kernel something. It says later whether it worked.
    fn tell(&mut self, command: u16, contents: &[u8]) {
        self.reaches(command, contents);
    }

    /// The same, for whoever waits for the answer: without this there is none.
    fn reaches(&mut self, command: u16, contents: &[u8]) -> bool {
        let Some(running) = &self.running else {
            return false;
        };
        let sent = running.manager.send(command, contents);
        if let Err(error) = &sent {
            eprintln!("bluetooth: command {command:#x} was not taken: {error}");
        }
        sent.is_ok()
    }

    fn get(&mut self, id: DeviceId) -> Option<&mut Known> {
        self.known.iter_mut().find(|known| known.id == id)
    }

    fn at(&mut self, address: Address) -> Option<&mut Known> {
        self.known.iter_mut().find(|known| known.address == address)
    }

    fn at_or_new(&mut self, address: Address) -> Option<&mut Known> {
        let place = self.known.iter().position(|known| known.address == address);
        let place = match place {
            Some(place) => place,
            None if self.known.len() >= MOST => return None,
            None => {
                self.last_id += 1;
                self.known.push(Known::new(self.last_id, address));
                self.known.len() - 1
            }
        };
        Some(&mut self.known[place])
    }

    fn obey(&mut self, command: Command) {
        if let Command::Pair(id) | Command::Connect(id) | Command::Forget(id) = command
            && let Some(device) = self.get(id)
        {
            device.problem = None;
        }
        match command {
            Command::On(true) if self.running.is_none() => self.switch_on(),
            Command::On(false) => self.switch_off(Power::Off),
            Command::On(true) => {}
            Command::Name(name) => {
                self.tell(command::NAME, &mgmt::name(&name));
                self.name = name;
            }
            // All others need a controller.
            _ if self.running.is_none() => {}
            Command::Scan => self.scan(),
            Command::Pair(id) => self.pair(id),
            Command::Answer(answer) => self.answer(&answer),
            Command::Connect(id) => self.connect(id),
            Command::Disconnect(id) => self.disconnect(id),
            Command::Forget(id) => self.forget(id),
        }
    }

    fn switch_on(&mut self) {
        self.power = Power::Starting;
        self.shared.publish(self.state());
        match self.start() {
            Ok(running) => {
                self.running = Some(running);
                self.power = Power::On;
                let wanted = self.known.iter().filter(|known| known.wanted);
                let wanted: Vec<_> = wanted.map(|known| known.address).collect();
                for address in wanted {
                    self.expect(address);
                }
            }
            Err(error) => {
                eprintln!("bluetooth: not started: {error}");
                self.power = Power::Problem(error.to_string());
            }
        }
    }

    fn start(&self) -> io::Result<Running> {
        const READY: Duration = Duration::from_secs(20);
        let (index, chip) = match &self.source {
            Source::Controller(index) => (*index, None),
            Source::Chip(options) => {
                let chip = Chip::start(options, self.address);
                let chip = chip.map_err(|error| io::Error::other(error.to_string()))?;
                (chip.index, Some(chip))
            }
        };
        let mut manager = Manager::open(index)?;
        manager.wait_for_controller(READY).map_err(|error| {
            io::Error::other(format!("the kernel cannot use the controller: {error}"))
        })?;
        let info = manager.info()?;
        if info.current & mgmt::POWERED != 0 {
            manager.request(command::POWERED, &[0])?;
        }
        let mut finds = 0;
        if info.supported & mgmt::CLASSIC != 0 {
            finds |= 0b001;
        }
        if info.supported & mgmt::LOW_ENERGY != 0 {
            manager.request(command::LOW_ENERGY, &[1])?;
            finds |= 0b110;
        }
        // Nobody can find us, and nobody can connect who is not paired.
        manager.request_if_supported(command::CONNECTABLE, &[0])?;
        manager.request(command::BONDABLE, &[0])?;
        manager.request_if_supported(command::SIMPLE_PAIRING, &[1])?;
        manager.request_if_supported(command::SECURE_CONNECTIONS, &[1])?;
        // A phone, a smart one.
        manager.request_if_supported(command::CLASS, &[2, 3 << 2])?;
        manager.request(command::ABILITIES, &[CAN_SHOW_AND_TYPE])?;
        manager.request(command::NAME, &mgmt::name(&self.name))?;
        self.load_keys(&mut manager, finds)?;
        manager.request(command::POWERED, &[1])?;

        let own = Address {
            bytes: info.address,
            kind: AddressKind::Classic,
        };
        let listen = |place| sys::listen(own, place);
        let listeners = if finds & 0b001 != 0 {
            Some([listen(classic::CONTROL)?, listen(classic::REPORTS)?])
        } else {
            None
        };
        Ok(Running {
            manager,
            own,
            listeners,
            finds,
            _chip: chip,
        })
    }

    /// The kernel forgets the keys together with the controller. Also done without any: then it knows
    /// that there are none.
    fn load_keys(&self, manager: &mut Manager, finds: u8) -> io::Result<()> {
        fn list<'a>(before: &[u8], keys: impl Iterator<Item = &'a [u8]>) -> Zeroizing<Vec<u8>> {
            let keys: Vec<_> = keys.collect();
            let size = before.len() + 2 + keys.iter().map(|key| key.len()).sum::<usize>();
            let mut all = Zeroizing::new(Vec::with_capacity(size));
            all.extend(before);
            all.extend((keys.len() as u16).to_le_bytes());
            keys.iter().for_each(|key| all.extend(*key));
            all
        }
        let keys = || self.known.iter().filter(|known| known.paired);
        if finds & 0b001 != 0 {
            let link = keys().filter_map(|known| known.keys.link.as_ref());
            let link = list(&[0], link.map(LinkKey::bytes));
            manager.request(command::LOAD_LINK_KEYS, &link)?;
        }
        if finds & 0b110 != 0 {
            let long = keys().flat_map(|known| &known.keys.long_term);
            let long = list(&[], long.map(LongTermKey::bytes));
            manager.request(command::LOAD_LONG_TERM_KEYS, &long)?;
            let identities = keys().filter_map(|known| known.keys.identity.as_ref());
            let identities = list(&[], identities.map(IdentityKey::bytes));
            manager.request(command::LOAD_IDENTITIES, &identities)?;
        }
        Ok(())
    }

    fn switch_off(&mut self, power: Power) {
        for known in &mut self.known {
            known.link = None;
            known.up = false;
            known.called = None;
            known.signal = None;
        }
        self.known.retain(|known| known.paired);
        self.scanning = false;
        self.pairing = None;
        if let Some(mut running) = self.running.take()
            && let Err(error) = running.manager.request(command::POWERED, &[0])
        {
            // It may be gone. The chip's power is switched off in any case.
            eprintln!("bluetooth: not switched off properly: {error}");
        }
        self.power = power;
    }

    fn scan(&mut self) {
        let Some(running) = &self.running else {
            return;
        };
        if self.scanning || self.pairing.is_some() {
            return;
        }
        let finds = running.finds & EVERYTHING;
        self.known.iter_mut().for_each(|known| known.heard = false);
        self.scanning = true;
        if !self.reaches(command::DISCOVER, &[finds]) {
            self.scanned();
        }
    }

    fn scanned(&mut self) {
        self.scanning = false;
        let busy = self.pairing.as_ref().map(|current| current.device);
        self.known
            .retain(|known| known.heard || known.paired || busy == Some(known.id));
    }

    fn pair(&mut self, id: DeviceId) {
        let busy = self.pairing.is_some();
        let Some(device) = self.get(id) else {
            return;
        };
        if busy {
            device.problem = Some(Problem::Busy);
            return;
        }
        if device.paired {
            return;
        }
        let who = device.address.written();
        self.pairing = Some(Current {
            device: id,
            ask: None,
            denied: false,
        });
        if self.scanning {
            let finds = self.running.as_ref().map_or(0, |running| running.finds);
            self.tell(command::STOP_DISCOVERING, &[finds]);
        }
        // Only for as long as this takes: others cannot use the moment, because the questions of any
        // device but this one are answered with no.
        self.tell(command::BONDABLE, &[1]);
        if !self.reaches(command::PAIR, &[&who[..], &[CAN_SHOW_AND_TYPE]].concat()) {
            self.paired(Err(Status::FAILED));
        }
    }

    fn paired(&mut self, result: Result<(), Status>) {
        let Some(current) = self.pairing.take() else {
            return;
        };
        self.tell(command::BONDABLE, &[0]);
        let Some(device) = self.get(current.device) else {
            return;
        };
        let has_key = device.keys.link.is_some() || !device.keys.long_term.is_empty();
        let problem = match result {
            Ok(()) if has_key => None,
            Ok(()) => Some(Problem::Failed("the device gave no lasting key".into())),
            Err(_) if current.denied => None,
            Err(status) => Some(match status {
                Status::CONNECT_FAILED | Status::TIMEOUT => Problem::NoAnswer,
                Status::AUTHENTICATION_FAILED | Status::REJECTED | Status::DISCONNECTED => {
                    Problem::NotPaired
                }
                status => Problem::Failed(status.to_string()),
            }),
        };
        if result.is_ok() && problem.is_none() {
            device.paired = true;
            if device.usable() {
                self.connect(current.device);
            }
            return;
        }
        device.problem = problem;
        device.keys = Keys::default();
        let who = device.address.written();
        self.tell(command::UNPAIR, &[&who[..], &[1]].concat());
    }

    /// Whether a question comes from the device that the user wants to pair.
    fn is_wanted(&mut self, address: Address) -> bool {
        let current = self.pairing.as_ref();
        let Some(id) = current.filter(|c| !c.denied).map(|current| current.device) else {
            return false;
        };
        self.get(id).is_some_and(|known| known.address == address)
    }

    fn ask(&mut self, address: Address, ask: Ask, no: u16) {
        if self.is_wanted(address) {
            if let Some(current) = &mut self.pairing {
                current.ask = Some(ask);
            }
        } else {
            self.refuse(address, no);
        }
    }

    fn refuse(&mut self, address: Address, no: u16) {
        eprintln!("bluetooth: a device that nobody asked for wants to pair: refused");
        self.tell(no, &address.written());
    }

    fn wants_pin(&mut self, address: Address, long: bool) {
        let kind = self.at(address).map(|known| known.details.kind());
        if kind != Some(Kind::Keyboard) || !self.is_wanted(address) {
            return self.ask(address, Ask::Pin, command::NO_PIN);
        }
        // A keyboard has none of its own. What is typed on it must be what we say.
        let code = made_up_code(if long { 16 } else { 6 });
        self.send_pin(address, &code);
        self.ask(address, Ask::Type(code), command::NO_PIN);
    }

    fn send_pin(&mut self, address: Address, code: &str) {
        let mut contents = Zeroizing::new(address.written().to_vec());
        contents.reserve_exact(17);
        contents.push(code.len() as u8);
        contents.extend(code.as_bytes());
        contents.resize(24, 0);
        self.tell(command::PIN, &contents);
    }

    fn answer(&mut self, answer: &Answer) {
        let Some(current) = &mut self.pairing else {
            return;
        };
        let id = current.device;
        let yes = !matches!(answer, Answer::No);
        let code = answer.code();
        // A code that cannot be right is asked for again.
        let fits = |code: &str, most: usize| !code.is_empty() && code.len() <= most;
        let digits = |code: &str| code.bytes().all(|byte| byte.is_ascii_digit());
        let ask = current.ask.clone();
        match (&ask, &code) {
            (Some(Ask::Passkey), Some(code)) if fits(code, 6) && digits(code) => {}
            (Some(Ask::Pin), Some(code)) if fits(code, 16) => {}
            (Some(Ask::Compare(_)), None) => {}
            _ if !yes => {}
            _ => return,
        }
        current.denied = !yes;
        current.ask = None;
        let Some(address) = self.get(id).map(|known| known.address) else {
            return;
        };
        let who = address.written();
        match (ask, code) {
            (Some(Ask::Passkey), Some(code)) => {
                let number: u32 = code.parse().unwrap_or_default();
                let contents = [&who[..], &number.to_le_bytes()].concat();
                self.tell(command::PASSKEY, &Zeroizing::new(contents));
            }
            (Some(Ask::Pin), Some(code)) => self.send_pin(address, &code),
            (Some(Ask::Compare(_)), _) if yes => self.tell(command::CONFIRM, &who),
            (Some(Ask::Compare(_)), _) => self.tell(command::DENY, &who),
            (Some(Ask::Passkey), None) => self.tell(command::NO_PASSKEY, &who),
            (Some(Ask::Pin), None) => self.tell(command::NO_PIN, &who),
            (Some(Ask::Type(_)) | None, _) => self.tell(command::CANCEL_PAIR, &who),
        }
    }

    /// Lets a paired device connect by itself.
    fn expect(&mut self, address: Address) {
        // Classic: it may call. Low Energy: the kernel connects as soon as it is heard.
        let how = if address.low_energy() { 2 } else { 1 };
        let contents = [&address.written()[..], &[how]].concat();
        self.tell(command::ADD_DEVICE, &contents);
        // Newer chips look for devices by themselves. They only find one behind an address that
        // changes if they are given its key, and the kernel does that only when it is told to.
        // Older chips leave it to the kernel, and then this is refused.
        const BY_ITS_KEY: u32 = 1 << 2;
        if self
            .at(address)
            .is_some_and(|known| known.keys.identity.is_some())
        {
            let contents = [&address.written()[..], &BY_ITS_KEY.to_le_bytes()].concat();
            self.tell(command::DEVICE_FLAGS, &contents);
        }
    }

    fn connect(&mut self, id: DeviceId) {
        let Some(device) = self.get(id) else {
            return;
        };
        if !device.paired || !device.usable() {
            device.problem = Some(Problem::NotUsable);
            return;
        }
        let address = device.address;
        if !std::mem::replace(&mut device.wanted, true) {
            self.expect(address);
        }
        self.start_link(id, Start::Call);
    }

    fn start_link(&mut self, id: DeviceId, start: Start) {
        let Some(running) = &self.running else {
            return;
        };
        let mut own = running.own;
        let (notes, shared) = (self.notes.clone(), self.shared.clone());
        let Some(device) = self.known.iter_mut().find(|known| known.id == id) else {
            return;
        };
        if device.link.is_some() {
            return;
        }
        if device.address.low_energy() {
            own.kind = AddressKind::Public;
        }
        device.links += 1;
        device.up = false;
        device.meanwhile = Meanwhile::Nothing;
        device.called = None;
        let number = device.links;
        let job = Job {
            own,
            device: device.address,
            name: device.details.name.clone().unwrap_or("Bluetooth".into()),
            known: device.input.clone(),
            start,
        };
        let link = Link::start(job, move |news| {
            // The receiver only ends together with us.
            let _ = notes.send((id, number, news));
            crate::signal(&shared.wake);
        });
        match link {
            Ok(link) => device.link = Some(link),
            Err(error) => device.problem = Some(Problem::Failed(error.to_string())),
        }
    }

    fn heard_from(&mut self, (id, number, news): Note) {
        let Some(device) = self.get(id).filter(|known| known.links == number) else {
            return;
        };
        match news {
            News::Up(input) => {
                device.up = true;
                device.problem = None;
                if input.is_some() {
                    device.input = input;
                }
            }
            News::Over(result) => {
                let was_up = std::mem::take(&mut device.up);
                if device.ended() {
                    return self.start_link(id, Start::Call);
                }
                if let Err(error) = result
                    && !was_up
                    && device.wanted
                    && device.problem.is_none()
                {
                    device.problem = Some(problem(&error));
                }
            }
        }
    }

    fn disconnect(&mut self, id: DeviceId) {
        let Some(device) = self.get(id) else {
            return;
        };
        device.wanted = false;
        device.called = None;
        let who = device.address.written();
        if let Some(link) = &device.link {
            link.stop();
        }
        if device.paired {
            self.tell(command::REMOVE_DEVICE, &who);
        }
        self.tell(command::DISCONNECT, &who);
    }

    fn forget(&mut self, id: DeviceId) {
        if self.pairing.as_ref().is_some_and(|now| now.device == id) {
            self.answer(&Answer::No);
            return;
        }
        let Some(device) = self.get(id).filter(|known| known.paired) else {
            return;
        };
        let who = device.address.written();
        if device.wanted {
            device.wanted = false;
            self.tell(command::REMOVE_DEVICE, &who);
        }
        self.tell(command::UNPAIR, &[&who[..], &[1]].concat());
        self.unpaired(id);
    }

    fn unpaired(&mut self, id: DeviceId) {
        if let Some(device) = self.get(id) {
            device.link = None;
            device.up = false;
            device.keys = Keys::default();
            device.input = None;
            device.paired = false;
            device.wanted = false;
            // It is still there, but only a scan can tell.
            if !device.heard {
                self.known.retain(|known| known.id != id);
            }
        }
    }

    fn look_at_events(&mut self) {
        let Some(running) = &mut self.running else {
            return;
        };
        match running.manager.events() {
            Ok(events) => {
                for event in events {
                    self.happened(event);
                }
            }
            Err(error) => self.switch_off(Power::Problem(format!("events are lost: {error}"))),
        }
    }

    fn happened(&mut self, event: Event) {
        match event {
            Event::Done {
                command: command::PAIR,
                result,
                ..
            } => self.paired(result),
            Event::Done {
                command: command::DISCOVER,
                result: Err(status),
                ..
            } => {
                eprintln!("bluetooth: cannot scan: {status}");
                self.scanned();
            }
            Event::Done { .. } | Event::Added => {}
            Event::Removed => self.switch_off(Power::Problem("the controller is gone".into())),
            Event::Settings(settings) => {
                if settings & mgmt::POWERED == 0 && self.running.is_some() {
                    self.switch_off(Power::Problem("the controller was switched off".into()));
                }
            }
            Event::LinkKey { keep: true, key } => {
                if let Some(device) = key.address().and_then(|at| self.key_owner(at)) {
                    device.keys.link = Some(key);
                }
            }
            Event::LongTermKey { keep: true, key } => {
                if let Some(device) = key.address().and_then(|at| self.key_owner(at)) {
                    let keys = &mut device.keys.long_term;
                    keys.retain(|old| !old.same_use(&key));
                    keys.push(key);
                }
            }
            Event::LinkKey { .. } | Event::LongTermKey { .. } => {}
            Event::Identity { before, key } => self.identified(before, key),
            Event::Connected(address, details) => self.connected(address, &details),
            Event::Disconnected(address, reason) => self.disconnected(address, reason),
            Event::ConnectFailed(..) => {} // whoever connects hears it too
            Event::WantsPin { address, long } => self.wants_pin(address, long),
            Event::WantsConfirmation { address, number } => {
                match number {
                    Some(number) => {
                        let ask = Ask::Compare(format!("{number:06}"));
                        self.ask(address, ask, command::DENY);
                    }
                    // Without a number there is only to say whether this device is wanted, and
                    // that was said with `Command::Pair`.
                    None if self.is_wanted(address) => {
                        self.tell(command::CONFIRM, &address.written());
                    }
                    None => self.refuse(address, command::DENY),
                }
            }
            Event::WantsPasskey(address) => {
                self.ask(address, Ask::Passkey, command::NO_PASSKEY);
            }
            Event::ShowPasskey(address, number) => {
                let ask = Ask::Type(format!("{number:06}"));
                self.ask(address, ask, command::CANCEL_PAIR);
            }
            Event::AuthenticationFailed(address, _) => {
                if let Some(device) = self.at(address)
                    && device.paired
                {
                    device.problem = Some(Problem::Forgotten);
                }
            }
            Event::Found {
                address,
                signal,
                flags,
                details,
            } => self.found(address, signal, flags, &details),
            Event::Discovering(true) => {}
            Event::Discovering(false) => {
                if self.scanning {
                    self.scanned();
                }
            }
            Event::Unpaired(address) => {
                if let Some(id) = self.at(address).map(|known| known.id) {
                    self.unpaired(id);
                }
            }
        }
    }

    /// Keys are only for the device that is being paired, and for those that change theirs.
    fn key_owner(&mut self, address: Address) -> Option<&mut Known> {
        let current = self.pairing.as_ref().map(|current| current.device);
        self.at(address)
            .filter(|known| known.paired || current == Some(known.id))
    }

    /// A device with a changing address has said who it is.
    fn identified(&mut self, before: [u8; 6], key: IdentityKey) {
        let current = self.pairing.as_ref().map(|current| current.device);
        let Some(address) = key.address() else {
            return;
        };
        let device = self.known.iter_mut().find(|known| {
            let same = known.address == address
                || known.address.bytes == before && known.address.low_energy();
            same && (known.paired || current == Some(known.id))
        });
        if let Some(device) = device {
            device.address = address;
            device.keys.identity = Some(key);
            let id = device.id;
            // From an earlier meeting, before it was known that they are one.
            self.known
                .retain(|known| known.address != address || known.id == id);
        }
    }

    fn found(&mut self, address: Address, signal: Option<i8>, flags: u32, details: &[u8]) {
        const NAME_WANTED: u32 = 1;
        const NOT_CONNECTABLE: u32 = 1 << 2;
        if address.low_energy() && flags & NOT_CONNECTABLE != 0 {
            return;
        }
        let Some(device) = self.at_or_new(address) else {
            return;
        };
        device.heard = true;
        device.signal = signal.or(device.signal);
        device.details.merge(Details::read(details));
        if flags & NAME_WANTED != 0 {
            // The kernel asks the device for its name if we do not know it.
            let known = u8::from(device.details.name.is_some());
            let contents = [&address.written()[..], &[known]].concat();
            self.tell(command::CONFIRM_NAME, &contents);
        }
    }

    fn connected(&mut self, address: Address, details: &[u8]) {
        let Some(device) = self.at(address) else {
            return;
        };
        device.details.merge(Details::read(details));
        if device.came() {
            let id = device.id;
            self.start_link(id, Start::Call);
        }
    }

    fn disconnected(&mut self, address: Address, reason: u8) {
        const NO_KEY: u8 = 4;
        if let Some(device) = self.at(address) {
            device.called = None;
            device.went();
            if reason == NO_KEY && device.paired {
                device.problem = Some(Problem::Forgotten);
            }
        }
    }

    /// Classic devices that come back connect twice: for control, then for their reports.
    fn look_at_listeners(&mut self) {
        let Some([control, reports]) = self.running.as_ref().and_then(|r| r.listeners.as_ref())
        else {
            return;
        };
        let mut calls = Vec::new();
        for (listener, first) in [(control, true), (reports, false)] {
            loop {
                match sys::accept(listener) {
                    Ok(Some((socket, address))) => calls.push((first, socket, address)),
                    Ok(None) => break,
                    Err(error) => {
                        eprintln!("bluetooth: a device could not connect: {error}");
                        break;
                    }
                }
            }
        }
        for (first, socket, bytes) in calls {
            let kind = AddressKind::Classic;
            let Some(device) = self.at(Address { bytes, kind }) else {
                continue;
            };
            // The kernel has checked the key. Who has none is not let in.
            if !device.paired || !device.wanted || !device.usable() || device.link.is_some() {
                continue;
            }
            if first {
                device.called = Some(socket);
            } else if let Some(control) = device.called.take() {
                let id = device.id;
                self.start_link(id, Start::Called(control, socket));
            }
        }
    }
}

/// We can show a number and type one.
const CAN_SHOW_AND_TYPE: u8 = 4;

fn problem(error: &io::Error) -> Problem {
    match error.raw_os_error() {
        Some(libc::ETIMEDOUT | libc::EHOSTDOWN | libc::EHOSTUNREACH | libc::ENETUNREACH) => {
            Problem::NoAnswer
        }
        Some(libc::EACCES | libc::EPERM | libc::EKEYREJECTED) => Problem::Forgotten,
        _ if error.kind() == io::ErrorKind::TimedOut => Problem::NoAnswer,
        _ => Problem::Failed(error.to_string()),
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn known(kind: AddressKind) -> Known {
        let address = Address {
            bytes: [1, 2, 3, 4, 5, 6],
            kind,
        };
        Known {
            paired: true,
            wanted: true,
            ..Known::new(1, address)
        }
    }

    #[test]
    fn a_device_that_is_back_before_its_link_has_ended_gets_another() {
        let mut device = known(AddressKind::Public);
        assert!(device.came());
        // The link itself connects it, and ends with the connection.
        device.link = Some(Link::idle());
        assert!(!device.came());
        device.went();
        assert!(!device.ended());
        // Now it is faster.
        device.link = Some(Link::idle());
        device.went();
        assert!(!device.came());
        assert!(device.ended());
        // And gone once more.
        device.link = Some(Link::idle());
        device.went();
        device.came();
        device.went();
        assert!(!device.ended());
        // A link that ends by itself is not started again and again.
        device.link = Some(Link::idle());
        device.came();
        assert!(!device.ended());
    }

    #[test]
    fn only_wanted_low_energy_devices_are_connected_by_the_kernel() {
        assert!(!known(AddressKind::Classic).came());
        let mut device = known(AddressKind::Public);
        device.link = Some(Link::idle());
        device.went();
        device.came();
        device.wanted = false;
        assert!(!device.ended());
    }

    #[test]
    fn what_the_kernel_does_not_take_is_over_at_once() {
        let state = State {
            power: Power::On,
            scanning: false,
            devices: Vec::new(),
            pairing: None,
        };
        let shared = Arc::new(Shared {
            state: std::sync::Mutex::new((state, false)),
            changed: crate::event().unwrap(),
            wake: crate::event().unwrap(),
        });
        let mut device = known(AddressKind::Public);
        device.paired = false;
        let id = device.id;
        let mut worker = Worker {
            shared: &shared,
            source: Source::Controller(0),
            name: String::new(),
            address: [0; 6],
            power: Power::On,
            running: Some(Running {
                own: device.address,
                manager: Manager::deaf(),
                listeners: None,
                finds: EVERYTHING,
                _chip: None,
            }),
            scanning: false,
            known: vec![device],
            last_id: 1,
            pairing: None,
            notes: mpsc::channel().0,
        };
        worker.pair(id);
        assert!(worker.pairing.is_none());
        assert!(worker.known[0].problem.is_some());
        worker.scan();
        assert!(!worker.scanning);
    }
}
