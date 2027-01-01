// SPDX-License-Identifier: GPL-3.0-or-later
//! Packs and unpacks data for `java.util.zip`, piece by piece.
use super::*;
use miniz_oxide::deflate::core::{CompressorOxide, create_comp_flags_from_zip_params};
use miniz_oxide::inflate::stream::InflateState;
use miniz_oxide::{DataFormat, MZError, MZFlush, MZStatus, deflate, inflate};

/// What is between two pieces.
pub(in crate::vm) enum Zip {
    Opens(Box<InflateState>),
    Packs(Box<CompressorOxide>),
}

impl Zip {
    /// Both keep some hundred kilobytes, at most.
    pub fn size(&self) -> usize {
        match self {
            Self::Opens(_) => 44 << 10,
            Self::Packs(_) => 320 << 10,
        }
    }
}

pub(super) fn find(name: &str) -> Option<Native> {
    Some(match name {
        "opens" => |vm, a| {
            let format = match a[0] {
                0 => DataFormat::Zlib,
                _ => DataFormat::Raw,
            };
            vm.peer(Own::Zip(Zip::Opens(InflateState::new_boxed(format))))
        },
        "packs" => |vm, a| {
            let bits = if a[0] == 0 { 15 } else { -15 };
            let flags = create_comp_flags_from_zip_params(a[1].clamp(-1, 9) as i32, bits, 0);
            vm.peer(Own::Zip(Zip::Packs(Box::new(CompressorOxide::new(flags)))))
        },
        // Returns how much came out. The last argument gets how much was taken, and how it stands.
        "work" => |vm, a| {
            let bytes = vm.bytes(a[1])?;
            let part = range(a[2], a[2].saturating_add(a[3]), bytes.len(), ARRAY)?;
            let input: Vec<u8> = bytes[part].iter().map(|&b| b as u8).collect();
            let size = vm.bytes(a[4])?.len();
            let to = range(a[5], a[5].saturating_add(a[6]), size, ARRAY)?;
            let flush = match a[7] {
                0 => MZFlush::None,
                1 => MZFlush::Sync,
                _ => MZFlush::Finish,
            };
            let mut out = vec![0; to.len()];
            let Own::Zip(zip) = vm.own_mut(a[0])? else {
                return Err(BAD.into());
            };
            let done = match zip {
                Zip::Opens(state) => {
                    inflate::stream::inflate(state, &input, &mut out, MZFlush::None)
                }
                Zip::Packs(state) => deflate::stream::deflate(state, &input, &mut out, flush),
            };
            let how = match done.status {
                Ok(MZStatus::StreamEnd) => 1,
                // It only needs more, or more room.
                Ok(_) | Err(MZError::Buf) => 0,
                Err(_) => 2,
            };
            vm.spent += (done.bytes_consumed + done.bytes_written) as u64 / 8;
            if let Body::Bytes(all) = vm.body(a[4])? {
                for (to, from) in all[to.start..].iter_mut().zip(&out[..done.bytes_written]) {
                    *to = *from as i8;
                }
            }
            if let Body::Ints(state) = vm.body(a[8])?
                && let [taken, stands, ..] = &mut state[..]
            {
                (*taken, *stands) = (done.bytes_consumed as i32, how);
            }
            Ok(done.bytes_written as i64)
        },
        _ => return None,
    })
}
