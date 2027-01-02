// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintStream;
import java.io.PrintWriter;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Function;

/** Names and their values, and files of them. It keeps them in a map of its own, as others expect the order of that. */
public class Properties extends Hashtable<Object, Object> {
    private final HashMap<Object, Object> map = new HashMap<>();
    protected volatile Properties defaults;

    public Properties() { super(1); }
    public Properties(int capacity) { super(1); if (capacity < 0) throw new IllegalArgumentException("Illegal initial capacity: " + capacity); }
    public Properties(Properties defaults) { super(1); this.defaults = defaults; }

    public synchronized Object setProperty(String key, String value) { return put(key, value); }

    public String getProperty(String key) {
        Object value = get(key);
        if (value instanceof String) return (String) value;
        Properties more = defaults;
        return more == null ? null : more.getProperty(key);
    }

    public String getProperty(String key, String or) {
        String value = getProperty(key);
        return value == null ? or : value;
    }

    public synchronized int size() { return map.size(); }
    public synchronized boolean isEmpty() { return map.isEmpty(); }
    public synchronized Enumeration<Object> keys() { return Collections.enumeration(new ArrayList<>(map.keySet())); }
    public synchronized Enumeration<Object> elements() { return Collections.enumeration(new ArrayList<>(map.values())); }
    public synchronized boolean contains(Object value) { return map.containsValue(Objects.requireNonNull(value)); }
    public boolean containsValue(Object value) { return contains(value); }
    public synchronized boolean containsKey(Object key) { return map.containsKey(Objects.requireNonNull(key)); }
    public synchronized Object get(Object key) { return map.get(Objects.requireNonNull(key)); }
    public synchronized Object put(Object key, Object value) { return map.put(Objects.requireNonNull(key), Objects.requireNonNull(value)); }
    public synchronized Object remove(Object key) { return map.remove(Objects.requireNonNull(key)); }
    public synchronized void clear() { map.clear(); }
    public Set<Object> keySet() { return Collections.synchronizedSet(map.keySet()); }
    public Collection<Object> values() { return Collections.synchronizedCollection(map.values()); }
    public Set<Entry<Object, Object>> entrySet() { return Collections.synchronizedSet(map.entrySet()); }
    public synchronized boolean equals(Object other) { return map.equals(other); }
    public synchronized int hashCode() { return map.hashCode(); }
    public synchronized String toString() { return map.toString(); }
    public synchronized void forEach(BiConsumer<? super Object, ? super Object> act) { map.forEach(act); }
    protected void rehash() {}

    public synchronized Object clone() {
        Properties out = new Properties(defaults);
        out.map.putAll(map);
        return out;
    }

    private void collect(Map<String, Object> out, boolean loud) {
        if (defaults != null) defaults.collect(out, loud);
        for (Entry<Object, Object> one : map.entrySet()) if (loud || one.getKey() instanceof String && one.getValue() instanceof String) out.put((String) one.getKey(), one.getValue());
    }

    public Enumeration<?> propertyNames() {
        Hashtable<String, Object> all = new Hashtable<>();
        collect(all, true);
        return all.keys();
    }

    public Set<String> stringPropertyNames() {
        HashMap<String, Object> all = new HashMap<>();
        collect(all, false);
        return Collections.unmodifiableSet(all.keySet());
    }

    public synchronized void load(InputStream in) throws IOException { load(new InputStreamReader(Objects.requireNonNull(in, "inStream parameter is null"), StandardCharsets.ISO_8859_1)); }

    public synchronized void load(Reader in) throws IOException {
        StringBuilder text = new StringBuilder();
        char[] part = new char[4096];
        for (int count; (count = Objects.requireNonNull(in, "reader parameter is null").read(part)) >= 0; ) text.append(part, 0, count);
        for (int at = 0; at < text.length(); ) at = line(text, at);
    }

