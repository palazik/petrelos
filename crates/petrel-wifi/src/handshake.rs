// SPDX-License-Identifier: GPL-3.0-or-later
//! The 4-way handshake of WPA2, and the later changes of the group key. Frames go in, frames and
//! keys come out; no socket and no clock.
//!
//! Against key reinstallation (KRACK): a key that is installed is never given out a second time,
//! however often the access point repeats itself, because the kernel would start its counters anew.

use zeroize::{Zeroize, Zeroizing};

use crate::crypto::{self, Secret};
use crate::elements::{Akm, CIPHER_BIP, CIPHER_CCMP, CIPHER_TKIP, Elements, Protection, RSN};

/// The 802.1X header and the fixed part of an EAPOL-Key frame.
const FIXED: usize = 99;
const MIC: std::ops::Range<usize> = 81..97;

const PAIRWISE: u16 = 1 << 3;
const INSTALL: u16 = 1 << 6;
const ACK: u16 = 1 << 7;
const HAS_MIC: u16 = 1 << 8;
const SECURE: u16 = 1 << 9;
const ERROR: u16 = 1 << 10;
const REQUEST: u16 = 1 << 11;
const ENCRYPTED: u16 = 1 << 12;

/// A key for the kernel.
#[derive(Clone, PartialEq, Eq)]
pub struct Key {
    pub index: u8,
    pub cipher: u32,
    /// Only for this access point's frames to us and ours to it.
    pub pairwise: bool,
    pub bytes: Zeroizing<Vec<u8>>,
    /// The counter of the last frame that was sent with it.
    pub sequence: [u8; 6],
}

/// Without the key itself.
impl std::fmt::Debug for Key {
    fn fmt(&self, f: &mut std::fmt::Formatter) -> std::fmt::Result {
        write!(f, "Key({}, {:x})", self.index, self.cipher)
    }
}

/// What to do, in this order.
#[derive(Debug, PartialEq, Eq)]
pub enum Step {
    Send(Vec<u8>),
    Install(Key),
    /// The handshake is complete.
    Done,
}

/// Why a frame was not accepted. Most are ignored, since anybody can send one.
#[derive(Debug, PartialEq, Eq)]
pub enum Refused {
    /// Broken, old, or not for us.
    Ignored(&'static str),
    /// The access point has the password, but promises something else now than in its beacons.
    Different,
}

/// The pairwise transient key, in its three parts.
struct Transient {
    confirmation: Secret<16>,
    encryption: Secret<16>,
    temporal: Secret<16>,
}

pub struct Supplicant {
    master: Secret<32>,
    station: [u8; 6],
    bssid: [u8; 6],
    protection: Protection,
    /// The RSN element of our association request.
    our_element: Vec<u8>,
    /// The one of its beacons.
    their_element: Vec<u8>,
    random: fn(&mut [u8; 32]),
    /// Ours. A new one for each handshake, but the same if the access point repeats itself.
    nonce: Option<[u8; 32]>,
    /// The handshake of `nonce` is complete.
    complete: bool,
    /// The first message's nonce, to notice when a new handshake starts.
    their_nonce: Option<[u8; 32]>,
    /// From the last complete handshake.
    current: Option<Transient>,
    /// The highest replay counter with a right MIC.
    counter: Option<u64>,
    /// The group keys that the kernel has.
    group: Vec<Key>,
    replies: u32,
}

struct Frame<'a> {
    info: u16,
    counter: u64,
    nonce: [u8; 32],
    sequence: [u8; 6],
    mic: [u8; 16],
    data: &'a [u8],
    /// The frame without its MIC, and without what may follow it.
    zeroed: Vec<u8>,
}

