// SPDX-License-Identifier: GPL-3.0-or-later
package android.text;

import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.style.AlignmentSpan;
import android.text.style.BackgroundColorSpan;
import android.text.style.BulletSpan;
import android.text.style.CharacterStyle;
import android.text.style.ForegroundColorSpan;
import android.text.style.ImageSpan;
import android.text.style.ParagraphStyle;
import android.text.style.QuoteSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StrikethroughSpan;
import android.text.style.StyleSpan;
import android.text.style.SubscriptSpan;
import android.text.style.SuperscriptSpan;
import android.text.style.TypefaceSpan;
import android.text.style.URLSpan;
import android.text.style.UnderlineSpan;
import java.util.ArrayList;
import java.util.Locale;
import org.xml.sax.XMLReader;
import org.xml.sax.helpers.AttributesImpl;

/** Makes a text with styles from simple HTML, and the other way round. */
public class Html {
    public static final int TO_HTML_PARAGRAPH_LINES_CONSECUTIVE = 0, TO_HTML_PARAGRAPH_LINES_INDIVIDUAL = 1,
        FROM_HTML_SEPARATOR_LINE_BREAK_PARAGRAPH = 1, FROM_HTML_SEPARATOR_LINE_BREAK_HEADING = 2, FROM_HTML_SEPARATOR_LINE_BREAK_LIST_ITEM = 4,
        FROM_HTML_SEPARATOR_LINE_BREAK_LIST = 8, FROM_HTML_SEPARATOR_LINE_BREAK_DIV = 16, FROM_HTML_SEPARATOR_LINE_BREAK_BLOCKQUOTE = 32,
        FROM_HTML_OPTION_USE_CSS_COLORS = 256, FROM_HTML_MODE_LEGACY = 0, FROM_HTML_MODE_COMPACT = 63;

    public interface ImageGetter {
        Drawable getDrawable(String source);
    }

    public interface TagHandler {
        void handleTag(boolean opening, String tag, Editable output, XMLReader xmlReader);
    }

    private static final float[] HEADS = {1.5f, 1.4f, 1.3f, 1.2f, 1.1f, 1};

    private Html() {}

    @Deprecated
    public static Spanned fromHtml(String source) { return fromHtml(source, FROM_HTML_MODE_LEGACY, null, null); }
    public static Spanned fromHtml(String source, int flags) { return fromHtml(source, flags, null, null); }
    @Deprecated
    public static Spanned fromHtml(String source, ImageGetter images, TagHandler tags) { return fromHtml(source, FROM_HTML_MODE_LEGACY, images, tags); }
    public static Spanned fromHtml(String source, int flags, ImageGetter images, TagHandler tags) { return new Reader(source, flags, images, tags).read(); }

    /** Where a tag was opened, and what will lie over its text. */
    private static final class Open {
        final String tag;
        final int at;
        final ArrayList<Object> styles = new ArrayList<>();

        Open(String tag, int at) {
            this.tag = tag;
            this.at = at;
        }
    }

    private static final class Reader {
        private final String source;
        private final int flags;
        private final ImageGetter images;
        private final TagHandler tags;
        private final SpannableStringBuilder out = new SpannableStringBuilder();
        private final ArrayList<Open> open = new ArrayList<>();
        private final HtmlReader reader = new HtmlReader();

        Reader(String source, int flags, ImageGetter images, TagHandler tags) {
            this.source = source;
            this.flags = flags;
            this.images = images;
            this.tags = tags;
        }

