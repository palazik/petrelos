// SPDX-License-Identifier: GPL-3.0-or-later
//! The calculator: what was typed, and what it comes to.

use petrel_render::{Align, Look, Rect, mix};

use crate::apps::App;
use crate::flow::Flow;
use crate::ui::{Feel, Id, Kind, Style, Ui, id, nth};
use crate::wifi::fit;
use crate::{BOLD, HEIGHT, MARGIN, MEDIUM, WIDTH, faded, icons, lerp};

const LONGEST: usize = 40;
/// How many sums it remembers, and how tall each one is.
const PAST: usize = 40;
const LINE: f32 = 42.0;

#[derive(Default)]
pub struct Calculator {
    typed: String,
    /// The line above is a finished result: a digit starts anew, an operator goes on from it.
    done: bool,
    /// What was worked out before, and what it came to. The newest one is the last.
    past: Vec<(String, String)>,
    rows: Flow<(String, String)>,
    /// How many there ever were, to tell them apart.
    count: u64,
    /// The list goes down to a new one.
    follows: bool,
}

fn operator(c: char) -> bool {
    matches!(c, '+' | '−' | '×' | '÷')
}

/// As it is typed on a keyboard, with other signs than here.
fn from_keyboard(text: &str) -> String {
    let signs = text.chars().filter(|c| *c != ' ').map(|c| match c {
        '*' | 'x' => '×',
        '/' | ':' => '÷',
        '-' => '−',
        ',' => '.',
        c => c,
    });
    signs.collect()
}

/// What something comes to that somebody searches for, if there is anything to work out.
pub(crate) fn calculate(text: &str) -> Option<String> {
    let typed = from_keyboard(text);
    let sum = typed.len() <= LONGEST && typed.contains(|c: char| c.is_ascii_digit());
    let sum = Calculator {
        typed: if sum { typed } else { String::new() },
        ..Calculator::default()
    };
    sum.result()
}

impl Calculator {
    #[cfg(test)]
    fn typed(&self) -> &str {
        &self.typed
    }

    /// The result so far, unless there is nothing to work out.
    pub fn result(&self) -> Option<String> {
        if self.done || !self.typed.chars().skip(1).any(operator) {
            return None;
        }
        Some(match evaluate(&self.typed)? {
            value if value.is_finite() => written(value),
            _ => "Not a number".to_owned(),
        })
    }

    pub fn press(&mut self, key: char) {
        match key {
            'C' => self.typed.clear(),
            '<' => match self.power() {
                Some(start) => self.typed.truncate(start),
                None => drop(self.typed.pop()),
            },
            '=' => {
                if let Some(value) = evaluate(&self.typed).filter(|value| value.is_finite()) {
                    let sum = std::mem::replace(&mut self.typed, written(value));
                    if !self.done && sum != self.typed {
                        self.remember(sum, self.typed.clone());
                    }
                    self.done = true;
                }
                return;
            }
            _ if self.done && !operator(key) => {
                self.typed.clear();
                self.add(key);
            }
            _ => self.add(key),
        }
        self.done = false;
    }

    fn remember(&mut self, sum: String, result: String) {
        if self.past.len() == PAST {
            self.past.remove(0);
        }
        self.past.push((sum, result));
        self.count += 1;
        self.follows = true;
    }

    /// Takes an earlier result: as the next number where one can stand, or else from the start.
    fn reuse(&mut self, result: &str) {
        let last = self.typed.chars().last();
        let goes_on = !self.done && last.is_some_and(|c| operator(c) || c == '(');
        if !goes_on {
            self.typed.clear();
        }
        if self.typed.len() + result.len() <= LONGEST {
            self.typed.push_str(result);
        }
        self.done = false;
    }

