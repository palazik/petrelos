// SPDX-License-Identifier: GPL-3.0-or-later
package test;

import java.net.*;
import java.util.concurrent.Callable;

/** Addresses of all kinds: how they are read, written and put together. */
public class Links implements Runnable {
    private static final StringBuilder out = new StringBuilder();

    private static void say(Object what) { out.append(what).append('\n'); }

    private static void step(String what, Callable<?> act) {
        try {
            say(what + ": " + act.call());
        } catch (Throwable e) {
            say(what + ": " + (e instanceof NullPointerException ? e.getClass() : e));
        }
    }

    private static String parts(URI u) { return u.getScheme() + "|" + u.getRawSchemeSpecificPart() + "|" + u.getRawAuthority() + "|" + u.getRawUserInfo() + "|" + u.getHost() + "|" + u.getPort() + "|" + u.getRawPath() + "|" + u.getRawQuery() + "|" + u.getRawFragment(); }

    public void run() {
        for (String s : new String[] {"", "a", "a:", "a:b", "1a:b", "a_b:c", ":b", "http://", "http:///p", "//", "///a", "//h", "http://h:80/", "http://h:-1/", "http://u@h", "http://u:p@h:1/p?q#f", "http://[::1]:80/", "http://[::1", "http://[zz]/",
            "http://[::1%eth0]/", "http://[::1]x/", "http://[1.2.3.4]/", "http://1.2.3/", "http://1.2.3.4/", "http://1.2.3.256/", "http://a..b/", "http://-a/", "http://a-/", "http://a.1/", "http://h%20h/", "http://h h/", "http://@h/", "http://a@b@c/",
            "http://h:99999999999/", "http://é/é", "a b", "/a%zz", "/a%4", "/a|b", "/a?b c", "/a#b c", "/a#b#c", "/a?b?c", "mailto:a b", "mailto:é\u0001", "mailto:a@b.c", "x:?q", "#f", "?q", "/a[b]", "/?a[b]", "a/b:c", "//h?q", "http://h#f", "http://h\\a",
            "http://[::1:2:3:4:5:6:7:8:9]/", "http://[1:2:3:4:5:6:7]/", "http://[::ffff:1.2.3.4]/", "http://[::ffff:1.2.3.400]/", "http://[:::]/", "http://$,;:/", "http://u:p@/x", "http://:80/", "http://x:80:90/", "a+b.c-d:e", "http://h/\u2028", "http://a.1b", "http://1a/", "file:/a/b", "file:///a", "urn:a:b"}) {
            step("uri " + s, () -> parts(new URI(s)));
            step(" as a server", () -> { new URI(s).parseServerAuthority(); return "good"; });
        }
        step("null", () -> new URI(null));
        URI coded = URI.create("http://u%40:p@h.de/%41%2F+%C3%A9%ff?q%20=%26#f%20g");
        step("decoded", () -> coded.getUserInfo() + "|" + coded.getAuthority() + "|" + coded.getPath() + "|" + coded.getQuery() + "|" + coded.getFragment() + "|" + coded.getSchemeSpecificPart());
        step("ascii", () -> URI.create("http://h/é\u4e2d?ü#\ud83d\ude00").toASCIIString());
        step("seven", () -> new URI("http", "u ser:p@", "h.de", 80, "/a b%20;c?d#é/[x]", "q=a b&c%[]", "f g#"));
        step("seven six", () -> new URI("http", null, "::1", -1, "/a", null, null) + " " + new URI(null, null, "h", -1, "a", null, null) + " " + new URI(null, null, null, -1, null, null, null) + "|" + new URI("a", null, "h", -1, "", null, null));
        step("seven relative", () -> new URI("http", null, "h", 80, "a", null, null));
        step("seven no host", () -> new URI("http", "u", null, 80, "/a", null, null));
        step("seven bad host", () -> new URI("http", null, "a b", 80, "/a", null, null));
        step("seven bad scheme", () -> new URI("1x", null, "ab", 80, "/a", null, null));
        step("five", () -> new URI("http", "a b:x[", "/p q", "q?", "f") + " " + new URI("http", "[::1]:8", "/p", null, null) + " " + new URI(null, null, "a:b", null, null));
        step("four", () -> new URI("http", "h", "/p q", "f ") + " " + new URI("file", null, "/p", null));
        step("three", () -> new URI("mailto", "a b@c%d", "x y") + " " + new URI(null, "//h/p", null));
        step("three none", () -> new URI("mailto", "", null));
        step("three null", () -> new URI("mailto", null, null));
        step("create", () -> URI.create("a b"));

        for (String s : new String[] {"/a/./b", "/a/../b", "/../a", "a/../../b", "a/..", "/a/b/..", "/a/b/.", ".", "..", "./a", "a/../b:c", "/a//b", "//h/a/../b?q#f", "a/./b/../c/", "/", "", "x:/a/../..", "x:y/../z", "/a/b/../../..", "../../a/../b", "/a/b/../", "..a/b"}) step("normal " + s, () -> URI.create(s).normalize());
        String[] bases = {"http://a/b/c/d;p?q", "http://a", "http://a/", "a/b", "file:/a/b/c", "mailto:x", "/x/y/z?q#f"};
        for (String base : bases) {
            StringBuilder all = new StringBuilder();
            for (String s : new String[] {"g:h", "g", "./g", "g/", "/g", "//g", "?y", "g?y", "#s", "g#s", ";x", "", ".", "./", "..", "../", "../g", "../..", "../../g", "../../../g", "/./g", "/../g", "g.", "..g", "./../g", "g/./h", "g;x=1/../y", "g?y/./x", "http:g", "?y#z"}) all.append(s).append(" > ").append(URI.create(base).resolve(s)).append("  ");
            step("from " + base, () -> all);
        }
        String[][] pairs = {{"http://a/b/", "http://a/b/c/d?q#f"}, {"http://a/b", "http://a/b/c"}, {"http://a/b", "http://a/bc"}, {"http://a/b", "http://a/b"}, {"http://a/b", "http://x/b/c"}, {"http://a/b", "https://a/b/c"}, {"HTTP://a/b", "http://a/b/c"}, {"a/b", "a/b/c"}, {"mailto:a", "mailto:b"}, {"/a/../b", "/b/./c"}, {"http://a", "http://a/b"}, {"/", "/a:b"}};
        for (String[] one : pairs) step("between " + one[0] + " " + one[1], () -> URI.create(one[0]).relativize(URI.create(one[1])));
        String[][] same = {{"http://a/%c3", "HTTP://A/%C3"}, {"http://a/B", "http://a/b"}, {"http://a:80/", "http://a/"}, {"a:b", "a:c"}, {"a:b", "a:b#c"}, {"/a", "a:b"}, {"a:/b", "a:b"}, {"http://u@h/", "http://U@h/"}, {"?a", "?b"}, {"#a", "#b"}, {"http://a_b:x/", "http://a_c:x/"}, {"A:b", "a:b"}};
        for (String[] one : same) step("same " + one[0] + " " + one[1], () -> { URI a = URI.create(one[0]), b = URI.create(one[1]); return a.equals(b) + " " + (!a.equals(b) || a.hashCode() == b.hashCode()) + " " + Integer.signum(a.compareTo(b)) + Integer.signum(b.compareTo(a)) + a.equals(null); });
    }

    public String toString() { return out.toString(); }

    public static void main(String[] args) {
        Links all = new Links();
        all.run();
        System.out.print(all);
    }
}
