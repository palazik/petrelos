// SPDX-License-Identifier: GPL-3.0-or-later

use std::time::Instant;

use super::*;
use crate::chance::Chance;

fn url(text: &str) -> Url {
    Url::parse(text).unwrap()
}

fn page(html: &str) -> WebPage {
    let page = read(html, &url("https://example.com/a/b?c#d")).page;
    check(&page);
    page
}

/// What the shell may rely on.
fn check(page: &WebPage) {
    assert!(page.front <= page.blocks.len());
    assert!(page.anchors.iter().all(|(_, at)| *at <= page.blocks.len()));
    for block in &page.blocks {
        let linked = block.runs.iter().filter_map(|run| run.link);
        let picture = match &block.kind {
            BlockKind::Picture(picture) => picture.link,
            _ => None,
        };
        assert!(linked.chain(picture).all(|link| link < page.links.len()));
        assert!(block.runs.iter().all(|run| !run.text.is_empty()));
        let is_text = !matches!(block.kind, BlockKind::Picture(_) | BlockKind::Rule);
        assert_eq!(is_text, !block.runs.is_empty());
    }
}

/// One line for each block.
fn show(html: &str) -> Vec<String> {
    let page = page(html);
    let text = |block: &Block| {
        let runs = block.runs.iter().map(|run| {
            let text = match run.link {
                Some(link) => format!("[{}]({})", run.text, page.links[link]),
                None => run.text.clone(),
            };
            if run.bold { format!("*{text}*") } else { text }
        });
        let text = runs.collect::<String>();
        let depth = "  ".repeat(block.depth.into());
        let quote = if block.quote { "> " } else { "" };
        let sign = match &block.kind {
            BlockKind::Heading(level) => "#".repeat((*level).into()) + " ",
            BlockKind::Item(sign) if sign.is_empty() => "- ".to_owned(),
            BlockKind::Item(sign) => format!("{sign} "),
            BlockKind::Caption => "^ ".to_owned(),
            BlockKind::Code => "$ ".to_owned(),
            BlockKind::Picture(picture) => format!("!{} {:?}", picture.url, picture.words),
            BlockKind::Rule => "---".to_owned(),
            BlockKind::Paragraph => String::new(),
        };
        format!("{depth}{quote}{sign}{text}")
    };
    page.blocks.iter().map(text).collect()
}

#[test]
fn headings_paragraphs_and_looks() {
    let html = "<!doctype html><title> A &amp;\n B </title><style>p{}</style><h1>Big</h1>
        <p>One <b>two</b>,\n  three<p>four<br>five<br><br>six <script>no()</script>
        <h7>x</h7></div></p><hr>end";
    let wanted = [
        "# Big",
        "One *two*, three",
        "four\nfive",
        "six x",
        "---",
        "end",
    ];
    assert_eq!(show(html), wanted);
    assert_eq!(page(html).title, "A & B");
}

#[test]
fn lists_quotes_tables_and_code() {
    let html = "<ul><li>a<li>b<ol start=3><li>c</li><li><p>d</p><p>e</p></ol><li></li>f</ul>
        <blockquote>g</blockquote><table><tr><th>h<th>i<tr><td>j<td></td><td>k</table>
        <pre>\n l\n   m\tn\n</pre><dl><dt>o<dd>p</dl>";
    let wanted = [
        "  - a",
        "  - b",
        "    3. c",
        "    4. d",
        "    e",
        "  f",
        "> g",
        "*h*  ·  *i*",
        "j  ·  k",
        "$  l\n   m    n",
        "*o*",
        "p",
    ];
    assert_eq!(show(html), wanted);
}

#[test]
fn a_number_belongs_to_the_text_after_it() {
    let html = "<table><tr><td>1.<td><div><a href=x>a</a></div><td>b</table>";
    assert_eq!(show(html), ["  1. [a](https://example.com/a/x)", "b"]);
    assert_eq!(
        show("<p>1.<p>2.<h1>c</h1><p>3.<ul><li>d</ul>4."),
        ["1.", "2.", "# c", "3.", "  - d", "4."]
    );
}

#[test]
fn links_lead_to_the_web_and_nowhere_else() {
    let html = "<a href=x>1</a> <a href='//other.org/y?a=1&b=2'>2</a> <a href=#z>3</a>
        <a href='javascript:x()'>4</a> <a href='mailto:a@b.c'>5</a> <a href='file:///etc'>6</a>
        <a href='//duckduckgo.com/l/?uddg=https%3A%2F%2Ffound.org%2F%3Fq%3D1&rut=2'>7</a>";
    let wanted = "[1](https://example.com/a/x) [2](https://other.org/y?a=1&b=2) \
        [3](https://example.com/a/b?c#z) 4 5 6 [7](https://found.org/?q=1)";
    assert_eq!(show(html), [wanted]);
    let buttons = "<h2><a href=x>1</a><a href=y>2</a> <a href=#1>§</a></h2>";
    let wanted = "## [1](https://example.com/a/x)  [2](https://example.com/a/y)";
    assert_eq!(show(buttons), [wanted]);
    assert_eq!(
        show("<base href=/c/><a href=x>1</a>"),
        ["[1](https://example.com/c/x)"]
    );
}

