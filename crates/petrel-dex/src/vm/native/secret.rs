// SPDX-License-Identifier: GPL-3.0-or-later
//! Hashes, ciphers and chance, for `java.security` and `javax.crypto`. The arithmetic is from the
//! RustCrypto crates. Here is how blocks are put together.
use super::*;
use aes::cipher::{Array, BlockCipherDecrypt, BlockCipherEncrypt, KeyInit};
use aes::{Aes128Dec, Aes128Enc, Aes192Dec, Aes192Enc, Aes256Dec, Aes256Enc};
use sha1::Sha1;
use sha2::{Digest, Sha224, Sha256, Sha384, Sha512};
use std::hash::{BuildHasher, RandomState};

pub(super) fn find(name: &str) -> Option<Native> {
    Some(match name {
        "hash" => |vm, a| {
            let data = taken(vm, a[1], 0, a[2])?;
            vm.spent += data.len() as u64 / 16;
            let out = hash(a[0], &[&data])?;
            give(vm, out)
        },
        "mac" => |vm, a| {
            let (key, data) = (all(vm, a[1])?, taken(vm, a[2], 0, a[3])?);
            vm.spent += data.len() as u64 / 16;
            let out = mac(a[0], &key, &[&data])?;
            give(vm, out)
        },
        "stretch" => |vm, a| {
            let (key, salt) = (all(vm, a[1])?, all(vm, a[2])?);
            let out = stretch(a[0], &key, &salt, a[3], a[4])?;
            give(vm, out)
        },
        "chain" => |vm, a| {
            let (key, mut start) = (all(vm, a[2])?, all(vm, a[3])?);
            let mut data = taken(vm, a[4], a[5], a[5].saturating_add(a[6]))?;
            vm.spent += data.len() as u64 / 16;
            chain(a[0], a[1] != 0, &key, &mut start, &mut data)?;
            put(vm, a[3], 0, &start)?;
            put(vm, a[4], a[5] as usize, &data)?;
            Ok(0)
        },
        // Nothing comes back if the seal is broken.
        "seal" => |vm, a| {
            let (key, start, more) = (all(vm, a[1])?, all(vm, a[2])?, all(vm, a[3])?);
            let data = all(vm, a[4])?;
            vm.spent += data.len() as u64 / 4;
            match seal(a[0] != 0, &key, &start, &more, data, a[5])? {
                Some(out) => give(vm, out),
                None => Ok(0),
            }
        },
        "random" => |vm, a| {
            let mut out = all(vm, a[0])?;
            chance(&mut out);
            put(vm, a[0], 0, &out)?;
            Ok(0)
        },
        _ => return None,
    })
}

fn all(vm: &mut Vm, id: i64) -> Out<Vec<u8>> {
    Ok(vm.bytes(id)?.iter().map(|&b| b as u8).collect())
}

fn taken(vm: &mut Vm, id: i64, from: i64, to: i64) -> Out<Vec<u8>> {
    let data = vm.bytes(id)?;
    let part = range(from, to, data.len(), ARRAY)?;
    Ok(data[part].iter().map(|&b| b as u8).collect())
}

fn put(vm: &mut Vm, id: i64, at: usize, data: &[u8]) -> Out<()> {
    let Body::Bytes(out) = vm.body(id)? else {
        return Err(BAD.into());
    };
    for (out, &b) in out[at..].iter_mut().zip(data) {
        *out = b as i8;
    }
    Ok(())
}

pub(super) fn give(vm: &mut Vm, data: Vec<u8>) -> Out {
    vm.charge(data.len())?;
    vm.heap.used -= data.len();
    let class = vm.class("[B")?;
    let data = data.into_iter().map(|b| b as i8).collect();
    vm.add(class, Body::Bytes(data)).map(i64::from)
}

fn hash(kind: i64, parts: &[&[u8]]) -> Out<Vec<u8>> {
    fn of<D: Digest>(parts: &[&[u8]]) -> Vec<u8> {
        let mut d = D::new();
        parts.iter().for_each(|part| d.update(part));
        d.finalize().to_vec()
    }
    Ok(match kind {
        1 => of::<Sha1>(parts),
        224 => of::<Sha224>(parts),
        256 => of::<Sha256>(parts),
        384 => of::<Sha384>(parts),
        512 => of::<Sha512>(parts),
        _ => return refuse("There is no such hash"),
    })
}

fn mac(kind: i64, key: &[u8], parts: &[&[u8]]) -> Out<Vec<u8>> {
    let size = if kind > 256 { 128 } else { 64 };
    let mut key = match key.len() > size {
        true => hash(kind, &[key])?,
        false => key.to_vec(),
    };
    key.resize(size, 0);
    let side = |by: u8| key.iter().map(|k| k ^ by).collect::<Vec<u8>>();
    let (inner, outer) = (side(0x36), side(0x5c));
    let mut all = vec![&inner[..]];
    all.extend(parts);
    let first = hash(kind, &all)?;
    hash(kind, &[&outer, &first])
}

