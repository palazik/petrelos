// SPDX-License-Identifier: GPL-3.0-or-later
//! The Android apps that can do something with a file. A part of the page with its details.

use std::path::{Path, PathBuf};

use petrel_render::{Align, Rect};

use super::{APPS, face, skin, tile};
use crate::android::AndroidCommand;
use crate::system::System;
use crate::ui::{Feel, Ui, id, nth};
use crate::wifi::{fit, readable};
use crate::{MEDIUM, faded, icons};

/// What a file is, by the end of its name, in the words that apps use for it.
fn kind(path: &Path) -> &'static str {
    let end = path.extension().unwrap_or_default().to_string_lossy();
    match end.to_lowercase().as_str() {
        "txt" | "log" | "conf" | "toml" | "ini" | "sh" | "text" => "text/plain",
        "md" => "text/markdown",
        "csv" => "text/csv",
        "xml" => "text/xml",
        "html" | "htm" => "text/html",
        "css" => "text/css",
        "ics" => "text/calendar",
        "vcf" => "text/x-vcard",
        "json" => "application/json",
        "js" => "application/javascript",
        "png" => "image/png",
        "jpg" | "jpeg" => "image/jpeg",
        "webp" => "image/webp",
        "gif" => "image/gif",
        "bmp" => "image/x-ms-bmp",
        "svg" => "image/svg+xml",
        "mp4" | "m4v" => "video/mp4",
        "webm" => "video/webm",
        "mkv" => "video/x-matroska",
        "mp3" => "audio/mpeg",
        "ogg" | "oga" | "opus" => "audio/ogg",
        "wav" => "audio/x-wav",
        "flac" => "audio/flac",
        "m4a" => "audio/mp4",
        "mid" | "midi" => "audio/midi",
        "pdf" => "application/pdf",
        "zip" => "application/zip",
        "epub" => "application/epub+zip",
        "gpx" => "application/gpx+xml",
        "kml" => "application/vnd.google-earth.kml+xml",
        "doc" => "application/msword",
        "docx" => "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "odt" => "application/vnd.oasis.opendocument.text",
        _ => "application/octet-stream",
    }
}

/// Whether "text/*" is meant when somebody has "text/plain".
fn fits(wanted: &str, kind: &str) -> bool {
    let (group, _) = kind.split_once('/').unwrap_or_default();
    match wanted.split_once('/') {
        Some(("*", _)) => true,
        Some((own, "*")) => own == group,
        _ => wanted == kind,
    }
}

/// One way to go on with a file.
struct Way {
    slot: usize,
    kind: &'static str,
    sent: bool,
}

/// What the apps of this phone can do with a file: show it, or take it. One that shows it need not be
/// asked to take it as well.
fn ways(system: &System, path: &Path) -> Vec<Way> {
    let own = kind(path);
    let reads = own.starts_with("text/") || own == "application/json";
    // Every text is also a plain one.
    let kinds = [
        Some(own),
        (reads && own != "text/plain").then_some("text/plain"),
    ];
    let fitting = |types: &[String]| {
        let mut kinds = kinds.into_iter().flatten();
        kinds.find(|kind| types.iter().any(|wanted| fits(wanted, kind)))
    };
    let guests = system.android.all.iter().enumerate();
    let mut all: Vec<Way> = guests
        .filter_map(|(slot, guest)| {
            let info = &guest.as_ref()?.info;
            let (kind, sent) = match fitting(&info.opens) {
                Some(kind) => (kind, false),
                None => (fitting(&info.takes)?, true),
            };
            Some(Way { slot, kind, sent })
        })
        .collect();
    all.sort_by_key(|way| way.sent);
    all
}

/// Whether any app can show it.
pub(super) fn can_open(system: &System, path: &Path) -> bool {
    ways(system, path).iter().any(|way| !way.sent)
}

const ROW: f32 = 62.0;

/// Shows them from `ui.y` on, and leaves `ui.y` below them.
pub(super) fn show(ui: &mut Ui, path: &Path, writes: bool) {
    let ways = ways(ui.system, path);
    let mut chosen = None;
    for (title, sent) in [("Open with", false), ("Send to", true)] {
        let own = ways.iter().filter(|way| way.sent == sent);
        let count = own.clone().count();
        if count == 0 {
            continue;
        }
        ui.heading(title);
        ui.card_of(count as f32 * ROW);
        for way in own {
            let Some(face) = face(ui.system, APPS.len() + way.slot) else {
                continue;
            };
            let r = ui.next_row(ROW);
            let key = nth(id("open with"), way.slot);
            if ui.tap(key, r) {
                chosen = Some(way);
            }
            ui.row_light(key, r);
            let y = r.center().1;
            let icon = Rect::new(r.x + 13.0, y - 20.0, 40.0, 40.0);
            let skin = skin(ui.system, &face, icon.w, false);
            tile(ui.p, &face, icon, skin, 1.0);
            let ink = ui.theme.ink;
            let name = fit(ui.p, &readable(&face.name, 60), 17.0, MEDIUM, r.w - 108.0);
            let x = r.x + 66.0;
            ui.p.text(x, y + 6.0, &name, 17.0, MEDIUM, ink, Align::Left);
            let color = faded(ink, 0.35);
            let x = r.x + r.w - 20.0;
            ui.p.icon(x, y, icons::FORWARD, 19.0, color);
        }
        ui.space(14.0);
    }
    if let Some(Way { slot, kind, sent }) = chosen
        && let Some(guest) = ui.system.guest(*slot)
    {
        let command = AndroidCommand::Open {
            slot: *slot,
            package: guest.info.package.clone(),
            path: PathBuf::from(path),
            writes,
            kind: (*kind).to_owned(),
            sent: *sent,
        };
        ui.feel(Feel::Tick);
        ui.system.android.commands.push(command);
        ui.system.android.opens = Some(APPS.len() + slot);
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::android::{AndroidInfo, Guest};

    #[test]
    fn apps_get_what_they_know() {
        assert!(fits("*/*", "video/mp4") && fits("text/*", "text/csv"));
        assert!(
            !fits("text/*", "image/png") && !fits("image/jpeg", "image/png") && !fits("", "a/b")
        );
        assert_eq!(kind(Path::new("/home/A.PNG")), "image/png");
        assert_eq!(kind(Path::new("/home/no end")), "application/octet-stream");

        let mut system = System::new();
        let add = |system: &mut System, slot: usize, opens: &[&str], takes: &[&str]| {
            let own = |types: &[&str]| types.iter().map(|&kind| kind.to_owned()).collect();
            let info = AndroidInfo {
                opens: own(opens),
                takes: own(takes),
                ..AndroidInfo::default()
            };
            let path = PathBuf::from("/apps/a.apk");
            system.android.all[slot] = Some(Guest { path, info });
        };
        add(&mut system, 0, &[], &["text/plain"]);
        add(&mut system, 2, &["text/plain"], &["text/plain"]);
        add(&mut system, 3, &["image/*"], &[]);
        let found = |name: &str| {
            let ways = ways(&system, Path::new(name)).into_iter();
            ways.map(|way| (way.slot, way.kind, way.sent))
                .collect::<Vec<_>>()
        };
        let plain = [(2, "text/plain", false), (0, "text/plain", true)];
        assert_eq!(found("/home/a.txt"), plain);
        assert_eq!(found("/home/a.md"), plain);
        assert_eq!(found("/home/a.jpg"), [(3, "image/jpeg", false)]);
        assert_eq!(found("/home/a.bin"), []);
        assert!(!can_open(&system, Path::new("/home/a.bin")));
    }
}