impl<'a> Frame<'a> {
    fn read(frame: &'a [u8]) -> Option<Self> {
        let length = usize::from(u16::from_be_bytes(array(frame, 2)?));
        let frame = frame.get(..4 + length)?;
        // Key frames of WPA2 only.
        if frame.len() < FIXED || frame[1] != 3 || frame[4] != 2 {
            return None;
        }
        let data = usize::from(u16::from_be_bytes(array(frame, 97)?));
        let mut zeroed = frame.to_vec();
        zeroed[MIC].fill(0);
        Some(Self {
            info: u16::from_be_bytes(array(frame, 5)?),
            counter: u64::from_be_bytes(array(frame, 9)?),
            nonce: array(frame, 17)?,
            sequence: array(frame, 65)?,
            mic: array(frame, MIC.start)?,
            data: frame.get(FIXED..FIXED + data)?,
            zeroed,
        })
    }
}

fn array<const N: usize>(bytes: &[u8], at: usize) -> Option<[u8; N]> {
    bytes.get(at..at + N)?.try_into().ok()
}

impl Supplicant {
    pub fn new(
        master: Secret<32>,
        station: [u8; 6],
        bssid: [u8; 6],
        protection: Protection,
        our_element: Vec<u8>,
        their_element: Vec<u8>,
        random: fn(&mut [u8; 32]),
    ) -> Self {
        Self {
            master,
            station,
            bssid,
            protection,
            our_element,
            their_element,
            random,
            nonce: None,
            complete: false,
            their_nonce: None,
            current: None,
            counter: None,
            group: Vec::new(),
            replies: 0,
        }
    }

    /// How often we have answered the first message since the last complete handshake. An access
    /// point that asks again and again does not like the answer: it has another password.
    pub fn replies(&self) -> u32 {
        self.replies
    }

    pub fn receive(&mut self, frame: &[u8]) -> Result<Vec<Step>, Refused> {
        let frame = Frame::read(frame).ok_or(Refused::Ignored("broken"))?;
        let version = match self.protection.akm {
            Akm::Psk => 2,
            Akm::PskSha256 => 3,
        };
        if frame.info & 7 != version || frame.info & ACK == 0 {
            return Err(Refused::Ignored("not a request of this kind"));
        }
        if frame.info & (ERROR | REQUEST) != 0 {
            return Err(Refused::Ignored("not from an access point"));
        }
        if self.counter.is_some_and(|last| frame.counter <= last) {
            return Err(Refused::Ignored("replayed"));
        }
        match (frame.info & PAIRWISE != 0, frame.info & HAS_MIC != 0) {
            (true, false) => self.first(&frame),
            (true, true) => self.third(&frame),
            (false, true) => self.new_group_key(&frame),
            (false, false) => Err(Refused::Ignored("without a MIC")),
        }
    }

    /// Message 1 has a nonce and no proof of anything, so nothing is decided by it.
    fn first(&mut self, frame: &Frame) -> Result<Vec<Step>, Refused> {
        let nonce = match self.nonce {
            Some(nonce) if self.their_nonce == Some(frame.nonce) => nonce,
            // Until the handshake is complete ours stays the same, or a forged message 1 could spoil
            // the real message 3.
            Some(nonce) if !self.complete => nonce,
            _ => {
                let mut nonce = [0; 32];
                (self.random)(&mut nonce);
                nonce
            }
        };
        // If the last handshake is only repeated, it stays complete.
        self.complete &= self.nonce == Some(nonce);
        self.nonce = Some(nonce);
        self.their_nonce = Some(frame.nonce);
        self.replies += 1;
        let keys = self.transient(&frame.nonce, &nonce);
        let element = &self.our_element;
        let reply = self.reply(frame, PAIRWISE, &nonce, element, &keys.confirmation);
        Ok(vec![Step::Send(reply)])
    }

