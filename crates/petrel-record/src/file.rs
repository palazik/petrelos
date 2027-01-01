// SPDX-License-Identifier: GPL-3.0-or-later
//! An MP4 file with one row of pictures. While it is written it consists of pieces of about a second,
//! and whatever is there can be played, also if nobody ever ends it. In the end it gets one table for
//! everything, as programs that cut films like it better, and the pieces are hidden.

use std::io::{self, Seek, SeekFrom, Write};

/// Steps in a second.
pub const SECOND: u64 = 90_000;

/// The place that hides the pieces in the end: an empty box of 16 bytes, right after the first.
const HIDE: u64 = 32;

struct Sample {
    size: u32,
    time: u32,
    whole: bool,
}

pub struct File<W> {
    out: W,
    size: (u32, u32),
    settings: [Vec<u8>; 2],
    /// Bytes that are written.
    bytes: u64,
    /// What is not written yet.
    data: Vec<u8>,
    /// All pictures. The time of the last one is not known before the next one comes.
    samples: Vec<Sample>,
    /// Where a piece begins: in the file, and its first picture.
    pieces: Vec<(u64, usize)>,
    /// The first picture that is not written yet, and when it is shown.
    first: usize,
    first_at: u64,
    last_at: u64,
}

/// A box: its size, its name, and what is in it.
fn pack(name: &[u8; 4], parts: &[&[u8]]) -> Vec<u8> {
    let size = 8 + parts.iter().map(|part| part.len()).sum::<usize>();
    let mut out = Vec::with_capacity(size);
    out.extend_from_slice(&(size as u32).to_be_bytes());
    out.extend_from_slice(name);
    parts.iter().for_each(|part| out.extend_from_slice(part));
    out
}

fn words(words: &[u32]) -> Vec<u8> {
    words.iter().flat_map(|word| word.to_be_bytes()).collect()
}

/// A table: how many lines, and the lines.
fn table(name: &[u8; 4], count: usize, lines: &[u32]) -> Vec<u8> {
    pack(name, &[&words(&[0, count as u32]), &words(lines)])
}

impl<W: Write + Seek> File<W> {
    /// `settings` are the two units that describe the pictures.
    pub fn new(mut out: W, size: (u32, u32), settings: [Vec<u8>; 2]) -> io::Result<Self> {
        let first = pack(b"ftyp", &[b"isom\0\0\x02\0isomiso5avc1mp41"]);
        debug_assert_eq!(first.len() as u64, HIDE);
        out.write_all(&first)?;
        out.write_all(&pack(b"free", &[&[0; 8]]))?;
        let mut file = Self {
            out,
            size,
            settings,
            bytes: HIDE + 16,
            data: Vec::new(),
            samples: Vec::new(),
            pieces: Vec::new(),
            first: 0,
            first_at: 0,
            last_at: 0,
        };
        let about = file.about(false);
        file.put(&about)?;
        Ok(file)
    }

    fn put(&mut self, bytes: &[u8]) -> io::Result<()> {
        self.out.write_all(bytes)?;
        self.bytes += bytes.len() as u64;
        Ok(())
    }

    /// Bytes so far, also those that still wait.
    pub fn bytes(&self) -> u64 {
        self.bytes + self.data.len() as u64
    }

    /// Adds a picture that is shown from `at` on.
    pub fn add(&mut self, picture: &[u8], whole: bool, at: u64) -> io::Result<()> {
        let at = self.end_last(at);
        if at - self.first_at >= SECOND {
            self.flush()?;
            self.first_at = at;
        }
        self.data.extend_from_slice(picture);
        self.samples.push(Sample {
            size: picture.len() as u32,
            time: 0,
            whole,
        });
        self.last_at = at;
        Ok(())
    }

    /// The last picture was there until now. Returns when that is: later than it began.
    fn end_last(&mut self, at: u64) -> u64 {
        let Some(last) = self.samples.last_mut() else {
            self.first_at = at;
            return at;
        };
        let time = at.saturating_sub(self.last_at).clamp(1, u32::MAX.into());
        last.time = time as u32;
        self.last_at + time
    }