        Spanned read() {
            int n = source.length(), i = 0;
            if (tags != null) {
                tags.handleTag(true, "html", out, reader);
                tags.handleTag(true, "body", out, reader);
            }
            while (i < n) {
                int next = source.indexOf('<', i);
                if (next < 0) next = n;
                if (next > i) text(source.substring(i, next));
                if (next == n) break;
                i = tag(next);
            }
            while (!open.isEmpty()) end(open.get(open.size() - 1).tag);
            if (tags != null) {
                tags.handleTag(false, "body", out, reader);
                tags.handleTag(false, "html", out, reader);
            }
            // A style over a paragraph must not reach into the next one: the line breaks at its end do not belong to it.
            for (ParagraphStyle one : out.getSpans(0, out.length(), ParagraphStyle.class)) {
                int start = out.getSpanStart(one), end = out.getSpanEnd(one);
                if (end - 2 >= 0 && out.charAt(end - 1) == '\n' && out.charAt(end - 2) == '\n') end--;
                if (end == start) out.removeSpan(one);
                else out.setSpan(one, start, end, Spannable.SPAN_PARAGRAPH);
            }
            return out;
        }

        /** Spaces become one, and there is none at the beginning of a line. */
        private void text(String raw) {
            StringBuilder some = new StringBuilder();
            String plain = plain(raw);
            for (int i = 0; i < plain.length(); i++) {
                char c = plain.charAt(i);
                if (c != ' ' && c != '\n' && c != '\t' && c != '\r') {
                    some.append(c);
                    continue;
                }
                char before = some.length() > 0 ? some.charAt(some.length() - 1) : out.length() > 0 ? out.charAt(out.length() - 1) : '\n';
                if (before != ' ' && before != '\n') some.append(' ');
            }
            out.append(some);
        }

        /** Reads the tag at `at`, and says where it ends. */
        private int tag(int at) {
            int n = source.length();
            if (source.startsWith("<!--", at)) {
                int end = source.indexOf("-->", at + 4);
                return end < 0 ? n : end + 3;
            }
            if (at + 1 >= n) {
                text("&lt;");
                return n;
            }
            char first = source.charAt(at + 1);
            if (first == '!' || first == '?') {
                int end = source.indexOf('>', at);
                return end < 0 ? n : end + 1;
            }
            boolean closes = first == '/';
            int i = at + (closes ? 2 : 1), from = i;
            while (i < n && (Character.isLetterOrDigit(source.charAt(i)) || source.charAt(i) == '-' || source.charAt(i) == '_' || source.charAt(i) == ':')) i++;
            if (i == from) {
                // Just a sign.
                text("&lt;");
                return at + 1;
            }
            String name = source.substring(from, i).toLowerCase(Locale.ROOT);
            AttributesImpl attributes = new AttributesImpl();
            boolean single = false;
            while (i < n && source.charAt(i) != '>') {
                char c = source.charAt(i);
                if (c == '/' || c <= ' ') {
                    single = c == '/' || single && c <= ' ';
                    i++;
                    continue;
                }
                single = false;
                int start = i;
                while (i < n && "=/> \t\r\n".indexOf(source.charAt(i)) < 0) i++;
                String key = source.substring(start, i).toLowerCase(Locale.ROOT), value = key;
                int after = i;
                while (after < n && source.charAt(after) <= ' ') after++;
                if (after < n && source.charAt(after) == '=') {
                    i = after + 1;
                    while (i < n && source.charAt(i) <= ' ') i++;
                    char quote = i < n ? source.charAt(i) : 0;
                    if (quote == '"' || quote == '\'') {
                        int end = source.indexOf(quote, i + 1);
                        if (end < 0) end = n;
                        value = source.substring(i + 1, end);
                        i = Math.min(n, end + 1);
                    } else {
                        start = i;
                        while (i < n && source.charAt(i) > ' ' && source.charAt(i) != '>') i++;
                        value = source.substring(start, i);
                    }
                    value = plain(value);
                } else if (i == start) {
                    i++;
                }
                if (attributes.getIndex(key) < 0) attributes.addAttribute("", key, key, "CDATA", value);
            }
            i = Math.min(n, i + 1);
            if (closes) {
                end(name);
            } else {
                start(name, attributes);
                if (name.equals("script") || name.equals("style")) {
                    int end = source.toLowerCase(Locale.ROOT).indexOf("</" + name, i);
                    i = end < 0 ? n : end;
                } else if (single && !name.equals("br") && !name.equals("img")) {
                    end(name);
                }
            }
            return i;
        }

