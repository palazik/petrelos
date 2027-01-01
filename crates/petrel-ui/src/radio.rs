// SPDX-License-Identifier: GPL-3.0-or-later
//! Carries words between the shell and Wi-Fi. They do not know each other: the shell also runs where
//! there is no radio.

use std::os::fd::{AsFd, BorrowedFd};

use petrel_shell as shell;
use petrel_shell::Shell;
use petrel_wifi as wifi;

pub struct Radio(wifi::Wifi);

impl Radio {
    /// The thread behind it waits for a device, which may come later or never.
    pub fn new() -> Self {
        Self(wifi::Wifi::start())
    }

    /// Hands over what is new on both sides. True if the picture changes with it.
    pub fn exchange(&self, shell: &mut Shell) -> bool {
        for command in shell.wifi_commands() {
            self.0.send(match command {
                shell::WifiCommand::On(on) => wifi::Command::On(on),
                shell::WifiCommand::Scan => wifi::Command::Scan,
                shell::WifiCommand::Join { name, password } => {
                    wifi::Command::Join { name, password }
                }
                shell::WifiCommand::Leave => wifi::Command::Leave,
            });
        }
        self.0
            .state()
            .is_some_and(|state| shell.set_wifi(translate(state)))
    }
}

/// Readable when there is something to hand over.
impl AsFd for Radio {
    fn as_fd(&self) -> BorrowedFd<'_> {
        self.0.as_fd()
    }
}

fn translate(state: wifi::State) -> shell::Wifi {
    let network = |network: wifi::Network| shell::Network {
        name: network.name,
        bars: network.bars,
        security: match network.security {
            wifi::Security::Open => shell::Security::Open,
            wifi::Security::Personal => shell::Security::Personal,
            wifi::Security::Unsupported => shell::Security::Unsupported,
        },
    };
    let problem = |problem| match problem {
        wifi::Problem::WrongPassword => shell::Problem::WrongPassword,
        wifi::Problem::NoAnswer => shell::Problem::NoAnswer,
        wifi::Problem::NoAddress => shell::Problem::NoAddress,
        wifi::Problem::Failed(why) => shell::Problem::Failed(why),
    };
    shell::Wifi {
        present: state.present,
        on: state.on,
        scanning: state.scanning,
        timed: state.timed,
        networks: state.networks.into_iter().map(network).collect(),
        link: match state.link {
            wifi::Link::None => shell::Link::None,
            wifi::Link::Joining(name) => shell::Link::Joining(name),
            wifi::Link::Joined {
                name,
                bars,
                address,
            } => shell::Link::Joined {
                name,
                bars,
                address,
            },
            wifi::Link::Problem { name, problem: why } => shell::Link::Problem {
                name,
                problem: problem(why),
            },
        },
    }
}
