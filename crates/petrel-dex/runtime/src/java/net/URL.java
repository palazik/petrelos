// SPDX-License-Identifier: GPL-3.0-or-later
package java.net;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Objects;

/** An address of something that can be loaded. */
public final class URL implements java.io.Serializable {
    private static URLStreamHandlerFactory factory;
    private static final HashMap<String, URLStreamHandler> handlers = new HashMap<>();

    private String protocol, host, authority, user, path, query, ref;
    private int port = -1;
    private transient URLStreamHandler handler;

    /** What every device knows. */
    private static final class Usual extends URLStreamHandler {
        private final String protocol;
        private final int port;
        Usual(String protocol, int port) { this.protocol = protocol; this.port = port; }
        protected int getDefaultPort() { return port; }
        protected URLConnection openConnection(URL url, Proxy proxy) throws IOException {
            if (proxy == null) throw new IllegalArgumentException("proxy can not be null");
            return openConnection(url);
        }

        protected URLConnection openConnection(URL url) throws IOException {
            return protocol.equals("http") ? new HttpURLConnection(url) : protocol.equals("https") ? new javax.net.ssl.HttpsURLConnection(url) : new URLConnection.Place(url);
        }
    }

    private static synchronized URLStreamHandler handler(String protocol) {
        URLStreamHandler known = handlers.get(protocol);
        if (known != null) return known;
        if (factory != null) known = factory.createURLStreamHandler(protocol);
        if (known == null && " http https file ftp ".contains(" " + protocol + " ")) known = new Usual(protocol, protocol.equals("http") ? 80 : protocol.equals("https") ? 443 : protocol.equals("ftp") ? 21 : -1);
        if (known != null) handlers.put(protocol, known);
        return known;
    }

    public static synchronized void setURLStreamHandlerFactory(URLStreamHandlerFactory other) {
        if (factory != null) throw new Error("factory already defined");
        handlers.clear();
        factory = other;
    }

    private void handled(URLStreamHandler by) throws MalformedURLException {
        handler = by != null ? by : handler(protocol);
        if (handler == null) throw new MalformedURLException("unknown protocol: " + protocol);
    }

    private static String small(String text) { return text.toLowerCase(java.util.Locale.ROOT); }

    public URL(String protocol, String host, int port, String file) throws MalformedURLException { this(protocol, host, port, file, null); }
    public URL(String protocol, String host, String file) throws MalformedURLException { this(protocol, host, -1, file); }

    public URL(String protocol, String host, int port, String file, URLStreamHandler by) throws MalformedURLException {
        this.protocol = small(protocol);
        if (host != null) {
            if (host.indexOf(':') >= 0 && !host.startsWith("[")) host = "[" + host + "]";
            if (port < -1) throw new MalformedURLException("Invalid port number :" + port);
            this.port = port;
            authority = port == -1 ? host : host + ":" + port;
        }
        this.host = host;
        int hash = file.indexOf('#');
        ref = hash < 0 ? null : file.substring(hash + 1);
        if (hash >= 0) file = file.substring(0, hash);
        int ask = file.lastIndexOf('?');
        query = ask < 0 ? null : file.substring(ask + 1);
        path = ask < 0 ? file : file.substring(0, ask);
        if (host != null && !host.isEmpty() && !path.isEmpty() && !path.startsWith("/")) path = "/" + path;
        handled(by);
    }

    public URL(String text) throws MalformedURLException { this(null, text); }
    public URL(URL base, String text) throws MalformedURLException { this(base, text, null); }

    private static boolean named(String text) {
        if (text.isEmpty() || !Character.isLetter(text.charAt(0))) return false;
        for (int i = 1; i < text.length(); i++) if (!Character.isLetterOrDigit(text.charAt(i)) && ".+-".indexOf(text.charAt(i)) < 0) return false;
        return true;
    }

    public URL(URL base, String text, URLStreamHandler by) throws MalformedURLException {
        try {
            int end = text.length(), at = 0;
            while (end > 0 && text.charAt(end - 1) <= ' ') end--;
            while (at < end && text.charAt(at) <= ' ') at++;
            if (text.regionMatches(true, at, "url:", 0, 4)) at += 4;
            boolean inside = at < text.length() && text.charAt(at) == '#';
            String named = null;
            for (int i = at; !inside && i < end && text.charAt(i) != '/'; i++) {
                if (text.charAt(i) != ':') continue;
                String name = small(text.substring(at, i));
                if (named(name)) {
                    named = name;
                    at = i + 1;
                }
                break;
            }
            protocol = named;
            if (base != null && (named == null || named.equalsIgnoreCase(base.protocol))) {
                if (by == null) by = base.handler;
                // An old way to write: with the protocol, and yet from where one is.
                if (base.path != null && base.path.startsWith("/")) named = null;
                if (named == null) {
                    protocol = base.protocol;
                    authority = base.authority;
                    user = base.user;
                    host = base.host;
                    port = base.port;
                    path = base.path;
                }
            }
            if (protocol == null) throw new MalformedURLException("no protocol: " + text);
            handled(by);
            int hash = text.indexOf('#', at);
            if (hash >= 0) {
                ref = text.substring(hash + 1, Math.max(end, hash + 1));
                end = hash;
            }
            if (base != null && named == null && at == end) {
                query = base.query;
                if (ref == null) ref = base.ref;
            }
            handler.parseURL(this, text, at, end);
        } catch (MalformedURLException e) {
            throw e;
        } catch (Exception e) {
            MalformedURLException bad = new MalformedURLException(e.getMessage());
            bad.initCause(e);
            throw bad;
        }
    }

    public static URL of(URI uri, URLStreamHandler by) throws MalformedURLException {
        if (!uri.isAbsolute()) throw new IllegalArgumentException("URI is not absolute");
        return by == null ? uri.toURL() : new URL(null, uri.toString(), by);
    }

    URLStreamHandler petrelHandler() { return handler; }

    void petrelSet(String protocol, String host, int port, String authority, String user, String path, String query, String ref) {
        this.protocol = protocol;
        this.host = host;
        this.port = port;
        this.authority = authority;
        this.user = user;
        this.path = path;
        this.query = query;
        this.ref = ref;
    }

    public URLConnection openConnection() throws IOException { return handler.openConnection(this); }

    public URLConnection openConnection(Proxy proxy) throws IOException {
        if (proxy == null) throw new IllegalArgumentException("proxy can not be null");
        return handler.openConnection(this, proxy);
    }

    public InputStream openStream() throws IOException { return openConnection().getInputStream(); }
    public Object getContent() throws IOException { return openConnection().getContent(); }
    public Object getContent(Class<?>[] kinds) throws IOException { return openConnection().getContent(kinds); }
    public String getProtocol() { return protocol; }
    public String getHost() { return host; }
    public int getPort() { return port; }
    public int getDefaultPort() { return handler.getDefaultPort(); }
    public String getPath() { return path; }
    public String getQuery() { return query; }
    public String getFile() { return path == null ? null : query == null ? path : path + "?" + query; }
    public String getRef() { return ref; }
    public String getAuthority() { return authority; }
    public String getUserInfo() { return user; }
    public boolean sameFile(URL other) { return handler.sameFile(this, other); }
    public URI toURI() throws URISyntaxException { return new URI(toString()); }
    public String toExternalForm() { return handler.toExternalForm(this); }
    public String toString() { return toExternalForm(); }
    public int hashCode() { return handler.hashCode(this); }
    public boolean equals(Object other) { return other instanceof URL && handler.equals(this, (URL) other); }
}