/// A key from a password: PBKDF2.
fn stretch(kind: i64, key: &[u8], salt: &[u8], rounds: i64, length: i64) -> Out<Vec<u8>> {
    if !(1..=20_000_000).contains(&rounds) || !(0..=1024).contains(&length) {
        return refuse("This would take too long");
    }
    let (length, mut out) = (length as usize, vec![]);
    for block in 1u32.. {
        if out.len() >= length {
            break;
        }
        let mut u = mac(kind, key, &[salt, &block.to_be_bytes()])?;
        let mut sum = u.clone();
        for _ in 1..rounds {
            u = mac(kind, key, &[&u])?;
            sum.iter_mut().zip(&u).for_each(|(s, u)| *s ^= u);
        }
        out.extend(sum);
    }
    out.truncate(length);
    Ok(out)
}

/// AES with one key, one way round.
enum Aes {
    E128(Aes128Enc),
    E192(Aes192Enc),
    E256(Aes256Enc),
    D128(Aes128Dec),
    D192(Aes192Dec),
    D256(Aes256Dec),
}

impl Aes {
    fn new(key: &[u8], open: bool) -> Out<Self> {
        let made = match (key.len(), open) {
            (16, false) => Aes128Enc::new_from_slice(key).ok().map(Self::E128),
            (24, false) => Aes192Enc::new_from_slice(key).ok().map(Self::E192),
            (32, false) => Aes256Enc::new_from_slice(key).ok().map(Self::E256),
            (16, true) => Aes128Dec::new_from_slice(key).ok().map(Self::D128),
            (24, true) => Aes192Dec::new_from_slice(key).ok().map(Self::D192),
            (32, true) => Aes256Dec::new_from_slice(key).ok().map(Self::D256),
            _ => None,
        };
        made.map_or_else(|| refuse("Unsupported key size"), Ok)
    }

    fn turn(&self, block: &mut [u8; 16]) {
        let mut b = Array::from(*block);
        match self {
            Self::E128(c) => c.encrypt_block(&mut b),
            Self::E192(c) => c.encrypt_block(&mut b),
            Self::E256(c) => c.encrypt_block(&mut b),
            Self::D128(c) => c.decrypt_block(&mut b),
            Self::D192(c) => c.decrypt_block(&mut b),
            Self::D256(c) => c.decrypt_block(&mut b),
        }
        *block = b.into();
    }
}

/// Turns whole blocks. `start` is what the next ones go on with.
fn chain(mode: i64, open: bool, key: &[u8], start: &mut [u8], data: &mut [u8]) -> Out<()> {
    let counts = mode == 2;
    let aes = Aes::new(key, open && !counts)?;
    if mode != 0 && start.len() != 16 {
        return refuse("Expected an IV with a length of 16 bytes");
    }
    if !counts && !data.len().is_multiple_of(16) {
        return refuse("This is not made of whole blocks");
    }
    for part in data.chunks_mut(16) {
        let mut block = [0; 16];
        if counts {
            block.copy_from_slice(start);
            aes.turn(&mut block);
            part.iter_mut().zip(block).for_each(|(p, b)| *p ^= b);
            for s in start.iter_mut().rev() {
                *s = s.wrapping_add(1);
                if *s != 0 {
                    break;
                }
            }
            continue;
        }
        block.copy_from_slice(part);
        let before = block;
        if mode == 1 && !open {
            block.iter_mut().zip(&*start).for_each(|(b, s)| *b ^= s);
        }
        aes.turn(&mut block);
        if mode == 1 && open {
            block.iter_mut().zip(&*start).for_each(|(b, s)| *b ^= s);
        }
        if mode == 1 {
            start.copy_from_slice(if open { &before } else { &block });
        }
        part.copy_from_slice(&block);
    }
    Ok(())
}

/// The product in the field that GCM counts in.
fn times(x: u128, y: u128) -> u128 {
    let (mut out, mut v) = (0, y);
    for i in (0..128).rev() {
        out ^= v & 0u128.wrapping_sub(x >> i & 1);
        v = v >> 1 ^ (0xe1 << 120) & 0u128.wrapping_sub(v & 1);
    }
    out
}

