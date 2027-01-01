// SPDX-License-Identifier: GPL-3.0-or-later
//! A DHCP client for IPv4 (RFC 2131). Packets and the time go in, packets and leases come out; no
//! socket and no clock. Times count from the start of the phone, sleep included.

use std::net::Ipv4Addr;
use std::time::Duration;

const MAGIC: [u8; 4] = [99, 130, 83, 99];
const OPTIONS: usize = 240;

const DISCOVER: u8 = 1;
const OFFER: u8 = 2;
const REQUEST: u8 = 3;
const ACK: u8 = 5;
const NAK: u8 = 6;
const RELEASE: u8 = 7;

/// Shorter leases are not taken: they would keep the phone busy, and staying longer than is allowed
/// could mean two devices with one address.
const SHORTEST: u32 = 10;

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Lease {
    pub address: Ipv4Addr,
    pub prefix: u8,
    pub router: Option<Ipv4Addr>,
    pub servers: Vec<Ipv4Addr>,
    /// The DHCP server.
    from: Ipv4Addr,
    renew: Duration,
    rebind: Duration,
    /// None if it never ends.
    pub end: Option<Duration>,
}

#[derive(Debug, PartialEq, Eq)]
pub enum Event {
    /// To one server, or to all.
    Send(Option<Ipv4Addr>, Vec<u8>),
    /// A new one, or the old one made longer.
    Leased(Lease),
    /// The address must not be used any more. A new one is asked for.
    Lost,
}

#[derive(Debug, Clone, PartialEq, Eq)]
enum Phase {
    Searching,
    Requesting(Offer),
    Bound(Lease),
}

#[derive(Debug, Clone, PartialEq, Eq)]
struct Offer {
    address: Ipv4Addr,
    server: Ipv4Addr,
}

pub struct Client {
    hardware: [u8; 6],
    transaction: u32,
    phase: Phase,
    tries: u32,
    next: Duration,
    started: Duration,
}

impl Client {
    /// `transaction` is a random number.
    pub fn new(hardware: [u8; 6], transaction: u32, now: Duration) -> Self {
        Self {
            hardware,
            transaction,
            phase: Phase::Searching,
            tries: 0,
            next: now,
            started: now,
        }
    }

    /// When `tick` wants to be called.
    pub fn next(&self) -> Duration {
        self.next
    }

    #[cfg(test)]
    fn is_bound(&self) -> bool {
        matches!(self.phase, Phase::Bound(_))
    }

    pub fn tick(&mut self, now: Duration) -> Vec<Event> {
        if now < self.next {
            return Vec::new();
        }
        match self.phase.clone() {
            Phase::Searching => {
                self.wait(now);
                vec![Event::Send(None, self.packet(now, DISCOVER, None, &[]))]
            }
            Phase::Requesting(_) if self.tries >= 4 => {
                self.restart(now);
                self.tick(now)
            }
            Phase::Requesting(offer) => {
                self.wait(now);
                vec![self.request(&offer, now)]
            }
            Phase::Bound(lease) => {
                if lease.end.is_some_and(|end| now >= end) {
                    self.restart(now);
                    let mut events = vec![Event::Lost];
                    events.extend(self.tick(now));
                    return events;
                }
                if self.tries == 0 {
                    self.transaction = self.transaction.wrapping_add(1);
                    self.started = now;
                }
                self.tries += 1;
                let end = lease.end.unwrap_or(Duration::MAX);
                let (to, until) = if now < lease.rebind {
                    (Some(lease.from), lease.rebind)
                } else {
                    (None, end)
                };
                // Again after half of the time that is left, but not more than once a minute.
                let pause = (until.saturating_sub(now) / 2).max(Duration::from_secs(60));
                self.next = now.saturating_add(pause).min(until);
                let packet = self.packet(now, REQUEST, Some(lease.address), &[]);
                vec![Event::Send(to, packet)]
            }
        }
    }

