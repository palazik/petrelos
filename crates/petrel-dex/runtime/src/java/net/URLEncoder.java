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

    public static String petrelEncode(String text, String keep, boolean plus, Charset charset) {
        StringBuilder out = new StringBuilder();
        for (byte b : text.getBytes(charset)) {
            char c = (char) (b & 255);
            if (c < 128 && Character.isLetterOrDigit(c) || keep.indexOf(c) >= 0) {
                out.append(c);
            } else if (c == ' ' && plus) {
                out.append('+');
            } else {
                out.append('%').append(Character.toUpperCase(Character.forDigit(c >> 4, 16)));
                out.append(Character.toUpperCase(Character.forDigit(c & 15, 16)));
            }
        }
        return out.toString();
    }
}
