// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import java.io.IOException;
import java.io.Writer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Locale;
import org.xml.sax.Attributes;
import org.xml.sax.SAXException;

/** Writes what it is told as XML, as HTML or as plain text. */
final class XmlOut extends org.xml.sax.ext.DefaultHandler2 {
    private static final String ALONE = " area base br col embed hr img input link meta param source track wbr ";

    private final Writer out;
    private final java.nio.charset.CharsetEncoder letters;
    private final String charset;
    private final boolean html, text;
    /** How far a level is moved in, or -1 for no line breaks at all. */
    private final int indent;
    boolean declares;
    String version, alone, publicId, systemId;
    final HashSet<String> raw = new HashSet<>();

    private final ArrayList<String> open = new ArrayList<>(), names = new ArrayList<>();
    /** For each open element whether it holds text, which line breaks would change. */
    private final ArrayList<Boolean> mixed = new ArrayList<>();
    private boolean inTag, started, inRaw, inType;

    XmlOut(Writer out, String charset, String method, int indent) {
        this.out = out;
        this.charset = charset;
        this.indent = indent;
        html = method.equalsIgnoreCase("html");
        text = method.equalsIgnoreCase("text");
        letters = java.nio.charset.Charset.forName(charset).newEncoder();
        mixed.add(false);
    }

    private void write(String text) throws SAXException {
        try {
            out.write(text);
        } catch (IOException e) {
            throw new SAXException(e);
        }
    }

    private boolean isMixed() { return mixed.get(mixed.size() - 1); }

    private void line(int depth) throws SAXException {
        if (indent < 0) return;
        StringBuilder line = new StringBuilder("\n");
        for (int i = 0; i < depth * indent; i++) line.append(' ');
        write(line.toString());
    }

    public void startDocument() throws SAXException {
        if (!declares || html || text) return;
        write("<?xml version=\"" + version + "\" encoding=\"" + charset + "\"" + (alone == null ? "" : " standalone=\"" + alone + "\"") + "?>");
    }

    private void close() throws SAXException {
        if (inTag) write(">");
        inTag = false;
    }

    public void startPrefixMapping(String prefix, String uri) {
        names.add(prefix);
        names.add(uri);
    }

    public void startElement(String space, String local, String full, Attributes all) throws SAXException {
        String name = full == null || full.isEmpty() ? local : full;
        if (!text) {
            close();
            if (!started) type(name);
            if (!isMixed() && (started || declares && !html)) line(open.size());
            write("<" + name);
            for (int i = 0; i < names.size(); i += 2) {
                String prefix = names.get(i);
                attribute(prefix.isEmpty() ? "xmlns" : "xmlns:" + prefix, names.get(i + 1));
            }
            for (int i = 0; i < all.getLength(); i++) {
                String one = all.getQName(i) == null || all.getQName(i).isEmpty() ? all.getLocalName(i) : all.getQName(i);
                boolean known = false;
                for (int k = 0; k < names.size(); k += 2) known |= one.equals(names.get(k).isEmpty() ? "xmlns" : "xmlns:" + names.get(k));
                if (!known) attribute(one, all.getValue(i));
            }
            inTag = true;
        }
        names.clear();
        started = true;
        open.add(name);
        mixed.add(isMixed());
    }

    private void attribute(String name, String value) throws SAXException {
        write(" " + name + "=\"");
        safe(value, true);
        write("\"");
    }

    private void type(String name) throws SAXException {
        if (systemId == null && (publicId == null || !html)) return;
        if (declares && !html) write("\n");
        write("<!DOCTYPE " + name);
        if (publicId != null) write(" PUBLIC \"" + publicId + "\"");
        else write(" SYSTEM");
        if (systemId != null) write(" \"" + systemId + "\"");
        write(declares && !html && indent >= 0 ? ">" : ">\n");
    }

    private boolean isAlone(String name) { return html && ALONE.contains(" " + name.toLowerCase(Locale.US) + " "); }

    public void endElement(String space, String local, String full) throws SAXException {
        String name = open.remove(open.size() - 1);
        boolean was = mixed.remove(mixed.size() - 1);
        if (text) return;
        if (inTag && isAlone(name)) {
            write(">");
        } else if (inTag && !html) {
            write("/>");
        } else {
            if (inTag) write(">");
            else if (!was) line(open.size());
            write("</" + name + ">");
        }
        inTag = false;
    }

    private void safe(String text, boolean attribute) throws SAXException {
        int from = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            String instead = null;
            if (c == '<') instead = html && attribute ? null : "&lt;";
            else if (c == '>') instead = html && attribute ? null : "&gt;";
            else if (c == '&') instead = "&amp;";
            else if (c == '"' && attribute) instead = "&quot;";
            else if (c == '\r' || attribute && (c == '\n' || c == '\t')) instead = "&#" + (int) c + ";";
            else if (c > 126 && !Character.isSurrogate(c) && !letters.canEncode(c)) instead = "&#" + (int) c + ";";
            else if (Character.isHighSurrogate(c) && i + 1 < text.length() && !letters.canEncode(text.substring(i, i + 2))) instead = "&#" + text.codePointAt(i) + ";";
            if (instead == null) continue;
            write(text.substring(from, i) + instead);
            if (Character.isHighSurrogate(c)) i++;
            from = i + 1;
        }
        write(from == 0 ? text : text.substring(from));
    }

    public void characters(char[] letters, int start, int count) throws SAXException {
        if (count == 0) return;
        String said = new String(letters, start, count), name = open.isEmpty() ? "" : open.get(open.size() - 1);
        // With line breaks of its own, those that were there are of no use.
        if (indent >= 0 && !text && !isMixed() && said.trim().isEmpty()) return;
        close();
        mixed.set(mixed.size() - 1, true);
        boolean asIs = html && (name.equalsIgnoreCase("script") || name.equalsIgnoreCase("style"));
        if (text || asIs) write(said);
        else if (!html && (inRaw || raw.contains(name))) write("<![CDATA[" + said.replace("]]>", "]]]]><![CDATA[>") + "]]>");
        else safe(said, false);
    }

    public void startCDATA() { inRaw = true; }
    public void endCDATA() { inRaw = false; }
    public void startDTD(String name, String publicId, String systemId) { inType = true; }
    public void endDTD() { inType = false; }

    public void comment(char[] letters, int start, int count) throws SAXException {
        if (text || inType) return;
        close();
        if (!isMixed() && started) line(open.size());
        write("<!--" + new String(letters, start, count) + "-->");
    }

    public void processingInstruction(String target, String data) throws SAXException {
        if (text) return;
        close();
        if (!isMixed() && started) line(open.size());
        write("<?" + target + (data == null || data.isEmpty() ? "" : " " + data) + (html ? ">" : "?>"));
    }

    public void endDocument() throws SAXException {
        if (indent >= 0 && !text) write("\n");
        try {
            out.flush();
        } catch (IOException e) {
            throw new SAXException(e);
        }
    }
}
