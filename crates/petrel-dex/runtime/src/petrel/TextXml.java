// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import org.xmlpull.v1.XmlPullParserException;

/** Reads XML from text. */
public final class TextXml extends Xml {
    private String all = "";
    private int at;
    private final ArrayList<String> open = new ArrayList<>();
    private final HashMap<String, String> spaces = new HashMap<>();
    private boolean spaced, ending;

    public void setFeature(String name, boolean on) { if (name.equals(FEATURE_PROCESS_NAMESPACES)) spaced = on; }
    public String getNamespace(String prefix) { return spaces.get(prefix); }

    public void setInput(Reader in) throws XmlPullParserException {
        StringBuilder out = new StringBuilder();
        try {
            char[] part = new char[8192];
            for (int n; in != null && (n = in.read(part)) >= 0; ) out.append(part, 0, n);
        } catch (IOException e) {
            throw new XmlPullParserException(e.getMessage(), e);
        }
        all = out.toString();
        at = all.startsWith("\ufeff") ? 1 : 0;
        type = START_DOCUMENT;
        depth = 0;
        line = 1;
        name = text = null;
        ending = false;
        open.clear();
    }

    public void setInput(InputStream in, String charset) throws XmlPullParserException {
        try {
            setInput(new InputStreamReader(in, charset == null ? "UTF-8" : charset));
        } catch (java.io.UnsupportedEncodingException e) {
            throw new XmlPullParserException(e.getMessage(), e);
        }
    }

    private XmlPullParserException wrong(String why) { return new XmlPullParserException(why + " (line " + line + ")"); }

    /** Goes to the end of this mark and behind it, and gives what was before. */
    private String until(String mark) throws XmlPullParserException {
        int end = all.indexOf(mark, at);
        if (end < 0) throw wrong("expected " + mark);
        String found = all.substring(at, end);
        for (int i = 0; i < found.length(); i++) if (found.charAt(i) == '\n') line++;
        at = end + mark.length();
        return found;
    }

    private String entities(String text) throws XmlPullParserException {
        if (text.indexOf('&') < 0) return text;
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            int end = c == '&' ? text.indexOf(';', i) : -1;
            if (c != '&' || end < 0) {
                out.append(c);
                continue;
            }
            String name = text.substring(i + 1, end);
            i = end;
            int known = java.util.Arrays.asList("lt", "gt", "amp", "quot", "apos").indexOf(name);
            if (known >= 0) {
                out.append("<>&\"'".charAt(known));
            } else if (name.startsWith("#")) {
                boolean hex = name.startsWith("#x");
                try {
                    out.appendCodePoint(Integer.parseInt(name.substring(hex ? 2 : 1), hex ? 16 : 10));
                } catch (IllegalArgumentException e) {
                    throw wrong("bad entity &" + name + ";");
                }
            } else {
                throw wrong("unresolved: &" + name + ";");
            }
        }
        return out.toString();
    }

    public int next() throws XmlPullParserException {
        if (type == END_TAG) {
            depth--;
            open.remove(open.size() - 1);
        }
        attributes.clear();
        name = text = null;
        space = "";
        if (type == START_TAG && empty) {
            empty = false;
            return end(open.get(open.size() - 1));
        }
        empty = false;
        StringBuilder found = new StringBuilder();
        while (at < all.length()) {
            if (all.charAt(at) != '<') {
                int end = all.indexOf('<', at);
                if (end < 0) end = all.length();
                String piece = all.substring(at, end);
                for (int i = 0; i < piece.length(); i++) if (piece.charAt(i) == '\n') line++;
                at = end;
                found.append(entities(piece.replace("\r\n", "\n")));
            } else if (all.startsWith("<!--", at)) {
                until("-->");
            } else if (all.startsWith("<![CDATA[", at)) {
                at += 9;
                found.append(until("]]>"));
            } else if (all.startsWith("<?", at)) {
                until("?>");
            } else if (all.startsWith("<!", at)) {
                until(">");
            } else {
                // Text is given first, if there is any inside of an element.
                if (found.length() > 0 && depth > 0) break;
                found.setLength(0);
                return tag();
            }
        }
        if (found.length() > 0 && depth > 0) {
            text = found.toString();
            return type = TEXT;
        }
        if (depth > 0) throw wrong("unexpected end of document");
        return type = END_DOCUMENT;
    }

    private int end(String full) {
        name = local(full);
        space = space(full, true);
        return type = END_TAG;
    }

    private String local(String full) { return spaced ? full.substring(full.indexOf(':') + 1) : full; }

    private String space(String full, boolean tag) {
        if (!spaced) return "";
        int colon = full.indexOf(':');
        if (colon < 0 && !tag) return "";
        String found = spaces.get(colon < 0 ? "" : full.substring(0, colon));
        return found == null ? "" : found;
    }

    private void spaces() {
        while (at < all.length() && Character.isWhitespace(all.charAt(at))) if (all.charAt(at++) == '\n') line++;
    }

    private String word() throws XmlPullParserException {
        int start = at;
        while (at < all.length() && " \t\r\n/>=<\"'".indexOf(all.charAt(at)) < 0) at++;
        if (start == at) throw wrong("a name is missing");
        return all.substring(start, at);
    }

    private int tag() throws XmlPullParserException {
        at++;
        if (all.startsWith("/", at)) {
            at++;
            String full = until(">").trim();
            if (open.isEmpty() || !open.get(open.size() - 1).equals(full)) throw wrong("unexpected </" + full + ">");
            return end(full);
        }
        String full = word();
        for (;;) {
            spaces();
            if (all.startsWith("/>", at)) {
                at += 2;
                empty = true;
                break;
            }
            if (all.startsWith(">", at)) {
                at++;
                break;
            }
            Attribute one = new Attribute();
            one.name = word();
            spaces();
            if (!all.startsWith("=", at)) throw wrong("expected = after " + one.name);
            at++;
            spaces();
            char quote = at < all.length() ? all.charAt(at) : 0;
            if (quote != '"' && quote != '\'') throw wrong("a value without quotes");
            at++;
            one.value = entities(until(String.valueOf(quote)).replace('\n', ' '));
            if (spaced && (one.name.equals("xmlns") || one.name.startsWith("xmlns:"))) {
                spaces.put(one.name.length() > 6 ? one.name.substring(6) : "", one.value);
            } else {
                attributes.add(one);
            }
        }
        for (Attribute one : attributes) {
            one.space = space(one.name, false);
            one.name = local(one.name);
        }
        open.add(full);
        depth++;
        name = local(full);
        space = space(full, true);
        return type = START_TAG;
    }
}