        private static boolean block(String tag) {
            switch (tag) {
                case "p": case "ul": case "ol": case "li": case "div": case "blockquote": case "h1": case "h2": case "h3": case "h4": case "h5": case "h6": return true;
                default: return false;
            }
        }

        /** How many line breaks stand around a block. */
        private int margin(String tag) {
            int flag = tag.equals("p") ? FROM_HTML_SEPARATOR_LINE_BREAK_PARAGRAPH : tag.equals("li") ? FROM_HTML_SEPARATOR_LINE_BREAK_LIST_ITEM
                : tag.equals("ul") || tag.equals("ol") ? FROM_HTML_SEPARATOR_LINE_BREAK_LIST : tag.equals("div") ? FROM_HTML_SEPARATOR_LINE_BREAK_DIV
                : tag.equals("blockquote") ? FROM_HTML_SEPARATOR_LINE_BREAK_BLOCKQUOTE : FROM_HTML_SEPARATOR_LINE_BREAK_HEADING;
            return (flags & flag) != 0 ? 1 : 2;
        }

        private void breaks(int wanted) {
            int length = out.length(), there = 0;
            if (length == 0) return;
            for (int i = length - 1; i >= 0 && out.charAt(i) == '\n'; i--) there++;
            for (; there < wanted; there++) out.append('\n');
        }

        private void start(String tag, AttributesImpl a) {
            if (tag.equals("br")) {
                out.append('\n');
                return;
            }
            if (tag.equals("img")) {
                image(a.getValue("src"));
                return;
            }
            if (block(tag)) breaks(margin(tag));
            Open one = new Open(tag, out.length());
            ArrayList<Object> styles = one.styles;
            switch (tag) {
                case "strong": case "b": styles.add(new StyleSpan(Typeface.BOLD)); break;
                case "em": case "cite": case "dfn": case "i": styles.add(new StyleSpan(Typeface.ITALIC)); break;
                case "big": styles.add(new RelativeSizeSpan(1.25f)); break;
                case "small": styles.add(new RelativeSizeSpan(0.8f)); break;
                case "tt": case "code": styles.add(new TypefaceSpan("monospace")); break;
                case "u": styles.add(new UnderlineSpan()); break;
                case "del": case "s": case "strike": styles.add(new StrikethroughSpan()); break;
                case "sup": styles.add(new SuperscriptSpan()); break;
                case "sub": styles.add(new SubscriptSpan()); break;
                case "li": styles.add(new BulletSpan()); break;
                case "blockquote": styles.add(new QuoteSpan()); break;
                case "a":
                    if (a.getValue("href") != null) styles.add(new URLSpan(a.getValue("href")));
                    break;
                case "font": {
                    int color = color(a.getValue("color"));
                    if (color != 0) styles.add(new ForegroundColorSpan(color));
                    if (a.getValue("face") != null) styles.add(new TypefaceSpan(a.getValue("face")));
                    break;
                }
                case "html": case "body": case "head": case "title": case "p": case "ul": case "div": case "span": break;
                default:
                    if (tag.length() == 2 && tag.charAt(0) == 'h' && tag.charAt(1) >= '1' && tag.charAt(1) <= '6') {
                        styles.add(new RelativeSizeSpan(HEADS[tag.charAt(1) - '1']));
                        styles.add(new StyleSpan(Typeface.BOLD));
                    } else if (tags != null) {
                        reader.attributes = a;
                        tags.handleTag(true, tag, out, reader);
                    }
            }
            String style = a.getValue("style");
            if (style != null) css(style, block(tag), styles);
            if (block(tag) && "center".equalsIgnoreCase(a.getValue("align"))) styles.add(new AlignmentSpan.Standard(Layout.Alignment.ALIGN_CENTER));
            open.add(one);
        }