/// AES-GCM: turns the data, and puts a seal behind it or looks at the one that is there.
fn seal(
    open: bool,
    key: &[u8],
    start: &[u8],
    more: &[u8],
    mut data: Vec<u8>,
    bits: i64,
) -> Out<Option<Vec<u8>>> {
    let size = match bits {
        96 | 104 | 112 | 120 | 128 => bits as usize / 8,
        _ => return refuse("Unsupported tag length"),
    };
    let aes = Aes::new(key, false)?;
    let mut h = [0; 16];
    aes.turn(&mut h);
    let h = u128::from_be_bytes(h);
    let sum = |parts: [&[u8]; 2]| {
        let mut out = 0;
        for block in parts.iter().flat_map(|part| part.chunks(16)) {
            let mut whole = [0; 16];
            whole[..block.len()].copy_from_slice(block);
            out = times(out ^ u128::from_be_bytes(whole), h);
        }
        let bits = parts.map(|part| part.len() as u128 * 8);
        let lengths = (bits[0] << 64) | bits[1];
        times(out ^ lengths, h)
    };
    let first = match start.len() {
        0 => return refuse("IV must not be empty"),
        12 => {
            let mut whole = [0; 16];
            whole[..12].copy_from_slice(start);
            whole[15] = 1;
            whole
        }
        _ => sum([&[], start]).to_be_bytes(),
    };
    let mut cover = first;
    aes.turn(&mut cover);
    let cover = u128::from_be_bytes(cover);
    let seal = match open {
        true if data.len() < size => return Ok(None),
        true => data.split_off(data.len() - size),
        false => vec![],
    };
    if open {
        let own = (sum([more, &data]) ^ cover).to_be_bytes();
        if own.iter().zip(&seal).fold(0, |all, (a, b)| all | a ^ b) != 0 {
            return Ok(None);
        }
    }
    // Only the last four bytes count, and go round.
    let n = u128::from_be_bytes(first);
    for (i, part) in (1u32..).zip(data.chunks_mut(16)) {
        let low = (n as u32).wrapping_add(i);
        let mut block = (n >> 32 << 32 | u128::from(low)).to_be_bytes();
        aes.turn(&mut block);
        part.iter_mut().zip(block).for_each(|(p, b)| *p ^= b);
    }
    if !open {
        let own = (sum([more, &data]) ^ cover).to_be_bytes();
        data.extend(&own[..size]);
    }
    Ok(Some(data))
}

/// Numbers nobody can know before. Each state has its own secret from the kernel.
fn chance(out: &mut [u8]) {
    let states = [RandomState::new(), RandomState::new()];
    for (i, part) in out.chunks_mut(32).enumerate() {
        let parts = states.each_ref().map(|s| s.hash_one(i).to_le_bytes());
        let more = states.each_ref().map(|s| s.hash_one(!i).to_le_bytes());
        let mixed = Sha256::new()
            .chain_update(parts.as_flattened())
            .chain_update(more.as_flattened())
            .finalize();
        part.copy_from_slice(&mixed[..part.len()]);
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn hex(text: &str) -> Vec<u8> {
        let digit = |i| u8::from_str_radix(&text[i..i + 2], 16).unwrap();
        (0..text.len()).step_by(2).map(digit).collect()
    }

    /// The examples from FIPS 197, NIST SP 800-38A, the GCM specification, RFC 4231 and RFC 6070.
    #[test]
    fn known_answers() {
        let sum = hash(256, &[b"a", b"bc"]).unwrap();
        assert!(sum.starts_with(&hex("ba7816bf8f01cfea")));
        let sum = mac(256, b"Jefe", &[b"what do ya want for nothing?"]).unwrap();
        assert!(sum.starts_with(&hex("5bdcc146bf60754e6a042426089575c7")));
        let key = stretch(1, b"password", b"salt", 4096, 20).unwrap();
        assert_eq!(key, hex("4b007901b765489abead49d926f721d065a429c1"));

        let key = hex("2b7e151628aed2a6abf7158809cf4f3c");
        let plain = hex("6bc1bee22e409f96e93d7e117393172a");
        let count = hex("f0f1f2f3f4f5f6f7f8f9fafbfcfdfeff");
        let zero = hex("000102030405060708090a0b0c0d0e0f");
        for (mode, start, want) in [
            (0, vec![], "3ad77bb40d7a3660a89ecaf32466ef97"),
            (1, zero, "7649abac8119b246cee98e9b12e9197d"),
            (2, count, "874d6191b620e3261bef6864990db6ce"),
        ] {
            let mut data = plain.clone();
            chain(mode, false, &key, &mut start.clone(), &mut data).unwrap();
            assert_eq!(data, hex(want), "{mode}");
            chain(mode, true, &key, &mut start.clone(), &mut data).unwrap();
            assert_eq!(data, plain, "{mode}");
        }

        let key = hex("feffe9928665731c6d6a8f9467308308");
        let start = hex("cafebabefacedbaddecaf888");
        let plain = hex(concat!(
            "d9313225f88406e5a55909c5aff5269a86a7a9531534f7da2e4c303d8a318a721c3c0c95956809532fcf0e24",
            "49a6b525b16aedf5aa0de657ba637b39"
        ));
        let more = hex("feedfacedeadbeeffeedfacedeadbeefabaddad2");
        let sealed = seal(false, &key, &start, &more, plain.clone(), 128);
        let mut sealed = sealed.unwrap().unwrap();
        assert!(sealed.starts_with(&hex("42831ec2217774244b7221b784d0d49c")));
        assert!(sealed.ends_with(&hex("5bc94fbc3221a5db94fae95ae7121a47")));
        let back = seal(true, &key, &start, &more, sealed.clone(), 128).unwrap();
        assert_eq!(back, Some(plain));
        sealed[3] ^= 1;
        let back = seal(true, &key, &start, &more, sealed, 128).unwrap();
        assert_eq!(back, None);
    }

    #[test]
    fn chance_differs() {
        let mut all = [[0; 40]; 2];
        all.iter_mut().for_each(|one| chance(one));
        assert_ne!(all[0], all[1]);
        assert_ne!(all[0][..8], all[0][32..]);
    }
}
