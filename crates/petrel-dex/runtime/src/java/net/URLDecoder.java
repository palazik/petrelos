// SPDX-License-Identifier: GPL-3.0-or-later
package java.net;

import java.io.ByteArrayOutputStream;
import java.io.UnsupportedEncodingException;

public class URLDecoder {
    public static String decode(String text) { return petrelDecode(text, true); }
    public static String decode(String text, String charset) throws UnsupportedEncodingException { return petrelDecode(text, true); }

    public static String petrelDecode(String text, boolean plus) {
        if (text.indexOf('%') < 0 && (!plus || text.indexOf('+') < 0)) return text;
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c != '%') {
                out.append(c == '+' && plus ? ' ' : c);
                continue;
            }
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            while (i < text.length() && text.charAt(i) == '%') {
                int high = i + 2 <= text.length() - 1 ? Character.digit(text.charAt(i + 1), 16) : -1;
                int low = i + 2 <= text.length() - 1 ? Character.digit(text.charAt(i + 2), 16) : -1;
                if (high < 0 || low < 0) throw new IllegalArgumentException("Illegal escape in " + text);
                bytes.write(high << 4 | low);
                i += 3;
            }
            i--;
            out.append(bytes);
        }
        return out.toString();
    }
}