        private void css(String style, boolean block, ArrayList<Object> styles) {
            for (String part : style.split(";")) {
                int colon = part.indexOf(':');
                if (colon < 0) continue;
                String key = part.substring(0, colon).trim().toLowerCase(Locale.ROOT), value = part.substring(colon + 1).trim().toLowerCase(Locale.ROOT);
                if (key.equals("color")) {
                    int color = color(value);
                    if (color != 0) styles.add(new ForegroundColorSpan(color));
                } else if (key.equals("background") || key.equals("background-color")) {
                    int color = color(value);
                    if (color != 0) styles.add(new BackgroundColorSpan(color));
                } else if (key.startsWith("text-decoration") && value.contains("line-through")) {
                    styles.add(new StrikethroughSpan());
                } else if (key.equals("text-align") && block) {
                    Layout.Alignment to = value.equals("center") ? Layout.Alignment.ALIGN_CENTER : value.equals("end") || value.equals("right") ? Layout.Alignment.ALIGN_OPPOSITE
                        : value.equals("start") || value.equals("left") ? Layout.Alignment.ALIGN_NORMAL : null;
                    if (to != null) styles.add(new AlignmentSpan.Standard(to));
                }
            }
        }

        /** 0 if it is no colour. Without an alpha it is a full one. */
        private int color(String text) {
            if (text == null || text.isEmpty()) return 0;
            text = text.trim().toLowerCase(Locale.ROOT);
            try {
                if (text.startsWith("rgb")) {
                    String[] parts = text.substring(text.indexOf('(') + 1, text.indexOf(')')).split(",");
                    return 0xff000000 | Integer.parseInt(parts[0].trim()) << 16 | Integer.parseInt(parts[1].trim()) << 8 | Integer.parseInt(parts[2].trim());
                }
                if (text.startsWith("#") && text.length() == 4) {
                    char r = text.charAt(1), g = text.charAt(2), b = text.charAt(3);
                    text = "#" + r + r + g + g + b + b;
                }
                if (text.charAt(0) >= '0' && text.charAt(0) <= '9') return 0xff000000 | Integer.decode(text);
                return Color.parseColor(text);
            } catch (RuntimeException e) {
                return 0;
            }
        }