    private static boolean blank(char c) { return c == ' ' || c == '\t' || c == '\f'; }
    private static boolean ends(char c) { return c == '\n' || c == '\r'; }

    /** Reads a line with all that belongs to it, and returns where the next one begins. */
    private int line(CharSequence text, int at) {
        int length = text.length();
        while (at < length && (blank(text.charAt(at)) || ends(text.charAt(at)))) at++;
        if (at < length && (text.charAt(at) == '#' || text.charAt(at) == '!')) {
            while (at < length && !ends(text.charAt(at))) at++;
            return at;
        }
        StringBuilder line = new StringBuilder();
        for (boolean escaped = false; at < length; at++) {
            char c = text.charAt(at);
            if (!ends(c)) {
                line.append(c);
                escaped = c == '\\' && !escaped;
                continue;
            }
            if (!escaped) break;
            // A line that goes on: neither the sign for it nor what the next one begins with belongs to it.
            line.setLength(line.length() - 1);
            escaped = false;
            if (c == '\r' && at + 1 < length && text.charAt(at + 1) == '\n') at++;
            while (at + 1 < length && blank(text.charAt(at + 1))) at++;
        }
        int end = 0;
        while (end < line.length() && !blank(line.charAt(end)) && line.charAt(end) != '=' && line.charAt(end) != ':') end += line.charAt(end) == '\\' ? 2 : 1;
        end = Math.min(end, line.length());
        int start = end;
        while (start < line.length() && blank(line.charAt(start))) start++;
        if (start < line.length() && (line.charAt(start) == '=' || line.charAt(start) == ':')) start++;
        while (start < line.length() && blank(line.charAt(start))) start++;
        if (line.length() > 0) put(plain(line.substring(0, end)), plain(line.substring(start)));
        return at;
    }