    pub fn receive(&mut self, packet: &[u8], now: Duration) -> Vec<Event> {
        let Some(answer) = Answer::read(packet, self.transaction, self.hardware) else {
            return Vec::new();
        };
        if answer.kind != NAK && answer.seconds.is_some_and(|seconds| seconds < SHORTEST) {
            return Vec::new();
        }
        match (&self.phase, answer.kind) {
            (Phase::Searching, OFFER) => {
                let (Some(server), true) = (answer.server, usable(answer.address)) else {
                    return Vec::new();
                };
                let offer = Offer {
                    address: answer.address,
                    server,
                };
                self.phase = Phase::Requesting(offer.clone());
                self.tries = 0;
                self.wait(now);
                vec![self.request(&offer, now)]
            }
            (Phase::Requesting(offer), ACK)
                if answer.server == Some(offer.server) && answer.address == offer.address =>
            {
                self.bind(answer, offer.server, now)
            }
            // While it is renewed another server may answer, but only once all were asked, and not
            // with another address.
            (Phase::Bound(lease), ACK | NAK)
                if now < lease.rebind && answer.server.is_some_and(|other| other != lease.from) =>
            {
                Vec::new()
            }
            (Phase::Bound(lease), ACK) if self.tries > 0 && answer.address == lease.address => {
                let server = answer.server.unwrap_or(lease.from);
                self.bind(answer, server, now)
            }
            (Phase::Requesting(offer), NAK) if answer.server == Some(offer.server) => {
                self.restart(now);
                // Not at once: a server that always says no would be asked without a pause.
                self.next = now + Duration::from_secs(1);
                Vec::new()
            }
            (Phase::Bound(_), NAK) if self.tries > 0 => {
                self.restart(now);
                self.next = now + Duration::from_secs(1);
                vec![Event::Lost]
            }
            _ => Vec::new(),
        }
    }

    /// Gives the address back.
    pub fn release(&mut self, now: Duration) -> Option<Event> {
        let Phase::Bound(lease) = &self.phase else {
            return None;
        };
        let (from, address) = (lease.from, lease.address);
        let options = [&[54, 4][..], &from.octets()].concat();
        let packet = self.packet(now, RELEASE, Some(address), &options);
        self.restart(now);
        Some(Event::Send(Some(from), packet))
    }

    fn bind(&mut self, answer: Answer, server: Ipv4Addr, now: Duration) -> Vec<Event> {
        let seconds = answer.seconds.unwrap_or(3600);
        let after = |seconds: u32| now + Duration::from_secs(seconds.into());
        let (mut renew, mut rebind) = (seconds / 2, seconds / 8 * 7);
        if let (Some(first), Some(second)) = (answer.renew, answer.rebind)
            && SHORTEST / 2 <= first
            && first < second
            && second < seconds
        {
            (renew, rebind) = (first, second);
        }
        let lease = Lease {
            address: answer.address,
            prefix: answer.prefix.unwrap_or(24),
            router: answer.router,
            servers: answer.servers,
            from: server,
            renew: after(renew),
            rebind: after(rebind),
            end: (seconds != u32::MAX).then(|| after(seconds)),
        };
        self.next = match lease.end {
            Some(_) => lease.renew,
            None => Duration::MAX,
        };
        self.tries = 0;
        self.phase = Phase::Bound(lease.clone());
        vec![Event::Leased(lease)]
    }

    fn restart(&mut self, now: Duration) {
        self.transaction = self.transaction.wrapping_add(1);
        self.phase = Phase::Searching;
        self.tries = 0;
        self.next = now;
        self.started = now;
    }

    /// 1, 2, 4, 8, 16, 32, 32, ... seconds
    fn wait(&mut self, now: Duration) {
        self.next = now + Duration::from_secs(1 << self.tries.min(5));
        self.tries += 1;
    }

    fn request(&self, offer: &Offer, now: Duration) -> Event {
        let mut options = vec![50, 4];
        options.extend(offer.address.octets());
        options.extend([54, 4]);
        options.extend(offer.server.octets());
        Event::Send(None, self.packet(now, REQUEST, None, &options))
    }

    fn packet(&self, now: Duration, kind: u8, ours: Option<Ipv4Addr>, options: &[u8]) -> Vec<u8> {
        let mut packet = vec![0; OPTIONS];
        packet[..4].copy_from_slice(&[1, 1, 6, 0]);
        packet[4..8].copy_from_slice(&self.transaction.to_be_bytes());
        let seconds = now.saturating_sub(self.started).as_secs();
        let seconds = u16::try_from(seconds).unwrap_or(u16::MAX);
        packet[8..10].copy_from_slice(&seconds.to_be_bytes());
        if let Some(ours) = ours {
            packet[12..16].copy_from_slice(&ours.octets());
        }
        packet[28..34].copy_from_slice(&self.hardware);
        packet[236..240].copy_from_slice(&MAGIC);
        packet.extend([53, 1, kind, 61, 7, 1]);
        packet.extend(self.hardware);
        packet.extend(options);
        if kind != RELEASE {
            // The largest answer, and what we want to know: netmask, router, name servers, times.
            packet.extend([57, 2, 5, 192, 55, 6, 1, 3, 6, 51, 58, 59]);
        }
        packet.push(255);
        packet.resize(packet.len().max(300), 0); // old servers drop shorter ones
        packet
    }
}