        private void image(String from) {
            Drawable picture = images == null || from == null ? null : images.getDrawable(from);
            if (picture == null) {
                picture = new android.graphics.drawable.GradientDrawable();
                ((android.graphics.drawable.GradientDrawable) picture).setStroke(2, 0x66808080);
                picture.setBounds(0, 0, 48, 48);
            }
            int at = out.length();
            out.append('\ufffc');
            out.setSpan(new ImageSpan(picture, from == null ? "" : from), at, at + 1, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        }

        private void end(String tag) {
            int at = open.size() - 1;
            while (at >= 0 && !open.get(at).tag.equals(tag)) at--;
            if (at < 0) return;
            // What was forgotten inside ends here too.
            while (open.size() > at + 1) close(open.remove(open.size() - 1));
            close(open.remove(at));
        }

        private void close(Open one) {
            int length = out.length();
            if (block(one.tag)) {
                if (length > one.at) breaks(one.tag.equals("li") ? 1 : margin(one.tag));
            } else if (tags != null && one.styles.isEmpty() && !known(one.tag)) {
                tags.handleTag(false, one.tag, out, reader);
            }
            for (Object style : one.styles) {
                int end = style instanceof ParagraphStyle ? out.length() : length, from = Math.min(one.at, end);
                if (from != end) out.setSpan(style, from, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }

        private static boolean known(String tag) { return tag.equals("html") || tag.equals("body") || tag.equals("head") || tag.equals("title") || tag.equals("span") || tag.equals("a") || tag.equals("font"); }
    }

    /** For those who look at the attributes of their own tags. */
    private static final class HtmlReader implements XMLReader {
        AttributesImpl attributes = new AttributesImpl();

        public boolean getFeature(String name) { return false; }
        public void setFeature(String name, boolean value) {}
        public Object getProperty(String name) { return attributes.getValue(name); }
        public void setProperty(String name, Object value) {}
        public void setEntityResolver(org.xml.sax.EntityResolver resolver) {}
        public org.xml.sax.EntityResolver getEntityResolver() { return null; }
        public void setDTDHandler(org.xml.sax.DTDHandler handler) {}
        public org.xml.sax.DTDHandler getDTDHandler() { return null; }
        public void setContentHandler(org.xml.sax.ContentHandler handler) {}
        public org.xml.sax.ContentHandler getContentHandler() { return null; }
        public void setErrorHandler(org.xml.sax.ErrorHandler handler) {}
        public org.xml.sax.ErrorHandler getErrorHandler() { return null; }
        public void parse(org.xml.sax.InputSource input) {}
        public void parse(String systemId) {}
    }

    private static final String NAMES = " lt < gt > amp & quot \" apos ' nbsp \u00a0 iexcl \u00a1 cent \u00a2 pound \u00a3 yen \u00a5 sect \u00a7 copy \u00a9 laquo \u00ab not \u00ac shy \u00ad reg \u00ae "
        + "deg \u00b0 plusmn \u00b1 sup2 \u00b2 sup3 \u00b3 acute \u00b4 micro \u00b5 para \u00b6 middot \u00b7 raquo \u00bb frac14 \u00bc frac12 \u00bd frac34 \u00be iquest \u00bf "
        + "Agrave \u00c0 Aacute \u00c1 Acirc \u00c2 Atilde \u00c3 Auml \u00c4 Aring \u00c5 AElig \u00c6 Ccedil \u00c7 Egrave \u00c8 Eacute \u00c9 Ecirc \u00ca Euml \u00cb Iacute \u00cd "
        + "Ntilde \u00d1 Oacute \u00d3 Ocirc \u00d4 Ouml \u00d6 times \u00d7 Oslash \u00d8 Uacute \u00da Uuml \u00dc szlig \u00df agrave \u00e0 aacute \u00e1 acirc \u00e2 atilde \u00e3 auml \u00e4 "
        + "aring \u00e5 aelig \u00e6 ccedil \u00e7 egrave \u00e8 eacute \u00e9 ecirc \u00ea euml \u00eb igrave \u00ec iacute \u00ed icirc \u00ee iuml \u00ef ntilde \u00f1 ograve \u00f2 oacute \u00f3 "
        + "ocirc \u00f4 otilde \u00f5 ouml \u00f6 divide \u00f7 oslash \u00f8 ugrave \u00f9 uacute \u00fa ucirc \u00fb uuml \u00fc yuml \u00ff ndash \u2013 mdash \u2014 lsquo \u2018 rsquo \u2019 "
        + "sbquo \u201a ldquo \u201c rdquo \u201d bdquo \u201e dagger \u2020 bull \u2022 hellip \u2026 lsaquo \u2039 rsaquo \u203a euro \u20ac trade \u2122 larr \u2190 uarr \u2191 rarr \u2192 darr \u2193 "
        + "minus \u2212 infin \u221e ne \u2260 le \u2264 ge \u2265 hearts \u2665 check \u2713 ensp \u2002 emsp \u2003 thinsp \u2009 zwnj \u200c zwj \u200d ";

    /** The text with its `&…;` read. */
    private static String plain(String text) {
        int at = text.indexOf('&');
        if (at < 0) return text;
        StringBuilder out = new StringBuilder(text.length());
        int from = 0;
        for (; at >= 0; at = text.indexOf('&', from)) {
            out.append(text, from, at);
            int end = at + 1, n = text.length();
            while (end < n && (Character.isLetterOrDigit(text.charAt(end)) || text.charAt(end) == '#')) end++;
            String name = text.substring(at + 1, end), is = null;
            if (name.startsWith("#") && name.length() > 1) {
                try {
                    boolean hex = (name.charAt(1) | 32) == 'x';
                    is = new String(Character.toChars(Integer.parseInt(name.substring(hex ? 2 : 1), hex ? 16 : 10)));
                } catch (IllegalArgumentException e) {
                    is = null;
                }
            } else if (!name.isEmpty()) {
                int known = NAMES.indexOf(" " + name + " ");
                if (known >= 0) is = NAMES.substring(known + name.length() + 2, known + name.length() + 3);
            }
            if (is == null) {
                out.append('&');
                from = at + 1;
            } else {
                out.append(is);
                from = end < n && text.charAt(end) == ';' ? end + 1 : end;
            }
        }
        return out.append(text, from, text.length()).toString();
    }

    @Deprecated
    public static String toHtml(Spanned text) { return toHtml(text, TO_HTML_PARAGRAPH_LINES_CONSECUTIVE); }

    public static String toHtml(Spanned text, int option) {
        StringBuilder out = new StringBuilder();
        if ((option & TO_HTML_PARAGRAPH_LINES_INDIVIDUAL) != 0) lines(out, text, 0, text.length());
        else quotes(out, text);
        return out.toString();
    }

    public static String escapeHtml(CharSequence text) {
        StringBuilder out = new StringBuilder();
        escape(out, text, 0, text.length());
        return out.toString();
    }

    private static String align(Spanned text, int start, int end, boolean named) {
        AlignmentSpan[] all = text.getSpans(start, end, AlignmentSpan.class);
        for (int i = all.length - 1; i >= 0; i--) {
            if ((text.getSpanFlags(all[i]) & Spanned.SPAN_PARAGRAPH) != Spanned.SPAN_PARAGRAPH) continue;
            Layout.Alignment to = all[i].getAlignment();
            return " style=\"text-align:" + (to == Layout.Alignment.ALIGN_CENTER ? "center" : to == Layout.Alignment.ALIGN_OPPOSITE ? "end" : "start") + ";\"";
        }
        return "";
    }

    private static void quotes(StringBuilder out, Spanned text) {
        int n = text.length();
        for (int i = 0, next; i < n; i = next) {
            next = text.nextSpanTransition(i, n, QuoteSpan.class);
            boolean quoted = text.getSpans(i, next, QuoteSpan.class).length > 0;
            if (quoted) out.append("<blockquote>");
            paragraphs(out, text, i, next);
            if (quoted) out.append("</blockquote>\n");
        }
    }

    /** One line break is a line, and two begin a new paragraph. */
    private static void paragraphs(StringBuilder out, Spanned text, int start, int end) {
        out.append("<p dir=\"ltr\"").append(align(text, start, end, false)).append('>');
        for (int i = start, next; i < end; i = next) {
            next = TextUtils.indexOf(text, '\n', i, end);
            if (next < 0) next = end;
            int breaks = 0;
            while (next < end && text.charAt(next) == '\n') {
                breaks++;
                next++;
            }
            styled(out, text, i, next - breaks);
            if (breaks == 1) {
                out.append("<br>\n");
                continue;
            }
            for (int k = 2; k < breaks; k++) out.append("<br>");
            if (next != end) out.append("</p>\n<p dir=\"ltr\"").append(align(text, next, end, false)).append('>');
        }
        out.append("</p>\n");
    }

    private static void lines(StringBuilder out, Spanned text, int start, int end) {
        boolean list = false;
        for (int i = start, next; i <= end; i = next + 1) {
            next = TextUtils.indexOf(text, '\n', i, end);
            if (next < 0) next = end;
            if (next == i) {
                if (list) out.append("</ul>\n");
                list = false;
                if (next < end) out.append("<br>\n");
                continue;
            }
            boolean item = text.getSpans(i, next, BulletSpan.class).length > 0;
            if (item && !list) out.append("<ul>\n");
            if (!item && list) out.append("</ul>\n");
            list = item;
            out.append(item ? "<li" : "<p dir=\"ltr\"").append(align(text, i, next, true)).append('>');
            styled(out, text, i, next);
            out.append(item ? "</li>\n" : "</p>\n");
        }
        if (list) out.append("</ul>\n");
    }

    private static String hex(int color) { return String.format("%06X", color & 0xffffff); }

    private static void styled(StringBuilder out, Spanned text, int start, int end) {
        for (int i = start, next; i < end; i = next) {
            next = text.nextSpanTransition(i, end, CharacterStyle.class);
            CharacterStyle[] all = text.getSpans(i, next, CharacterStyle.class);
            ArrayList<String> closing = new ArrayList<>();
            boolean picture = false;
            for (CharacterStyle one : all) {
                if (one instanceof StyleSpan) {
                    int style = ((StyleSpan) one).getStyle();
                    if ((style & Typeface.BOLD) != 0) tag(out, closing, "<b>", "</b>");
                    if ((style & Typeface.ITALIC) != 0) tag(out, closing, "<i>", "</i>");
                } else if (one instanceof TypefaceSpan) {
                    if ("monospace".equals(((TypefaceSpan) one).getFamily())) tag(out, closing, "<tt>", "</tt>");
                } else if (one instanceof SuperscriptSpan) {
                    tag(out, closing, "<sup>", "</sup>");
                } else if (one instanceof SubscriptSpan) {
                    tag(out, closing, "<sub>", "</sub>");
                } else if (one instanceof UnderlineSpan) {
                    tag(out, closing, "<u>", "</u>");
                } else if (one instanceof StrikethroughSpan) {
                    tag(out, closing, "<span style=\"text-decoration:line-through;\">", "</span>");
                } else if (one instanceof URLSpan) {
                    tag(out, closing, "<a href=\"" + escapeHtml(((URLSpan) one).getURL()) + "\">", "</a>");
                } else if (one instanceof ImageSpan) {
                    out.append("<img src=\"").append(((ImageSpan) one).getSource()).append("\">");
                    picture = true;
                } else if (one instanceof RelativeSizeSpan) {
                    tag(out, closing, "<span style=\"font-size:" + String.format("%.2f", ((RelativeSizeSpan) one).getSizeChange()) + "em;\">", "</span>");
                } else if (one instanceof ForegroundColorSpan) {
                    tag(out, closing, "<span style=\"color:#" + hex(((ForegroundColorSpan) one).getForegroundColor()) + ";\">", "</span>");
                } else if (one instanceof BackgroundColorSpan) {
                    tag(out, closing, "<span style=\"background-color:#" + hex(((BackgroundColorSpan) one).getBackgroundColor()) + ";\">", "</span>");
                }
            }
            if (!picture) escape(out, text, i, next);
            for (int k = closing.size() - 1; k >= 0; k--) out.append(closing.get(k));
        }
    }

    private static void tag(StringBuilder out, ArrayList<String> closing, String begin, String end) {
        out.append(begin);
        closing.add(end);
    }

    private static void escape(StringBuilder out, CharSequence text, int start, int end) {
        for (int i = start; i < end; i++) {
            char c = text.charAt(i);
            if (c == '<') {
                out.append("&lt;");
            } else if (c == '>') {
                out.append("&gt;");
            } else if (c == '&') {
                out.append("&amp;");
            } else if (Character.isHighSurrogate(c) && i + 1 < end && Character.isLowSurrogate(text.charAt(i + 1))) {
                out.append("&#").append(Character.toCodePoint(c, text.charAt(++i))).append(';');
            } else if (c > 0x7e || c < ' ') {
                out.append("&#").append((int) c).append(';');
            } else if (c == ' ') {
                while (i + 1 < end && text.charAt(i + 1) == ' ') {
                    out.append("&nbsp;");
                    i++;
                }
                out.append(' ');
            } else {
                out.append(c);
            }
        }
    }
}
