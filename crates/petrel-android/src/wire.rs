// SPDX-License-Identifier: GPL-3.0-or-later
//! The messages between an app's process and the shell's side: four bytes with the length, one that
//! says what it is, and then its parts.

use std::io::{self, Read, Write};

/// The longest message to an app, which has its .apk file, and the longest from it.
pub const MOST_IN: usize = (128 << 20) + 1;
pub const MOST_OUT: usize = 20 << 20;

/// To an app's process.
pub mod to {
    pub const PACKAGE: u8 = 0;
    pub const START: u8 = 1;
    pub const TOUCH: u8 = 2;
    pub const TYPE: u8 = 3;
    pub const DELETE: u8 = 4;
    pub const BACK: u8 = 5;
    pub const SHOW: u8 = 6;
    /// The last frame has arrived, so there may be another.
    pub const NEXT: u8 = 7;
    /// Only to be answered.
    pub const PING: u8 = 8;
    /// Save and end.
    pub const QUIT: u8 = 9;
    /// What became of something that it wanted from the internet.
    pub const NET: u8 = 10;
    /// Whether it may use the internet, and there is one.
    pub const ONLINE: u8 = 11;
    /// Somebody has tapped one of its notifications.
    pub const NOTICE: u8 = 12;
    /// What is in the clipboard, if it may know.
    pub const CLIP: u8 = 13;
    /// The file that was chosen, if one was.
    pub const GIVEN: u8 = 14;
    /// What became of reading or writing a file.
    pub const DOCUMENT: u8 = 15;
    /// A file that is opened with it, or sent to it.
    pub const OPENS: u8 = 16;
    /// Only its icon is wanted.
    pub const LOOK: u8 = 17;
}

/// From an app's process.
pub mod from {
    pub const INFO: u8 = 0;
    pub const PICTURE: u8 = 1;
    /// All pictures so far are not needed any more.
    pub const FORGET: u8 = 2;
    pub const FRAME: u8 = 3;
    pub const SAYS: u8 = 4;
    pub const VIBRATES: u8 = 5;
    pub const SAVED: u8 = 6;
    pub const PONG: u8 = 7;
    pub const OVER: u8 = 8;
    /// What it wants from the internet.
    pub const NET: u8 = 9;
    /// Shows a notification, or takes it back.
    pub const NOTICE: u8 = 10;
    pub const WITHDRAW: u8 = 11;
    /// Puts a text into the clipboard, or wants to read it.
    pub const COPY: u8 = 12;
    pub const PASTE: u8 = 13;
    /// Opens an address of the web.
    pub const BROWSE: u8 = 14;
    /// Lets the user choose a file, and reads and writes such a file.
    pub const PICK: u8 = 15;
    pub const READ: u8 = 16;
    pub const WRITE: u8 = 17;
    /// Its icon, and the colour around it if it covers the whole tile.
    pub const ICON: u8 = 18;
}

/// What a frame consists of.
pub mod draw {
    pub const SHAPE: u8 = 0;
    pub const OUTLINE: u8 = 1;
    pub const TEXT: u8 = 2;
    pub const PICTURE: u8 = 3;
    pub const CLIP: u8 = 4;
    pub const POP: u8 = 5;
    pub const LINE: u8 = 6;
    pub const SHADOW: u8 = 7;
}

pub struct Message(Vec<u8>);

impl Message {
    pub fn new(kind: u8) -> Self {
        Self(vec![0, 0, 0, 0, kind])
    }

    pub fn kind(&self) -> u8 {
        self.0[4]
    }

    pub fn byte(mut self, value: u8) -> Self {
        self.0.push(value);
        self
    }

    pub fn number(mut self, value: u32) -> Self {
        self.0.extend(value.to_le_bytes());
        self
    }

    pub fn long(mut self, value: u64) -> Self {
        self.0.extend(value.to_le_bytes());
        self
    }

    pub fn numbers(mut self, values: &[f32]) -> Self {
        self.0
            .extend(values.iter().flat_map(|value| value.to_le_bytes()));
        self
    }

    pub fn bytes(mut self, bytes: &[u8]) -> Self {
        self = self.number(bytes.len() as u32);
        self.0.extend(bytes);
        self
    }

    /// Bytes up to the end of the message.
    pub fn raw(mut self, bytes: &[u8]) -> Self {
        self.0.extend(bytes);
        self
    }

