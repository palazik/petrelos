// SPDX-License-Identifier: GPL-3.0-or-later
package java.net;

/** Names in other letters than those of English, as the internet writes them (RFC 3492). */
public final class IDN {
    public static final int ALLOW_UNASSIGNED = 1, USE_STD3_ASCII_RULES = 2;
    private static final int BASE = 36, LEAST = 1, MOST = 26, SKEW = 38, DAMP = 700;

    private IDN() {}

    public static String toASCII(String name) { return toASCII(name, 0); }

    public static String toASCII(String name, int flags) {
        StringBuilder out = new StringBuilder();
        String[] parts = name.replace('\u3002', '.').replace('\uff0e', '.').replace('\uff61', '.').split("\\.", -1);
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) out.append('.');
            String part = parts[i];
            if (!plain(part)) {
                // What counts as the same letter is written in one way (RFC 3490).
                part = part.toLowerCase(java.util.Locale.ROOT).replace("\u00df", "ss").replace('\u03c2', '\u03c3');
                part = java.text.Normalizer.normalize(part, java.text.Normalizer.Form.NFKC);
            }
            String one = plain(part) ? part : "xn--" + pack(part);
            if (one.length() > 63 || one.isEmpty() && i < parts.length - 1) throw new IllegalArgumentException("The label in the input is too long or empty");
            out.append(one);
        }
        return out.toString();
    }

    private static boolean plain(String text) {
        for (int i = 0; i < text.length(); i++) if (text.charAt(i) >= 128) return false;
        return true;
    }

    public static String toUnicode(String name) { return toUnicode(name, 0); }

    public static String toUnicode(String name, int flags) {
        StringBuilder out = new StringBuilder();
        String[] parts = name.split("\\.", -1);
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) out.append('.');
            String open = parts[i].toLowerCase(java.util.Locale.ROOT).startsWith("xn--") ? unpack(parts[i].substring(4)) : null;
            out.append(open == null ? parts[i] : open);
        }
        return out.toString();
    }

    private static int adapt(int delta, int points, boolean first) {
        delta = first ? delta / DAMP : delta / 2;
        delta += delta / points;
        int k = 0;
        for (; delta > (BASE - LEAST) * MOST / 2; k += BASE) delta /= BASE - LEAST;
        return k + (BASE - LEAST + 1) * delta / (delta + SKEW);
    }

    private static int edge(int k, int bias) { return Math.max(LEAST, Math.min(MOST, k - bias)); }
    private static char digit(int value) { return (char) (value < 26 ? 'a' + value : '0' + value - 26); }

    private static String pack(String text) {
        StringBuilder out = new StringBuilder();
        int[] points = text.codePoints().toArray();
        for (int c : points) if (c < 128) out.append((char) c);
        int plain = out.length(), done = plain, n = 128, delta = 0, bias = 72;
        if (plain > 0) out.append('-');
        while (done < points.length) {
            int next = Integer.MAX_VALUE;
            for (int c : points) if (c >= n && c < next) next = c;
            delta += (next - n) * (done + 1);
            n = next;
            for (int c : points) {
                if (c < n) delta++;
                if (c != n) continue;
                int q = delta;
                for (int k = BASE; ; k += BASE) {
                    int t = edge(k, bias);
                    if (q < t) break;
                    out.append(digit(t + (q - t) % (BASE - t)));
                    q = (q - t) / (BASE - t);
                }
                out.append(digit(q));
                bias = adapt(delta, done + 1, done == plain);
                delta = 0;
                done++;
            }
            delta++;
            n++;
        }
        return out.toString();
    }

    private static String unpack(String text) {
        int cut = text.lastIndexOf('-'), n = 128, i = 0, bias = 72;
        StringBuilder out = new StringBuilder(cut > 0 ? text.substring(0, cut) : "");
        int count = out.length();
        for (int at = cut + 1; at < text.length(); ) {
            int before = i, weight = 1;
            for (int k = BASE; ; k += BASE) {
                if (at >= text.length()) return null;
                char c = Character.toLowerCase(text.charAt(at++));
                int value = c >= 'a' && c <= 'z' ? c - 'a' : c >= '0' && c <= '9' ? c - '0' + 26 : -1;
                if (value < 0) return null;
                i += value * weight;
                int t = edge(k, bias);
                if (value < t) break;
                weight *= BASE - t;
            }
            bias = adapt(i - before, count + 1, before == 0);
            n += i / (count + 1);
            i %= count + 1;
            if (i < 0 || !Character.isValidCodePoint(n)) return null;
            out.insert(out.offsetByCodePoints(0, i++), new String(Character.toChars(n)));
            count++;
        }
        return out.toString();
    }
}
