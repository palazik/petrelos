// SPDX-License-Identifier: GPL-3.0-or-later

use std::net::{Ipv4Addr, TcpListener};
use std::process::Command;
use std::sync::mpsc::RecvTimeoutError;

use rustls::pki_types::pem::PemObject;
use rustls::pki_types::{CertificateDer, PrivateKeyDer};
use rustls::{RootCertStore, ServerConfig, ServerConnection, StreamOwned};

use super::*;

const PATIENCE: Duration = Duration::from_secs(20);

struct Desk {
    lines: AppLines,
    news: Receiver<NetNews>,
}

impl Desk {
    fn new(tls: Arc<ClientConfig>) -> Self {
        let (say, news) = channel();
        let say = std::sync::Mutex::new(say);
        let tell: Tell = Arc::new(move |news| {
            let _ = say.lock().unwrap().send(news);
        });
        let mut lines = AppLines::new(tls, Arc::new(AtomicBool::new(true)), tell);
        lines.own = true;
        Self { lines, news }
    }

    fn ask(&mut self, ask: NetAsk) {
        self.lines.ask(ask);
    }

    fn open(&mut self, place: SocketAddr) -> NetNews {
        self.ask(NetAsk::Open {
            line: 1,
            address: place.ip().to_string(),
            port: place.port(),
            millis: 5000,
        });
        self.next()
    }

    fn next(&self) -> NetNews {
        self.news.recv_timeout(PATIENCE).expect("no news")
    }

    /// Takes what comes until the other side ends, and gives it with the count of what was sent.
    fn all(&mut self) -> (Vec<u8>, usize) {
        let (mut all, mut sent) = (Vec::new(), 0);
        loop {
            match self.next() {
                NetNews::Data { line, bytes } => {
                    all.extend_from_slice(&bytes);
                    let count = bytes.len() as u32;
                    self.ask(NetAsk::Took { line, count });
                }
                NetNews::Sent { count, .. } => sent += count as usize,
                NetNews::End { .. } => return (all, sent),
                other => panic!("{other:?}"),
            }
        }
    }

    /// Waits until no thread is left.
    fn rests(&self) {
        let start = Instant::now();
        while self.lines.threads.load(Ordering::Relaxed) > 0 {
            assert!(start.elapsed() < PATIENCE, "a thread goes on");
            thread::sleep(Duration::from_millis(2));
        }
    }
}

fn known() -> Arc<ClientConfig> {
    crate::http::tests::client().tls()
}

fn listen() -> (TcpListener, SocketAddr) {
    let listener = TcpListener::bind((Ipv4Addr::LOCALHOST, 0)).unwrap();
    let place = listener.local_addr().unwrap();
    (listener, place)
}

#[test]
fn much_goes_there_and_comes_back() {
    let (listener, place) = listen();
    let server = thread::spawn(move || {
        let (mut socket, _) = listener.accept().unwrap();
        let mut all = Vec::new();
        socket.read_to_end(&mut all).unwrap();
        socket.write_all(&all).unwrap();
        // And twice as much as the app has room for.
        socket.write_all(&vec![7; 2 * NET_WINDOW]).unwrap();
    });
    let mut desk = Desk::new(known());
    assert!(matches!(desk.open(place), NetNews::Opened { line: 1, .. }));
    let bytes: Vec<u8> = (0..NET_WINDOW).map(|i| (i % 251) as u8).collect();
    desk.ask(NetAsk::Send {
        line: 1,
        bytes: bytes.clone(),
    });
    desk.ask(NetAsk::Done { line: 1 });
    let (all, sent) = desk.all();
    assert_eq!(sent, bytes.len());
    assert!(all.starts_with(&bytes));
    assert_eq!(all.len(), 3 * NET_WINDOW);
    server.join().unwrap();
    desk.ask(NetAsk::Close { line: 1 });
    desk.rests();
}

#[test]
fn nothing_comes_that_there_is_no_room_for() {
    let (listener, place) = listen();
    let server = thread::spawn(move || {
        let (mut socket, _) = listener.accept().unwrap();
        // The app goes away in the middle of it.
        let _ = socket.write_all(&vec![7; 64 * NET_WINDOW]);
    });
    let mut desk = Desk::new(known());
    desk.open(place);
    let mut all = 0;
    loop {
        match desk.news.recv_timeout(Duration::from_millis(300)) {
            Ok(NetNews::Data { bytes, .. }) => all += bytes.len(),
            Err(RecvTimeoutError::Timeout) => break,
            other => panic!("{other:?}"),
        }
    }
    assert_eq!(all, NET_WINDOW);
    let threads = Arc::clone(&desk.lines.threads);
    drop(desk);
    server.join().unwrap();
    let start = Instant::now();
    while threads.load(Ordering::Relaxed) > 0 {
        assert!(start.elapsed() < PATIENCE, "a thread goes on");
        thread::sleep(Duration::from_millis(2));
    }
}

