// SPDX-License-Identifier: GPL-3.0-or-later
//! Uses an app with the real internet before its picture is taken: "net:weather:Riga" looks for a
//! place, chooses the first one and opens it, and "net:web:example.com" opens a page. What follows is done with fingers: "200,300" taps there,
//! "200,700>200,300" swipes.

use std::error::Error;
use std::path::PathBuf;
use std::time::{Duration, Instant};

use petrel_net::Net;
use petrel_shell::{HEIGHT, Key, Phase, Shell, WIDTH};

/// How long an answer may take.
const PATIENCE: Duration = Duration::from_secs(40);

pub struct Live {
    net: Net,
}

type Draw<'a> = &'a mut dyn FnMut(&mut Shell) -> (bool, f64);

impl Live {
    /// Downloads go to a folder in `root`.
    pub fn new(root: PathBuf) -> Self {
        Self {
            net: Net::start(root, || {}),
        }
    }

    /// Goes through all steps. `draw` makes a frame, and tells whether anything moves and the time.
    pub fn play(&self, shell: &mut Shell, words: &str, draw: Draw) -> Result<(), Box<dyn Error>> {
        let (app, rest) = words
            .split_once(':')
            .ok_or("an app and a text are needed")?;
        let (text, steps) = rest.split_once('|').unwrap_or((rest, ""));
        shell.set_net(Vec::new());
        match app {
            "weather" => {
                self.tap(shell, (WIDTH - 62.0, HEIGHT - 86.0), draw);
                self.write(shell, text, draw);
                self.tap(shell, (200.0, 248.0), draw);
                self.tap(shell, (200.0, 200.0), draw);
            }
            "web" => {
                self.tap(shell, (200.0, 175.0), draw);
                self.write(shell, &format!("{text}\n"), draw);
            }
            _ => return Err(format!("{app} does not use the internet").into()),
        }
        for step in steps.split('|').filter(|step| !step.is_empty()) {
            let place = |word: &str| -> Result<(f32, f32), Box<dyn Error>> {
                let (x, y) = word.split_once(',').ok_or("a tap is x,y")?;
                Ok((x.parse()?, y.parse()?))
            };
            match step.split_once('>') {
                Some((from, to)) => self.swipe(shell, place(from)?, place(to)?, draw),
                None => self.tap(shell, place(step)?, draw),
            }
        }
        Ok(())
    }

    /// Draws until nothing moves and nothing is awaited.
    fn settle(&self, shell: &mut Shell, draw: Draw) -> f64 {
        let start = Instant::now();
        loop {
            let news = self.net.exchange(shell);
            let (moves, now) = draw(shell);
            // What this frame asked for is part of it.
            let news = news | self.net.exchange(shell);
            if !moves && !news && !self.net.is_busy() {
                return now;
            }
            if start.elapsed() > PATIENCE {
                println!("it goes on for too long");
                return now;
            }
            if !moves {
                std::thread::sleep(Duration::from_millis(5));
            }
        }
    }

    fn write(&self, shell: &mut Shell, text: &str, draw: Draw) {
        for letter in text.chars() {
            shell.write(if letter == '\n' {
                Key::Enter
            } else {
                Key::Char(letter)
            });
            draw(shell);
        }
        self.settle(shell, draw);
    }

    fn tap(&self, shell: &mut Shell, at: (f32, f32), draw: Draw) {
        self.swipe(shell, at, at, draw);
    }

    fn swipe(&self, shell: &mut Shell, from: (f32, f32), to: (f32, f32), draw: Draw) {
        let mut time = self.settle(shell, draw);
        shell.touch(0, Phase::Down, from.0, from.1, time);
        for step in 1..=12 {
            time = draw(shell).1;
            let t = step as f32 / 12.0;
            let at = (from.0 + (to.0 - from.0) * t, from.1 + (to.1 - from.1) * t);
            shell.touch(0, Phase::Move, at.0, at.1, time);
        }
        shell.touch(0, Phase::Up, to.0, to.1, time);
        self.settle(shell, draw);
    }
}
