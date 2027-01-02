// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.io.UnsupportedEncodingException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.function.Function;
import org.xmlpull.v1.XmlPullParserException;

/** Reads XML from text, and what a document says about its own entities and attributes. */
public final class TextXml extends Xml {
    static final String XML_SPACE = "http://www.w3.org/XML/1998/namespace", NAMES_SPACE = "http://www.w3.org/2000/xmlns/";
    private static final String DECLARES = "http://xmlpull.org/v1/doc/features.html#report-namespace-prefixes",
        RELAXED = "http://xmlpull.org/v1/doc/features.html#relaxed", SHORT = "http://xmlpull.org/v1/doc/properties.html#xmldecl-";
    private static final int MOST = 4 << 20;

    /** Something that `&name;` stands for. */
    static final class Entity {
        String name, value, publicId, systemId, notation;
    }

    /** What ATTLIST says of an attribute. */
    private static final class Default {
        String name, type, value;
    }

    private String all = "", encoding;
    private int at, counted, grown;
    private final ArrayList<String> open = new ArrayList<>(), prefixes = new ArrayList<>(), uris = new ArrayList<>();
    private int[] counts = new int[8];
    private final HashMap<String, String> told = new HashMap<>();
    private final HashMap<String, ArrayList<Default>> defaults = new HashMap<>();
    private final HashMap<String, Entity> parts = new HashMap<>();
    private boolean spaced, relaxed, rooted;

    /** Whether names of namespaces are attributes too. */
    boolean declares;
    /** Whether a document has to follow all rules, which apps that only walk through one do not expect. */
    boolean strict;
    /** Finds the text of an entity that is somewhere else. */
    Function<Entity, String> outside;
    final LinkedHashMap<String, Entity> entities = new LinkedHashMap<>();
    String rootName, publicId, systemId, subset, version;
    Boolean alone;

    public void setFeature(String name, boolean on) {
        if (name.equals(FEATURE_PROCESS_NAMESPACES)) spaced = on;
        else if (name.equals(DECLARES)) declares = on;
        else if (name.equals(RELAXED)) relaxed = on;
    }

    public boolean getFeature(String name) { return name.equals(FEATURE_PROCESS_NAMESPACES) ? spaced : name.equals(DECLARES) ? declares : name.equals(RELAXED) && relaxed; }

    public Object getProperty(String name) {
        if (name.equals(SHORT + "version")) return version;
        return name.equals(SHORT + "standalone") ? alone : null;
    }

    public String getInputEncoding() { return encoding; }
    public void defineEntityReplacementText(String name, String text) { told.put(name, text); }

    public int getNamespaceCount(int depth) {
        if (depth > this.depth) throw new IndexOutOfBoundsException();
        return counts[depth];
    }

    public String getNamespacePrefix(int index) { return prefixes.get(index); }
    public String getNamespaceUri(int index) { return uris.get(index); }

    public String getNamespace(String prefix) {
        if ("xml".equals(prefix)) return XML_SPACE;
        if ("xmlns".equals(prefix)) return NAMES_SPACE;
        for (int i = prefixes.size() - 1; i >= 0; i--) {
            String one = prefixes.get(i);
            if (one == null ? prefix == null || prefix.isEmpty() : one.equals(prefix)) return uris.get(i);
        }
        return null;
    }

    public String getPrefix() {
        int colon = spaced && !open.isEmpty() && (type == START_TAG || type == END_TAG) ? open.get(open.size() - 1).indexOf(':') : -1;
        return colon < 0 ? null : open.get(open.size() - 1).substring(0, colon);
    }

    /** The name with its prefix. */
    String fullName() { return open.get(open.size() - 1); }

    public int getLineNumber() {
        int end = Math.min(at, all.length());
        for (int i; (i = all.indexOf('\n', counted)) >= 0 && i < end; counted = i + 1) line++;
        return line;
    }

    public int getColumnNumber() { return at - all.lastIndexOf('\n', at - 1); }

