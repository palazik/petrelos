// SPDX-License-Identifier: GPL-3.0-or-later
//! The internet for `petrel.Net`. The host has the connections, and here is what came from them and
//! what waits to be sent. A thread that has to wait rests until there is news about its line.
use super::*;
use crate::net::{NET_WINDOW, NetAsk, NetFailure, NetNews};
use std::collections::VecDeque;

/// No app may have more lines than this.
const MOST: usize = 64;

#[derive(Default)]
struct Line {
    /// The answer to the last question is there.
    ready: bool,
    words: Vec<String>,
    port: u16,
    certificates: Vec<Vec<u8>>,
    /// What came and was not read yet, and how much of it was read since the host was told.
    data: VecDeque<u8>,
    took: usize,
    /// What the host has not sent yet.
    sends: usize,
    ended: bool,
    failed: Option<(NetFailure, String)>,
    /// The threads that wait for news.
    waits: Vec<usize>,
}

#[derive(Default)]
pub(in crate::vm) struct Lines {
    all: HashMap<u32, Line>,
    last: u32,
    pub asks: Vec<NetAsk>,
}

fn problem(why: NetFailure) -> &'static str {
    match why {
        NetFailure::Lost => "java/net/SocketException",
        NetFailure::NoName => "java/net/UnknownHostException",
        NetFailure::Refused => "java/net/ConnectException",
        NetFailure::TooSlow => "java/net/SocketTimeoutException",
        NetFailure::Insecure => "javax/net/ssl/SSLHandshakeException",
    }
}

impl Vm {
    /// What the app asked the internet for since the last time.
    pub(in crate::vm) fn net_asks(&mut self) -> Vec<NetAsk> {
        std::mem::take(&mut self.host.lines.asks)
    }

    /// Tells the app what became of something that it asked for.
    pub(in crate::vm) fn net_news(&mut self, news: NetNews) {
        let (NetNews::Found { line, .. }
        | NetNews::Opened { line, .. }
        | NetNews::Secured { line, .. }
        | NetNews::Sent { line, .. }
        | NetNews::Data { line, .. }
        | NetNews::End { line }
        | NetNews::Failed { line, .. }) = news;
        // The app may have closed it in the meantime.
        let Some(line) = self.host.lines.all.get_mut(&line) else {
            return;
        };
        match news {
            NetNews::Found { addresses, .. } => {
                line.words = addresses;
                line.ready = true;
            }
            NetNews::Opened { port, .. } => {
                line.port = port;
                line.ready = true;
            }
            NetNews::Secured {
                protocol,
                cipher,
                certificates,
                ..
            } => {
                line.words = vec![protocol, cipher];
                line.certificates = certificates;
                line.ready = true;
            }
            NetNews::Sent { count, .. } => line.sends = line.sends.saturating_sub(count as usize),
            NetNews::Data { bytes, .. } => line.data.extend(bytes),
            NetNews::End { .. } => line.ended = true,
            NetNews::Failed { why, text, .. } => {
                line.failed.get_or_insert((why, text));
            }
        }
        for thread in std::mem::take(&mut line.waits) {
            self.unpark(thread);
        }
    }

    pub(in crate::vm) fn set_online(&mut self, online: bool) {
        self.host.online = online;
        if online {
            return;
        }
        let all: Vec<u32> = self.host.lines.all.keys().copied().collect();
        for line in all {
            self.net_news(NetNews::Failed {
                line,
                why: NetFailure::Lost,
                text: "Network is unreachable".to_owned(),
            });
        }
    }

    fn line(&mut self, id: i64) -> Out<&mut Line> {
        let line = self.host.lines.all.get_mut(&(id as u32));
        line.ok_or_else(|| Stop::Raise("java/net/SocketException", "Socket closed".into()))
    }

    /// Rests until there is news, and then the native is called once more. `until` is less than zero if
    /// there is no end to that.
    fn rests<T>(&mut self, id: i64, until: i64) -> Out<T> {
        let (me, now) = (self.current, self.clock());
        if until >= 0 && now >= until {
            return raise("java/net/SocketTimeoutException", "timeout");
        }
        let line = self.line(id)?;
        if !line.waits.contains(&me) {
            line.waits.push(me);
        }
        let until = if until < 0 { i64::MAX } else { until };
        Err(Stop::Again(State::Park(until)))
    }

    /// A line on which an answer has come.
    fn answered(&mut self, id: i64, until: i64) -> Out<&mut Line> {
        let line = self.line(id)?;
        if let Some((why, text)) = line.failed.clone() {
            return raise(problem(why), text);
        }
        if !line.ready {
            return self.rests(id, until);
        }
        self.line(id)
    }