/// What a server says. Only usable values get in.
struct Answer {
    kind: u8,
    address: Ipv4Addr,
    server: Option<Ipv4Addr>,
    prefix: Option<u8>,
    router: Option<Ipv4Addr>,
    servers: Vec<Ipv4Addr>,
    seconds: Option<u32>,
    renew: Option<u32>,
    rebind: Option<u32>,
}

fn usable(address: Ipv4Addr) -> bool {
    !(address.octets()[0] == 0
        || address.is_loopback()
        || address.is_multicast()
        || address.octets()[0] >= 240)
}

impl Answer {
    fn read(packet: &[u8], transaction: u32, hardware: [u8; 6]) -> Option<Self> {
        let (header, mut options) = packet.split_at_checked(OPTIONS)?;
        if header[..3] != [2, 1, 6]
            || header[4..8] != transaction.to_be_bytes()
            || header[28..34] != hardware
            || header[236..240] != MAGIC
        {
            return None;
        }
        let mut answer = Self {
            kind: 0,
            address: Ipv4Addr::new(header[16], header[17], header[18], header[19]),
            server: None,
            prefix: None,
            router: None,
            servers: Vec::new(),
            seconds: None,
            renew: None,
            rebind: None,
        };
        while let Some((&code, rest)) = options.split_first() {
            if code == 255 {
                break;
            }
            if code == 0 {
                options = rest;
                continue;
            }
            let (&length, rest) = rest.split_first()?;
            let (value, rest) = rest.split_at_checked(length.into())?;
            options = rest;
            let number = value.first_chunk().map(|bytes| u32::from_be_bytes(*bytes));
            let address = number.map(Ipv4Addr::from_bits).filter(|a| usable(*a));
            match code {
                1 => {
                    let mask =
                        number.filter(|mask| mask.leading_ones() + mask.trailing_zeros() == 32);
                    answer.prefix = mask.map(|mask| mask.leading_ones() as u8);
                }
                3 => answer.router = address,
                6 => {
                    let list = value.as_chunks::<4>().0.iter().map(|s| Ipv4Addr::from(*s));
                    answer.servers = list.filter(|a| usable(*a)).take(3).collect();
                }
                51 => answer.seconds = number,
                53 => answer.kind = *value.first()?,
                54 => answer.server = address,
                58 => answer.renew = number,
                59 => answer.rebind = number,
                _ => {}
            }
        }
        Some(answer)
    }
}

/// Puts IP and UDP headers around a packet from nobody to everybody.
pub fn broadcast(data: &[u8]) -> Vec<u8> {
    let length = |length: usize| u16::try_from(length).expect("DHCP is short").to_be_bytes();
    let mut packet = vec![0x45, 0];
    packet.extend(length(28 + data.len()));
    packet.extend([0, 0, 0, 0, 64, 17, 0, 0, 0, 0, 0, 0, 255, 255, 255, 255]);
    let sum = checksum(&packet).to_be_bytes();
    packet[10..12].copy_from_slice(&sum);
    packet.extend([0, 68, 0, 67]);
    packet.extend(length(8 + data.len()));
    packet.extend([0, 0]);
    packet.extend(data);
    // The pseudo header: addresses, protocol, length.
    let mut covered = vec![0, 0, 0, 0, 255, 255, 255, 255, 0, 17];
    covered.extend(length(8 + data.len()));
    covered.extend(&packet[20..]);
    let sum = match checksum(&covered) {
        0 => 0xffff, // 0 would mean that there is none
        sum => sum,
    };
    packet[26..28].copy_from_slice(&sum.to_be_bytes());
    packet
}

fn checksum(data: &[u8]) -> u16 {
    let words = data
        .chunks(2)
        .map(|pair| u32::from(pair[0]) << 8 | u32::from(*pair.get(1).unwrap_or(&0)));
    let mut sum: u32 = words.sum();
    while sum > 0xffff {
        sum = (sum & 0xffff) + (sum >> 16);
    }
    !(sum as u16)
}

