// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.util.ArrayList;
import java.util.Arrays;

/** Writes XML as its author says, and finds prefixes for the namespaces. */
public final class XmlWriter implements org.xmlpull.v1.XmlSerializer {
    private static final String INDENT = "http://xmlpull.org/v1/doc/features.html#indent-output";

    /** The space and the name of each open tag, and its prefix. */
    private final ArrayList<String[]> open = new ArrayList<>();
    /** Prefixes and what they stand for, and how many there are at each depth. */
    private final ArrayList<String> prefixes = new ArrayList<>(), spaces = new ArrayList<>();
    private final ArrayList<Integer> counts = new ArrayList<>();
    private Writer out;
    private boolean inTag, indents, unicode = true;
    /** Whether there is text in the tags that are open, which line breaks would change. */
    private boolean[] mixed = new boolean[8];
    private int made;

    public void setFeature(String name, boolean on) {
        if (!name.equals(INDENT)) throw new RuntimeException("Unsupported Feature");
        indents = on;
    }

    public boolean getFeature(String name) { return name.equals(INDENT) && indents; }
    public void setProperty(String name, Object value) { throw new RuntimeException("Unsupported Property:" + value); }
    public Object getProperty(String name) { throw new RuntimeException("Unsupported property"); }

    public void setOutput(OutputStream out, String charset) throws IOException {
        if (out == null) throw new IllegalArgumentException("os == null");
        setOutput(new OutputStreamWriter(out, charset == null ? "UTF-8" : charset));
        unicode = charset == null || charset.toLowerCase(java.util.Locale.US).startsWith("utf");
    }

    public void setOutput(Writer out) {
        this.out = out;
        open.clear();
        prefixes.clear();
        spaces.clear();
        counts.clear();
        inTag = false;
        unicode = true;
        made = 0;
        Arrays.fill(mixed, false);
    }

    public int getDepth() { return open.size(); }
    public String getName() { return open.isEmpty() ? null : open.get(open.size() - 1)[1]; }
    public String getNamespace() { return open.isEmpty() ? null : open.get(open.size() - 1)[0]; }

    public void setPrefix(String prefix, String space) throws IOException {
        close();
        declare(prefix, space);
    }

    private void declare(String prefix, String space) {
        prefixes.add(prefix == null ? "" : prefix);
        spaces.add(space == null ? "" : space);
    }

    /** The prefix that stands for this now, or null. */
    private String known(String space, boolean attribute) {
        if (space.equals(TextXml.XML_SPACE)) return "xml";
        for (int i = prefixes.size() - 1; i >= 0; i--) {
            String prefix = prefixes.get(i);
            if (!spaces.get(i).equals(space) || attribute && prefix.isEmpty()) continue;
            if (prefixes.lastIndexOf(prefix) == i) return prefix;
        }
        return null;
    }

    public String getPrefix(String space, boolean make) {
        String found = known(space, false);
        if (found != null || !make) return found;
        return make(space);
    }

    private String make(String space) {
        if (space.isEmpty()) {
            declare("", "");
            return "";
        }
        String prefix;
        do prefix = "n" + made++; while (prefixes.contains(prefix));
        declare(prefix, space);
        return prefix;
    }

    private int before() { return counts.isEmpty() ? 0 : counts.get(counts.size() - 1); }

    /** Ends the start tag that is being written. */
    private void close() throws IOException {
        if (!inTag) return;
        inTag = false;
        names();
        counts.set(counts.size() - 1, prefixes.size());
        out.write(">");
    }

    private void names() throws IOException {
        int from = counts.size() < 2 ? 0 : counts.get(counts.size() - 2);
        for (int i = from; i < prefixes.size(); i++) {
            String prefix = prefixes.get(i);
            out.write(prefix.isEmpty() ? " xmlns=\"" : " xmlns:" + prefix + "=\"");
            safe(spaces.get(i), '"');
            out.write("\"");
        }
    }

