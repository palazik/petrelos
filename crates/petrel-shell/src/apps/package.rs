// SPDX-License-Identifier: GPL-3.0-or-later
//! What an .apk file is, and the ways to install, open and uninstall it.
//! A part of the page with a file's details.

use std::path::Path;

use petrel_render::{Align, Look, Rect};

use super::{APPS, Face, skin, tile};
use crate::android::AndroidInfo;
use crate::ui::{Style, Ui, id, nth};
use crate::wifi::{fit, readable};
use crate::{HEAVY, MARGIN, MEDIUM, WIDTH, faded, icons};

/// Shows it from `ui.y` on, and leaves `ui.y` below it.
pub(super) fn show(ui: &mut Ui, path: &Path) {
    if ui.system.android.gone.as_deref() == Some(path) {
        ui.note("It is uninstalled.");
        ui.space(12.0);
        return;
    }
    let looked = ui.system.android.looked.as_ref();
    let info = match looked {
        Some((of, info)) if of == path => info.clone(),
        _ => {
            ui.card_of(CARD);
            ui.y += CARD + 14.0;
            return;
        }
    };
    match info {
        Ok(info) => app(ui, path, &info),
        Err(why) => {
            ui.note(&format!("It cannot run here: {}.", readable(&why, 300)));
            ui.space(12.0);
        }
    }
}

const CARD: f32 = 178.0;

fn app(ui: &mut Ui, path: &Path, info: &AndroidInfo) {
    let (ink, top) = (ui.theme.ink, ui.y);
    let r = Rect::new(MARGIN, top, WIDTH - MARGIN * 2.0, CARD);
    ui.p.shape(r, Look::paint(ui.theme.card, 24.0));
    let face = Face {
        name: info.name.clone(),
        icon: icons::PACKAGE,
        color: 0x3B7350,
        stamp: info.icon.clone(),
        whole: info.whole,
    };
    let icon = Rect::new(r.x + 18.0, top + 18.0, 64.0, 64.0);
    let skin = skin(ui.system, &face, icon.w, false);
    tile(ui.p, &face, icon, skin, 1.0);
    let (x, wide) = (icon.x + 80.0, r.w - 116.0);
    let name = fit(ui.p, &info.name, 21.0, HEAVY, wide);
    ui.p.text(x, top + 45.0, &name, 21.0, HEAVY, ink, Align::Left);
    let soft = faded(ink, 0.62);
    let version = fit(
        ui.p,
        &format!("Version {}", info.version),
        14.0,
        MEDIUM,
        wide,
    );
    ui.p.text(x, top + 67.0, &version, 14.0, MEDIUM, soft, Align::Left);

    let android = &ui.system.android;
    let there = android.find(&info.package);
    let button = Rect::new(r.x + 18.0, top + 104.0, r.w - 36.0, 54.0);
    let full = there.is_none() && android.all.iter().all(Option::is_some);
    let same = there
        .and_then(|slot| android.all[slot].as_ref())
        .is_some_and(|guest| guest.info.version == info.version);
    let note = if android.installs.is_some() {
        Some("Installing…")
    } else if full {
        Some("The home screen is full. Uninstall an app first.")
    } else {
        None
    };
    if let Some(note) = note {
        let y = button.center().1 + 5.0;
        ui.p.text(button.x, y, note, 14.0, MEDIUM, soft, Align::Left);
    } else if let Some(slot) = there.filter(|_| same) {
        if ui.button(id("open package"), button, "Open", Style::Accent) {
            ui.system.android.opens = Some(APPS.len() + slot);
        }
    } else {
        let word = if there.is_some() { "Update" } else { "Install" };
        if ui.button(id("install package"), button, word, Style::Accent) {
            ui.system.android.install(path.to_owned(), info.clone());
        }
    }
    ui.y = top + CARD + 6.0;
    let failed = ui.system.android.failed.as_ref();
    if let Some((_, why)) = failed.filter(|(of, _)| of == path) {
        let text = format!("It is not installed: {}.", readable(why, 200));
        ui.space(4.0);
        ui.note(&text);
    }
    let online = info.wants_internet();
    if let Some(slot) = there {
        ui.space(8.0);
        ui.card_of(if online { 144.0 } else { 72.0 });
        if online {
            let on = !ui.system.android.kept_off[slot];
            let detail = if on {
                "It can reach any server"
            } else {
                "It is kept out of the internet"
            };
            if ui.switch(nth(id("app internet"), slot), "Internet", detail, on) {
                ui.system.android.kept_off[slot] = on;
            }
        }
        let on = !ui.system.android.muted[slot];
        let detail = if on {
            "It can tell you something"
        } else {
            "Nothing of it is shown"
        };
        if ui.switch(nth(id("app notices"), slot), "Notices", detail, on) {
            ui.system.android.muted[slot] = on;
        }
        ui.space(10.0);
    }
    if let Some(slot) = there.filter(|_| note.is_none()) {
        ui.space(6.0);
        let r = Rect::new(MARGIN, ui.y, WIDTH - MARGIN * 2.0, 50.0);
        // What it saved goes too, so one tap is not enough.
        let sure = ui.system.android.doubted == Some(slot);
        let (word, style) = if sure {
            ("Tap again to delete it and its data", Style::Alert)
        } else {
            ("Uninstall", Style::Quiet)
        };
        if ui.button(id("remove package"), r, word, style) {
            if sure {
                ui.system.android.uninstall(slot);
            } else {
                ui.system.android.doubted = Some(slot);
            }
        }
        ui.y += 56.0;
    }
    if !info.wants.is_empty() {
        let wants = info.wants.iter().map(|want| readable(want, 60));
        let wants = wants.take(8).collect::<Vec<_>>().join(", ");
        ui.space(4.0);
        let net = if online { "use the internet, " } else { "" };
        ui.note(&format!(
            "It asks for: {wants}. It can {net}vibrate, show notices, and copy and paste while it is \
             in front. Of your files it sees only those that you choose for it."
        ));
    }
    ui.space(12.0);
}