    public void setInput(Reader in) throws XmlPullParserException {
        StringBuilder out = new StringBuilder();
        try {
            char[] part = new char[8192];
            for (int n; in != null && (n = in.read(part)) >= 0; ) out.append(part, 0, n);
        } catch (IOException e) {
            throw new XmlPullParserException(e.getMessage(), e);
        }
        begin(out.toString());
    }

    public void setInput(InputStream in, String charset) throws XmlPullParserException {
        if (in == null) throw new IllegalArgumentException("is == null");
        try {
            begin(read(in, charset));
        } catch (UnsupportedEncodingException e) {
            throw new XmlPullParserException(e.getMessage(), e);
        } catch (IOException e) {
            throw new XmlPullParserException(e.getMessage(), e);
        }
    }

    /** Reads all of it. If nobody says how it is written, its first bytes do. */
    private String read(InputStream in, String charset) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] part = new byte[8192];
        for (int n; (n = in.read(part)) >= 0; ) out.write(part, 0, n);
        byte[] bytes = out.toByteArray();
        int a = bytes.length > 1 ? bytes[0] & 255 : 0, b = bytes.length > 1 ? bytes[1] & 255 : 0;
        if (charset == null) {
            if (a == 0xfe && b == 0xff || a == 0 && b == '<') {
                charset = "UTF-16BE";
            } else if (a == 0xff && b == 0xfe || a == '<' && b == 0) {
                charset = "UTF-16LE";
            } else {
                String start = new String(bytes, 0, Math.min(bytes.length, 200), "ISO-8859-1");
                int end = start.startsWith("<?xml") ? start.indexOf("?>") : -1;
                charset = end < 0 ? null : said(start.substring(0, end), "encoding");
                if (charset == null || charset.regionMatches(true, 0, "UTF-16", 0, 6)) charset = "UTF-8";
            }
        }
        encoding = charset;
        return new String(bytes, charset);
    }

    /** The value of something in `<?xml ... ?>`. */
    private static String said(String text, String name) {
        int i = text.indexOf(name);
        if (i < 0) return null;
        int start = i + name.length();
        while (start < text.length() && (text.charAt(start) == '=' || Character.isWhitespace(text.charAt(start)))) start++;
        if (start >= text.length()) return null;
        int end = text.indexOf(text.charAt(start), start + 1);
        return end < 0 ? null : text.substring(start + 1, end);
    }

    private void begin(String text) throws XmlPullParserException {
        all = text.indexOf('\r') < 0 ? text : text.replace("\r\n", "\n").replace('\r', '\n');
        at = counted = all.startsWith("\ufeff") ? 1 : 0;
        type = START_DOCUMENT;
        depth = grown = 0;
        line = 1;
        name = this.text = null;
        rootName = publicId = systemId = subset = version = null;
        alone = null;
        rooted = empty = false;
        open.clear();
        prefixes.clear();
        uris.clear();
        defaults.clear();
        entities.clear();
        parts.clear();
        attributes.clear();
        if (all.startsWith("<?xml", at) && at + 5 < all.length() && Character.isWhitespace(all.charAt(at + 5))) {
            String found = until("?>");
            version = said(found, "version");
            String value = said(found, "standalone");
            if (value != null) alone = value.equals("yes");
        }
    }

    private XmlPullParserException wrong(String why) { return new XmlPullParserException(why + " (position:line " + getLineNumber() + ", column " + getColumnNumber() + ")"); }

    /** Goes to the end of this mark and behind it, and gives what was before. */
    private String until(String mark) throws XmlPullParserException {
        int end = all.indexOf(mark, at);
        if (end < 0) throw wrong("unterminated, expected " + mark);
        String found = all.substring(at, end);
        at = end + mark.length();
        return found;
    }

    /** What a character or one of the five known entities stands for, or null. */
    private String plain(String name) throws XmlPullParserException {
        int known = Arrays.asList("lt", "gt", "amp", "quot", "apos").indexOf(name);
        if (known >= 0) return String.valueOf("<>&\"'".charAt(known));
        if (!name.startsWith("#")) return null;
        boolean hex = name.startsWith("#x");
        try {
            return new String(Character.toChars(Integer.parseInt(name.substring(hex ? 2 : 1), hex ? 16 : 10)));
        } catch (IllegalArgumentException e) {
            throw wrong("invalid character reference: &" + name + ";");
        }
    }

    /** What an entity is replaced by, before entities in that are. Null if nobody knows. */
    private String meaning(String name) throws XmlPullParserException {
        String told = this.told.get(name);
        if (told != null) return told;
        Entity one = entities.get(name);
        if (one == null) return null;
        if (one.value == null) {
            String found = outside == null ? null : outside.apply(one);
            one.value = found == null ? "" : found;
        }
        grown += one.value.length() + 16;
        if (grown > MOST) throw wrong("the entities of this document are too large");
        return one.value;
    }

    /** A text with everything that stands for something else put in. Attributes may not hold tags. */
    private String entities(String text, boolean attribute, int level) throws XmlPullParserException {
        int next = text.indexOf('&');
        if (next < 0) return text;
        if (level > 24) throw wrong("recursive entity reference");
        StringBuilder out = new StringBuilder();
        int from = 0;
        for (; next >= 0; next = text.indexOf('&', from)) {
            int end = text.indexOf(';', next);
            out.append(text, from, next);
            String name = end < 0 ? "" : text.substring(next + 1, end);
            if (name.isEmpty() || !name.startsWith("#") && !isName(name)) {
                if (!relaxed) throw wrong("unterminated entity ref");
                out.append('&');
                from = next + 1;
                continue;
            }
            from = end + 1;
            String found = plain(name);
            if (found == null && (found = meaning(name)) != null) {
                if (attribute && strict && found.indexOf('<') >= 0) throw wrong("an attribute may not hold <");
                found = entities(attribute ? found.replace('\n', ' ').replace('\t', ' ') : found, attribute, level + 1);
            }
            if (found == null && !relaxed) throw wrong("unresolved: &" + name + ";");
            out.append(found == null ? "&" + name + ";" : found);
        }
        return out.append(text, from, text.length()).toString();
    }

    /** The text until the next tag. An entity with tags becomes a part of the document, and the text ends before it. */
    private String letters() throws XmlPullParserException {
        int end = all.indexOf('<', at);
        if (end < 0) end = all.length();
        if (!entities.isEmpty() || !told.isEmpty()) {
            for (int i = all.indexOf('&', at); i >= 0 && i < end; i = all.indexOf('&', i + 1)) {
                int last = all.indexOf(';', i);
                String name = last < 0 ? "" : all.substring(i + 1, last), found = plain(name.isEmpty() ? "x" : name) != null ? null : meaning(name);
                if (found == null || found.indexOf('<') < 0) continue;
                String before = entities(all.substring(at, i), false, 0);
                getLineNumber();
                grown += 1024;
                all = all.substring(0, i) + found + all.substring(last + 1);
                at = i;
                return before;
            }
        }
        String piece = all.substring(at, end);
        if (strict && piece.contains("]]>")) throw wrong("text may not hold ]]>");
        at = end;
        return entities(piece, false, 0);
    }

    /** Ends what the last step has found. True if the element was empty, and now ends. */
    private boolean leave() {
        if (type == END_TAG) {
            open.remove(open.size() - 1);
            depth--;
            while (prefixes.size() > counts[depth]) {
                prefixes.remove(prefixes.size() - 1);
                uris.remove(uris.size() - 1);
            }
        }
        boolean was = type == START_TAG && empty;
        attributes.clear();
        name = text = null;
        space = "";
        empty = false;
        return was;
    }

    private static boolean isBlank(String text) { return text.trim().isEmpty(); }

    public int next() throws XmlPullParserException {
        if (leave()) return end();
        String first = null;
        StringBuilder found = null;
        while (at < all.length()) {
            char next = all.charAt(at) != '<' ? 0 : at + 1 < all.length() ? all.charAt(at + 1) : '<';
            if (next != 0 && next != '!' && next != '?') {
                // Text is given first, if there is any inside of an element.
                if (first != null && depth > 0) break;
                return tag();
            }
            String piece = null;
            if (next == 0) {
                piece = letters();
                if (depth == 0 && !relaxed && !isBlank(piece)) throw wrong("unexpected text outside of the document element");
            } else if (all.startsWith("<![CDATA[", at)) {
                at += 9;
                piece = until("]]>");
            } else {
                aside();
                name = text = null;
            }
            if (piece == null || piece.isEmpty()) continue;
            if (first == null) first = piece;
            else if (found == null) found = new StringBuilder(first).append(piece);
            else found.append(piece);
        }
        if (first != null && depth > 0) {
            text = found == null ? first : found.toString();
            return type = TEXT;
        }
        return close();
    }

    public int nextToken() throws XmlPullParserException { return step(true); }

    /** The next part, whatever it is. Entities are one of their own, or a part of the text. */
    int step(boolean apart) throws XmlPullParserException {
        if (leave()) return end();
        while (at < all.length()) {
            char c = all.charAt(at);
            if (c == '<') {
                char next = at + 1 < all.length() ? all.charAt(at + 1) : '<';
                if (next != '!' && next != '?') return tag();
                if (!all.startsWith("<![CDATA[", at)) return type = aside();
                at += 9;
                text = until("]]>");
                return type = CDSECT;
            }
            if (apart && c == '&') {
                at++;
                name = until(";");
                text = plain(name);
                if (text == null) text = meaning(name);
                return type = ENTITY_REF;
            }
            if (apart) {
                int end = all.indexOf('<', at), entity = all.indexOf('&', at);
                if (end < 0) end = all.length();
                if (entity >= 0 && entity < end) end = entity;
                text = all.substring(at, end);
                at = end;
            } else {
                text = letters();
                if (text.isEmpty()) continue;
            }
            if (depth > 0) return type = TEXT;
            if (!relaxed && !isBlank(text)) throw wrong("unexpected text outside of the document element");
            return type = IGNORABLE_WHITESPACE;
        }
        return close();
    }

    private int close() throws XmlPullParserException {
        if (depth > 0 && !relaxed) throw wrong("unexpected end of document");
        if (strict && !rooted) throw wrong("no element found");
        return type = END_DOCUMENT;
    }

    private int aside() throws XmlPullParserException {
        if (all.startsWith("<!--", at)) {
            at += 4;
            text = until("-->");
            if (strict && (text.contains("--") || text.endsWith("-"))) throw wrong("a comment may not hold --");
            return COMMENT;
        }
        if (all.startsWith("<?", at)) {
            at += 2;
            text = until("?>");
            if (strict && (text.isEmpty() || Character.isWhitespace(text.charAt(0)) || text.startsWith("xml "))) throw wrong("invalid processing instruction");
            return PROCESSING_INSTRUCTION;
        }
        if (!all.startsWith("<!DOCTYPE", at)) throw wrong("unexpected <!");
        int start = at + 9;
        at = start;
        doctype();
        text = all.substring(Math.min(start, at - 1), at - 1);
        return DOCDECL;
    }

    private String quoted() throws XmlPullParserException {
        spaces();
        char quote = at < all.length() ? all.charAt(at) : 0;
        if (quote != '"' && quote != '\'') throw wrong("a value without quotes");
        at++;
        return until(String.valueOf(quote));
    }

    private boolean skips(String word) {
        if (!all.startsWith(word, at)) return false;
        at += word.length();
        return true;
    }

    private void doctype() throws XmlPullParserException {
        spaces();
        rootName = word();
        spaces();
        if (skips("PUBLIC")) {
            publicId = quoted();
            systemId = quoted();
        } else if (skips("SYSTEM")) {
            systemId = quoted();
        }
        spaces();
        if (skips("[")) {
            int start = at;
            while (declaration()) { }
            subset = all.substring(Math.min(start, at - 1), at - 1);
            spaces();
        }
        if (!skips(">")) throw wrong("unterminated DOCTYPE");
    }

    private boolean declaration() throws XmlPullParserException {
        spaces();
        if (skips("]")) return false;
        if (skips("<!--")) {
            until("-->");
        } else if (skips("<?")) {
            until("?>");
        } else if (all.startsWith("%", at)) {
            int start = at++;
            Entity part = parts.get(until(";"));
            String value = part == null || part.value == null ? "" : part.value;
            grown += value.length() + 16;
            if (grown > MOST) throw wrong("the entities of this document are too large");
            getLineNumber();
            all = all.substring(0, start) + value + all.substring(at);
            at = start;
        } else if (skips("<!ENTITY")) {
            entity();
        } else if (skips("<!ATTLIST")) {
            attributes();
        } else if (skips("<!")) {
            while (!skips(">")) {
                if (at >= all.length()) throw wrong("unterminated declaration");
                char c = all.charAt(at);
                if (c == '"' || c == '\'') quoted();
                else at++;
            }
        } else {
            throw wrong("unexpected text in DOCTYPE");
        }
        return true;
    }

    private void entity() throws XmlPullParserException {
        Entity one = new Entity();
        spaces();
        boolean part = skips("%");
        spaces();
        one.name = word();
        spaces();
        if (skips("PUBLIC")) {
            one.publicId = quoted();
            one.systemId = quoted();
        } else if (skips("SYSTEM")) {
            one.systemId = quoted();
        } else {
            String value = quoted();
            // Characters are put in now, and other entities only when this one is used.
            StringBuilder out = new StringBuilder();
            int from = 0;
            for (int i = value.indexOf("&#"); i >= 0; i = value.indexOf("&#", from)) {
                int end = value.indexOf(';', i);
                if (end < 0) throw wrong("unterminated entity ref");
                String found = plain(value.substring(i + 1, end));
                // & and < keep their meaning as text.
                out.append(value, from, i).append(found.equals("&") || found.equals("<") ? value.substring(i, end + 1) : found);
                from = end + 1;
            }
            one.value = out.append(value, from, value.length()).toString();
        }
        spaces();
        if (skips("NDATA")) {
            spaces();
            one.notation = word();
        }
        spaces();
        if (!skips(">")) throw wrong("unterminated ENTITY");
        if (part) parts.putIfAbsent(one.name, one);
        else entities.putIfAbsent(one.name, one);
    }

    private void attributes() throws XmlPullParserException {
        spaces();
        ArrayList<Default> all = defaults.computeIfAbsent(word(), name -> new ArrayList<>());
        for (;;) {
            spaces();
            if (skips(">")) return;
            Default one = new Default();
            one.name = word();
            spaces();
            if (this.all.startsWith("(", at)) one.type = until(")") + ")";
            else one.type = word();
            spaces();
            if (one.type.equals("NOTATION")) until(")");
            spaces();
            if (!skips("#REQUIRED") && !skips("#IMPLIED")) {
                skips("#FIXED");
                one.value = value(quoted());
            }
            boolean known = false;
            for (Default other : all) known |= other.name.equals(one.name);
            if (!known) all.add(one);
        }
    }

    private int end() {
        String full = fullName();
        name = local(full);
        space = spaced ? none(getNamespace(getPrefixOf(full))) : "";
        return type = END_TAG;
    }

    private static String none(String text) { return text == null ? "" : text; }
    private static String getPrefixOf(String full) { return full.indexOf(':') < 0 ? null : full.substring(0, full.indexOf(':')); }
    private String local(String full) { return spaced ? full.substring(full.indexOf(':') + 1) : full; }
    private void spaces() { while (at < all.length() && all.charAt(at) <= ' ') at++; }

    private String word() throws XmlPullParserException {
        int start = at;
        while (at < all.length() && " \t\n/>=<\"'()[]".indexOf(all.charAt(at)) < 0) at++;
        String found = all.substring(start, at);
        if (found.isEmpty() || strict && !isName(found)) throw wrong("name expected");
        return found;
    }

    static boolean isName(String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c == '_' || c == ':' || c >= 0xc0 && c != 0xd7 && c != 0xf7) continue;
            if (i == 0 || (c < '0' || c > '9') && c != '-' && c != '.' && c != 0xb7) return false;
        }
        return !text.isEmpty();
    }

    /** What an attribute is worth: each space in it is one, whatever it was. */
    private String value(String text) throws XmlPullParserException {
        if (strict && text.indexOf('<') >= 0) throw wrong("an attribute may not hold <");
        return entities(text.replace('\n', ' ').replace('\t', ' '), true, 0);
    }

    private int tag() throws XmlPullParserException {
        at++;
        if (skips("/")) {
            String full = until(">").trim();
            if (open.isEmpty() || !open.get(open.size() - 1).equals(full)) {
                throw wrong(open.isEmpty() ? "unexpected </" + full + ">" : "expected: /" + open.get(open.size() - 1) + " read: " + full);
            }
            return end();
        }
        String full = word();
        if (depth == 0 && rooted && strict) throw wrong("junk after the document element");
        rooted = true;
        for (;;) {
            int start = at;
            spaces();
            if (skips("/>")) {
                empty = true;
                break;
            }
            if (skips(">")) break;
            if (at >= all.length()) throw wrong("unexpected end of document");
            if (strict && start == at) throw wrong("a space is missing before an attribute");
            Attribute one = new Attribute();
            one.name = word();
            spaces();
            if (skips("=")) {
                one.value = value(quoted());
            } else if (relaxed) {
                one.value = one.name;
            } else {
                throw wrong("expected = after " + one.name);
            }
            add(one);
        }
        ArrayList<Default> more = defaults.get(full);
        if (more != null) {
            for (Default said : more) {
                Attribute known = null;
                for (Attribute one : attributes) if (one.name.equals(said.name)) known = one;
                if (known == null && said.value != null) {
                    known = new Attribute();
                    known.name = said.name;
                    known.value = said.value;
                    known.implied = true;
                    add(known);
                }
                if (known != null) known.type = said.type.endsWith(")") ? "NMTOKEN" : said.type;
                if (known != null && !known.type.equals("CDATA")) known.value = known.value.trim().replaceAll(" +", " ");
            }
        }
        depth++;
        if (counts.length <= depth) counts = Arrays.copyOf(counts, 2 * depth);
        counts[depth] = prefixes.size();
        open.add(full);
        name = local(full);
        type = START_TAG;
        if (!spaced) {
            if (strict) twice();
            return type;
        }
        space = space(getPrefixOf(full), true);
        for (Attribute one : attributes) {
            String prefix = getPrefixOf(one.name);
            one.space = one.name.equals("xmlns") ? NAMES_SPACE : space(prefix, false);
            one.prefix = prefix;
            one.name = local(one.name);
        }
        if (strict) twice();
        return type;
    }

    private void twice() throws XmlPullParserException {
        for (int i = 1; i < attributes.size(); i++) {
            Attribute one = attributes.get(i);
            for (int k = 0; k < i; k++) if (attributes.get(k).name.equals(one.name) && attributes.get(k).space.equals(one.space)) throw wrong("duplicate attribute " + one.name);
        }
    }

    private void add(Attribute one) throws XmlPullParserException {
        boolean names = spaced && (one.name.equals("xmlns") || one.name.startsWith("xmlns:"));
        if (names) {
            if (one.name.length() > 5 && one.value.isEmpty() && !relaxed) throw wrong("illegal empty namespace");
            prefixes.add(one.name.length() > 5 ? one.name.substring(6) : null);
            uris.add(one.value);
        }
        if (!names || declares) attributes.add(one);
    }

    private String space(String prefix, boolean tag) throws XmlPullParserException {
        if (prefix == null && !tag) return "";
        String found = getNamespace(prefix);
        if (found == null && prefix != null && !relaxed) throw wrong("undefined prefix: " + prefix);
        return none(found);
    }

    public int nextTag() throws XmlPullParserException, IOException {
        next();
        if (type == TEXT && isWhitespace()) next();
        if (type != START_TAG && type != END_TAG) throw wrong("expected start or end tag");
        return type;
    }
}