    pub fn finish(mut self) -> Vec<u8> {
        let long = (self.0.len() - 4) as u32;
        self.0[..4].copy_from_slice(&long.to_le_bytes());
        self.0
    }

    pub fn send(self, to: &mut impl Write) -> io::Result<()> {
        to.write_all(&self.finish())?;
        to.flush()
    }
}

/// Reads one message: what it is, and its parts. `None` at the end.
pub fn receive(from: &mut impl Read, most: usize) -> io::Result<Option<(u8, Vec<u8>)>> {
    let mut long = [0; 4];
    match from.read_exact(&mut long) {
        Ok(()) => {}
        Err(error) if error.kind() == io::ErrorKind::UnexpectedEof => return Ok(None),
        Err(error) => return Err(error),
    }
    let long = u32::from_le_bytes(long) as usize;
    if long == 0 || long > most {
        return Err(io::ErrorKind::InvalidData.into());
    }
    let mut kind = [0];
    from.read_exact(&mut kind)?;
    let mut rest = Vec::new();
    // Room is made as the bytes come in, not because somebody says that they will.
    let read = from.take(long as u64 - 1).read_to_end(&mut rest)?;
    if read != long - 1 {
        return Err(io::ErrorKind::UnexpectedEof.into());
    }
    Ok(Some((kind[0], rest)))
}

/// The parts of a message. `None` as soon as something does not fit.
pub struct Parts<'a>(pub &'a [u8]);

impl<'a> Parts<'a> {
    fn take(&mut self, count: usize) -> Option<&'a [u8]> {
        let (part, rest) = self.0.split_at_checked(count)?;
        self.0 = rest;
        Some(part)
    }

    pub fn is_empty(&self) -> bool {
        self.0.is_empty()
    }

    pub fn byte(&mut self) -> Option<u8> {
        self.take(1).map(|part| part[0])
    }

    pub fn number(&mut self) -> Option<u32> {
        Some(u32::from_le_bytes(self.take(4)?.try_into().ok()?))
    }

    pub fn long(&mut self) -> Option<u64> {
        Some(u64::from_le_bytes(self.take(8)?.try_into().ok()?))
    }

    /// Numbers that can be drawn with.
    pub fn numbers<const N: usize>(&mut self) -> Option<[f32; N]> {
        let mut numbers = [0.0; N];
        for number in &mut numbers {
            *number = f32::from_le_bytes(self.take(4)?.try_into().ok()?);
            if !number.is_finite() || number.abs() > 1e6 {
                return None;
            }
        }
        Some(numbers)
    }

    pub fn bytes(&mut self) -> Option<&'a [u8]> {
        let count = self.number()? as usize;
        self.take(count)
    }

    pub fn text(&mut self) -> Option<String> {
        self.bytes()
            .map(|bytes| String::from_utf8_lossy(bytes).into_owned())
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parts_come_out_as_they_went_in() {
        let message = Message::new(9)
            .byte(1)
            .number(2)
            .long(3)
            .numbers(&[4.5, -5.0])
            .bytes(b"six")
            .finish();
        let mut stream = &message[..];
        let (kind, parts) = receive(&mut stream, 100).unwrap().unwrap();
        assert_eq!(kind, 9);
        let mut parts = Parts(&parts);
        assert_eq!(parts.byte(), Some(1));
        assert_eq!(parts.number(), Some(2));
        assert_eq!(parts.long(), Some(3));
        assert_eq!(parts.numbers(), Some([4.5, -5.0]));
        assert_eq!(parts.text().as_deref(), Some("six"));
        assert!(parts.is_empty() && parts.byte().is_none());
        assert!(receive(&mut stream, 100).unwrap().is_none());
    }

    #[test]
    fn what_is_broken_is_refused() {
        let message = Message::new(1).bytes(&[7; 50]).finish();
        assert!(receive(&mut &message[..], 20).is_err(), "too long");
        assert!(receive(&mut &message[..30], 100).is_err(), "cut off");
        assert!(receive(&mut &[0, 0, 0, 0, 1][..], 100).is_err(), "empty");
        let nothing = f32::NAN.to_le_bytes();
        assert_eq!(Parts(&nothing).numbers::<1>(), None);
        assert_eq!(Parts(&[9, 0, 0, 0, 1]).bytes(), None);
    }
}
