// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.util.ArrayList;

/** Writes XML without line breaks, and without names of namespaces. */
public final class XmlWriter implements org.xmlpull.v1.XmlSerializer {
    private final ArrayList<String> open = new ArrayList<>();
    private Writer out;
    private boolean inTag;

    public void setFeature(String name, boolean on) {}
    public void setProperty(String name, Object value) {}
    public void setPrefix(String prefix, String space) {}
    public void setOutput(OutputStream out, String charset) throws IOException { this.out = new OutputStreamWriter(out, charset == null ? "UTF-8" : charset); }
    public void setOutput(Writer out) { this.out = out; }
    public int getDepth() { return open.size(); }
    public String getName() { return open.isEmpty() ? null : open.get(open.size() - 1); }

    private void plain(String text) throws IOException {
        if (inTag) out.write(">");
        inTag = false;
        out.write(text);
    }

    private static String safe(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    public void startDocument(String charset, Boolean alone) throws IOException {
        out.write("<?xml version='1.0' encoding='" + (charset == null ? "UTF-8" : charset) + "'"
            + (alone == null ? "" : " standalone='" + (alone ? "yes" : "no") + "'") + " ?>");
    }

    public void endDocument() throws IOException {
        while (!open.isEmpty()) endTag(null, getName());
        flush();
    }

    public XmlWriter startTag(String space, String name) throws IOException {
        plain("<" + name);
        open.add(name);
        inTag = true;
        return this;
    }

    public XmlWriter attribute(String space, String name, String value) throws IOException {
        if (!inTag) throw new IllegalStateException("illegal position for attribute");
        out.write(" " + name + "=\"" + safe(value).replace("\n", "&#10;") + "\"");
        return this;
    }

    public XmlWriter endTag(String space, String name) throws IOException {
        if (!name.equals(getName())) throw new IllegalArgumentException("</" + name + "> does not match start");
        open.remove(open.size() - 1);
        if (inTag) out.write(" />");
        else out.write("</" + name + ">");
        inTag = false;
        return this;
    }

    public XmlWriter text(String text) throws IOException {
        plain(safe(text));
        return this;
    }

    public void cdsect(String text) throws IOException { plain("<![CDATA[" + text + "]]>"); }
    public void comment(String text) throws IOException { plain("<!--" + text + "-->"); }
    public void ignorableWhitespace(String text) throws IOException { plain(text); }

    public void flush() throws IOException {
        plain("");
        out.flush();
    }
}