/// The data of an IP packet, if it is one for a DHCP client.
pub fn unpack(packet: &[u8]) -> Option<&[u8]> {
    let first = *packet.first()?;
    let header = usize::from(first & 15) * 4;
    let total = usize::from(u16::from_be_bytes([*packet.get(2)?, *packet.get(3)?]));
    let fragment = u16::from_be_bytes([*packet.get(6)?, *packet.get(7)?]) & 0x3fff;
    if first >> 4 != 4 || header < 20 || fragment != 0 || *packet.get(9)? != 17 {
        return None;
    }
    let udp = packet.get(header..total)?;
    let [_, _, 0, 68, high, low, _, _] = *udp.first_chunk()? else {
        return None;
    };
    udp.get(8..usize::from(u16::from_be_bytes([high, low])))
}

#[cfg(test)]
mod tests {
    use super::*;

    const US: [u8; 6] = [2, 0, 0, 0, 0, 0];
    const SERVER: Ipv4Addr = Ipv4Addr::new(10, 0, 0, 1);
    const ADDRESS: Ipv4Addr = Ipv4Addr::new(10, 0, 0, 7);

    fn at(seconds: u64) -> Duration {
        Duration::from_secs(1000 + seconds)
    }

    fn sent(events: &[Event]) -> (Option<Ipv4Addr>, u8, &[u8]) {
        let Some(Event::Send(to, packet)) = events.last() else {
            panic!("{events:?}")
        };
        (*to, packet[OPTIONS + 2], packet)
    }

    fn answer(to: &[u8], kind: u8, options: &[u8]) -> Vec<u8> {
        let mut packet = to[..OPTIONS].to_vec();
        packet[0] = 2;
        packet[16..20].copy_from_slice(&ADDRESS.octets());
        packet.extend([53, 1, kind, 0, 54, 4, 10, 0, 0, 1]);
        packet.extend([1, 4, 255, 255, 255, 0, 3, 4, 10, 0, 0, 1]);
        packet.extend([6, 8, 10, 0, 0, 1, 9, 9, 9, 9]);
        packet.extend(options);
        packet.push(255);
        packet
    }

    fn bound(seconds: u32) -> (Client, Lease) {
        let mut client = Client::new(US, 5, at(0));
        let events = client.tick(at(0));
        let (to, kind, packet) = sent(&events);
        assert_eq!((to, kind), (None, DISCOVER));
        let events = client.receive(&answer(packet, OFFER, &[]), at(0));
        let (to, kind, packet) = sent(&events);
        assert_eq!((to, kind), (None, REQUEST));
        let time = [&[51, 4][..], &seconds.to_be_bytes()].concat();
        let events = client.receive(&answer(packet, ACK, &time), at(0));
        let [Event::Leased(lease)] = &events[..] else {
            panic!("{events:?}")
        };
        (client, lease.clone())
    }

    #[test]
    fn gets_an_address() {
        let (client, lease) = bound(1000);
        assert_eq!((lease.address, lease.prefix), (ADDRESS, 24));
        assert_eq!(lease.router, Some(SERVER));
        assert_eq!(lease.servers, [SERVER, Ipv4Addr::new(9, 9, 9, 9)]);
        assert_eq!(lease.end, Some(at(1000)));
        assert!(client.is_bound());
        assert_eq!(client.next(), at(500));
    }

    #[test]
    fn renews_then_rebinds_then_loses_it() {
        let (mut client, lease) = bound(1000);
        assert_eq!(client.tick(at(499)), []);
        let events = client.tick(at(500));
        let (to, kind, packet) = sent(&events);
        assert_eq!((to, kind), (Some(SERVER), REQUEST));
        assert_eq!(packet[12..16], ADDRESS.octets());
        let ack = answer(packet, ACK, &[51, 4, 0, 0, 3, 232]);
        let events = client.receive(&ack, at(501));
        let [Event::Leased(longer)] = &events[..] else {
            panic!()
        };
        assert_eq!(longer.end, Some(at(1501)));
        assert_eq!(longer.address, lease.address);
        // The same answer again changes nothing.
        assert_eq!(client.receive(&ack, at(502)), []);

        // Nobody answers any more.
        let mut kinds = Vec::new();
        loop {
            let now = client.next();
            let events = client.tick(now);
            if events[0] == Event::Lost {
                assert_eq!(now, at(1501));
                assert_eq!(sent(&events).1, DISCOVER);
                break;
            }
            kinds.push(sent(&events).0);
        }
        assert_eq!(kinds.first(), Some(&Some(SERVER)));
        assert_eq!(kinds.last(), Some(&None));
        assert!(kinds.len() < 15, "{}", kinds.len());
        assert!(!client.is_bound());
    }