    /// Message 3 proves that the access point has the password, and brings the group key.
    fn third(&mut self, frame: &Frame) -> Result<Vec<Step>, Refused> {
        let nonce = self.nonce.ok_or(Refused::Ignored("too early"))?;
        let keys = self.transient(&frame.nonce, &nonce);
        self.check(frame, &keys)?;
        if frame.info & INSTALL == 0 || frame.info & SECURE == 0 {
            return Err(Refused::Ignored("nothing to install"));
        }
        let data = decrypt(frame, &keys)?;
        let element = Elements(&data).find(|(id, _)| *id == RSN);
        let element = element.map(|(id, body)| [&[id, body.len() as u8], body].concat());
        if element.as_ref() != Some(&self.their_element) {
            return Err(Refused::Different);
        }
        let group = self.group_keys(&data, frame)?;

        let reply = self.reply(frame, PAIRWISE | SECURE, &[0; 32], &[], &keys.confirmation);
        let mut steps = vec![Step::Send(reply)];
        let installed = self.current.as_ref();
        if installed.is_none_or(|old| *old.temporal != *keys.temporal) {
            steps.push(Step::Install(Key {
                index: 0,
                cipher: CIPHER_CCMP,
                pairwise: true,
                bytes: Zeroizing::new(keys.temporal.to_vec()),
                sequence: [0; 6],
            }));
            self.current = Some(keys);
        }
        self.install_group(group, &mut steps);
        steps.push(Step::Done);
        (self.replies, self.complete) = (0, true);
        Ok(steps)
    }

    fn new_group_key(&mut self, frame: &Frame) -> Result<Vec<Step>, Refused> {
        let keys = self.current.take().ok_or(Refused::Ignored("too early"))?;
        let steps = self.group_message(frame, &keys);
        self.current = Some(keys);
        steps
    }

    fn group_message(&mut self, frame: &Frame, keys: &Transient) -> Result<Vec<Step>, Refused> {
        self.check(frame, keys)?;
        if frame.info & SECURE == 0 {
            return Err(Refused::Ignored("not secure"));
        }
        let data = decrypt(frame, keys)?;
        let group = self.group_keys(&data, frame)?;
        let reply = self.reply(frame, SECURE, &[0; 32], &[], &keys.confirmation);
        let mut steps = vec![Step::Send(reply)];
        self.install_group(group, &mut steps);
        Ok(steps)
    }

    /// Only a frame with a right MIC moves the replay counter.
    fn check(&mut self, frame: &Frame, keys: &Transient) -> Result<(), Refused> {
        let akm = self.protection.akm;
        if !crypto::mic_is_right(akm, &keys.confirmation, &frame.zeroed, &frame.mic) {
            return Err(Refused::Ignored("wrong MIC"));
        }
        self.counter = Some(frame.counter);
        Ok(())
    }

    fn install_group(&mut self, keys: Vec<Key>, steps: &mut Vec<Step>) {
        for key in keys {
            let known = |old: &Key| old.index == key.index && old.bytes == key.bytes;
            if self.group.iter().any(known) {
                continue;
            }
            self.group.retain(|old| old.index != key.index);
            self.group.push(key.clone());
            steps.push(Step::Install(key));
        }
    }

    /// The group keys in the decrypted data. The first one must be there.
    fn group_keys(&self, data: &[u8], frame: &Frame) -> Result<Vec<Key>, Refused> {
        let mut keys = Vec::new();
        for (id, body) in Elements(data) {
            let Some((&[0x00, 0x0f, 0xac, kind], body)) = body.split_first_chunk() else {
                continue;
            };
            match (id, kind, body) {
                (0xdd, 1, [flags, _, key @ ..]) => {
                    let mut bytes = Zeroizing::new(key.to_vec());
                    let index = flags & 3;
                    let cipher = self.protection.group;
                    let length = if cipher == CIPHER_TKIP { 32 } else { 16 };
                    if index == 0 || bytes.len() != length {
                        return Err(Refused::Ignored("strange group key"));
                    }
                    if cipher == CIPHER_TKIP {
                        // It has the MIC keys as the access point sees them: sending first.
                        let (sending, receiving) = bytes[16..].split_at_mut(8);
                        sending.swap_with_slice(receiving);
                    }
                    keys.push(Key {
                        index,
                        cipher,
                        pairwise: false,
                        bytes,
                        sequence: frame.sequence,
                    });
                }
                (0xdd, 9, _) if self.protection.mfp => {
                    let (Some(index), Some(sequence), Some(key)) =
                        (array(body, 0), array(body, 2), array::<16>(body, 8))
                    else {
                        return Err(Refused::Ignored("strange management key"));
                    };
                    let (4 | 5, 24) = (u16::from_le_bytes(index), body.len()) else {
                        return Err(Refused::Ignored("strange management key"));
                    };
                    keys.push(Key {
                        index: index[0],
                        cipher: CIPHER_BIP,
                        pairwise: false,
                        bytes: Zeroizing::new(key.to_vec()),
                        sequence,
                    });
                }
                _ => {}
            }
        }
        if keys.iter().all(|key| key.cipher == CIPHER_BIP) {
            return Err(Refused::Ignored("no group key"));
        }
        Ok(keys)
    }

