// SPDX-License-Identifier: GPL-3.0-or-later
package java.net;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public class URLConnection {
    private static boolean caches = true;

    protected URL url;
    protected boolean connected, doInput = true, doOutput, useCaches = caches, allowUserInteraction;
    protected long ifModifiedSince;
    private int connectTimeout, readTimeout;
    /** What the app says about its question. */
    final TreeMap<String, List<String>> asked = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

    protected URLConnection(URL url) {
        this.url = url;
    }

    public void connect() throws IOException {
        if (!url.getProtocol().equals("file")) throw new UnknownServiceException("protocol doesn't support input: " + url.getProtocol());
        connected = true;
    }

    private File file() { return new File(URLDecoder.petrelDecode(url.getPath(), false)); }

    public InputStream getInputStream() throws IOException {
        connect();
        return new FileInputStream(file());
    }

    public OutputStream getOutputStream() throws IOException {
        throw new UnknownServiceException("protocol doesn't support output");
    }

    private void early() { if (connected) throw new IllegalStateException("Already connected"); }

    public URL getURL() { return url; }
    public void setConnectTimeout(int millis) {
        if (millis < 0) throw new IllegalArgumentException("timeoutMillis < 0");
        connectTimeout = millis;
    }
    public int getConnectTimeout() { return connectTimeout; }
    public void setReadTimeout(int millis) {
        if (millis < 0) throw new IllegalArgumentException("timeoutMillis < 0");
        readTimeout = millis;
    }
    public int getReadTimeout() { return readTimeout; }
    public void setDoInput(boolean on) { early(); doInput = on; }
    public boolean getDoInput() { return doInput; }
    public void setDoOutput(boolean on) { early(); doOutput = on; }
    public boolean getDoOutput() { return doOutput; }
    public void setUseCaches(boolean on) { early(); useCaches = on; }
    public boolean getUseCaches() { return useCaches; }
    public void setDefaultUseCaches(boolean on) { caches = on; }
    public boolean getDefaultUseCaches() { return caches; }
    public void setAllowUserInteraction(boolean on) { early(); allowUserInteraction = on; }
    public boolean getAllowUserInteraction() { return allowUserInteraction; }
    public void setIfModifiedSince(long time) { early(); ifModifiedSince = time; }
    public long getIfModifiedSince() { return ifModifiedSince; }

    public void setRequestProperty(String key, String value) {
        early();
        if (key == null) throw new NullPointerException("field == null");
        asked.remove(key);
        if (value != null) addRequestProperty(key, value);
    }

    public void addRequestProperty(String key, String value) {
        early();
        if (key == null) throw new NullPointerException("field == null");
        if (value == null) return;
        if ((key + value).indexOf('\n') >= 0 || (key + value).indexOf('\r') >= 0) throw new IllegalArgumentException("Unexpected line end in a header: " + key);
        asked.computeIfAbsent(key, k -> new ArrayList<>()).add(value);
    }

    public String getRequestProperty(String key) {
        List<String> all = key == null ? null : asked.get(key);
        return all == null ? null : all.get(all.size() - 1);
    }

    public Map<String, List<String>> getRequestProperties() { early(); return Collections.unmodifiableMap(asked); }

    public String getHeaderField(String name) { return null; }
    public String getHeaderField(int which) { return null; }
    public String getHeaderFieldKey(int which) { return null; }
    public Map<String, List<String>> getHeaderFields() { return Collections.emptyMap(); }

    public int getHeaderFieldInt(String name, int or) {
        long value = getHeaderFieldLong(name, or);
        return value == (int) value ? (int) value : or;
    }

    public long getHeaderFieldLong(String name, long or) {
        try {
            return Long.parseLong(getHeaderField(name).trim());
        } catch (RuntimeException e) {
            return or;
        }
    }

    public long getHeaderFieldDate(String name, long or) {
        String text = getHeaderField(name);
        long time = text == null ? -1 : HttpCookie.petrelDate(text);
        return time < 0 ? or : time;
    }

    public int getContentLength() {
        long length = getContentLengthLong();
        return length > Integer.MAX_VALUE ? -1 : (int) length;
    }
    public long getContentLengthLong() { return url.getProtocol().equals("file") ? file().length() : getHeaderFieldLong("Content-Length", -1); }
    public String getContentType() { return url.getProtocol().equals("file") ? guessContentTypeFromName(url.getPath()) : getHeaderField("Content-Type"); }
    public String getContentEncoding() { return getHeaderField("Content-Encoding"); }
    public long getLastModified() { return url.getProtocol().equals("file") ? file().lastModified() : getHeaderFieldDate("Last-Modified", 0); }
    public long getDate() { return getHeaderFieldDate("Date", 0); }
    public long getExpiration() { return getHeaderFieldDate("Expires", 0); }
    public Object getContent() throws IOException { return getInputStream(); }
    public String toString() { return getClass().getName() + ":" + url; }

    public static String guessContentTypeFromName(String name) {
        return android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substring(name.lastIndexOf('.') + 1).toLowerCase(java.util.Locale.ROOT));
    }

    public static String guessContentTypeFromStream(InputStream in) throws IOException {
        if (!in.markSupported()) return null;
        in.mark(16);
        byte[] head = new byte[16];
        int n = Math.max(0, in.read(head));
        in.reset();
        String text = new String(head, 0, n, java.nio.charset.StandardCharsets.ISO_8859_1);
        String[][] known = {{"GIF8", "image/gif"}, {"\u0089PNG", "image/png"}, {"\u00ff\u00d8\u00ff", "image/jpeg"}, {"<?xml", "application/xml"}, {"<!", "text/html"}, {"<html", "text/html"}, {"%PDF", "application/pdf"}, {"PK\u0003\u0004", "application/zip"}};
        for (String[] one : known) if (text.startsWith(one[0])) return one[1];
        return null;
    }
}
