// SPDX-License-Identifier: GPL-3.0-or-later
package android.util;

public class Base64 {
    public static final int DEFAULT = 0, NO_PADDING = 1, NO_WRAP = 2, CRLF = 4, URL_SAFE = 8, NO_CLOSE = 16;
    private static final String DIGITS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";

    private Base64() {}

    public static byte[] encode(byte[] bytes, int flags) { return encodeToString(bytes, flags).getBytes(); }
    public static String encodeToString(byte[] bytes, int flags) { return encodeToString(bytes, 0, bytes.length, flags); }
    public static byte[] decode(byte[] text, int flags) { return decode(new String(text), flags); }

    public static String encodeToString(byte[] bytes, int start, int count, int flags) {
        StringBuilder out = new StringBuilder();
        String digits = (flags & URL_SAFE) != 0 ? DIGITS.replace('+', '-').replace('/', '_') : DIGITS;
        String line = (flags & CRLF) != 0 ? "\r\n" : "\n";
        boolean wrap = (flags & NO_WRAP) == 0;
        for (int i = 0; i < count; i += 3) {
            int part = (bytes[start + i] & 255) << 16;
            if (i + 1 < count) part |= (bytes[start + i + 1] & 255) << 8;
            if (i + 2 < count) part |= bytes[start + i + 2] & 255;
            for (int k = 0; k < 4; k++) {
                if (k <= count - i) out.append(digits.charAt(part >> 18 - k * 6 & 63));
                else if ((flags & NO_PADDING) == 0) out.append('=');
            }
            if (wrap && i % 57 == 54) out.append(line);
        }
        if (wrap && count % 57 != 0) out.append(line);
        return out.toString();
    }

    public static byte[] decode(String text, int flags) {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        int part = 0, count = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '=') break;
            int digit = DIGITS.indexOf(c == '-' ? '+' : c == '_' ? '/' : c);
            if (digit < 0) {
                if (Character.isWhitespace(c)) continue;
                throw new IllegalArgumentException("bad base-64");
            }
            part = part << 6 | digit;
            if (++count % 4 == 0) {
                out.write(part >> 16);
                out.write(part >> 8);
                out.write(part);
            }
        }
        if (count % 4 == 1) throw new IllegalArgumentException("bad base-64");
        if (count % 4 == 2) out.write(part >> 4);
        if (count % 4 == 3) {
            out.write(part >> 10);
            out.write(part >> 2);
        }
        return out.toByteArray();
    }
}