    fn transient(&self, theirs: &[u8; 32], ours: &[u8; 32]) -> Transient {
        let addresses = [self.station, self.bssid];
        let nonces = [*theirs, *ours];
        let mut data = Vec::with_capacity(76);
        data.extend(addresses.iter().min().into_iter().flatten());
        data.extend(addresses.iter().max().into_iter().flatten());
        data.extend(nonces.iter().min().into_iter().flatten());
        data.extend(nonces.iter().max().into_iter().flatten());
        let mut key = Zeroizing::new([0; 48]);
        let label = "Pairwise key expansion";
        let akm = self.protection.akm;
        crypto::derive(akm, &self.master[..], label, &data, &mut key[..]);
        let part = |at: usize| {
            let mut part = Zeroizing::new([0; 16]);
            part.copy_from_slice(&key[at..at + 16]);
            part
        };
        Transient {
            confirmation: part(0),
            encryption: part(16),
            temporal: part(32),
        }
    }

    fn reply(
        &self,
        to: &Frame,
        info: u16,
        nonce: &[u8; 32],
        data: &[u8],
        key: &[u8; 16],
    ) -> Vec<u8> {
        let info = info | HAS_MIC | to.info & 7;
        let mut frame = key_frame(info, to.counter, nonce, [0; 6], data);
        let mic = crypto::mic(self.protection.akm, key, &frame);
        frame[MIC].copy_from_slice(&mic);
        frame
    }
}

impl Drop for Supplicant {
    fn drop(&mut self) {
        self.nonce.zeroize();
    }
}

fn decrypt(frame: &Frame, keys: &Transient) -> Result<Zeroizing<Vec<u8>>, Refused> {
    if frame.info & ENCRYPTED == 0 {
        return Err(Refused::Ignored("not encrypted"));
    }
    crypto::unwrap(&keys.encryption, frame.data).ok_or(Refused::Ignored("broken key data"))
}

fn key_frame(info: u16, counter: u64, nonce: &[u8; 32], sequence: [u8; 6], data: &[u8]) -> Vec<u8> {
    let mut frame = Vec::with_capacity(FIXED + data.len());
    let length = |length: usize| u16::try_from(length).unwrap_or(u16::MAX).to_be_bytes();
    frame.extend([1, 3]);
    frame.extend(length(FIXED - 4 + data.len()));
    frame.push(2);
    frame.extend(info.to_be_bytes());
    frame.extend([0, 0]); // key length: only the access point gives it
    frame.extend(counter.to_be_bytes());
    frame.extend(nonce);
    frame.extend([0; 16]);
    frame.extend(sequence);
    frame.extend([0; 2 + 8 + 16]);
    frame.extend(length(data.len()));
    frame.extend(data);
    frame
}

#[cfg(test)]
mod tests {
    use super::*;

    const STATION: [u8; 6] = [2, 0, 0, 0, 0, 0];
    const BSSID: [u8; 6] = [2, 0, 0, 0, 1, 0];

    /// The other side.
    struct AccessPoint {
        supplicant: Supplicant,
        counter: u64,
    }

    const GROUP: u8 = 0x77;

    fn protection(akm: Akm) -> Protection {
        Protection {
            akm,
            group: CIPHER_CCMP,
            mfp: akm == Akm::PskSha256,
        }
    }

    fn random(nonce: &mut [u8; 32]) {
        rustix::rand::getrandom(nonce, rustix::rand::GetRandomFlags::empty()).unwrap();
    }