#[test]
fn pictures_that_can_be_shown() {
    let html =
        "<img src=a.png alt='An  a' width=300 height=200px><img src=b.svg><img src=c.jpg width=1>
        <img src='data:image/png;base64,AAAA' data-src='http://other.org/d.jpg'>
        <a href=e><img src=e.gif alt=E></a>
        <img srcset='f1.jpg 320w, f2.jpg 700w, f3.jpg 2000w' src=f.jpg><figcaption>g</figcaption>";
    let wanted = [
        "!https://example.com/a/a.png \"An a\"",
        "!https://other.org/d.jpg \"\"",
        "[E](https://example.com/a/e)",
        "!https://example.com/a/f2.jpg \"\"",
        "^ g",
    ];
    assert_eq!(show(html), wanted);
    let BlockKind::Picture(picture) = &page(html).blocks[0].kind else {
        panic!("it is a picture");
    };
    assert_eq!(picture.size, Some((300.0, 200.0)));
}

#[test]
fn lists_of_pictures_are_written_in_many_ways() {
    for (set, wanted) in [
        ("a.jpg 320w, b.jpg 700w", "b.jpg"),
        ("a.jpg 320w,b.jpg 700w", "b.jpg"),
        ("\n  a.jpg 320w,\n  b.jpg 700w,\n", "b.jpg"),
        ("a.jpg 1x,b.jpg 2x", "b.jpg"),
        ("a.jpg, b.jpg 2x", "b.jpg"),
        ("a.jpg 320w , b.jpg 700w", "b.jpg"),
        // A comma inside an address belongs to it.
        (
            "w_320,h_200/a.jpg 320w,w_700,h_400/a.jpg 700w",
            "w_700,h_400/a.jpg",
        ),
        ("data:image/gif;base64,R0lGOD 1x,b.jpg 2x", "b.jpg"),
        ("a.jpg 700w 400h, b.jpg 2000w", "a.jpg"),
        ("a.jpg wide, b.jpg 700w", "b.jpg"),
        ("a.jpg", "a.jpg"),
    ] {
        assert_eq!(smallest_enough(set), Some(wanted), "{set:?}");
    }
    for set in ["", " ", ",", " , ,", "a.jpg wide", "a.jpg NaNw"] {
        assert_eq!(smallest_enough(set), None, "{set:?}");
    }
}

#[test]
fn a_picture_for_those_without_scripts_is_not_shown_twice() {
    let one = "!https://example.com/a/a.jpg \"A\"";
    let other = "!https://example.com/a/b.jpg \"B\"";
    let lazy = "<img src=wait.gif data-src=a.jpg alt=A>";
    let twice = format!("{lazy}<noscript><img src=a.jpg alt=A></noscript>");
    assert_eq!(show(&twice), [one]);
    // Another one is shown, and so is the only one.
    let both = format!("{lazy}<noscript><img src=b.jpg alt=B></noscript>");
    assert_eq!(show(&both), [one, other]);
    let only = "<img src=wait.gif alt=A><noscript><img src=a.jpg alt=A></noscript>";
    assert_eq!(show(only), [one]);
    // Whoever writes it twice outside of that means it.
    assert_eq!(show(&format!("{lazy}{lazy}")), [one, one]);
}

#[test]
fn what_it_is_about_comes_first() {
    let long = "word ".repeat(60);
    let html = format!(
        "<nav><a href=m>Menu</a></nav><div>Above</div><main id=top><header>Head</header>{long}</main>
         <footer id=foot>Foot</footer>"
    );
    let page = page(&html);
    let texts: Vec<_> = page
        .blocks
        .iter()
        .map(|block| block.runs[0].text.as_str())
        .collect();
    assert_eq!(texts, ["Head", long.trim(), "Menu", "Above", "Foot"]);
    assert_eq!(page.front, 2);
    assert_eq!(
        page.anchors,
        [("top".to_owned(), 0), ("foot".to_owned(), 4)]
    );
}

#[test]
fn a_menu_that_is_not_called_one_goes_behind_the_text() {
    let menu = "<li><a href=x>Link</a>".repeat(9);
    let long = "word ".repeat(30);
    let with = page(&format!(
        "<h1>A</h1><ul>{menu}</ul><p>{long}</p><ul>{menu}</ul>"
    ));
    assert_eq!((with.front, with.blocks.len()), (11, 20));
    assert_eq!(with.blocks[1].kind, BlockKind::Paragraph);
    // A page that is a list of links stays one.
    let only = page(&format!("<h1>A</h1><ul>{menu}</ul><p>Short.</p>"));
    assert_eq!(only.front, 11);
}

