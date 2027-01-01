// SPDX-License-Identifier: GPL-3.0-or-later
package android.net;

import android.os.Parcel;
import android.os.Parcelable;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** An address. Its parts are kept as they are written, and only decoded for those who ask. */
public abstract class Uri implements Parcelable, Comparable<Uri> {
    public static final Uri EMPTY = new Parts(null, null, null, "", null, null);
    public static final Parcelable.Creator<Uri> CREATOR = new Parcelable.Creator<Uri>() {
        public Uri createFromParcel(Parcel in) { return (Uri) in.readValue(null); }
        public Uri[] newArray(int size) { return new Uri[size]; }
    };

    private Uri() {}

    private static final class Parts extends Uri {
        private final String scheme, opaque, authority, path, query, fragment;
        private String text;
        private List<String> segments;

        Parts(String scheme, String opaque, String authority, String path, String query, String fragment) {
            this.scheme = scheme;
            this.opaque = opaque;
            this.authority = authority;
            this.path = path;
            this.query = query;
            this.fragment = fragment;
        }

        public boolean isHierarchical() { return opaque == null; }
        public boolean isRelative() { return scheme == null; }
        public String getScheme() { return scheme; }
        public String getEncodedAuthority() { return authority; }
        public String getAuthority() { return decode(authority); }
        public String getEncodedPath() { return path; }
        public String getPath() { return decode(path); }
        public String getEncodedQuery() { return query; }
        public String getQuery() { return decode(query); }
        public String getEncodedFragment() { return fragment; }
        public String getFragment() { return decode(fragment); }
        public String getSchemeSpecificPart() { return decode(getEncodedSchemeSpecificPart()); }

        public String getEncodedSchemeSpecificPart() {
            if (opaque != null) return opaque;
            return (authority == null ? "" : "//" + authority) + (path == null ? "" : path) + (query == null ? "" : "?" + query);
        }

        public String getUserInfo() { return decode(getEncodedUserInfo()); }

        public String getEncodedUserInfo() {
            int at = authority == null ? -1 : authority.lastIndexOf('@');
            return at < 0 ? null : authority.substring(0, at);
        }

        /** Where the port starts, or -1. The colons of a longer address in brackets are none. */
        private int port() {
            int colon = authority.lastIndexOf(':');
            return colon > authority.lastIndexOf(']') && colon > authority.lastIndexOf('@') ? colon : -1;
        }

        public String getHost() {
            if (authority == null) return null;
            int end = port();
            return decode(authority.substring(authority.lastIndexOf('@') + 1, end < 0 ? authority.length() : end));
        }

        public int getPort() {
            int at = authority == null ? -1 : port();
            if (at < 0) return -1;
            try {
                return Integer.parseInt(decode(authority.substring(at + 1)));
            } catch (NumberFormatException e) {
                return -1;
            }
        }

        public List<String> getPathSegments() {
            if (segments != null) return segments;
            if (path == null || path.isEmpty()) return segments = Collections.emptyList();
            ArrayList<String> out = new ArrayList<>();
            for (int at = 0; at <= path.length(); ) {
                int end = path.indexOf('/', at);
                if (end < 0) end = path.length();
                if (end > at) out.add(decode(path.substring(at, end)));
                at = end + 1;
            }
            return segments = Collections.unmodifiableList(out);
        }

        public String getLastPathSegment() {
            List<String> all = getPathSegments();
            return all.isEmpty() ? null : all.get(all.size() - 1);
        }

        public Builder buildUpon() {
            Builder out = new Builder().scheme(scheme);
            if (opaque != null) return out.encodedOpaquePart(opaque).encodedFragment(fragment);
            return out.encodedAuthority(authority).encodedPath(path).encodedQuery(query).encodedFragment(fragment);
        }

        public String toString() {
            if (text != null) return text;
            return text = (scheme == null ? "" : scheme + ":") + getEncodedSchemeSpecificPart() + (fragment == null ? "" : "#" + fragment);
        }
    }

