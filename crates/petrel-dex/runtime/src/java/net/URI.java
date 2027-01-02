// SPDX-License-Identifier: GPL-3.0-or-later
package java.net;

public final class URI implements Comparable<URI>, java.io.Serializable {
    private final String text, scheme, rest, authority, path, query, fragment;

    public URI(String text) throws URISyntaxException {
        this.text = text;
        if (text.indexOf(' ') >= 0) throw new URISyntaxException(text, "Illegal character", text.indexOf(' '));
        int hash = text.indexOf('#');
        fragment = hash < 0 ? null : text.substring(hash + 1);
        String all = hash < 0 ? text : text.substring(0, hash);
        int colon = all.indexOf(':'), slash = all.indexOf('/');
        boolean named = colon > 0 && (slash < 0 || colon < slash);
        scheme = named ? all.substring(0, colon) : null;
        rest = named ? all.substring(colon + 1) : all;
        if (rest.isEmpty() && named) throw new URISyntaxException(text, "Expected scheme-specific part", text.length());
        boolean opaque = named && !rest.startsWith("/");
        int ask = rest.indexOf('?');
        query = ask < 0 || opaque ? null : rest.substring(ask + 1);
        String place = ask < 0 ? rest : rest.substring(0, ask);
        if (place.startsWith("//")) {
            int end = place.indexOf('/', 2);
            authority = end < 0 ? place.substring(2) : place.substring(2, end);
            path = end < 0 ? "" : place.substring(end);
        } else {
            authority = null;
            path = opaque ? null : place;
        }
    }

    public static URI create(String text) {
        try {
            return new URI(text);
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException(e.getMessage(), e);
        }
    }

    private static String decode(String text) {
        return text == null ? null : URLDecoder.petrelDecode(text, false);
    }

    private static String hostPort(String authority) {
        return authority.substring(authority.lastIndexOf('@') + 1);
    }

    public String getScheme() { return scheme; }
    public String getSchemeSpecificPart() { return decode(rest); }
    public String getRawSchemeSpecificPart() { return rest; }
    public String getAuthority() { return decode(authority); }
    public String getRawAuthority() { return authority; }
    public String getPath() { return decode(path); }
    public String getRawPath() { return path; }
    public String getQuery() { return decode(query); }
    public String getRawQuery() { return query; }
    public String getFragment() { return decode(fragment); }
    public String getRawFragment() { return fragment; }
    public boolean isAbsolute() { return scheme != null; }
    public boolean isOpaque() { return path == null; }

    public String getRawUserInfo() {
        String all = getRawAuthority();
        int at = all == null ? -1 : all.lastIndexOf('@');
        return at < 0 ? null : all.substring(0, at);
    }

    public String getUserInfo() {
        int at = authority == null ? -1 : authority.lastIndexOf('@');
        return at < 0 ? null : decode(authority.substring(0, at));
    }

    public String getHost() {
        if (authority == null || authority.isEmpty()) return null;
        String host = hostPort(authority);
        int colon = host.lastIndexOf(':');
        return colon < 0 || host.endsWith("]") ? host : host.substring(0, colon);
    }

    public int getPort() {
        if (authority == null) return -1;
        String host = hostPort(authority);
        int colon = host.lastIndexOf(':');
        try {
            return colon < 0 ? -1 : Integer.parseInt(host.substring(colon + 1));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    public URI normalize() {
        if (path == null || !path.contains("./")) return this;
        return create((scheme == null ? "" : scheme + ":") + (authority == null ? "" : "//" + authority)
            + petrel.Files.plain(path) + (query == null ? "" : "?" + query) + (fragment == null ? "" : "#" + fragment));
    }

    public URI resolve(String other) { return resolve(create(other)); }

    public URI resolve(URI other) {
        if (other.scheme != null || path == null) return other;
        String start = (scheme == null ? "" : scheme + ":");
        if (other.authority != null) return create(start + other);
        start += authority == null ? "" : "//" + authority;
        if (other.path.startsWith("/")) return create(start + other);
        return create(start + path.substring(0, path.lastIndexOf('/') + 1) + other).normalize();
    }

    public URL toURL() throws MalformedURLException { return new URL(text); }
    public String toString() { return text; }
    public String toASCIIString() { return text; }
    public int compareTo(URI other) { return text.compareTo(other.text); }
    public boolean equals(Object other) { return other instanceof URI && ((URI) other).text.equals(text); }
    public int hashCode() { return text.hashCode(); }
}
