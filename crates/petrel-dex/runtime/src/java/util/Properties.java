// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.Reader;

public class Properties extends Hashtable<Object, Object> {
    protected Properties defaults;

    public Properties() {}

    public Properties(Properties defaults) {
        this.defaults = defaults;
    }

    public Object setProperty(String key, String value) {
        return put(key, value);
    }

    public String getProperty(String key) {
        Object value = get(key);
        if (value instanceof String) return (String) value;
        return defaults == null ? null : defaults.getProperty(key);
    }

    public String getProperty(String key, String or) {
        String value = getProperty(key);
        return value == null ? or : value;
    }

    public Enumeration<?> propertyNames() {
        return Collections.enumeration(stringPropertyNames());
    }

    public Set<String> stringPropertyNames() {
        TreeSet<String> names = new TreeSet<>();
        if (defaults != null) names.addAll(defaults.stringPropertyNames());
        for (Object key : keySet()) if (key instanceof String) names.add((String) key);
        return names;
    }

    public void load(InputStream in) throws IOException {
        load(new InputStreamReader(in, "ISO-8859-1"));
    }

    public void load(Reader in) throws IOException {
        BufferedReader lines = new BufferedReader(in);
        String line;
        while ((line = lines.readLine()) != null) {
            line = line.trim();
            if (line.isEmpty() || line.charAt(0) == '#' || line.charAt(0) == '!') continue;
            while (line.endsWith("\\") && !line.endsWith("\\\\")) {
                String more = lines.readLine();
                line = line.substring(0, line.length() - 1) + (more == null ? "" : more.trim());
            }
            int end = 0;
            while (end < line.length() && " \t=:".indexOf(line.charAt(end)) < 0) end += line.charAt(end) == '\\' ? 2 : 1;
            end = Math.min(end, line.length());
            int start = end;
            while (start < line.length() && " \t".indexOf(line.charAt(start)) >= 0) start++;
            if (start < line.length() && "=:".indexOf(line.charAt(start)) >= 0) start++;
            put(plain(line.substring(0, end)), plain(line.substring(start).trim()));
        }
    }

    private static String plain(String text) {
        if (text.indexOf('\\') < 0) return text;
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c != '\\' || ++i >= text.length()) {
                out.append(c);
                continue;
            }
            c = text.charAt(i);
            int known = "tnrf".indexOf(c);
            if (c == 'u' && i + 4 < text.length()) {
                out.append((char) Integer.parseInt(text.substring(i + 1, i + 5), 16));
                i += 4;
            } else {
                out.append(known < 0 ? c : "\t\n\r\f".charAt(known));
            }
        }
        return out.toString();
    }

    public void store(OutputStream out, String comment) throws IOException {
        StringBuilder text = new StringBuilder(comment == null ? "" : "#" + comment + "\n");
        for (String key : stringPropertyNames()) {
            String value = getProperty(key).replace("\\", "\\\\").replace("\n", "\\n");
            text.append(key.replace(" ", "\\ ").replace("=", "\\=")).append('=').append(value).append('\n');
        }
        out.write(text.toString().getBytes());
        out.flush();
    }
    public void store(java.io.Writer out, String comment) throws IOException {
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        store(bytes, comment);
        out.write(bytes.toString());
        out.flush();
    }

    @Deprecated public void save(OutputStream out, String comment) {
        try {
            store(out, comment);
        } catch (IOException e) {
            // This old one says nothing about it.
        }
    }

    public void list(java.io.PrintStream out) {
        out.println("-- listing properties --");
        for (String key : stringPropertyNames()) out.println(petrelShort(key, getProperty(key)));
    }

    public void list(java.io.PrintWriter out) {
        out.println("-- listing properties --");
        for (String key : stringPropertyNames()) out.println(petrelShort(key, getProperty(key)));
    }

    private static String petrelShort(String key, String value) { return key + "=" + (value.length() > 40 ? value.substring(0, 37) + "..." : value); }
}