    public static Uri parse(String text) {
        if (text == null) throw new NullPointerException("uriString");
        int colon = text.indexOf(':'), hash = text.indexOf('#');
        int slash = text.indexOf('/'), mark = text.indexOf('?');
        // A colon that comes later belongs to a path.
        if (colon >= 0 && (slash >= 0 && slash < colon || mark >= 0 && mark < colon || hash >= 0 && hash < colon)) colon = -1;
        String scheme = colon < 0 ? null : text.substring(0, colon);
        if (colon >= 0) hash = text.indexOf('#', colon);
        String fragment = hash < 0 ? null : text.substring(hash + 1);
        int end = hash < 0 ? text.length() : hash;
        Parts out;
        if (colon >= 0 && (colon + 1 >= end || text.charAt(colon + 1) != '/')) {
            out = new Parts(scheme, text.substring(colon + 1, end), null, null, null, fragment);
        } else {
            int at = colon + 1;
            String authority = null, query = null;
            if (text.startsWith("//", at) && at + 2 <= end) {
                int stop = at + 2;
                while (stop < end && "/\\?".indexOf(text.charAt(stop)) < 0) stop++;
                authority = text.substring(at + 2, stop);
                at = stop;
            }
            int question = text.indexOf('?', at);
            if (question >= 0 && question < end) {
                query = text.substring(question + 1, end);
                end = question;
            }
            out = new Parts(scheme, null, authority, text.substring(at, end), query, fragment);
        }
        out.text = text;
        return out;
    }

    public static Uri fromFile(File file) {
        if (file == null) throw new NullPointerException("file");
        return new Parts("file", null, "", encode(file.getAbsolutePath(), "/"), null, null);
    }

    public static Uri fromParts(String scheme, String part, String fragment) {
        if (scheme == null) throw new NullPointerException("scheme");
        if (part == null) throw new NullPointerException("ssp");
        return new Parts(scheme, encode(part), null, null, null, encode(fragment));
    }

    public abstract boolean isHierarchical();
    public abstract boolean isRelative();
    public abstract String getScheme();
    public abstract String getSchemeSpecificPart();
    public abstract String getEncodedSchemeSpecificPart();
    public abstract String getAuthority();
    public abstract String getEncodedAuthority();
    public abstract String getUserInfo();
    public abstract String getEncodedUserInfo();
    public abstract String getHost();
    public abstract int getPort();
    public abstract String getPath();
    public abstract String getEncodedPath();
    public abstract String getQuery();
    public abstract String getEncodedQuery();
    public abstract String getFragment();
    public abstract String getEncodedFragment();
    public abstract List<String> getPathSegments();
    public abstract String getLastPathSegment();
    public abstract String toString();
    public abstract Builder buildUpon();