    /// Writes a piece with all that waits.
    fn flush(&mut self) -> io::Result<()> {
        let samples = &self.samples[self.first..];
        if samples.is_empty() {
            return Ok(());
        }
        let number = self.pieces.len() as u32 + 1;
        let lines = samples.iter().flat_map(|sample| {
            let kind = if sample.whole {
                0x0200_0000
            } else {
                0x0101_0000
            };
            [sample.time, sample.size, kind]
        });
        let lines = words(&lines.collect::<Vec<_>>());
        let piece = |start: u32| {
            let run = [0x701, samples.len() as u32, start];
            let track = [
                pack(b"tfhd", &[&words(&[0x2_0000, 1])]),
                pack(
                    b"tfdt",
                    &[&words(&[0x100_0000]), &self.first_at.to_be_bytes()],
                ),
                pack(b"trun", &[&words(&run), &lines]),
            ]
            .concat();
            let head = pack(b"mfhd", &[&words(&[0, number])]);
            pack(b"moof", &[&head, &pack(b"traf", &[&track])])
        };
        let size = piece(0).len() as u32;
        let head = piece(size + 8);
        self.put(&head)?;
        self.put(&words(&[self.data.len() as u32 + 8]))?;
        self.put(b"mdat")?;
        self.pieces.push((self.bytes, self.first));
        let data = std::mem::take(&mut self.data);
        self.put(&data)?;
        self.data = data;
        self.data.clear();
        self.first = self.samples.len();
        Ok(())
    }

    /// Ends the file. The last picture is there until `at`.
    pub fn finish(mut self, at: u64) -> io::Result<W> {
        self.end_last(at);
        self.flush()?;
        // First the table is there, and then everything else is hidden: it can be played at any time.
        let end = self.bytes;
        let about = self.about(true);
        self.put(&about)?;
        self.out.flush()?;
        self.out.seek(SeekFrom::Start(HIDE))?;
        self.out.write_all(&words(&[1]))?;
        self.out.write_all(b"mdat")?;
        self.out.write_all(&(end - HIDE).to_be_bytes())?;
        self.out.flush()?;
        Ok(self.out)
    }

    /// What is in the file. `all` is with the table of all pictures, and otherwise it says that there
    /// are pieces.
    fn about(&self, all: bool) -> Vec<u8> {
        let one = 0x1_0000;
        let same = [one, 0, 0, 0, one, 0, 0, 0, 0x4000_0000];
        let (width, height) = self.size;
        let samples = if all { &self.samples[..] } else { &[] };
        let time: u64 = samples.iter().map(|sample| u64::from(sample.time)).sum();
        let time = u32::try_from(time).unwrap_or(u32::MAX);
        let steps = SECOND as u32;

        let mut film = vec![0, 0, 0, steps, time, one, 0x0100_0000, 0, 0];
        film.extend(same);
        film.extend([0, 0, 0, 0, 0, 0, 2]);
        let mut track = vec![3, 0, 0, 1, 0, time, 0, 0, 0, 0];
        track.extend(same);
        track.extend([width << 16, height << 16]);

        let boxes = [
            pack(
                b"mdhd",
                // The language is not known.
                &[&words(&[0, 0, 0, steps, time, 0x55C4_0000])],
            ),
            pack(b"hdlr", &[&words(&[0, 0]), b"vide", &[0; 12], b"Screen\0"]),
            pack(
                b"minf",
                &[
                    &pack(b"vmhd", &[&words(&[1, 0, 0])]),
                    &pack(
                        b"dinf",
                        &[&pack(
                            b"dref",
                            &[&words(&[0, 1]), &pack(b"url ", &[&words(&[1])])],
                        )],
                    ),
                    &self.tables(samples),
                ],
            ),
        ]
        .concat();
        let track = [pack(b"tkhd", &[&words(&track)]), pack(b"mdia", &[&boxes])].concat();
        let mut parts = vec![pack(b"mvhd", &[&words(&film)]), pack(b"trak", &[&track])];
        if !all {
            let usual = pack(b"trex", &[&words(&[0, 1, 1, 0, 0, 0])]);
            parts.push(pack(b"mvex", &[&usual]));
        }
        pack(b"moov", &[&parts.concat()])
    }