    /// The sums from before, above the line that is typed.
    fn history(&mut self, ui: &mut Ui) {
        let t = ui.theme;
        let first = self.count - self.past.len() as u64;
        let all: Vec<_> = (first..).zip(self.past.iter().cloned()).collect();
        let some = !all.is_empty();
        let area = Rect::new(0.0, 52.0, WIDTH, 172.0);
        let mut taken = None;
        let mut rows = std::mem::take(&mut self.rows);
        rows.set(ui, all);
        ui.scroll(id("past"), area, |ui, _| {
            let tall = rows.arrange(ui, 0.0, |_, _| LINE);
            // Only as long as it follows: a finger can look at older ones.
            self.follows = self.follows && ui.scroll_along(id("past"), tall) && rows.moves;
            // A few stand right above the line, and not at the top.
            let above = (area.h - tall).max(0.0);
            ui.group((0.0, above), 1.0, (0.0, 0.0), 1.0, |ui| {
                rows.draw(ui, |ui, (sum, result), at, r| {
                    let key = nth(id("past sum"), at.unwrap_or(PAST));
                    let down = ui.pressed(key);
                    if at.is_some() && ui.tap(key, Rect::new(96.0, r.y, WIDTH - 96.0, r.h)) {
                        taken = Some(result.clone());
                    }
                    let (right, y) = (WIDTH - 28.0, r.y + 27.0);
                    let ink = mix(t.ink, t.accent, down);
                    let wide = ui.p.width(result, 19.0, BOLD).min(200.0);
                    let result = fit(ui.p, result, 19.0, BOLD, 200.0);
                    ui.p.text(right, y, &result, 19.0, BOLD, ink, Align::Right);
                    let room = right - wide - 14.0 - 84.0;
                    let sum = fit(ui.p, &format!("{sum} ="), 16.0, MEDIUM, room);
                    let x = right - wide - 10.0;
                    ui.p.text(x, y, &sum, 16.0, MEDIUM, t.soft, Align::Right);
                });
            });
            tall
        });
        self.rows = rows;
        if let Some(result) = taken {
            self.reuse(&result);
            ui.feel(Feel::Tick);
        }
        let there = ui.to(id("can clear"), f32::from(u8::from(some)), 0.26, 1.0);
        let deaf = ui.deaf;
        ui.deaf |= !some;
        let at = (MARGIN + 24.0, 82.0);
        ui.group((0.0, 0.0), 0.8 + 0.2 * there, at, there, |ui| {
            if ui.round(id("clear past"), at, 44.0, icons::TRASH, Style::Quiet) {
                self.past.clear();
            }
        });
        ui.deaf = deaf;
    }

    /// Where the last number begins, if it is a result like 1e13. Such a number is not changed by
    /// single digits, because half of one means something else.
    fn power(&self) -> Option<usize> {
        let (digits, power) = self.typed.rsplit_once('e')?;
        let power = power.strip_prefix('−').unwrap_or(power);
        if !power.chars().all(|c| c.is_ascii_digit()) {
            return None;
        }
        let number = digits.trim_end_matches(|c: char| c.is_ascii_digit() || c == '.');
        Some(number.len())
    }

    /// Adds only what can stand there, so that wrong input cannot be typed.
    fn add(&mut self, key: char) {
        if self.typed.chars().count() >= LONGEST {
            return;
        }
        if self.power().is_some() && (key.is_ascii_digit() || key == '.') {
            return;
        }
        let last = self.typed.chars().last();
        let open = self.typed.matches('(').count() > self.typed.matches(')').count();
        let after_value = last.is_some_and(|c| c.is_ascii_digit() || matches!(c, '.' | ')'));
        match key {
            '0'..='9' if last != Some(')') => {}
            '.' => {
                let number = self.typed.rsplit(|c: char| !c.is_ascii_digit() && c != '.');
                let number = number.into_iter().next().unwrap_or("");
                if number.contains('.') || last == Some(')') {
                    return;
                }
                if number.is_empty() {
                    self.typed.push('0');
                }
            }
            '(' if !after_value => {}
            ')' if open && after_value => {}
            '−' if last.is_none() || last == Some('(') => {}
            _ if operator(key) && after_value => {}
            _ if operator(key) && last.is_some_and(operator) && self.typed.chars().count() > 1 => {
                self.typed.pop(); // the last one counts
                if self.typed.ends_with('(') {
                    return;
                }
            }
            _ => return,
        }
        self.typed.push(key);
    }
}

fn evaluate(text: &str) -> Option<f64> {
    // What is still open at the end does not count yet.
    let text = text.trim_end_matches(|c| operator(c) || c == '(');
    let mut rest: Vec<char> = text.chars().rev().collect();
    let value = sum(&mut rest);
    rest.is_empty().then_some(value?)
}

fn sum(rest: &mut Vec<char>) -> Option<f64> {
    let mut value = product(rest)?;
    while let Some(sign @ ('+' | '−')) = rest.last().copied() {
        rest.pop();
        let next = product(rest)?;
        value = if sign == '+' {
            value + next
        } else {
            value - next
        };
    }
    Some(value)
}

fn product(rest: &mut Vec<char>) -> Option<f64> {
    let mut value = number(rest)?;
    while let Some(sign @ ('×' | '÷')) = rest.last().copied() {
        rest.pop();
        let next = number(rest)?;
        value = if sign == '×' {
            value * next
        } else {
            value / next
        };
    }
    Some(value)
}