    private static String plain(String text) {
        if (text.indexOf('\\') < 0) return text;
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c != '\\') {
                out.append(c);
                continue;
            }
            if (++i >= text.length()) break;
            c = text.charAt(i);
            int known = "tnrf".indexOf(c);
            if (c == 'u') {
                int value = 0;
                for (int k = 1; k <= 4; k++) {
                    int digit = i + k < text.length() ? Character.digit(text.charAt(i + k), 16) : -1;
                    if (digit < 0) throw new IllegalArgumentException("Malformed \\uxxxx encoding.");
                    value = value * 16 + digit;
                }
                out.append((char) value);
                i += 4;
            } else {
                out.append(known < 0 ? c : "\t\n\r\f".charAt(known));
            }
        }
        return out.toString();
    }

    private static String safe(String text, boolean name, boolean narrow) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            int known = "\t\n\r\f".indexOf(c);
            if (known >= 0) out.append('\\').append("tnrf".charAt(known));
            else if (c == ' ' ? name || i == 0 : "\\=:#!".indexOf(c) >= 0) out.append('\\').append(c);
            else if ((c < 32 || c > 126) && narrow) out.append(unicode(c));
            else out.append(c);
        }
        return out.toString();
    }

    private static String unicode(char c) { return "\\u" + HexFormat.of().withUpperCase().toHexDigits(c); }

    public void store(OutputStream out, String comment) throws IOException { store(new OutputStreamWriter(out, StandardCharsets.ISO_8859_1), comment, true); }
    public void store(Writer out, String comment) throws IOException { store(out, comment, false); }

    private void store(Writer out, String comment, boolean narrow) throws IOException {
        StringBuilder text = new StringBuilder();
        if (comment != null) {
            text.append('#');
            for (int i = 0; i < comment.length(); i++) {
                char c = comment.charAt(i);
                if (c > 255 && narrow) text.append(unicode(c));
                else if (!ends(c)) text.append(c);
                else {
                    if (c == '\r' && i + 1 < comment.length() && comment.charAt(i + 1) == '\n') i++;
                    text.append('\n');
                    // Every line of it has to be a comment.
                    if (i + 1 == comment.length() || comment.charAt(i + 1) != '#' && comment.charAt(i + 1) != '!') text.append('#');
                }
            }
            text.append('\n');
        }
        text.append('#').append(new Date()).append('\n');
        synchronized (this) {
            for (Entry<Object, Object> one : entrySet()) text.append(safe((String) one.getKey(), true, narrow)).append('=').append(safe((String) one.getValue(), false, narrow)).append('\n');
        }
        out.write(text.toString());
        out.flush();
    }

    @Deprecated public void save(OutputStream out, String comment) {
        try {
            store(out, comment);
        } catch (IOException e) {
            // This old one says nothing about it.
        }
    }

    public void storeToXML(OutputStream out, String comment) throws IOException { storeToXML(out, comment, StandardCharsets.UTF_8); }
    public void storeToXML(OutputStream out, String comment, String charset) throws IOException { storeToXML(out, comment, Charset.forName(Objects.requireNonNull(charset))); }
    private static String marked(String text) { return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("\r", "&#xd;"); }

    public void storeToXML(OutputStream out, String comment, Charset charset) throws IOException {
        StringBuilder text = new StringBuilder("<?xml version=\"1.0\" encoding=\"" + charset.name() + "\"?>\n<!DOCTYPE properties SYSTEM \"http://java.sun.com/dtd/properties.dtd\">\n<properties>\n");
        if (comment != null) text.append("<comment>").append(marked(comment)).append("</comment>\n");
        synchronized (this) {
            for (Entry<Object, Object> one : entrySet()) {
                if (!(one.getKey() instanceof String && one.getValue() instanceof String)) continue;
                text.append("<entry key=\"").append(marked((String) one.getKey())).append("\">").append(marked((String) one.getValue())).append("</entry>\n");
            }
        }
        out.write(text.append("</properties>\n").toString().getBytes(charset));
        out.flush();
    }

    public synchronized void loadFromXML(InputStream in) throws IOException, InvalidPropertiesFormatException {
        org.w3c.dom.Element root;
        try {
            javax.xml.parsers.DocumentBuilder parser = javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder();
            // The one kind of page that these files name is known, so nobody has to fetch it.
            parser.setEntityResolver((name, place) -> new org.xml.sax.InputSource(new java.io.StringReader("")));
            parser.setErrorHandler(new org.xml.sax.helpers.DefaultHandler());
            root = parser.parse(Objects.requireNonNull(in)).getDocumentElement();
        } catch (org.xml.sax.SAXException | javax.xml.parsers.ParserConfigurationException e) {
            throw new InvalidPropertiesFormatException(e);
        } finally {
            if (in != null) in.close();
        }
        if (!root.getTagName().equals("properties")) throw new InvalidPropertiesFormatException("not a list of properties: " + root.getTagName());
        for (org.w3c.dom.Node one = root.getFirstChild(); one != null; one = one.getNextSibling()) {
            if (!(one instanceof org.w3c.dom.Element)) continue;
            org.w3c.dom.Element item = (org.w3c.dom.Element) one;
            if (item.getTagName().equals("comment")) continue;
            if (!item.getTagName().equals("entry") || !item.hasAttribute("key")) throw new InvalidPropertiesFormatException("unknown element: " + item.getTagName());
            put(item.getAttribute("key"), item.getTextContent());
        }
    }

    private String listed() {
        StringBuilder out = new StringBuilder("-- listing properties --\n");
        HashMap<String, Object> all = new HashMap<>();
        collect(all, true);
        for (Entry<String, Object> one : all.entrySet()) {
            String value = (String) one.getValue();
            out.append(one.getKey()).append('=').append(value.length() > 40 ? value.substring(0, 37) + "..." : value).append('\n');
        }
        return out.toString();
    }

    public void list(PrintStream out) { out.print(listed()); }
    public void list(PrintWriter out) { out.print(listed()); }
}