    fn tables(&self, samples: &[Sample]) -> Vec<u8> {
        let [about, more] = &self.settings;
        let short = |number: usize| (number as u16).to_be_bytes();
        let avc = pack(
            b"avcC",
            &[
                &[1, about[1], about[2], about[3], 0xFF, 0xE1],
                &short(about.len()),
                about,
                &[1],
                &short(more.len()),
                more,
            ],
        );
        // BT.709, from 16 to 235.
        let colours = pack(b"colr", &[b"nclx", &[0, 1, 0, 1, 0, 1, 0]]);
        let (width, height) = self.size;
        let entry = pack(
            b"avc1",
            &[
                &words(&[0, 1, 0, 0, 0, 0]),
                &words(&[width << 16 | height, 0x48_0000, 0x48_0000, 0]),
                &short(1),
                &[0; 32],
                &[0, 24, 0xFF, 0xFF],
                &avc,
                &colours,
            ],
        );

        let mut times: Vec<u32> = Vec::new();
        for sample in samples {
            match times.as_mut_slice() {
                [.., count, time] if *time == sample.time => *count += 1,
                _ => times.extend([1, sample.time]),
            }
        }
        let whole = (1..).zip(samples).filter(|(_, sample)| sample.whole);
        let whole: Vec<u32> = whole.map(|(number, _)| number).collect();
        let pieces = if samples.is_empty() {
            &[]
        } else {
            &self.pieces[..]
        };
        let mut groups: Vec<u32> = Vec::new();
        for (i, (_, first)) in pieces.iter().enumerate() {
            let next = pieces.get(i + 1).map_or(samples.len(), |next| next.1);
            let count = (next - first) as u32;
            if groups.last_chunk::<2>().is_none_or(|last| last[0] != count) {
                groups.extend([i as u32 + 1, count, 1]);
            }
        }
        let sizes: Vec<u32> = samples.iter().map(|sample| sample.size).collect();
        let places = pieces
            .iter()
            .flat_map(|(at, _)| [(at >> 32) as u32, *at as u32]);
        let places: Vec<u32> = places.collect();
        let mut tables = vec![
            pack(b"stsd", &[&words(&[0, 1]), &entry]),
            table(b"stts", times.len() / 2, &times),
            table(b"stsc", groups.len() / 3, &groups),
            pack(
                b"stsz",
                &[&words(&[0, 0, sizes.len() as u32]), &words(&sizes)],
            ),
            table(b"co64", pieces.len(), &places),
        ];
        if !samples.is_empty() {
            tables.push(table(b"stss", whole.len(), &whole));
        }
        pack(b"stbl", &[&tables.concat()])
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::io::Cursor;

    /// The names and the contents of the boxes.
    fn boxes(mut bytes: &[u8]) -> Vec<(String, &[u8])> {
        let mut found = Vec::new();
        while !bytes.is_empty() {
            let mut size = u32::from_be_bytes(*bytes.first_chunk().unwrap()) as usize;
            let mut head = 8;
            if size == 1 {
                size = u64::from_be_bytes(bytes[8..16].try_into().unwrap()) as usize;
                head = 16;
            }
            let name = String::from_utf8(bytes[4..8].to_vec()).unwrap();
            found.push((name, &bytes[head..size]));
            bytes = &bytes[size..];
        }
        found
    }

    fn names(bytes: &[u8]) -> String {
        let names: Vec<String> = boxes(bytes).into_iter().map(|found| found.0).collect();
        names.join(" ")
    }

    fn inside<'a>(bytes: &'a [u8], path: &str) -> &'a [u8] {
        path.split(' ').fold(bytes, |bytes, name| {
            let found = boxes(bytes).into_iter().find(|found| found.0 == name);
            found.unwrap_or_else(|| panic!("no {name}")).1
        })
    }

    fn film() -> File<Cursor<Vec<u8>>> {
        let settings = [vec![0x67, 66, 192, 32, 9], vec![0x68, 1]];
        let mut file = File::new(Cursor::new(Vec::new()), (720, 1584), settings).unwrap();
        for i in 0..150_u64 {
            let picture = vec![i as u8; 10 + i as usize];
            file.add(&picture, i % 100 == 0, i * 1500).unwrap();
        }
        file
    }

    #[test]
    fn what_was_cut_off_is_a_film_too() {
        let bytes = film().out.into_inner();
        assert_eq!(names(&bytes), "ftyp free moov moof mdat moof mdat");
        assert_eq!(names(inside(&bytes, "moov")), "mvhd trak mvex");
        let run = inside(&bytes, "moof traf trun");
        assert_eq!(run[4..8], 60_u32.to_be_bytes());
        // The first picture is where it says, counted from the beginning of the piece.
        let moof = bytes.windows(4).position(|w| w == b"moof").unwrap() - 4;
        let start = u32::from_be_bytes(run[8..12].try_into().unwrap()) as usize;
        assert_eq!(
            bytes[moof + start..][..11],
            [0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1]
        );
    }

    #[test]
    fn a_whole_one_has_one_table() {
        let bytes = film().finish(150 * 1500 + 90_000).unwrap().into_inner();
        assert_eq!(names(&bytes), "ftyp mdat moov");
        let table = |name: &str| inside(&bytes, &format!("moov trak mdia minf stbl {name}"));
        let numbers = |name: &str| -> Vec<u32> {
            let (words, _) = table(name).as_chunks::<4>();
            words.iter().map(|word| u32::from_be_bytes(*word)).collect()
        };
        assert_eq!(numbers("stts"), [0, 2, 149, 1500, 1, 91_500]);
        assert_eq!(numbers("stss"), [0, 2, 1, 101]);
        assert_eq!(numbers("stsc"), [0, 2, 1, 60, 1, 3, 30, 1]);
        assert_eq!(numbers("stsz")[..5], [0, 0, 150, 10, 11]);
        let places = numbers("co64");
        assert_eq!(places[1], 3);
        for (i, first) in [0, 60, 120].into_iter().enumerate() {
            let at = places[3 + i * 2] as usize;
            assert_eq!(bytes[at..at + 10], [first; 10]);
        }
    }
}
