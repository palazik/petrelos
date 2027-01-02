// SPDX-License-Identifier: GPL-3.0-or-later
package java.net;

import java.io.ByteArrayOutputStream;
import java.io.UnsupportedEncodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

public class URLDecoder {
    public URLDecoder() {}
    public static String decode(String text) { return decode(text, StandardCharsets.UTF_8); }

    public static String decode(String text, String charset) throws UnsupportedEncodingException {
        if (charset.isEmpty()) throw new UnsupportedEncodingException("URLDecoder: empty string enc parameter");
        return decode(text, Charset.named(charset));
    }

    public static String decode(String text, Charset charset) {
        java.util.Objects.requireNonNull(charset, "Charset");
        StringBuilder out = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c != '%') {
                out.append(c == '+' ? ' ' : c);
                continue;
            }
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            for (; i < text.length() && text.charAt(i) == '%'; i += 3) {
                if (i + 3 > text.length()) throw new IllegalArgumentException("URLDecoder: Incomplete trailing escape (%) pattern");
                int high = Character.digit(text.charAt(i + 1), 16), low = Character.digit(text.charAt(i + 2), 16);
                if (high < 0 || low < 0) throw new IllegalArgumentException("URLDecoder: Illegal hex characters in escape (%) pattern - Error at index " + (high < 0 ? 0 : 1) + " in: \"" + text.substring(i + 1, i + 3) + "\"");
                bytes.write(high << 4 | low);
            }
            i--;
            out.append(new String(bytes.toByteArray(), charset));
        }
        return out.toString();
    }

    /** For those who leave `+` alone. */
    public static String petrelDecode(String text, boolean plus) { return decode(plus ? text : text.replace("+", "%2B"), StandardCharsets.UTF_8); }
}
