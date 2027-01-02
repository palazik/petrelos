// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public final class HexFormat {
    private static final HexFormat PLAIN = new HexFormat("", "", "", false);
    private final String gap, before, after;
    private final boolean upper;

    private HexFormat(String gap, String before, String after, boolean upper) {
        this.gap = Objects.requireNonNull(gap, "delimiter");
        this.before = Objects.requireNonNull(before, "prefix");
        this.after = Objects.requireNonNull(after, "suffix");
        this.upper = upper;
    }

    public static HexFormat of() { return PLAIN; }
    public static HexFormat ofDelimiter(String gap) { return new HexFormat(gap, "", "", false); }
    public HexFormat withDelimiter(String gap) { return new HexFormat(gap, before, after, upper); }
    public HexFormat withPrefix(String before) { return new HexFormat(gap, before, after, upper); }
    public HexFormat withSuffix(String after) { return new HexFormat(gap, before, after, upper); }
    public HexFormat withUpperCase() { return new HexFormat(gap, before, after, true); }
    public HexFormat withLowerCase() { return new HexFormat(gap, before, after, false); }
    public String delimiter() { return gap; }
    public String prefix() { return before; }
    public String suffix() { return after; }
    public boolean isUpperCase() { return upper; }
    public char toLowHexDigit(int value) { return (upper ? "0123456789ABCDEF" : "0123456789abcdef").charAt(value & 15); }
    public char toHighHexDigit(int value) { return toLowHexDigit(value >> 4); }
    public String formatHex(byte[] bytes) { return formatHex(bytes, 0, bytes.length); }

    public String formatHex(byte[] bytes, int from, int to) {
        Objects.checkFromToIndex(from, to, bytes.length);
        StringBuilder out = new StringBuilder();
        for (int i = from; i < to; i++) {
            if (i > from) out.append(gap);
            out.append(before).append(toHighHexDigit(bytes[i])).append(toLowHexDigit(bytes[i])).append(after);
        }
        return out.toString();
    }

    public <A extends Appendable> A formatHex(A out, byte[] bytes) { return formatHex(out, bytes, 0, bytes.length); }

    public <A extends Appendable> A formatHex(A out, byte[] bytes, int from, int to) {
        try {
            out.append(formatHex(bytes, from, to));
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e.getMessage(), e);
        }
        return out;
    }

    public byte[] parseHex(CharSequence text) { return parseHex(text, 0, text.length()); }

    public byte[] parseHex(CharSequence text, int from, int to) {
        Objects.checkFromToIndex(from, to, text.length());
        String s = text.subSequence(from, to).toString();
        if (s.isEmpty()) return new byte[0];
        int one = before.length() + 2 + after.length(), step = one + gap.length();
        if ((s.length() + gap.length()) % step != 0) throw new IllegalArgumentException("string is incorrect length: " + s.length());
        byte[] out = new byte[(s.length() + gap.length()) / step];
        for (int i = 0; i < out.length; i++) {
            int at = i * step;
            if (!s.startsWith(before, at) || !s.startsWith(after, at + before.length() + 2) || i + 1 < out.length && !s.startsWith(gap, at + one)) throw new IllegalArgumentException("found: " + s);
            out[i] = (byte) fromHexDigits(s, at + before.length(), at + before.length() + 2);
        }
        return out;
    }

    public byte[] parseHex(char[] text, int from, int to) { return parseHex(new String(text, from, to - from)); }

    private String digits(long value, int count) {
        StringBuilder out = new StringBuilder(count);
        for (int i = count - 1; i >= 0; i--) out.append(toLowHexDigit((int) (value >>> i * 4)));
        return out.toString();
    }

    public <A extends Appendable> A toHexDigits(A out, byte value) {
        try {
            out.append(digits(value, 2));
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e.getMessage(), e);
        }
        return out;
    }

    public String toHexDigits(byte value) { return digits(value, 2); }
    public String toHexDigits(char value) { return digits(value, 4); }
    public String toHexDigits(short value) { return digits(value, 4); }
    public String toHexDigits(int value) { return digits(value, 8); }
    public String toHexDigits(long value) { return digits(value, 16); }

    public String toHexDigits(long value, int count) {
        if (count < 0 || count > 16) throw new IllegalArgumentException("number of digits: " + count);
        return digits(value, count);
    }

    public static boolean isHexDigit(int c) { return c >= '0' && c <= '9' || c >= 'a' && c <= 'f' || c >= 'A' && c <= 'F'; }

    public static int fromHexDigit(int c) {
        if (!isHexDigit(c)) throw new NumberFormatException("not a hexadecimal digit: \"" + (char) c + "\" = " + c);
        return Character.digit(c, 16);
    }

    private static long number(CharSequence text, int from, int to, int most) {
        Objects.checkFromToIndex(from, to, text.length());
        if (to - from > most) throw new IllegalArgumentException("string is too long: " + (to - from));
        long out = 0;
        for (int i = from; i < to; i++) out = out << 4 | fromHexDigit(text.charAt(i));
        return out;
    }

    public static int fromHexDigits(CharSequence text) { return fromHexDigits(text, 0, text.length()); }
    public static int fromHexDigits(CharSequence text, int from, int to) { return (int) number(text, from, to, 8); }
    public static long fromHexDigitsToLong(CharSequence text) { return fromHexDigitsToLong(text, 0, text.length()); }
    public static long fromHexDigitsToLong(CharSequence text, int from, int to) { return number(text, from, to, 16); }
    public boolean equals(Object o) { return o instanceof HexFormat && upper == ((HexFormat) o).upper && gap.equals(((HexFormat) o).gap) && before.equals(((HexFormat) o).before) && after.equals(((HexFormat) o).after); }
    public int hashCode() { return Objects.hash(gap, before, after) * 31 + Boolean.hashCode(upper); }
    public String toString() { return "uppercase: " + upper + ", delimiter: \"" + gap + "\", prefix: \"" + before + "\", suffix: \"" + after + "\""; }
}
