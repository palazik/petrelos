// SPDX-License-Identifier: GPL-3.0-or-later
//! A package, and what it says about itself.
use crate::archive::Archive;
use crate::res::{Attribute, Device, Node, Resources, Value, kind, xml};
use crate::system::SDK;
use crate::{Picture, Result, picture};

#[derive(Clone, Debug, Default)]
pub struct Info {
    pub package: String,
    pub label: String,
    pub version_name: String,
    pub min_sdk: u32,
    pub permissions: Vec<String>,
    pub main_activity: String,
    /// The types of files that it can show, and of those that can be sent to it, as "text/*".
    pub opens: Vec<String>,
    pub takes: Vec<String>,
    pub icon: Option<Picture>,
}

pub struct Apk {
    pub(crate) files: Archive,
    pub(crate) info: Info,
    pub(crate) problems: Vec<String>,
    /// The version of Android that it meets: the one that it needs, if that is newer than ours.
    pub(crate) sdk: u32,
}

/// More permissions than this are not read.
const MOST: usize = 1000;

/// No app is told that this is a newer Android.
const NEWEST: u32 = 34;

/// More types of files than this are not read, and none that is longer.
const MOST_TYPES: usize = 64;
const LONGEST_TYPE: usize = 120;

/// The device that the package is read for when nothing is known about the real one.
const SOME_DEVICE: Device = Device {
    sdk: SDK,
    width: 360,
    height: 640,
    density: 640, // icons are seen large
    dark: false,
};

/// Attributes of the manifest, by Android's numbers. Some packages leave out the names.
const NAME: u32 = 0x0101_0003;
const LABEL: u32 = 0x0101_0001;
const ICON: u32 = 0x0101_0002;
const VERSION_NAME: u32 = 0x0101_021c;
const MIN_SDK: u32 = 0x0101_020c;
const TARGET: u32 = 0x0101_0202;
const MIME_TYPE: u32 = 0x0101_0026;
const SCHEME: u32 = 0x0101_0027;

impl Apk {
    /// The libraries that the app brings for a kind of processor, by the name of their folder.
    pub fn libraries(&self, processor: &str) -> Result<Vec<(String, Vec<u8>)>> {
        let folder = format!("lib/{processor}/");
        let names = self.files.names().filter_map(|name| {
            let name = name.strip_prefix(&folder)?;
            (name.ends_with(".so") && !name.contains('/')).then(|| name.to_owned())
        });
        let read = |name: String| {
            let bytes = self.files.file(&format!("{folder}{name}"))?;
            Ok((name, bytes))
        };
        names.take(MOST).map(read).collect()
    }

    pub fn info(&self) -> Info {
        self.info.clone()
    }

    pub fn problems(&self) -> &[String] {
        &self.problems
    }

    pub fn read(bytes: Vec<u8>) -> Result<Self> {
        let files = Archive::read(bytes)?;
        let resources = match files.has("resources.arsc") {
            true => Resources::read(&files.file("resources.arsc")?, &SOME_DEVICE)?,
            false => Resources::default(),
        };
        let nodes = xml(&files.file("AndroidManifest.xml")?)?;
        let mut reader = Reader {
            files: &files,
            resources: &resources,
            info: Info {
                min_sdk: 1,
                ..Info::default()
            },
            problems: vec![],
        };
        reader.read(&nodes)?;
        let (info, problems) = (reader.info, reader.problems);
        Ok(Self {
            sdk: info.min_sdk.clamp(SDK, NEWEST),
            files,
            info,
            problems,
        })
    }
}

/// What a part of an app says that it does.
#[derive(Default)]
struct Filter {
    /// How deep inside the manifest it is.
    depth: usize,
    views: bool,
    sends: bool,
    /// Somebody else may start it.
    default: bool,
    /// It names kinds of addresses, and those of files are among them.
    schemes: bool,
    files: bool,
    types: Vec<String>,
}

struct Reader<'a> {
    files: &'a Archive,
    resources: &'a Resources,
    info: Info,
    problems: Vec<String>,
}

/// An attribute by its number. Some packages have only names.
fn find(attrs: &[Attribute], id: u32) -> Option<&Attribute> {
    let name = match id {
        NAME => "name",
        LABEL => "label",
        ICON => "icon",
        VERSION_NAME => "versionName",
        MIN_SDK => "minSdkVersion",
        MIME_TYPE => "mimeType",
        SCHEME => "scheme",
        _ => "targetActivity",
    };
    let by_name = || attrs.iter().find(|a| a.id == 0 && &*a.name == name);
    attrs.iter().find(|a| a.id == id).or_else(by_name)
}

