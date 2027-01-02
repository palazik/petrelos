// SPDX-License-Identifier: GPL-3.0-or-later
package java.net;

import java.io.UnsupportedEncodingException;
import java.nio.charset.Charset;

public class URLEncoder {
    private URLEncoder() {}

    public static String encode(String text) { return petrelEncode(text, ".-*_", true, Charset.defaultCharset()); }

    public static String encode(String text, String charset) throws UnsupportedEncodingException {
        return petrelEncode(text, ".-*_", true, Charset.named(charset));
    }

    public static String encode(String text, Charset charset) { return petrelEncode(text, ".-*_", true, charset); }

    /** What may stay stays. All else between is written together, as some charsets begin with a mark. */
    public static String petrelEncode(String text, String keep, boolean plus, Charset charset) {
        java.util.Objects.requireNonNull(charset, "charset");
        StringBuilder out = new StringBuilder();
        for (int i = 0, end; i < text.length(); i = end) {
            char c = text.charAt(i);
            end = i + 1;
            if (stays(c, keep) || c == ' ' && plus) {
                out.append(c == ' ' ? '+' : c);
                continue;
            }
            while (end < text.length() && !stays(text.charAt(end), keep) && !(text.charAt(end) == ' ' && plus)) end++;
            for (byte b : text.substring(i, end).getBytes(charset)) out.append('%').append("0123456789ABCDEF".charAt(b >> 4 & 15)).append("0123456789ABCDEF".charAt(b & 15));
        }
        return out.toString();
    }

    private static boolean stays(char c, String keep) { return c < 128 && Character.isLetterOrDigit(c) || keep.indexOf(c) >= 0; }
}
