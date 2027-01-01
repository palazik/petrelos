// SPDX-License-Identifier: GPL-3.0-or-later
//! Tests of everything about Bluetooth in the interface.

use crate::bluetooth::{
    Bluetooth, BluetoothCommand as Command, BluetoothPower, Gadget, GadgetKind, GadgetLink,
    PairingAsk,
};
use crate::controls;
use crate::tests::Phone;

fn gadget(id: usize, paired: bool, link: GadgetLink) -> Gadget {
    Gadget {
        id,
        name: Some(format!("Example {id}")),
        kind: GadgetKind::Keyboard,
        paired,
        usable: true,
        link,
        problem: None,
    }
}

fn radio(gadgets: Vec<Gadget>) -> Bluetooth {
    Bluetooth {
        present: true,
        power: BluetoothPower::On,
        scanning: false,
        gadgets,
        pairing: None,
    }
}

/// The page, opened with fingers.
fn page(state: Bluetooth) -> Phone {
    let mut phone = Phone::new("home");
    phone.shell.set_bluetooth(state);
    phone.open(3);
    phone.rest();
    phone.tap((200.0, 178.0));
    phone.rest();
    phone
}

/// The first row of the first list.
const FIRST: (f32, f32) = (200.0, 292.0);

#[test]
fn without_a_radio_there_is_no_bluetooth() {
    for pose in ["home", "settings", "controls"] {
        let mut without = Phone::new(pose);
        without.rest();
        let mut told = Phone::new(pose);
        let absent = Bluetooth {
            present: false,
            ..radio(vec![gadget(0, true, GadgetLink::Connected)])
        };
        told.shell.set_bluetooth(absent);
        told.rest();
        assert_eq!(without.scene.len(), told.scene.len(), "{pose}");
        assert!(told.shell.bluetooth_commands().is_empty());
        told.shell.set_bluetooth(radio(Vec::new()));
        told.rest();
        if pose == "settings" {
            // The list is longer than the screen, so it is the first row that tells.
            told.tap((200.0, 177.0));
            told.rest();
            assert!(told.shell.system.blue.watched);
        } else {
            let more = told.scene.len() > without.scene.len();
            assert_eq!(more, pose != "home", "{pose}");
        }
    }
}

#[test]
fn it_looks_for_devices_only_while_the_page_is_open() {
    let mut phone = page(radio(Vec::new()));
    assert_eq!(phone.shell.bluetooth_commands(), [Command::Scan]);
    assert_eq!(phone.shell.bluetooth_commands(), []);
    let later = |phone: &mut Phone| {
        phone.now += 30.0;
        phone.shell.set_time(phone.now, None);
        phone.shell.bluetooth_commands()
    };
    assert_eq!(later(&mut phone), [Command::Scan]);
    phone.close();
    phone.rest();
    assert_eq!(later(&mut phone), []);
}

#[test]
fn a_device_is_paired_after_the_question() {
    let new = || radio(vec![gadget(5, false, GadgetLink::None)]);
    let mut phone = page(new());
    phone.shell.bluetooth_commands();
    phone.tap(FIRST);
    phone.rest();
    assert_eq!(phone.shell.bluetooth_commands(), [Command::Pair(5)]);
    assert_eq!(phone.shell.timeout(), None, "the screen stays on for it");
    let ask = Some(PairingAsk::Compare("123456".to_owned()));
    let asks = Bluetooth {
        pairing: Some((5, ask)),
        ..new()
    };
    assert!(phone.shell.set_bluetooth(asks));
    phone.rest();
    phone.tap((290.0, 380.0)); // Yes
    phone.rest();
    assert_eq!(phone.shell.bluetooth_commands(), [Command::Agree(true)]);
    // It worked, so the list is back, with the device in the other part of it.
    phone
        .shell
        .set_bluetooth(radio(vec![gadget(5, true, GadgetLink::Connected)]));
    phone.rest();
    phone.shell.bluetooth_commands();
    phone.tap(FIRST);
    phone.rest();
    phone.tap((200.0, 281.0)); // Disconnect
    phone.rest();
    assert_eq!(phone.shell.bluetooth_commands(), [Command::Disconnect(5)]);
    phone.tap((200.0, 347.0)); // Forget
    phone.rest();
    assert!(
        phone
            .shell
            .bluetooth_commands()
            .contains(&Command::Forget(5))
    );
}

#[test]
fn a_code_is_typed_and_sent() {
    let mut phone = page(radio(vec![gadget(5, false, GadgetLink::None)]));
    phone.tap(FIRST);
    phone.rest();
    let asks = Bluetooth {
        pairing: Some((5, Some(PairingAsk::Code))),
        ..radio(vec![gadget(5, false, GadgetLink::None)])
    };
    phone.shell.set_bluetooth(asks);
    phone.rest();
    phone.shell.bluetooth_commands();
    for x in [94.0, 200.0, 306.0] {
        phone.tap((x, 340.0));
        phone.rest();
    }
    phone.tap((200.0, 734.0));
    phone.rest();
    let sent = phone.shell.bluetooth_commands();
    assert_eq!(sent, [Command::Code("123".to_owned())]);
    assert_eq!(format!("{sent:?}"), "[Code]", "never in a log");
}

#[test]
fn leaving_the_question_is_a_no() {
    let mut phone = page(radio(vec![gadget(5, false, GadgetLink::None)]));
    phone.tap(FIRST);
    phone.rest();
    phone.shell.bluetooth_commands();
    phone.close();
    phone.rest();
    assert_eq!(phone.shell.bluetooth_commands(), [Command::Agree(false)]);
    assert_eq!(phone.shell.bluetooth_commands(), []);
}

#[test]
fn two_radios_share_a_row_and_one_has_it_alone() {
    let mut phone = Phone::new("controls-wifi");
    phone.rest();
    let row = controls::tile(controls::WIFI);
    let right = (row.x + row.w - 40.0, row.center().1);
    phone.shell.wifi_commands();
    phone.tap(right);
    phone.rest();
    assert_eq!(phone.shell.wifi_commands().len(), 1);
    phone.shell.set_bluetooth(radio(Vec::new()));
    phone.rest();
    phone.tap(right);
    phone.rest();
    assert!(phone.shell.wifi_commands().is_empty());
    assert_eq!(phone.shell.bluetooth_commands(), [Command::On(false)]);
}

#[test]
fn the_arrow_is_drawn_and_goes() {
    let mut phone = Phone::new("home");
    phone.rest();
    let before = phone.scene.len();
    assert!(phone.shell.set_pointer(Some((100.0, 100.0))));
    assert!(!phone.shell.set_pointer(Some((100.0, 100.0))));
    phone.rest();
    assert_eq!(phone.scene.len(), before + 2);
    assert!(phone.shell.set_pointer(None));
    phone.rest();
    assert_eq!(phone.scene.len(), before);
}