    fn supplicant(akm: Akm, key: u8) -> Supplicant {
        let protection = protection(akm);
        let ours = protection.element();
        let theirs = [&[RSN, 4][..], &[1, 0, 9, 9]].concat();
        let master = Zeroizing::new([key; 32]);
        Supplicant::new(master, STATION, BSSID, protection, ours, theirs, random)
    }

    fn group_key(index: u8, key: u8) -> Vec<u8> {
        let mut data = vec![0xdd, 22, 0, 0x0f, 0xac, 1, index, 0];
        data.extend([key; 16]);
        data.extend([0xdd, 28, 0, 0x0f, 0xac, 9, 4, 0, 1, 0, 0, 0, 0, 0]);
        data.extend([key; 16]);
        data
    }

    impl AccessPoint {
        fn new(akm: Akm) -> Self {
            Self {
                supplicant: supplicant(akm, 1),
                counter: 0,
            }
        }

        fn version(&self) -> u16 {
            match self.supplicant.protection.akm {
                Akm::Psk => 2,
                Akm::PskSha256 => 3,
            }
        }

        fn first(&mut self, nonce: u8) -> Vec<u8> {
            self.counter += 1;
            let info = PAIRWISE | ACK | self.version();
            key_frame(info, self.counter, &[nonce; 32], [0; 6], &[])
        }

        fn signed(&mut self, info: u16, nonce: u8, keys: &Transient, data: &[u8]) -> Vec<u8> {
            self.counter += 1;
            let mut data = data.to_vec();
            if !data.len().is_multiple_of(8) || data.len() < 16 {
                data.push(0xdd);
                data.resize(data.len().next_multiple_of(8).max(16), 0);
            }
            let info = info | ACK | HAS_MIC | SECURE | ENCRYPTED | self.version();
            let data = crypto::wrap(&keys.encryption, &data);
            let sequence = [5, 0, 0, 0, 0, 0];
            let mut frame = key_frame(info, self.counter, &[nonce; 32], sequence, &data);
            let akm = self.supplicant.protection.akm;
            let mic = crypto::mic(akm, &keys.confirmation, &frame);
            frame[MIC].copy_from_slice(&mic);
            frame
        }

        /// The keys that belong to the answer to message 1.
        fn keys(&self, nonce: u8, steps: &[Step]) -> Transient {
            let [Step::Send(second)] = steps else {
                panic!("{steps:?}")
            };
            let second = Frame::read(second).unwrap();
            assert_eq!(second.data, self.supplicant.our_element);
            let keys = self.supplicant.transient(&[nonce; 32], &second.nonce);
            let akm = self.supplicant.protection.akm;
            let right = crypto::mic_is_right(akm, &keys.confirmation, &second.zeroed, &second.mic);
            assert!(right);
            keys
        }

        fn third(&mut self, nonce: u8, keys: &Transient, element: &[u8]) -> Vec<u8> {
            let data = [element, &group_key(1, GROUP)].concat();
            self.signed(PAIRWISE | INSTALL, nonce, keys, &data)
        }
    }

    fn installed(steps: &[Step]) -> Vec<(u8, bool)> {
        let keys = steps.iter().filter_map(|step| match step {
            Step::Install(key) => Some((key.index, key.pairwise)),
            _ => None,
        });
        keys.collect()
    }

