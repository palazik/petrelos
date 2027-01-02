// SPDX-License-Identifier: GPL-3.0-or-later
package java.net;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

public final class HttpCookie implements Cloneable {
    private static final String[] DATES = {"EEE, dd MMM yyyy HH:mm:ss zzz", "EEE, dd-MMM-yyyy HH:mm:ss zzz", "EEEE, dd-MMM-yy HH:mm:ss zzz", "EEE MMM d HH:mm:ss yyyy"};

    private final String name;
    private String value, domain, path, comment, commentURL, ports;
    private long age = -1;
    private final long born = System.currentTimeMillis();
    private boolean secure, httpOnly, discard;
    private int version = 1;

    public HttpCookie(String name, String value) {
        String clean = name.trim();
        boolean good = !clean.isEmpty() && clean.charAt(0) != '$';
        for (int i = 0; i < clean.length(); i++) good &= clean.charAt(i) > 32 && clean.charAt(i) < 127 && ",;".indexOf(clean.charAt(i)) < 0;
        if (!good) throw new IllegalArgumentException("Invalid name: " + name);
        this.name = clean;
        this.value = value;
    }

    /** The time of a date as HTTP writes it, or -1. */
    static long petrelDate(String text) {
        for (String one : DATES) {
            SimpleDateFormat format = new SimpleDateFormat(one, Locale.US);
            format.setTimeZone(TimeZone.getTimeZone("GMT"));
            try {
                return format.parse(text.trim()).getTime();
            } catch (ParseException e) {
                // Then it is another one.
            }
        }
        return -1;
    }

    static String petrelDate(long time) {
        SimpleDateFormat format = new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss", Locale.US);
        format.setTimeZone(TimeZone.getTimeZone("GMT"));
        return format.format(new Date(time)) + " GMT";
    }

    public static List<HttpCookie> parse(String header) {
        String text = header;
        String low = text.toLowerCase(Locale.ROOT);
        if (low.startsWith("set-cookie2:")) text = text.substring(12);
        else if (low.startsWith("set-cookie:")) text = text.substring(11);
        String[] parts = text.split(";");
        int cut = parts[0].indexOf('=');
        if (cut < 0) throw new IllegalArgumentException("Invalid cookie name-value pair");
        HttpCookie out = new HttpCookie(parts[0].substring(0, cut), bare(parts[0].substring(cut + 1).trim()));
        out.version = 0;
        long until = -1;
        for (int i = 1; i < parts.length; i++) {
            int at = parts[i].indexOf('=');
            String key = (at < 0 ? parts[i] : parts[i].substring(0, at)).trim().toLowerCase(Locale.ROOT), value = at < 0 ? "" : bare(parts[i].substring(at + 1).trim());
            switch (key) {
                case "domain": if (!value.isEmpty()) out.domain = value.toLowerCase(Locale.ROOT); break;
                case "path": if (value.startsWith("/")) out.path = value; break;
                case "secure": out.secure = true; break;
                case "httponly": out.httpOnly = true; break;
                case "comment": out.comment = value; break;
                case "expires": until = petrelDate(value); break;
                case "version": out.version = value.equals("1") ? 1 : 0; break;
                case "max-age":
                    try {
                        out.age = Math.max(0, Long.parseLong(value));
                    } catch (NumberFormatException e) {
                        // Then it holds until the app ends.
                    }
                    break;
            }
        }
        if (out.age < 0 && until >= 0) out.age = Math.max(0, (until - System.currentTimeMillis()) / 1000);
        return Collections.singletonList(out);
    }

    private static String bare(String text) { return text.length() > 1 && text.startsWith("\"") && text.endsWith("\"") ? text.substring(1, text.length() - 1) : text; }

    public static boolean domainMatches(String domain, String host) {
        if (domain == null || host == null) return false;
        String own = domain.toLowerCase(Locale.ROOT), other = host.toLowerCase(Locale.ROOT);
        if (own.startsWith(".")) own = own.substring(1);
        return other.equals(own) || own.indexOf('.') > 0 && other.endsWith("." + own) && InetAddress.petrelParse(other) == null;
    }

    public boolean hasExpired() { return age == 0 || age > 0 && System.currentTimeMillis() - born > age * 1000; }
    public String getName() { return name; }
    public String getValue() { return value; }
    public void setValue(String value) { this.value = value; }
    public String getDomain() { return domain; }
    public void setDomain(String domain) { this.domain = domain == null ? null : domain.toLowerCase(Locale.ROOT); }
    public String getPath() { return path; }
    public void setPath(String path) { this.path = path; }
    public long getMaxAge() { return age; }
    public void setMaxAge(long seconds) { age = seconds; }
    public boolean getSecure() { return secure; }
    public void setSecure(boolean on) { secure = on; }
    public boolean isHttpOnly() { return httpOnly; }
    public void setHttpOnly(boolean on) { httpOnly = on; }
    public String getComment() { return comment; }
    public void setComment(String text) { comment = text; }
    public String getCommentURL() { return commentURL; }
    public void setCommentURL(String text) { commentURL = text; }
    public String getPortlist() { return ports; }
    public void setPortlist(String text) { ports = text; }
    public boolean getDiscard() { return discard; }
    public void setDiscard(boolean on) { discard = on; }
    public int getVersion() { return version; }
    public void setVersion(int version) { this.version = version; }
    private static boolean same(String a, String b) { return a == null ? b == null : a.equalsIgnoreCase(b); }
    public boolean equals(Object other) { return other instanceof HttpCookie && name.equalsIgnoreCase(((HttpCookie) other).name) && same(domain, ((HttpCookie) other).domain) && java.util.Objects.equals(path, ((HttpCookie) other).path); }
    public int hashCode() { return name.toLowerCase(Locale.ROOT).hashCode() + (domain == null ? 0 : domain.hashCode()) + (path == null ? 0 : path.hashCode()); }
    public Object clone() {
        try {
            return super.clone();
        } catch (CloneNotSupportedException e) {
            throw new AssertionError(e);
        }
    }
    public String toString() { return version == 0 ? name + "=" + value : name + "=\"" + value + "\"" + (path == null ? "" : ";$Path=\"" + path + "\"") + (domain == null ? "" : ";$Domain=\"" + domain + "\""); }
}