impl Reader<'_> {
    fn value(&self, attrs: &[Attribute], id: u32) -> Option<Value> {
        let value = &find(attrs, id)?.value;
        Some(self.resources.resolve(value)?.0)
    }

    fn text(&self, attrs: &[Attribute], id: u32) -> String {
        self.value(attrs, id)
            .map(|value| value.text().to_owned())
            .unwrap_or_default()
    }

    /// The full name of a class. Those in the package may leave it out.
    fn class(&self, name: String) -> String {
        if name.starts_with('.') {
            format!("{}{name}", self.info.package)
        } else if !name.is_empty() && !name.contains('.') {
            format!("{}.{name}", self.info.package)
        } else {
            name
        }
    }

    fn read(&mut self, nodes: &[Node]) -> Result<()> {
        let mut depth = 0;
        let mut activity = String::new();
        let (mut main, mut launcher) = (false, false);
        let mut applications = 0;
        let mut filter: Option<Filter> = None;
        for node in nodes {
            let (name, attrs) = match node {
                Node::Open { name, attrs, .. } => (&**name, attrs),
                Node::Close(_) => {
                    depth -= 1;
                    if let Some(filter) = filter.take_if(|filter| filter.depth == depth) {
                        self.keep(filter);
                    }
                    continue;
                }
                Node::Text(_) => continue,
            };
            if depth <= 2 {
                activity.clear();
            }
            match name {
                "manifest" => {
                    let package = attrs.iter().find(|a| &*a.name == "package");
                    self.info.package = package.map_or(String::new(), |a| a.value.text().into());
                    self.info.version_name = self.text(attrs, VERSION_NAME);
                }
                "uses-sdk" => {
                    if let Some(value) = self.value(attrs, MIN_SDK) {
                        self.info.min_sdk = value.data;
                    }
                }
                "uses-permission" if self.info.permissions.len() < MOST => {
                    let permission = self.text(attrs, NAME);
                    self.info.permissions.push(permission);
                }
                "application" => {
                    applications += 1;
                    if applications > 1 {
                        return Err("duplicate application".into());
                    }
                    self.info.label = self.text(attrs, LABEL);
                    self.icon(attrs);
                }
                "activity" => activity = self.class(self.text(attrs, NAME)),
                "activity-alias" => activity = self.class(self.text(attrs, TARGET)),
                "intent-filter" => {
                    (main, launcher) = (false, false);
                    filter = (!activity.is_empty()).then(|| Filter {
                        depth,
                        ..Filter::default()
                    });
                }
                "action" => {
                    let name = self.text(attrs, NAME);
                    main |= name == "android.intent.action.MAIN";
                    if let Some(filter) = &mut filter {
                        filter.views |= name == "android.intent.action.VIEW";
                        filter.sends |= name == "android.intent.action.SEND";
                    }
                }
                "category" => {
                    let name = self.text(attrs, NAME);
                    launcher |= name == "android.intent.category.LAUNCHER";
                    if let Some(filter) = &mut filter {
                        filter.default |= name == "android.intent.category.DEFAULT";
                    }
                }
                "data" => {
                    let (kind, scheme) = (self.text(attrs, MIME_TYPE), self.text(attrs, SCHEME));
                    if let Some(filter) = &mut filter {
                        filter.schemes |= !scheme.is_empty();
                        filter.files |= matches!(&*scheme, "content" | "file");
                        if kind.contains('/') && kind.len() <= LONGEST_TYPE {
                            filter.types.push(kind.to_lowercase());
                        }
                    }
                }
                _ => (),
            }
            if launcher && main && depth >= 4 && self.info.main_activity.is_empty() {
                self.info.main_activity = activity.clone();
            }
            depth += 1;
        }
        if self.info.package.is_empty() {
            return Err("missing package".into());
        }
        if self.info.label.is_empty() {
            self.info.label = self.info.package.clone();
        }
        Ok(())
    }

    fn keep(&mut self, filter: Filter) {
        let views = filter.views && (filter.files || !filter.schemes);
        for (does, kept) in [
            (views, &mut self.info.opens),
            (filter.sends, &mut self.info.takes),
        ] {
            for kind in filter.types.iter().filter(|_| does && filter.default) {
                if kept.len() < MOST_TYPES && !kept.contains(kind) {
                    kept.push(kind.clone());
                }
            }
        }
    }

    /// A package without an icon that can be read is still a package.
    fn icon(&mut self, attrs: &[Attribute]) {
        let Some(value) = self.value(attrs, ICON) else {
            return;
        };
        let name = value.text().to_owned();
        if value.kind != kind::STRING || name.ends_with(".xml") {
            return;
        }
        match self.files.file(&name).and_then(|data| picture(&data, 1)) {
            Ok(icon) => self.info.icon = Some(icon),
            Err(why) => self.problems.push(format!("icon {name}: {why}")),
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn truncated() {
        for n in 0..256 {
            assert!(Apk::read(vec![0; n]).is_err());
        }
    }

    #[test]
    fn manifest() {
        let apk = Apk::read(include_bytes!("../tests/apps/Sample.apk").to_vec()).unwrap();
        assert_eq!(apk.info().main_activity, "test.Sample");
        assert_eq!(apk.info().label, "Sample");
    }
}