    public boolean isOpaque() { return !isHierarchical(); }
    public boolean isAbsolute() { return !isRelative(); }
    public boolean equals(Object other) { return other instanceof Uri && toString().equals(other.toString()); }
    public int hashCode() { return toString().hashCode(); }
    public int compareTo(Uri other) { return toString().compareTo(other.toString()); }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeValue(this); }
    public static void writeToParcel(Parcel out, Uri uri) { out.writeValue(uri); }

    public String toSafeString() {
        String scheme = getScheme();
        boolean web = "http".equals(scheme) || "https".equals(scheme) || "ftp".equals(scheme) || "rtsp".equals(scheme);
        return web ? scheme + "://" + getHost() + (getPort() < 0 ? "" : ":" + getPort()) + "/..." : toString();
    }

    private void hierarchical() {
        if (isOpaque()) throw new UnsupportedOperationException("This isn't a hierarchical URI.");
    }

    public Set<String> getQueryParameterNames() {
        hierarchical();
        String query = getEncodedQuery();
        if (query == null) return Collections.emptySet();
        LinkedHashSet<String> out = new LinkedHashSet<>();
        for (String part : query.split("&")) {
            int mark = part.indexOf('=');
            if (!part.isEmpty()) out.add(decode(mark < 0 ? part : part.substring(0, mark)));
        }
        return Collections.unmodifiableSet(out);
    }

    public List<String> getQueryParameters(String key) {
        hierarchical();
        if (key == null) throw new NullPointerException("key");
        String query = getEncodedQuery();
        if (query == null) return Collections.emptyList();
        ArrayList<String> out = new ArrayList<>();
        for (String part : query.split("&")) {
            int mark = part.indexOf('=');
            if (decode(mark < 0 ? part : part.substring(0, mark)).equals(key)) out.add(mark < 0 ? "" : decode(part.substring(mark + 1).replace('+', ' ')));
        }
        return Collections.unmodifiableList(out);
    }

    public String getQueryParameter(String key) {
        List<String> all = getQueryParameters(key);
        return all.isEmpty() ? null : all.get(0);
    }

    public boolean getBooleanQueryParameter(String key, boolean or) {
        String value = getQueryParameter(key);
        return value == null ? or : !value.equalsIgnoreCase("false") && !value.equals("0");
    }

    public Uri normalizeScheme() {
        String scheme = getScheme();
        if (scheme == null || scheme.equals(scheme.toLowerCase())) return this;
        return buildUpon().scheme(scheme.toLowerCase()).build();
    }

    public static Uri withAppendedPath(Uri base, String path) { return base.buildUpon().appendEncodedPath(path).build(); }

    private static boolean plain(char c, String allow) {
        return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || "_-!.~'()*".indexOf(c) >= 0 || allow != null && allow.indexOf(c) >= 0;
    }

    public static String encode(String text) { return encode(text, null); }

    public static String encode(String text, String allow) {
        if (text == null) return null;
        int length = text.length(), at = 0;
        while (at < length && plain(text.charAt(at), allow)) at++;
        if (at == length) return text;
        StringBuilder out = new StringBuilder(length + 16);
        for (at = 0; at < length; ) {
            int start = at;
            while (at < length && plain(text.charAt(at), allow)) at++;
            out.append(text, start, at);
            start = at;
            while (at < length && !plain(text.charAt(at), allow)) at++;
            for (byte b : text.substring(start, at).getBytes(java.nio.charset.StandardCharsets.UTF_8)) {
                out.append('%').append("0123456789ABCDEF".charAt(b >> 4 & 15)).append("0123456789ABCDEF".charAt(b & 15));
            }
        }
        return out.toString();
    }

    public static String decode(String text) {
        if (text == null || text.indexOf('%') < 0) return text;
        StringBuilder out = new StringBuilder(text.length());
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        for (int i = 0; i < text.length(); ) {
            char c = text.charAt(i);
            if (c != '%') {
                out.append(c);
                i++;
                continue;
            }
            bytes.reset();
            while (i < text.length() && text.charAt(i) == '%') {
                int high = i + 1 < text.length() ? Character.digit(text.charAt(i + 1), 16) : -1;
                int low = i + 2 < text.length() ? Character.digit(text.charAt(i + 2), 16) : -1;
                if (high < 0 || low < 0) break;
                bytes.write(high << 4 | low);
                i += 3;
            }
            out.append(new String(bytes.toByteArray(), java.nio.charset.StandardCharsets.UTF_8));
            if (i < text.length() && text.charAt(i) == '%') {
                out.append('\ufffd');
                i++;
            }
        }
        return out.toString();
    }

    public static final class Builder {
        private String scheme, opaque, authority, path, query, fragment;

        public Builder scheme(String scheme) {
            this.scheme = scheme;
            return this;
        }

        public Builder encodedOpaquePart(String part) {
            opaque = part;
            return this;
        }

        public Builder encodedAuthority(String authority) {
            opaque = null;
            this.authority = authority;
            return this;
        }

        public Builder encodedPath(String path) {
            opaque = null;
            this.path = path;
            return this;
        }

        public Builder encodedQuery(String query) {
            opaque = null;
            this.query = query;
            return this;
        }

        public Builder encodedFragment(String fragment) {
            this.fragment = fragment;
            return this;
        }

        public Builder opaquePart(String part) { return encodedOpaquePart(encode(part)); }
        public Builder authority(String authority) { return encodedAuthority(encode(authority, "@:[]")); }
        public Builder path(String path) { return encodedPath(encode(path, "/")); }
        public Builder query(String query) { return encodedQuery(encode(query)); }
        public Builder fragment(String fragment) { return encodedFragment(encode(fragment)); }
        public Builder appendPath(String segment) { return appendEncodedPath(encode(segment)); }

        public Builder appendEncodedPath(String segment) {
            if (segment == null) return this;
            if (path == null || path.isEmpty()) return encodedPath("/" + segment);
            return encodedPath(path.endsWith("/") ? path + segment : path + "/" + segment);
        }

        public Builder appendQueryParameter(String key, String value) {
            String part = encode(key) + "=" + encode(value);
            return encodedQuery(query == null || query.isEmpty() ? part : query + "&" + part);
        }

        public Builder clearQuery() { return encodedQuery(null); }

        public Uri build() {
            if (opaque != null) {
                if (scheme == null) throw new UnsupportedOperationException("An opaque URI must have a scheme.");
                return new Parts(scheme, opaque, null, null, null, fragment);
            }
            String full = path == null ? "" : path;
            if (!full.isEmpty() && !full.startsWith("/") && (scheme != null || authority != null && !authority.isEmpty())) full = "/" + full;
            return new Parts(scheme, null, authority, full, query, fragment);
        }

        public String toString() { return build().toString(); }
    }
}
