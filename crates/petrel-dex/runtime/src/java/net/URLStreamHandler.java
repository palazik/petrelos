// SPDX-License-Identifier: GPL-3.0-or-later
package java.net;

import java.io.IOException;

/** Knows how the addresses of one protocol are read and written, and how to get what is there. */
public abstract class URLStreamHandler {
    public URLStreamHandler() {}
    protected abstract URLConnection openConnection(URL url) throws IOException;
    protected URLConnection openConnection(URL url, Proxy proxy) throws IOException { throw new UnsupportedOperationException("Method not implemented."); }
    protected int getDefaultPort() { return -1; }

    protected void parseURL(URL url, String text, int at, int end) {
        String user = url.getUserInfo(), authority = url.getAuthority(), host = url.getHost(), path = url.getPath(), query = url.getQuery();
        int port = url.getPort();
        boolean onlyQuery = false;
        if (at < end) {
            int ask = text.indexOf('?', at);
            onlyQuery = ask == at;
            if (ask >= 0 && ask < end) {
                query = text.substring(ask + 1, end);
                end = ask;
            }
        }
        if (text.startsWith("//", at) && at + 2 <= end) {
            at += 2;
            int stop = at;
            while (stop < end && text.charAt(stop) != '/' && text.charAt(stop) != '?') stop++;
            authority = host = text.substring(at, stop);
            user = null;
            port = -1;
            int mark = authority.indexOf('@');
            if (mark >= 0) {
                boolean two = mark != authority.lastIndexOf('@');
                user = two ? null : authority.substring(0, mark);
                host = two ? "" : authority.substring(mark + 1);
            }
            if (host.startsWith("[")) {
                int close = host.indexOf(']');
                if (close < 3) throw new IllegalArgumentException("Invalid authority field: " + authority);
                String rest = host.substring(close + 1);
                host = host.substring(0, close + 1);
                if (InetAddress.petrelParse(host) == null) throw new IllegalArgumentException("Invalid host: " + host);
                if (!rest.isEmpty() && rest.charAt(0) != ':') throw new IllegalArgumentException("Invalid authority field: " + authority);
                if (rest.length() > 1) port = Integer.parseInt(rest.substring(1));
            } else if (host.indexOf(':') >= 0) {
                int colon = host.indexOf(':');
                if (colon + 1 < host.length()) port = Integer.parseInt(host.substring(colon + 1));
                host = host.substring(0, colon);
            }
            if (port < -1) throw new IllegalArgumentException("Invalid port number :" + port);
            at = stop;
            path = null;
        }
        if (host == null) host = "";
        if (at < end) {
            String more = text.substring(at, end);
            if (more.charAt(0) == '/') path = more;
            else if (path != null && !path.isEmpty()) path = plain((path.lastIndexOf('/') < 0 && authority != null ? "/" : path.substring(0, path.lastIndexOf('/') + 1)) + more);
            else path = (authority != null ? "/" : "") + more;
        } else if (onlyQuery && path != null) {
            path = path.substring(0, Math.max(0, path.lastIndexOf('/'))) + "/";
        }
        if (path == null) path = "";
        setURL(url, url.getProtocol(), host, port, authority, user, path, query, url.getRef());
    }

    private static String plain(String path) {
        int i;
        while ((i = path.indexOf("/./")) >= 0) path = path.substring(0, i) + path.substring(i + 2);
        for (i = 0; (i = path.indexOf("/../", i)) >= 0; ) {
            int before = i == 0 ? -1 : path.lastIndexOf('/', i - 1);
            if (i > 0 && before >= 0 && path.indexOf("/../", before) != 0) {
                path = path.substring(0, before) + path.substring(i + 3);
                i = 0;
            } else {
                i += 3;
            }
        }
        while (path.endsWith("/..")) {
            int before = path.lastIndexOf('/', path.length() - 4);
            if (before < 0) break;
            path = path.substring(0, before + 1);
        }
        if (path.startsWith("./") && path.length() > 2) path = path.substring(2);
        return path.endsWith("/.") ? path.substring(0, path.length() - 1) : path;
    }

    protected boolean equals(URL a, URL b) { return java.util.Objects.equals(a.getRef(), b.getRef()) && sameFile(a, b); }
    private static int port(URL url) { return url.getPort() != -1 ? url.getPort() : url.getDefaultPort(); }
    protected int hashCode(URL url) { return ((url.getProtocol().hashCode() * 31 + url.getHost().toLowerCase(java.util.Locale.ROOT).hashCode()) * 31 + url.getFile().hashCode()) * 31 + port(url) + java.util.Objects.hashCode(url.getRef()); }
    protected boolean sameFile(URL a, URL b) { return a.getProtocol().equalsIgnoreCase(b.getProtocol()) && a.getFile().equals(b.getFile()) && port(a) == port(b) && hostsEqual(a, b); }

    /** Names are compared, and not the machines behind them: nobody waits for the internet to put a URL in a map. */
    protected boolean hostsEqual(URL a, URL b) { return a.getHost().equalsIgnoreCase(b.getHost()); }

    protected InetAddress getHostAddress(URL url) {
        try {
            return url.getHost().isEmpty() ? null : InetAddress.getByName(url.getHost());
        } catch (UnknownHostException e) {
            return null;
        }
    }

    protected String toExternalForm(URL url) {
        String authority = url.getAuthority(), ref = url.getRef();
        return url.getProtocol() + ":" + (authority == null || authority.isEmpty() ? "" : "//" + authority) + url.getFile() + (ref == null ? "" : "#" + ref);
    }

    protected void setURL(URL url, String protocol, String host, int port, String authority, String user, String path, String query, String ref) {
        if (url.petrelHandler() != this) throw new SecurityException("handler for url different from this handler");
        url.petrelSet(protocol, host, port, authority, user, path, query, ref);
    }

    @Deprecated protected void setURL(URL url, String protocol, String host, int port, String file, String ref) {
        int mark = host == null ? -1 : host.lastIndexOf('@'), ask = file == null ? -1 : file.lastIndexOf('?');
        String authority = host == null || host.isEmpty() ? null : port == -1 ? host : host + ":" + port;
        setURL(url, protocol, mark < 0 ? host : host.substring(mark + 1), port, authority, mark < 0 ? null : host.substring(0, mark), ask < 0 ? file : file.substring(0, ask), ask < 0 ? null : file.substring(ask + 1), ref);
    }
}
