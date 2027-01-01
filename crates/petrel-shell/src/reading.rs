// SPDX-License-Identifier: GPL-3.0-or-later
//! A web page as it is read here: text in blocks, one below the other, and where its links lead. Its
//! own look, its forms and its scripts are gone.

use std::sync::Arc;

use petrel_render::Stamp;

/// Everything in it comes from a stranger.
#[derive(Clone, Debug, Default, PartialEq)]
pub struct WebPage {
    /// Where it came from in the end.
    pub url: String,
    pub title: String,
    pub blocks: Vec<Block>,
    /// So many blocks are what the page is about. Menus and the like come after them.
    pub front: usize,
    pub links: Vec<String>,
    /// Places in it with a name, and the block where each one is.
    pub anchors: Vec<(String, usize)>,
    /// There is hardly anything to read, but there are scripts that may have brought it.
    pub empty: bool,
    /// It was too long, and the end is missing.
    pub cut: bool,
    /// It comes from a network at home, so it may show pictures from there.
    pub local: bool,
}

#[derive(Clone, Debug, PartialEq)]
pub struct Block {
    pub kind: BlockKind,
    pub runs: Vec<Run>,
    /// How many lists it is in.
    pub depth: u8,
    /// Somebody else's words.
    pub quote: bool,
}

#[derive(Clone, Debug, PartialEq)]
pub enum BlockKind {
    /// From 1, the largest, to 6.
    Heading(u8),
    Paragraph,
    /// With its number, or nothing if it has none.
    Item(String),
    /// Below a picture.
    Caption,
    /// Spaces and line ends count.
    Code,
    Picture(Picture),
    /// A line across.
    Rule,
}

#[derive(Clone, Debug, PartialEq)]
pub struct Picture {
    pub url: String,
    /// What is on it, in words.
    pub words: String,
    /// How large the page wants it, if it says so.
    pub size: Option<(f32, f32)>,
    /// A place in `links`.
    pub link: Option<usize>,
}

/// A picture that came.
#[derive(Clone, Debug)]
pub struct WebPicture {
    /// How large it really is. The stamp may be smaller.
    pub size: (u32, u32),
    pub stamp: Arc<Stamp>,
}

/// Some text that looks the same.
#[derive(Clone, Debug, Default, PartialEq)]
pub struct Run {
    /// It can have line ends in it.
    pub text: String,
    pub bold: bool,
    pub code: bool,
    /// A place in `links`.
    pub link: Option<usize>,
}

/// Something that is no page. It can be saved.
#[derive(Clone, Debug, PartialEq)]
pub struct Offer {
    pub url: String,
    pub name: String,
    pub size: Option<u64>,
}

/// What an address leads to.
#[derive(Clone, Debug)]
pub enum Found {
    Page(Box<WebPage>),
    File(Offer),
}