    #[test]
    fn a_server_that_says_no() {
        let (mut client, _) = bound(1000);
        let events = client.tick(at(500));
        let nak = answer(sent(&events).2, NAK, &[]);
        assert_eq!(client.receive(&nak, at(500)), [Event::Lost]);
        assert_eq!(client.tick(at(500)), []);
        assert_eq!(sent(&client.tick(at(501))).1, DISCOVER);
    }

    #[test]
    fn only_its_own_server_renews_until_all_are_asked() {
        const OTHER: Ipv4Addr = Ipv4Addr::new(10, 0, 0, 2);
        // The server names itself after the netmask and the router.
        let from_other = |mut packet: Vec<u8>| {
            let own = [&[54, 4][..], &SERVER.octets()].concat();
            let at = packet.windows(6).position(|part| part == own).unwrap();
            packet[at + 2..at + 6].copy_from_slice(&OTHER.octets());
            packet
        };
        let time = [51, 4, 0, 0, 3, 232];
        for kind in [ACK, NAK] {
            let (mut client, _) = bound(1000);
            let events = client.tick(at(500));
            let packet = from_other(answer(sent(&events).2, kind, &time));
            assert_eq!(client.receive(&packet, at(501)), []);
            assert!(client.is_bound());
            // Once it asks all servers, any may answer.
            while sent(&client.tick(client.next())).0.is_some() {}
            let [event] = &client.receive(&packet, at(900))[..] else {
                panic!()
            };
            assert_eq!(*event == Event::Lost, kind == NAK);
        }
    }

    #[test]
    fn a_lease_that_is_over_at_once_is_not_taken() {
        let mut client = Client::new(US, 5, at(0));
        let events = client.tick(at(0));
        let short = answer(sent(&events).2, OFFER, &[51, 4, 0, 0, 0, 9]);
        assert_eq!(client.receive(&short, at(0)), []);
        let fine = answer(sent(&events).2, OFFER, &[51, 4, 0, 0, 0, 10]);
        assert_eq!(client.receive(&fine, at(0)).len(), 1);
    }

    #[test]
    fn asks_with_growing_pauses() {
        let mut client = Client::new(US, 5, at(0));
        let mut times = Vec::new();
        for _ in 0..7 {
            let now = client.next();
            times.push((now - at(0)).as_secs());
            assert_eq!(sent(&client.tick(now)).1, DISCOVER);
        }
        assert_eq!(times, [0, 1, 3, 7, 15, 31, 63]);
    }

    #[test]
    fn strange_times_and_endless_leases() {
        let (client, lease) = bound(20);
        assert_eq!((lease.end, client.next()), (Some(at(20)), at(10)));
        let (client, lease) = bound(u32::MAX);
        assert_eq!((lease.end, client.next()), (None, Duration::MAX));
    }

    #[test]
    fn hostile_answers_do_no_harm() {
        let mut client = Client::new(US, 5, at(0));
        let events = client.tick(at(0));
        let good = answer(sent(&events).2, OFFER, &[51, 4, 0, 0, 3, 232]);
        for length in 0..good.len() {
            let mut client = Client::new(US, 5, at(0));
            client.receive(&good[..length], at(0));
            for value in 0..=255 {
                let mut bad = good.clone();
                bad[length] = value;
                Answer::read(&bad, 5, US);
            }
        }
        for address in [[0; 4], [127, 0, 0, 1], [224, 0, 0, 1], [255; 4]] {
            let mut bad = good.clone();
            bad[16..20].copy_from_slice(&address);
            assert_eq!(client.receive(&bad, at(0)), []);
        }
        // Of another transaction, and for another device.
        for place in [7, 33] {
            let mut bad = good.clone();
            bad[place] ^= 1;
            assert_eq!(client.receive(&bad, at(0)), []);
        }
        assert_eq!(client.receive(&good, at(0)).len(), 1);
    }

    #[test]
    fn headers() {
        let mut packet = broadcast(b"hello");
        assert_eq!(checksum(&packet[..20]), 0);
        let mut covered = vec![0, 0, 0, 0, 255, 255, 255, 255, 0, 17, 0, 13];
        covered.extend(&packet[20..]);
        assert_eq!(checksum(&covered), 0);
        assert_eq!(unpack(&packet), None); // for a server
        packet[23] = 68;
        assert_eq!(unpack(&packet), Some(&b"hello"[..]));
        for length in 0..packet.len() {
            assert_eq!(unpack(&packet[..length]), None);
            for value in 0..=255 {
                let mut bad = packet.clone();
                bad[length] = value;
                unpack(&bad);
            }
        }
    }
}