    private void safe(String text, char quote) throws IOException {
        int from = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            String instead = null;
            if (c == '&') instead = "&amp;";
            else if (c == '<') instead = "&lt;";
            else if (c == '>') instead = "&gt;";
            else if (c == quote) instead = c == '"' ? "&quot;" : "&apos;";
            else if (c == '\n' || c == '\r' || c == '\t') instead = quote == 0 ? null : "&#" + (int) c + ";";
            else if (c < 32 || c == 0xfffe || c == 0xffff) throw new IllegalArgumentException("Illegal character (U+" + Integer.toHexString(c) + ")");
            else if (Character.isHighSurrogate(c) && i + 1 < text.length() && Character.isLowSurrogate(text.charAt(i + 1))) instead = unicode ? null : "&#" + text.codePointAt(i) + ";";
            else if (Character.isSurrogate(c) && !(i > 0 && Character.isHighSurrogate(text.charAt(i - 1)))) throw new IllegalArgumentException("Bad surrogate pair (U+" + Integer.toHexString(c) + ")");
            else if (c > 126 && !unicode) instead = "&#" + (int) c + ";";
            if (instead == null) continue;
            out.write(text, from, i - from);
            out.write(instead);
            if (Character.isHighSurrogate(c)) i++;
            from = i + 1;
        }
        out.write(text, from, text.length() - from);
    }

    private void line(int depth) throws IOException {
        out.write("\r\n");
        for (int i = 0; i < depth; i++) out.write("  ");
    }

    public void startDocument(String charset, Boolean alone) throws IOException {
        if (charset != null && charset.toLowerCase(java.util.Locale.US).startsWith("utf")) unicode = true;
        out.write("<?xml version='1.0' ");
        if (charset != null) out.write("encoding='" + charset + "' ");
        if (alone != null) out.write("standalone='" + (alone ? "yes" : "no") + "' ");
        out.write("?>");
    }

    public void endDocument() throws IOException {
        while (!open.isEmpty()) endTag(getNamespace(), getName());
        flush();
    }

    public XmlWriter startTag(String space, String name) throws IOException {
        close();
        int depth = open.size();
        if (indents && !mixed[depth] && depth > 0) line(depth);
        // Names that were set before this tag belong to it.
        int from = before();
        counts.add(prefixes.size());
        String prefix = space == null ? "" : getPrefix(space, true);
        if (space != null && space.isEmpty()) {
            for (int i = from; i < prefixes.size(); i++) if (prefixes.get(i).isEmpty() && !spaces.get(i).isEmpty()) throw new IllegalStateException("Cannot set default namespace for elements in no namespace");
        }
        open.add(new String[] {space, name, prefix});
        if (mixed.length <= depth + 1) mixed = Arrays.copyOf(mixed, 2 * mixed.length);
        mixed[depth + 1] = mixed[depth];
        out.write(prefix.isEmpty() ? "<" + name : "<" + prefix + ":" + name);
        inTag = true;
        return this;
    }

    public XmlWriter attribute(String space, String name, String value) throws IOException {
        if (!inTag) throw new IllegalStateException("illegal position for attribute");
        String prefix = "";
        if (space != null && !space.isEmpty()) {
            prefix = known(space, true);
            if (prefix == null) prefix = make(space);
        }
        char quote = value.indexOf('"') < 0 ? '"' : '\'';
        out.write(" " + (prefix.isEmpty() ? "" : prefix + ":") + name + "=" + quote);
        safe(value, quote);
        out.write(quote);
        return this;
    }

    public XmlWriter endTag(String space, String name) throws IOException {
        int last = open.size() - 1;
        if (last < 0 || !name.equals(getName()) || !java.util.Objects.equals(space, getNamespace())) {
            throw new IllegalArgumentException("</{" + space + "}" + name + "> does not match start");
        }
        String prefix = open.remove(last)[2];
        if (inTag) {
            names();
            out.write(" />");
            inTag = false;
        } else {
            if (indents && !mixed[last + 1]) line(last);
            out.write("</" + (prefix.isEmpty() ? "" : prefix + ":") + name + ">");
        }
        mixed[last + 1] = false;
        counts.remove(last);
        while (prefixes.size() > before()) {
            prefixes.remove(prefixes.size() - 1);
            spaces.remove(spaces.size() - 1);
        }
        return this;
    }


    public XmlWriter text(String text) throws IOException {
        close();
        mixed[open.size()] = true;
        safe(text, (char) 0);
        return this;
    }

    public XmlWriter text(char[] text, int start, int count) throws IOException { return text(new String(text, start, count)); }

    public void cdsect(String text) throws IOException {
        close();
        mixed[open.size()] = true;
        // The end of such a part cannot stand in it.
        out.write("<![CDATA[" + text.replace("]]>", "]]]]><![CDATA[>") + "]]>");
    }

    public void entityRef(String name) throws IOException {
        close();
        out.write("&" + name + ";");
    }

    public void processingInstruction(String text) throws IOException {
        close();
        out.write("<?" + text + "?>");
    }

    public void comment(String text) throws IOException {
        close();
        out.write("<!--" + text + "-->");
    }

    public void docdecl(String text) throws IOException { out.write("<!DOCTYPE" + text + ">"); }
    public void ignorableWhitespace(String text) throws IOException { text(text); }

    public void flush() throws IOException {
        close();
        out.flush();
    }
}