fn number(rest: &mut Vec<char>) -> Option<f64> {
    match rest.last()? {
        '−' => {
            rest.pop();
            number(rest).map(|value| -value)
        }
        '(' => {
            rest.pop();
            let value = sum(rest)?;
            // A bracket that was not closed yet ends with the line.
            matches!(rest.pop(), Some(')') | None).then_some(value)
        }
        _ => {
            let mut digits = String::new();
            while let Some(c) = rest.pop_if(|c| c.is_ascii_digit() || matches!(c, '.' | 'e')) {
                digits.push(c);
                if c == 'e'
                    && let Some(sign) = rest.pop_if(|c| *c == '−')
                {
                    digits.push(if sign == '−' { '-' } else { '+' });
                }
            }
            digits.parse().ok()
        }
    }
}

/// Ten digits, which hides the rounding of binary fractions.
fn written(value: f64) -> String {
    let size = value.abs();
    if size != 0.0 && !(1e-6..1e12).contains(&size) {
        let text = format!("{value:.8e}");
        let (digits, power) = text.split_once('e').unwrap_or((&text, "0"));
        let digits = digits.trim_end_matches('0').trim_end_matches('.');
        return format!("{digits}e{power}").replace('-', "−");
    }
    let whole = if size < 1.0 {
        1
    } else {
        size.log10() as usize + 1
    };
    let text = format!("{value:.*}", 12_usize.saturating_sub(whole).min(10));
    let text = if text.contains('.') {
        text.trim_end_matches('0').trim_end_matches('.')
    } else {
        &text
    };
    if text == "-0" { "0" } else { text }.replace('-', "−")
}

const KEYS: [[char; 4]; 5] = [
    ['C', '(', ')', '÷'],
    ['7', '8', '9', '×'],
    ['4', '5', '6', '−'],
    ['1', '2', '3', '+'],
    ['0', '.', '<', '='],
];
const KEY: Id = id("key");
const GAP: f32 = 10.0;
const WIDE: f32 = (WIDTH - MARGIN * 2.0 - GAP * 3.0) / 4.0;

impl App for Calculator {
    fn closed(&mut self) {
        self.typed.clear();
        self.done = false;
    }

    fn keep(&self) -> String {
        let lines = self.past.iter();
        lines
            .map(|(sum, result)| format!("{sum}\t{result}\n"))
            .collect()
    }

    fn restore(&mut self, kept: &str) {
        for (sum, result) in kept.lines().filter_map(|line| line.split_once('\t')) {
            // Only what it can have written itself.
            let fits = |value: f64| value.is_finite() && written(value) == result;
            if sum.len() <= LONGEST * 3 && evaluate(sum).is_some_and(fits) {
                self.remember(sum.to_owned(), result.to_owned());
            }
        }
    }

    fn pose(&mut self, name: &str) {
        if name == "calculator-used" {
            for sum in ["1250÷4", "(18+7)×3", "0.1+0.2", "999999999999×10"] {
                self.typed = sum.to_owned();
                self.done = false;
                self.press('=');
            }
            self.typed = "75×1.2".to_owned();
            self.done = false;
        }
    }

    fn visit(&mut self, page: &str) {
        self.typed = from_keyboard(page);
        self.done = false;
    }

    #[cfg(test)]
    fn text(&self) -> String {
        self.typed.clone()
    }

