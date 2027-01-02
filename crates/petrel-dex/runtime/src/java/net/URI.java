// SPDX-License-Identifier: GPL-3.0-or-later
package java.net;

import java.nio.charset.StandardCharsets;

/** A name or a place of something, as RFC 2396 and RFC 2732 write it. */
public final class URI implements Comparable<URI>, java.io.Serializable {
    private static final String LETTERS = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789", PLAIN = LETTERS + "_-!.~'()*", ANY = PLAIN + ";/?:@&=+$,[]";
    private static final String USER = PLAIN + ";:&=+$,", REGISTRY = USER + "@", PATH = PLAIN + ":@&=+$,;/";

    private final String text, scheme, rest, authority, user, host, path, query, fragment;
    private final int port;

    private URI(String scheme, String rest, String authority, String user, String host, int port, String path, String query, String fragment, String text) {
        this.scheme = scheme;
        this.authority = authority;
        this.user = user;
        this.host = host;
        this.port = port;
        this.path = path;
        this.query = query;
        this.fragment = fragment;
        this.rest = rest != null ? rest : (authority == null ? "" : "//" + authority) + path + (query == null ? "" : "?" + query);
        this.text = text != null ? text : (scheme == null ? "" : scheme + ":") + this.rest + (fragment == null ? "" : "#" + fragment);
    }

    public URI(String text) throws URISyntaxException { this(new Reader(text, false)); }

    private URI(Reader in) { this(in.scheme, in.rest, in.authority, in.user, in.host, in.port, in.path, in.query, in.fragment, in.text); }

    public URI(String scheme, String user, String host, int port, String path, String query, String fragment) throws URISyntaxException { this(new Reader(whole(scheme, server(user, host, port), absolute(scheme, path, whole(scheme, server(user, host, port), path, query, fragment)), query, fragment), true)); }
    public URI(String scheme, String host, String path, String fragment) throws URISyntaxException { this(scheme, null, host, -1, path, null, fragment); }
    public URI(String scheme, String authority, String path, String query, String fragment) throws URISyntaxException { this(new Reader(whole(scheme, authority == null ? null : bracketed(authority, REGISTRY + "[]"), absolute(scheme, path, whole(scheme, authority == null ? null : bracketed(authority, REGISTRY + "[]"), path, query, fragment)), query, fragment), false)); }
    public URI(String scheme, String rest, String fragment) throws URISyntaxException { this(new Reader((scheme == null ? "" : scheme + ":") + (rest == null ? "" : quote(rest, ANY)) + (fragment == null ? "" : "#" + quote(fragment, ANY)), false)); }

    private static String server(String user, String host, int port) {
        if (host == null) return null;
        boolean six = host.indexOf(':') >= 0 && !host.startsWith("[") && !host.endsWith("]");
        return (user == null ? "" : quote(user, USER) + "@") + (six ? "[" + host + "]" : host) + (port < 0 ? "" : ":" + port);
    }

    /** What stands in brackets is left as it is. */
    private static String bracketed(String text, String good) {
        int end = text.indexOf(']');
        return text.startsWith("[") && end > 0 ? text.substring(0, end + 1) + quote(text.substring(end + 1), good) : quote(text, good);
    }

    private static String whole(String scheme, String authority, String path, String query, String fragment) {
        return (scheme == null ? "" : scheme + ":") + (authority == null ? "" : "//" + authority) + (path == null ? "" : quote(path, PATH.replace(";", "") + ";")) + (query == null ? "" : "?" + quote(query, ANY)) + (fragment == null ? "" : "#" + quote(fragment, ANY));
    }

    private static String absolute(String scheme, String path, String text) throws URISyntaxException {
        if (scheme != null && path != null && !path.isEmpty() && path.charAt(0) != '/') throw new URISyntaxException(text, "Relative path in absolute URI");
        return path;
    }