#[test]
fn a_page_that_needs_scripts_is_called_empty() {
    assert!(page("<div id=app></div><script src=x></script>").empty);
    assert!(page("<noscript>Turn on scripts!</noscript><script src=x></script>").empty);
    assert!(!page("<p>Short.").empty);
    assert!(!page(&format!("<script></script><p>{}", "long ".repeat(50))).empty);
}

#[test]
fn a_page_can_lead_on() {
    let turn = |html: &str| {
        read(html, &url("https://example.com/"))
            .turn
            .map(String::from)
    };
    let to = |content| turn(&format!("<meta http-equiv=Refresh content=\"{content}\">"));
    assert_eq!(to("0; url=/next").unwrap(), "https://example.com/next");
    assert_eq!(
        to("1;URL='http://other.org/'").unwrap(),
        "http://other.org/"
    );
    for stays in [
        "600; url=/next",
        "5",
        "0; url=/",
        "x; url=/a",
        "0; url=javascript:a",
        "0;\u{e9}\u{e9}",
    ] {
        assert!(to(stays).is_none_or(|to| !to.contains("next")), "{stays}");
    }
}

#[test]
fn hidden_things_stay_hidden() {
    let html =
        "<div hidden>a</div><p style='x:y; DISPLAY: none'>b</p><p style='display : none'>c</p>
        <svg><title>d</title><text>e</text></svg><select><option>f</select><button>g</button>h";
    assert_eq!(show(html), ["b", "h"]);
    // Also below everything that is noticed.
    let deep = "<div>".repeat(5000) + "<script>no</script>yes";
    assert_eq!(show(&deep), ["yes"]);
}

/// How long a page may take that wants to be slow. Tests are built without optimizations.
const PATIENCE: u128 = 20_000;

#[test]
fn a_hostile_page_is_not_slow() {
    const SIZE: usize = 512 << 10;
    for part in [
        "<div>",
        "<b>",
        "</b>",
        "<p>",
        "<a href=x>",
        "<li>",
        "<ul><li>",
        "<table><tr><td>",
        "<",
        "</",
        "&",
        "&amp;",
        "&#x41",
        "<!--",
        "<!-->",
        "<script>",
        "</script",
        "<a b='",
        "<a =",
        "<a b=c ",
        "<br>",
        "<hr>",
        "a ",
        "a\n",
        "<pre>\n",
        "\u{200B}",
        "<i><p></i>",
        "<title>",
        "<img src=x>",
        "<p id=a>",
        "<td>a",
        "\"",
        "<svg>",
        "é",
    ] {
        let html = part.repeat(SIZE / part.len());
        let start = Instant::now();
        let page = page(&html);
        let time = start.elapsed().as_millis();
        assert!(time < PATIENCE, "{part:?} took {time} ms");
        assert!(page.blocks.len() <= MOST_BLOCKS + 2, "{part:?}");
        let long = page
            .blocks
            .iter()
            .flat_map(|block| &block.runs)
            .map(|run| run.text.len());
        assert!(long.sum::<usize>() <= MOST_TEXT + SIZE, "{part:?}");
    }
}

#[test]
fn anything_at_all_can_come() {
    const PARTS: [&str; 44] = [
        "<",
        ">",
        "/",
        "</",
        "=",
        "'",
        "\"",
        "&",
        ";",
        "#",
        "!",
        "--",
        "<!--",
        "-->",
        " ",
        "\n",
        "\t",
        "a",
        "é",
        "\0",
        "\u{1F600}",
        "<p>",
        "</p>",
        "<ul>",
        "<ol start=-9223372036854775808>",
        "<li value=9223372036854775807>",
        "</ul>",
        "<table>",
        "<tr>",
        "<td>",
        "</table>",
        "<a href=",
        "x",
        "</a>",
        "<img src=a width=",
        "<pre>",
        "</pre>",
        "<script>",
        "</script>",
        "<title>",
        "<base href=",
        "<main>",
        "<nav>",
        "<h1 id=",
    ];
    let mut chance = Chance::new(7);
    for _ in 0..6000 {
        let count = chance.below(60);
        let html: String = (0..count)
            .map(|_| PARTS[chance.below(PARTS.len())])
            .collect();
        page(&html);
        check(&read_plain(&html, &url("http://example.com/")));
    }
    for _ in 0..2000 {
        let bytes: Vec<u8> = (0..chance.below(200))
            .map(|_| chance.below(256) as u8)
            .collect();
        page(&String::from_utf8_lossy(&bytes));
    }
}

#[test]
fn plain_text_keeps_its_lines() {
    let page = read_plain("a\n\tb\r\n\n", &url("http://example.com/a.txt"));
    assert_eq!(page.blocks[0].runs[0].text, "a\n    b");
    let long = read_plain(&"line\n".repeat(100_000), &url("http://example.com/a.txt"));
    assert!(
        long.blocks
            .iter()
            .all(|block| block.runs[0].text.len() <= MOST_IN_BLOCK)
    );
}