#[test]
fn the_phone_itself_cannot_be_called() {
    let (_listener, place) = listen();
    let mut desk = Desk::new(known());
    desk.lines.own = false;
    for address in [
        "127.0.0.1",
        "::1",
        "0.0.0.0",
        "::",
        "::ffff:127.0.0.1",
        "224.0.0.1",
        "255.255.255.255",
        "nonsense",
    ] {
        desk.ask(NetAsk::Open {
            line: 1,
            address: address.to_owned(),
            port: place.port(),
            millis: 1000,
        });
        let news = desk.next();
        let refused = matches!(
            news,
            NetNews::Failed {
                why: NetFailure::Refused,
                ..
            }
        );
        assert!(refused, "{address}: {news:?}");
    }
    desk.rests();
}

#[test]
fn nobody_is_there() {
    let (listener, place) = listen();
    drop(listener);
    let news = Desk::new(known()).open(place);
    let refused = matches!(
        news,
        NetNews::Failed {
            why: NetFailure::Refused,
            ..
        }
    );
    assert!(refused, "{news:?}");
}

/// A certificate for "petrel.test" that vouches for itself. It is made anew each time, so that there
/// is no key in the repository.
struct Papers {
    server: Arc<ServerConfig>,
    trust: Arc<ClientConfig>,
    certificate: Vec<u8>,
}

fn papers(name: &str) -> Papers {
    let folder = std::env::temp_dir().join(format!("petrel-net-{name}-{}", std::process::id()));
    std::fs::create_dir_all(&folder).unwrap();
    let (key, certificate) = (folder.join("key.pem"), folder.join("certificate.pem"));
    let output = Command::new("openssl")
        .args("req -x509 -newkey ec -pkeyopt ec_paramgen_curve:prime256v1 -nodes".split(' '))
        .args("-days 2 -subj /CN=petrel.test -addext subjectAltName=DNS:petrel.test".split(' '))
        .args("-addext basicConstraints=critical,CA:FALSE".split(' '))
        .arg("-keyout")
        .arg(&key)
        .arg("-out")
        .arg(&certificate)
        .output()
        .expect("this test needs openssl");
    assert!(output.status.success(), "{output:?}");
    let keys = PrivateKeyDer::from_pem_file(&key).unwrap();
    let one = CertificateDer::from_pem_file(&certificate).unwrap();
    std::fs::remove_dir_all(&folder).unwrap();
    let provider = Arc::new(rustls_graviola::default_provider());
    let server = ServerConfig::builder_with_provider(Arc::clone(&provider))
        .with_safe_default_protocol_versions()
        .unwrap()
        .with_no_client_auth()
        .with_single_cert(vec![one.clone()], keys)
        .unwrap();
    let mut roots = RootCertStore::empty();
    roots.add(one.clone()).unwrap();
    let trust = ClientConfig::builder_with_provider(provider)
        .with_safe_default_protocol_versions()
        .unwrap()
        .with_root_certificates(roots)
        .with_no_client_auth();
    Papers {
        server: Arc::new(server),
        trust: Arc::new(trust),
        certificate: one.to_vec(),
    }
}

/// Says back what it hears, in capital letters.
fn serve(listener: TcpListener, config: Arc<ServerConfig>) -> thread::JoinHandle<()> {
    thread::spawn(move || {
        let (socket, _) = listener.accept().unwrap();
        let mut stream = StreamOwned::new(ServerConnection::new(config).unwrap(), socket);
        let mut all = Vec::new();
        // Whoever does not trust it hangs up.
        if stream.read_to_end(&mut all).is_ok() {
            stream.write_all(&all.to_ascii_uppercase()).unwrap();
            stream.conn.send_close_notify();
            stream.flush().unwrap();
        }
    })
}

fn secure(name: &str) -> NetAsk {
    NetAsk::Secure {
        line: 1,
        name: name.to_owned(),
    }
}

#[test]
fn what_is_secret_stays_secret() {
    let papers = papers("secret");
    let (listener, place) = listen();
    let server = serve(listener, papers.server);
    let mut desk = Desk::new(papers.trust);
    desk.open(place);
    desk.ask(secure("petrel.test"));
    // It does not have to wait with what it says.
    let words = b"hello ".repeat(20_000);
    desk.ask(NetAsk::Send {
        line: 1,
        bytes: words.clone(),
    });
    desk.ask(NetAsk::Done { line: 1 });
    let NetNews::Secured {
        protocol,
        cipher,
        certificates,
        ..
    } = desk.next()
    else {
        panic!("it is not safe");
    };
    assert_eq!(protocol, "TLSv1.3");
    assert!(cipher.starts_with("TLS_AES_"), "{cipher}");
    assert_eq!(certificates, [papers.certificate]);
    let (all, sent) = desk.all();
    assert_eq!(sent, words.len());
    assert!(all == words.to_ascii_uppercase());
    server.join().unwrap();
}

#[test]
fn nobody_else_is_believed() {
    let papers = papers("strangers");
    for (tls, name) in [
        (known(), "petrel.test"),
        (Arc::clone(&papers.trust), "other.test"),
    ] {
        let (listener, place) = listen();
        let server = serve(listener, Arc::clone(&papers.server));
        let mut desk = Desk::new(tls);
        desk.open(place);
        desk.ask(secure(name));
        desk.ask(NetAsk::Send {
            line: 1,
            bytes: b"password".to_vec(),
        });
        let news = desk.next();
        let refused = matches!(
            news,
            NetNews::Failed {
                why: NetFailure::Insecure,
                ..
            }
        );
        assert!(refused, "{name}: {news:?}");
        server.join().unwrap();
        desk.rests();
    }
}
