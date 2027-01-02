// SPDX-License-Identifier: GPL-3.0-or-later
package java.net;

import java.io.IOException;
import java.io.InputStream;

/** An address. Nothing can be loaded from it: apps have no network here. */
public final class URL implements java.io.Serializable {
    private final URI uri;

    public URL(String text) throws MalformedURLException {
        URI uri;
        try {
            uri = new URI(text.trim().replace(" ", "%20"));
        } catch (URISyntaxException e) {
            throw new MalformedURLException(e.getMessage());
        }
        if (uri.getScheme() == null) throw new MalformedURLException("no protocol: " + text);
        this.uri = uri;
    }

    public URL(String protocol, String host, int port, String file) throws MalformedURLException { this(protocol + ":" + (host == null || host.isEmpty() ? "" : "//" + host) + (port < 0 ? "" : ":" + port) + (host != null && !host.isEmpty() && !file.isEmpty() && !file.startsWith("/") ? "/" : "") + file); }
    public URL(String protocol, String host, String file) throws MalformedURLException { this(protocol, host, -1, file); }

    public URL(URL base, String text) throws MalformedURLException {
        this(base == null ? text : base.uri.resolve(text).toString());
    }

    public URLConnection openConnection() throws IOException {
        String scheme = uri.getScheme();
        if (scheme.equals("http")) return new HttpURLConnection(this);
        if (scheme.equals("https")) return new javax.net.ssl.HttpsURLConnection(this);
        return new URLConnection(this);
    }

    public URLConnection openConnection(Proxy proxy) throws IOException { return openConnection(); }
    public InputStream openStream() throws IOException { return openConnection().getInputStream(); }
    public String getProtocol() { return uri.getScheme(); }
    public String getHost() { return uri.getHost() == null ? "" : uri.getHost(); }
    public int getPort() { return uri.getPort(); }
    public int getDefaultPort() { return getProtocol().equals("https") ? 443 : getProtocol().equals("http") ? 80 : -1; }
    public String getPath() { return uri.getRawPath() == null ? "" : uri.getRawPath(); }
    public String getQuery() { return uri.getRawQuery(); }
    public String getFile() { return getPath() + (getQuery() == null ? "" : "?" + getQuery()); }
    public String getRef() { return uri.getRawFragment(); }
    public String getAuthority() { return uri.getRawAuthority(); }
    public String getUserInfo() { return uri.getUserInfo(); }
    public URI toURI() throws URISyntaxException { return uri; }
    public String toExternalForm() { return uri.toString(); }
    public String toString() { return uri.toString(); }
    public int hashCode() { return uri.hashCode(); }
    public boolean equals(Object other) { return other instanceof URL && ((URL) other).uri.equals(uri); }
}