    public static URI create(String text) {
        try {
            return new URI(text);
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException(e.getMessage(), e);
        }
    }

    private static boolean other(char c) { return c > 127 && !Character.isISOControl(c) && !Character.isSpaceChar(c); }

    private static void escape(StringBuilder out, String text) {
        for (byte b : text.getBytes(StandardCharsets.UTF_8)) out.append('%').append("0123456789ABCDEF".charAt(b >> 4 & 15)).append("0123456789ABCDEF".charAt(b & 15));
    }

    private static String quote(String text, String good) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (good.indexOf(c) >= 0 || other(c)) out.append(c);
            else escape(out, String.valueOf(c));
        }
        return out.toString();
    }

    /** Reads a whole address. A server that is no good may still be a name that only some registry knows. */
    private static final class Reader {
        final String text;
        String scheme, rest, authority, user, host, path, query, fragment;
        int port = -1;

        Reader(String text, boolean server) throws URISyntaxException {
            this.text = text;
            int hash = text.indexOf('#'), end = hash < 0 ? text.length() : hash, at = 0;
            int colon = first(text, ":/?#", 0);
            if (colon < text.length() && text.charAt(colon) == ':') {
                if (colon == 0) throw new URISyntaxException(text, "Expected scheme name", 0);
                check(0, 1, LETTERS.substring(0, 52), false, "scheme name");
                check(1, colon, LETTERS + "+-.", false, "scheme name");
                scheme = text.substring(0, colon);
                at = colon + 1;
                if (at == end) throw new URISyntaxException(text, "Expected scheme-specific part", at);
            }
            rest = text.substring(at, end);
            if (scheme != null && text.charAt(at) != '/') {
                check(at, end, ANY, true, "opaque part");
            } else {
                if (text.startsWith("//", at)) {
                    int start = at + 2;
                    at = first(text, "/?#", start);
                    if (at > start) authority(start, at, server);
                    else if (at >= end) throw new URISyntaxException(text, "Expected authority", start);
                }
                int ask = first(text, "?#", at);
                check(at, ask, PATH, true, "path");
                path = text.substring(at, ask);
                if (ask < end) {
                    check(ask + 1, end, ANY, true, "query");
                    query = text.substring(ask + 1, end);
                }
            }
            if (hash < 0) return;
            check(hash + 1, text.length(), ANY, true, "fragment");
            fragment = text.substring(hash + 1);
        }

        static int first(String text, String of, int at) {
            while (at < text.length() && of.indexOf(text.charAt(at)) < 0) at++;
            return at;
        }

        private URISyntaxException bad(String what, int at) { return new URISyntaxException(text, what, at); }

        /** Goes on until a letter does not fit. */
        private int span(int at, int end, String good, boolean wide) throws URISyntaxException {
            for (; at < end; at++) {
                char c = text.charAt(at);
                if (good.indexOf(c) >= 0 || wide && other(c)) continue;
                if (c != '%' || !wide) return at;
                if (at + 3 > end || Character.digit(text.charAt(at + 1), 16) < 0 || Character.digit(text.charAt(at + 2), 16) < 0) throw bad("Malformed escape pair", at);
                at += 2;
            }
            return at;
        }

        private void check(int at, int end, String good, boolean wide, String what) throws URISyntaxException {
            int stop = span(at, end, good, wide);
            if (stop < end) throw bad("Illegal character in " + what, stop);
        }

        private void authority(int at, int end, boolean server) throws URISyntaxException {
            authority = text.substring(at, end);
            boolean six = authority.indexOf('[') >= 0;
            int stop = six ? end : span(at, end, REGISTRY, true);
            if (stop < end) throw bad("Illegal character in authority", stop);
            try {
                server(at, end);
            } catch (URISyntaxException e) {
                user = host = null;
                port = -1;
                if (server || six) throw e;
            }
        }

        void server(int at, int end) throws URISyntaxException {
            int mark = text.indexOf('@', at);
            if (mark >= 0 && mark < end) {
                check(at, mark, USER, true, "user info");
                user = text.substring(at, mark);
                at = mark + 1;
            }
            if (at >= end) throw bad("Expected hostname", at);
            int stop;
            if (text.charAt(at) == '[') {
                stop = text.indexOf(']', at);
                if (stop < 0 || stop > end) throw bad("Expected closing bracket for IPv6 address", end);
                int zone = text.indexOf('%', at);
                zone = zone < 0 || zone > stop ? stop : zone;
                six(at + 1, zone);
                if (zone < stop) {
                    if (zone + 1 == stop) throw bad("scope id expected", zone);
                    check(zone + 1, stop, LETTERS + "_.", false, "scope id");
                }
                stop++;
            } else {
                stop = text.indexOf(':', at);
                if (stop < 0 || stop > end) stop = end;
                if (stop == at) throw bad("Expected hostname", at);
                if (InetAddress.petrelParse(text.substring(at, stop)) == null) name(at, stop);
            }
            host = text.substring(at, stop);
            if (stop == end) return;
            if (text.charAt(stop) != ':') throw bad("Expected port number", stop);
            if (++stop == end) return;
            for (int i = stop; i < end; i++) if (text.charAt(i) < '0' || text.charAt(i) > '9') throw bad("Illegal character in port number", i);
            try {
                port = Integer.parseInt(text.substring(stop, end));
            } catch (NumberFormatException e) {
                throw bad("Malformed port number", stop);
            }
        }

        /** Parts with dots between them. Android also takes `_`, as many names in a home have it. */
        private void name(int at, int end) throws URISyntaxException {
            int start = at, last = at;
            while (at < end) {
                last = at;
                int stop = span(at, end, LETTERS + "-_", false);
                if (stop == at || text.charAt(at) == '-') throw bad("Illegal character in hostname", at);
                if (stop < end && text.charAt(stop) != '.') throw bad("Illegal character in hostname", stop);
                if (text.charAt(stop - 1) == '-') throw bad("Illegal character in hostname", stop - 1);
                at = stop + 1;
            }
            if (last > start && Character.digit(text.charAt(last), 10) >= 0) throw bad("Illegal character in hostname", last);
        }

        private static boolean four(String part) { return part.matches("[0-9]{1,3}") && Integer.parseInt(part) < 256; }

        private void six(int at, int end) throws URISyntaxException {
            int start = at, bytes = 0;
            boolean gap = false;
            while (at < end) {
                if (text.startsWith("::", at)) {
                    if (gap) throw bad("Malformed IPv6 address", start);
                    gap = true;
                    at += 2;
                    if (at >= end) break;
                } else if (at > start) {
                    if (text.charAt(at) != ':') throw bad("Malformed IPv6 address", start);
                    at++;
                }
                int stop = span(at, end, "0123456789abcdefABCDEF", false);
                if (stop < end && text.charAt(stop) == '.') {
                    if (at == start) throw bad("Malformed IPv6 address", at);
                    for (int from = at; from < end; from = first(text, ".", from) + 1) if (!four(text.substring(from, Math.min(first(text, ".", from), end)))) throw bad("Malformed IPv4 address", from);
                    if (!gap && bytes != 12 || InetAddress.petrelParse(text.substring(at, end)) == null) throw bad("Malformed IPv4 address", at);
                    bytes += 4;
                    break;
                }
                if (stop == at) throw bad(at == start ? "Malformed IPv6 address" : "Expected hex digits or IPv4 address", at);
                if (stop - at > 4) throw bad("IPv6 hexadecimal digit sequence too long", at);
                at = stop;
                bytes += 2;
            }
            if (bytes > (gap ? 14 : 16)) throw bad("IPv6 address too long", start);
            if (!gap && bytes < 16) throw bad("IPv6 address too short", start);
        }
    }

    public URI parseServerAuthority() throws URISyntaxException {
        if (host != null || authority == null) return this;
        return new URI(new Reader(text, true));
    }

    /** Takes out `.`, and `..` with what stands before it. */
    private static String plain(String path) {
        boolean root = path.startsWith("/");
        java.util.ArrayList<String> out = new java.util.ArrayList<>();
        String[] parts = path.split("/", -1);
        boolean open = false, changed = false;
        for (int i = root ? 1 : 0; i < parts.length; i++) {
            String one = parts[i];
            boolean last = i == parts.length - 1;
            if (one.isEmpty() && !last) {
                changed = true;
                continue;
            }
            boolean up = one.equals("..") && !out.isEmpty() && !out.get(out.size() - 1).equals("..");
            open = one.isEmpty() || one.equals(".") || up;
            changed |= open && !one.isEmpty();
            if (up) out.remove(out.size() - 1);
            else if (!open) out.add(one);
        }
        if (!changed) return path;
        String text = (root ? "/" : "") + String.join("/", out) + (open && !out.isEmpty() ? "/" : "");
        // Else its start would be taken for a scheme.
        return !root && !out.isEmpty() && out.get(0).indexOf(':') >= 0 ? "./" + text : text;
    }

    public URI normalize() {
        if (path == null || path.isEmpty()) return this;
        String plain = plain(path);
        return plain.equals(path) ? this : new URI(scheme, null, authority, user, host, port, plain, query, fragment, null);
    }

    public URI resolve(String other) { return resolve(create(other)); }

    public URI resolve(URI other) {
        if (other.path == null || path == null) return other;
        if (other.scheme == null && other.authority == null && other.path.isEmpty() && other.fragment != null && other.query == null) {
            return fragment != null && other.fragment.equals(fragment) ? this : new URI(scheme, null, authority, user, host, port, path, query, other.fragment, null);
        }
        if (other.scheme != null) return other;
        if (other.authority != null) return new URI(scheme, null, other.authority, other.user, other.host, other.port, other.path, other.query, other.fragment, null);
        String at = other.path;
        if (!at.startsWith("/")) {
            String base = path.substring(0, path.lastIndexOf('/') + 1);
            at = plain((base.isEmpty() && authority != null && !at.isEmpty() ? "/" : base) + at);
        }
        return new URI(scheme, null, authority, user, host, port, at, other.query, other.fragment, null);
    }

    public URI relativize(URI other) {
        if (other.path == null || path == null) return other;
        if (!(scheme == null ? other.scheme == null : scheme.equalsIgnoreCase(other.scheme)) || !same(authority, other.authority)) return other;
        String base = plain(path), child = plain(other.path);
        if (!base.equals(child)) {
            if (!base.endsWith("/")) base += "/";
            if (!child.startsWith(base)) return other;
        }
        return new URI(null, null, null, null, null, -1, child.substring(base.length()), other.query, other.fragment, null);
    }

    public URL toURL() throws MalformedURLException {
        if (scheme == null) throw new IllegalArgumentException("URI is not absolute");
        return new URL(text);
    }

    public String getScheme() { return scheme; }
    public boolean isAbsolute() { return scheme != null; }
    public boolean isOpaque() { return path == null; }
    public String getRawSchemeSpecificPart() { return rest; }
    public String getSchemeSpecificPart() { return decode(rest); }
    public String getRawAuthority() { return authority; }
    public String getAuthority() { return decode(authority); }
    public String getRawUserInfo() { return user; }
    public String getUserInfo() { return decode(user); }
    public String getHost() { return host; }
    public int getPort() { return port; }
    public String getRawPath() { return path; }
    public String getPath() { return decode(path); }
    public String getRawQuery() { return query; }
    public String getQuery() { return decode(query); }
    public String getRawFragment() { return fragment; }
    public String getFragment() { return decode(fragment); }

    /** What stands in brackets is not decoded, as `%` begins the name of a network there. */
    private static String decode(String text) {
        if (text == null || text.indexOf('%') < 0) return text;
        int open = text.indexOf('['), end = text.indexOf(']');
        if (open < 0 || end < open) return URLDecoder.petrelDecode(text, false);
        return URLDecoder.petrelDecode(text.substring(0, open), false) + text.substring(open, end + 1) + decode(text.substring(end + 1));
    }

    public String toASCIIString() {
        StringBuilder out = new StringBuilder();
        for (int i = 0, end; i < text.length(); i = end) {
            end = i + 1;
            if (text.charAt(i) < 128) {
                out.append(text.charAt(i));
                continue;
            }
            while (end < text.length() && text.charAt(end) >= 128) end++;
            escape(out, java.text.Normalizer.normalize(text.substring(i, end), java.text.Normalizer.Form.NFC));
        }
        return out.toString();
    }

    /** In `%xy`, large and small letters are the same. */
    private static String even(String text) {
        if (text == null || text.indexOf('%') < 0) return text;
        StringBuilder out = new StringBuilder(text);
        for (int i = 0; i + 2 < out.length(); i++) {
            if (out.charAt(i) != '%') continue;
            out.setCharAt(i + 1, Character.toUpperCase(out.charAt(i + 1)));
            out.setCharAt(i + 2, Character.toUpperCase(out.charAt(i + 2)));
        }
        return out.toString();
    }

    private static boolean same(String a, String b) { return a == null ? b == null : b != null && even(a).equals(even(b)); }
    private static int order(String a, String b) { return same(a, b) ? 0 : a == null ? -1 : b == null ? 1 : a.compareTo(b); }
    private static int orderAnyCase(String a, String b) { return java.util.Objects.equals(a, b) ? 0 : a == null ? -1 : b == null ? 1 : a.compareToIgnoreCase(b); }

    public boolean equals(Object other) {
        if (other == this) return true;
        if (!(other instanceof URI)) return false;
        URI one = (URI) other;
        if (isOpaque() != one.isOpaque() || !(scheme == null ? one.scheme == null : scheme.equalsIgnoreCase(one.scheme)) || !same(fragment, one.fragment)) return false;
        if (isOpaque()) return same(rest, one.rest);
        if (!same(path, one.path) || !same(query, one.query)) return false;
        if (host != null && one.host != null) return same(user, one.user) && host.equalsIgnoreCase(one.host) && port == one.port;
        return same(authority, one.authority);
    }

    public int hashCode() {
        int hash = scheme == null ? 0 : scheme.toLowerCase(java.util.Locale.ROOT).hashCode();
        hash = hash * 31 + java.util.Objects.hashCode(even(fragment));
        if (isOpaque()) return hash * 31 + even(rest).hashCode();
        hash = (hash * 31 + even(path).hashCode()) * 31 + java.util.Objects.hashCode(even(query));
        return hash * 31 + (host == null ? java.util.Objects.hashCode(even(authority)) : (java.util.Objects.hashCode(even(user)) * 31 + host.toLowerCase(java.util.Locale.ROOT).hashCode()) * 31 + port);
    }

    public int compareTo(URI other) {
        int side = orderAnyCase(scheme, other.scheme);
        if (side != 0) return side;
        if (isOpaque() != other.isOpaque()) return isOpaque() ? 1 : -1;
        if (isOpaque()) return (side = order(rest, other.rest)) != 0 ? side : order(fragment, other.fragment);
        if (host != null && other.host != null) {
            if ((side = order(user, other.user)) != 0 || (side = orderAnyCase(host, other.host)) != 0 || (side = port - other.port) != 0) return side;
        } else if ((side = order(authority, other.authority)) != 0) {
            return side;
        }
        return (side = order(path, other.path)) != 0 || (side = order(query, other.query)) != 0 ? side : order(fragment, other.fragment);
    }

    public String toString() { return text; }
}