    fn new_line(&mut self, ask: impl FnOnce(u32) -> NetAsk, offline: &'static str) -> Out {
        if !self.host.online {
            return raise(offline, "There is no internet, or this app may not use it");
        }
        let lines = &mut self.host.lines;
        if lines.all.len() >= MOST {
            return raise("java/net/SocketException", "Too many open files");
        }
        lines.last += 1;
        lines.all.insert(lines.last, Line::default());
        lines.asks.push(ask(lines.last));
        Ok(lines.last.into())
    }

    fn end_line(&mut self, id: i64) {
        if let Some(line) = self.host.lines.all.remove(&(id as u32)) {
            let line_id = id as u32;
            self.host.lines.asks.push(NetAsk::Close { line: line_id });
            for thread in line.waits {
                self.unpark(thread);
            }
        }
    }
}

pub(super) fn find(name: &str) -> Option<Native> {
    Some(match name {
        "find" => |vm, a| {
            let name = vm.text(a[0])?;
            vm.new_line(
                |line| NetAsk::Find { line, name },
                "java/net/UnknownHostException",
            )
        },
        "found" => |vm, a| {
            let words = std::mem::take(&mut vm.answered(a[0], a[1])?.words);
            vm.host.lines.all.remove(&(a[0] as u32));
            vm.strings(&words)
        },
        "open" => |vm, a| {
            let address = vm.text(a[0])?;
            let (port, millis) = (a[1] as u16, a[2].clamp(0, 600_000) as u32);
            vm.new_line(
                |line| NetAsk::Open {
                    line,
                    address,
                    port,
                    millis,
                },
                "java/net/ConnectException",
            )
        },
        "opened" => |vm, a| Ok(vm.answered(a[0], a[1])?.port.into()),
        "secure" => |vm, a| {
            let name = vm.text(a[1])?;
            vm.line(a[0])?.ready = false;
            let line = a[0] as u32;
            vm.host.lines.asks.push(NetAsk::Secure { line, name });
            Ok(0)
        },
        "secured" => |vm, a| {
            let words = vm.answered(a[0], a[1])?.words.clone();
            vm.strings(&words)
        },
        "certificate" => |vm, a| {
            let line = vm.line(a[0])?;
            let Some(bytes) = line.certificates.get(a[1] as usize) else {
                return Ok(0);
            };
            let bytes = bytes.iter().map(|&b| b as i8).collect();
            let class = vm.class("[B")?;
            vm.add(class, Body::Bytes(bytes)).map(i64::from)
        },
        "available" => |vm, a| Ok(vm.line(a[0])?.data.len() as i64),
        "read" => |vm, a| {
            let size = vm.bytes(a[1])?.len();
            let to = range(a[2], a[2].saturating_add(a[3]), size, ARRAY)?;
            let line = vm.line(a[0])?;
            if line.data.is_empty() {
                return match line.failed.clone() {
                    _ if line.ended => Ok(-1),
                    Some((why, text)) => raise(problem(why), text),
                    None => vm.rests(a[0], a[4]),
                };
            }
            let count = line.data.len().min(to.len());
            let part: Vec<i8> = line.data.drain(..count).map(|b| b as i8).collect();
            line.took += count;
            // Not for each byte, but before the other side has to stop.
            let took = (line.took >= NET_WINDOW / 4).then(|| std::mem::take(&mut line.took));
            if let Some(took) = took {
                let (line, count) = (a[0] as u32, took as u32);
                vm.host.lines.asks.push(NetAsk::Took { line, count });
            }
            vm.spent += count as u64 / 16;
            let Body::Bytes(out) = vm.body(a[1])? else {
                return Err(BAD.into());
            };
            out[to.start..to.start + count].copy_from_slice(&part);
            Ok(count as i64)
        },
        // Returns how much it has taken, which is more than nothing.
        "write" => |vm, a| {
            let bytes = vm.bytes(a[1])?;
            let part = range(a[2], a[2].saturating_add(a[3]), bytes.len(), ARRAY)?;
            let all: Vec<u8> = bytes[part].iter().map(|&b| b as u8).collect();
            let line = vm.line(a[0])?;
            if let Some((why, text)) = line.failed.clone() {
                return raise(problem(why), text);
            }
            let room = NET_WINDOW.saturating_sub(line.sends).min(all.len());
            if room == 0 && !all.is_empty() {
                return vm.rests(a[0], -1);
            }
            line.sends += room;
            vm.spent += room as u64 / 16;
            let (line, bytes) = (a[0] as u32, all[..room].to_vec());
            vm.host.lines.asks.push(NetAsk::Send { line, bytes });
            Ok(room as i64)
        },
        "done" => |vm, a| {
            vm.line(a[0])?;
            let line = a[0] as u32;
            vm.host.lines.asks.push(NetAsk::Done { line });
            Ok(0)
        },
        "close" => |vm, a| {
            vm.end_line(a[0]);
            Ok(0)
        },
        _ => return None,
    })
}