    #[test]
    fn complete_handshake_and_new_keys() {
        for akm in [Akm::Psk, Akm::PskSha256] {
            let mut ap = AccessPoint::new(akm);
            let mut station = supplicant(akm, 1);
            let element = station.their_element.clone();

            let steps = station.receive(&ap.first(1)).unwrap();
            let keys = ap.keys(1, &steps);
            // It repeats itself: the answer is the same but for the counter.
            let steps = station.receive(&ap.first(1)).unwrap();
            assert_eq!(*ap.keys(1, &steps).temporal, *keys.temporal);
            assert_eq!(station.replies(), 2);
            // A forged one in between must not matter.
            station.receive(&ap.first(9)).unwrap();

            let third = ap.third(1, &keys, &element);
            let steps = station.receive(&third).unwrap();
            let expected: &[_] = match akm {
                Akm::Psk => &[(0, true), (1, false)],
                Akm::PskSha256 => &[(0, true), (1, false), (4, false)],
            };
            assert_eq!(installed(&steps), expected);
            assert!(matches!(steps[0], Step::Send(_)));
            assert_eq!(steps.last(), Some(&Step::Done));
            assert_eq!(station.replies(), 0);
            let Some(Step::Install(group)) = steps.get(2) else {
                panic!()
            };
            assert_eq!((group.bytes[0], group.sequence[0]), (GROUP, 5));

            // The same frame again, and message 3 again with a new counter: KRACK.
            assert_eq!(station.receive(&third), Err(Refused::Ignored("replayed")));
            let steps = station.receive(&ap.third(1, &keys, &element)).unwrap();
            assert_eq!(installed(&steps), []);
            assert!(matches!(steps[0], Step::Send(_)));

            // A new group key is installed once.
            let next = group_key(2, 0x55);
            let steps = station.receive(&ap.signed(0, 0, &keys, &next)).unwrap();
            assert_eq!(installed(&steps)[0], (2, false));
            let steps = station.receive(&ap.signed(0, 0, &keys, &next)).unwrap();
            assert_eq!(installed(&steps), []);

            // A new handshake has a new nonce, and so a new key.
            let steps = station.receive(&ap.first(2)).unwrap();
            let newer = ap.keys(2, &steps);
            assert_ne!(*newer.temporal, *keys.temporal);
            // And a forged one in between does not matter here either.
            station.receive(&ap.first(9)).unwrap();
            let steps = station.receive(&ap.third(2, &newer, &element)).unwrap();
            assert_eq!(installed(&steps)[0], (0, true));
        }
    }

    #[test]
    fn another_password_and_another_element() {
        let mut ap = AccessPoint::new(Akm::Psk);
        let mut station = supplicant(Akm::Psk, 1);
        let element = station.their_element.clone();
        let steps = station.receive(&ap.first(1)).unwrap();
        let keys = ap.keys(1, &steps);

        let mut other = supplicant(Akm::Psk, 2);
        other.receive(&ap.first(1)).unwrap();
        let refused = other.receive(&ap.third(1, &keys, &element));
        assert_eq!(refused, Err(Refused::Ignored("wrong MIC")));
        assert_eq!(other.counter, None);

        let weaker = [RSN, 4, 1, 0, 9, 8];
        for element in [&weaker[..], &[]] {
            let refused = station.receive(&ap.third(1, &keys, element));
            assert_eq!(refused, Err(Refused::Different));
            assert!(station.current.is_none());
        }
    }

    #[test]
    fn hostile_frames_do_no_harm() {
        let mut ap = AccessPoint::new(Akm::Psk);
        let mut station = supplicant(Akm::Psk, 1);
        let element = station.their_element.clone();
        let steps = station.receive(&ap.first(1)).unwrap();
        let keys = ap.keys(1, &steps);
        let third = ap.third(1, &keys, &element);
        for length in 0..third.len() {
            assert!(station.receive(&third[..length]).is_err());
            let mut bad = third.clone();
            for bit in 0..8 {
                bad[length] = third[length] ^ 1 << bit;
                // The version of 802.1X is not looked at, but the MIC covers it.
                let steps = station.receive(&bad).unwrap_or_default();
                assert_eq!(installed(&steps), []);
            }
        }
        // Signed, but nonsense inside.
        for data in [&[0xdd, 255][..], &[0xdd, 5, 0, 0x0f, 0xac, 1, 1], &[0; 24]] {
            let data = [&element[..], data].concat();
            let frame = ap.signed(PAIRWISE | INSTALL, 1, &keys, &data);
            assert!(station.receive(&frame).is_err());
        }
        let steps = station.receive(&ap.third(1, &keys, &element)).unwrap();
        assert_eq!(installed(&steps), [(0, true), (1, false)]);
    }
}