    fn show(&mut self, ui: &mut Ui) {
        let t = ui.theme;
        let all = Rect::new(0.0, 0.0, WIDTH, HEIGHT);
        ui.p.shape(all, Look::paint(t.paper, 0.0));
        let mut keys = Vec::new();
        for (i, c) in KEYS.into_iter().flatten().enumerate() {
            let r = Rect::new(
                MARGIN + (i % 4) as f32 * (WIDE + GAP),
                386.0 + (i / 4) as f32 * (78.0 + GAP),
                WIDE,
                78.0,
            );
            let key = nth(KEY, i);
            let kind = if c == '<' { Kind::Repeat } else { Kind::Key };
            ui.hot(key, r.grow(GAP / 2.0), kind);
            keys.push((key, c));
            let down = ui.pressed(key);
            let (fill, tone) = match c {
                '=' => (t.accent, t.on_accent),
                '÷' | '×' | '−' | '+' => (faded(t.accent, 0.22), t.ink),
                'C' | '(' | ')' => (faded(t.ink, 0.10), t.ink),
                _ => (t.card, t.ink),
            };
            ui.group((0.0, 0.0), 1.0 - down * 0.06, r.center(), 1.0, |ui| {
                // The corners open up under the finger.
                let radius = lerp(26.0, 39.0, down);
                ui.p.shape(r, Look::paint(mix(fill, t.accent, down * 0.35), radius));
                let (x, y) = r.center();
                if c == '<' {
                    ui.p.icon(x, y, icons::DELETE, 30.0, tone);
                } else {
                    let label = c.to_string();
                    ui.p.text(x, y + 10.0, &label, 30.0, MEDIUM, tone, Align::Center);
                }
            });
        }
        for c in ui.pressed_keys(&keys) {
            self.press(c);
            ui.feel(Feel::Tick);
        }
        self.history(ui);
        // What is typed shrinks smoothly to fit, and the result moves up when it becomes the line.
        let result = self.result();
        let typed = if self.typed.is_empty() {
            "0"
        } else {
            &self.typed
        };
        let wide = ui.p.width(typed, 1.0, BOLD).max(0.01);
        let size = ui.to(
            id("size"),
            ((WIDTH - 60.0) / wide).clamp(13.0, 72.0),
            0.22,
            1.0,
        );
        let lift = ui.to(id("lift"), f32::from(u8::from(result.is_some())), 0.3, 0.9);
        let right = WIDTH - 28.0;
        let y = 332.0 - lift * 46.0;
        ui.p.text(right, y, typed, size, BOLD, t.ink, Align::Right);
        if let Some(result) = result {
            let color = faded(t.soft, lift.clamp(0.0, 1.0));
            ui.p.text(right, 344.0, &result, 34.0, BOLD, color, Align::Right);
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn after(keys: &str) -> Calculator {
        let mut calculator = Calculator::default();
        keys.chars().for_each(|key| calculator.press(key));
        calculator
    }

    #[test]
    fn works_out() {
        for (keys, result) in [
            ("2+3×4=", "14"),
            ("(2+3)×4=", "20"),
            ("0.1+0.2=", "0.3"),
            ("10÷4=", "2.5"),
            ("7−9=", "−2"),
            ("−3×2=", "−6"),
            ("2÷3=", "0.6666666667"),
            ("999999999999×10=", "1e13"),
            ("100=", "100"),
            ("12−5−3=", "4"),
            ("8÷4÷2=", "1"),
            ("2×(3+4=", "14"),
        ] {
            assert_eq!(after(keys).typed(), result, "{keys}");
        }
    }

    #[test]
    fn remembers_sums() {
        let mut one = after("2+3=×2=7=");
        let sums: Vec<_> = one.past.iter().map(|past| past.0.as_str()).collect();
        assert_eq!(sums, ["2+3", "5×2"], "a number alone is no sum");
        one.closed();
        assert_eq!((one.past.len(), one.typed()), (2, ""));
        "4×".chars().for_each(|key| one.press(key));
        one.reuse("−10");
        assert_eq!(one.result().as_deref(), Some("−40"));
        one.reuse("5");
        assert_eq!(one.typed(), "5");
        let mut next = Calculator::default();
        next.restore(&(one.keep() + "1+1\t3\nnonsense\n\t\n"));
        assert_eq!(next.past, one.past);
        // Only the length keeps this from filling the stack.
        next.restore(&format!("{}1\t1\n1÷0\tinf\n", "(".repeat(200_000)));
        assert_eq!(next.past, one.past);
    }

    #[test]
    fn goes_on_after_a_result() {
        assert_eq!(after("2+3=×2=").typed(), "10");
        assert_eq!(after("2+3=7").typed(), "7");
        assert_eq!(after("999999999999×10=+1=").typed(), "1e13");
    }

    #[test]
    fn shows_the_result_while_typing() {
        assert_eq!(after("2+").result().as_deref(), Some("2"));
        assert_eq!(after("2+5").result().as_deref(), Some("7"));
        assert_eq!(after("5").result(), None);
        assert_eq!(after("5÷0").result().as_deref(), Some("Not a number"));
        assert_eq!(after("5÷0=").typed(), "5÷0");
    }

    #[test]
    fn takes_only_what_can_stand_there() {
        assert_eq!(after("+×÷)").typed(), "");
        assert_eq!(after("5+×3").typed(), "5×3");
        assert_eq!(after("1..5.2").typed(), "1.52");
        assert_eq!(after(".5").typed(), "0.5");
        assert_eq!(after("−+").typed(), "−");
        assert_eq!(after("12<<<").typed(), "");
        assert_eq!(after(&"1".repeat(60)).typed().len(), LONGEST);
    }

    #[test]
    fn a_power_of_ten_is_deleted_as_a_whole() {
        for (keys, left) in [
            ("999999999999×10=<", ""),
            ("999999999999×10=+<<", ""),
            ("999999999999×10=+<5", "1e13"),
            ("999999999999×10=+<.", "1e13"),
            ("1÷99999999=−2<<<", ""),
        ] {
            assert_eq!(after(keys).typed(), left, "{keys}");
        }
    }
}
