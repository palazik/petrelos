// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang;

public final class Character implements java.io.Serializable, Comparable<Character> {
    public static final Class<Character> TYPE = (Class<Character>) Class.primitive("C");
    public static final char MIN_VALUE = '\u0000';
    public static final char MAX_VALUE = '\uffff';
    public static final int MIN_RADIX = 2;
    public static final int MAX_RADIX = 36;
    public static final char MIN_HIGH_SURROGATE = '\ud800';
    public static final char MAX_HIGH_SURROGATE = '\udbff';
    public static final char MIN_LOW_SURROGATE = '\udc00';
    public static final char MAX_LOW_SURROGATE = '\udfff';
    public static final char MIN_SURROGATE = '\ud800';
    public static final char MAX_SURROGATE = '\udfff';
    public static final int MIN_SUPPLEMENTARY_CODE_POINT = 0x10000;
    public static final int MIN_CODE_POINT = 0;
    public static final int MAX_CODE_POINT = 0x10ffff;
    public static final int SIZE = 16;
    public static final int BYTES = 2;
    public static final byte UNASSIGNED = 0;
    public static final byte UPPERCASE_LETTER = 1;
    public static final byte LOWERCASE_LETTER = 2;
    public static final byte OTHER_LETTER = 5;
    public static final byte NON_SPACING_MARK = 6;
    public static final byte DECIMAL_DIGIT_NUMBER = 9;
    public static final byte SPACE_SEPARATOR = 12;
    public static final byte LINE_SEPARATOR = 13;
    public static final byte PARAGRAPH_SEPARATOR = 14;
    public static final byte CONTROL = 15;
    public static final byte OTHER_PUNCTUATION = 24;
    public static final byte OTHER_SYMBOL = 28;
    public static final byte DIRECTIONALITY_UNDEFINED = -1, DIRECTIONALITY_LEFT_TO_RIGHT = 0, DIRECTIONALITY_RIGHT_TO_LEFT = 1, DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC = 2,
        DIRECTIONALITY_EUROPEAN_NUMBER = 3, DIRECTIONALITY_EUROPEAN_NUMBER_SEPARATOR = 4, DIRECTIONALITY_EUROPEAN_NUMBER_TERMINATOR = 5,
        DIRECTIONALITY_ARABIC_NUMBER = 6, DIRECTIONALITY_COMMON_NUMBER_SEPARATOR = 7, DIRECTIONALITY_NONSPACING_MARK = 8,
        DIRECTIONALITY_BOUNDARY_NEUTRAL = 9, DIRECTIONALITY_PARAGRAPH_SEPARATOR = 10, DIRECTIONALITY_SEGMENT_SEPARATOR = 11,
        DIRECTIONALITY_WHITESPACE = 12, DIRECTIONALITY_OTHER_NEUTRALS = 13, DIRECTIONALITY_LEFT_TO_RIGHT_EMBEDDING = 14,
        DIRECTIONALITY_LEFT_TO_RIGHT_OVERRIDE = 15, DIRECTIONALITY_RIGHT_TO_LEFT_EMBEDDING = 16, DIRECTIONALITY_RIGHT_TO_LEFT_OVERRIDE = 17,
        DIRECTIONALITY_POP_DIRECTIONAL_FORMAT = 18, DIRECTIONALITY_LEFT_TO_RIGHT_ISOLATE = 19, DIRECTIONALITY_RIGHT_TO_LEFT_ISOLATE = 20,
        DIRECTIONALITY_FIRST_STRONG_ISOLATE = 21, DIRECTIONALITY_POP_DIRECTIONAL_ISOLATE = 22;

    private static final int LETTER = 1, DIGIT = 2, UPPER = 4, LOWER = 8, SPACE = 16, WHITE = 32, STEERS = 64;
    /** What the first letters are, so that they need not be asked for. */
    private static final byte[] KNOWN = new byte[128];

    static {
        for (int i = 0; i < 128; i++) KNOWN[i] = (byte) kind(i);
    }

    private final char value;

    public Character(char value) {
        this.value = value;
    }

    private static native int kind(int point);
    private static native int upper(int point);
    private static native int lower(int point);

    private static boolean is(int point, int what) {
        return ((point >= 0 && point < 128 ? KNOWN[point] : kind(point)) & what) != 0;
    }

    public static Character valueOf(char value) { return new Character(value); }
    public char charValue() { return value; }
    public int hashCode() { return value; }
    public static int hashCode(char value) { return value; }
    public String toString() { return String.valueOf(value); }
    public static String toString(char value) { return String.valueOf(value); }
    public static String toString(int point) { return new StringBuilder().appendCodePoint(point).toString(); }
    public int compareTo(Character other) { return value - other.value; }
    public static int compare(char a, char b) { return a - b; }

    public boolean equals(Object other) {
        return other instanceof Character && ((Character) other).value == value;
    }

    public static boolean isLetter(int point) { return is(point, LETTER); }
    public static boolean isDigit(int point) { return is(point, DIGIT); }
    public static boolean isLetterOrDigit(int point) { return is(point, LETTER | DIGIT); }
    public static boolean isAlphabetic(int point) { return is(point, LETTER); }
    public static boolean isUpperCase(int point) { return is(point, UPPER); }
    public static boolean isLowerCase(int point) { return is(point, LOWER); }
    public static boolean isSpaceChar(int point) { return is(point, SPACE); }
    public static boolean isWhitespace(int point) { return is(point, WHITE); }
    public static boolean isISOControl(int point) { return is(point, STEERS); }
    public static boolean isLetter(char letter) { return is(letter, LETTER); }
    public static boolean isDigit(char letter) { return is(letter, DIGIT); }
    public static boolean isLetterOrDigit(char letter) { return is(letter, LETTER | DIGIT); }
    public static boolean isUpperCase(char letter) { return is(letter, UPPER); }
    public static boolean isLowerCase(char letter) { return is(letter, LOWER); }
    public static boolean isTitleCase(char letter) { return false; }
    public static boolean isSpaceChar(char letter) { return is(letter, SPACE); }
    public static boolean isWhitespace(char letter) { return is(letter, WHITE); }
    public static boolean isISOControl(char letter) { return is(letter, STEERS); }
    public static boolean isJavaIdentifierStart(char c) { return is(c, LETTER) || c == '_' || c == '$'; }
    public static boolean isJavaIdentifierPart(char c) { return is(c, LETTER | DIGIT) || c == '_' || c == '$'; }
    public static boolean isJavaIdentifierStart(int c) { return is(c, LETTER) || c == '_' || c == '$'; }
    public static boolean isJavaIdentifierPart(int c) { return is(c, LETTER | DIGIT) || c == '_' || c == '$'; }
    public static boolean isDefined(char letter) { return true; }
    public static boolean isIdeographic(int point) { return point >= 0x3400 && point < 0xa000; }
    public static byte getDirectionality(char letter) { return getDirectionality((int) letter); }

    public static byte getDirectionality(int point) { return petrel.Directions.of(point); }

    public static int getType(char letter) {
        return getType((int) letter);
    }

    public static int getType(int point) {
        if (is(point, UPPER)) return UPPERCASE_LETTER;
        if (is(point, LOWER)) return LOWERCASE_LETTER;
        if (is(point, LETTER)) return OTHER_LETTER;
        if (is(point, DIGIT)) return DECIMAL_DIGIT_NUMBER;
        if (is(point, STEERS)) return CONTROL;
        if (is(point, SPACE)) return SPACE_SEPARATOR;
        if (point >= 0x300 && point < 0x370) return NON_SPACING_MARK;
        return point < 128 ? OTHER_PUNCTUATION : OTHER_SYMBOL;
    }

    public static char toUpperCase(char letter) {
        if (letter < 128) return letter >= 'a' && letter <= 'z' ? (char) (letter - 32) : letter;
        return (char) upper(letter);
    }

    public static char toLowerCase(char letter) {
        if (letter < 128) return letter >= 'A' && letter <= 'Z' ? (char) (letter + 32) : letter;
        return (char) lower(letter);
    }

    public static int toUpperCase(int point) { return upper(point); }
    public static int toLowerCase(int point) { return lower(point); }
    public static char toTitleCase(char letter) { return toUpperCase(letter); }
    public static int toTitleCase(int point) { return upper(point); }

    public static int digit(char letter, int radix) {
        return digit((int) letter, radix);
    }

    public static int digit(int point, int radix) {
        int value = -1;
        if (point >= '0' && point <= '9') value = point - '0';
        else if (point >= 'a' && point <= 'z') value = point - 'a' + 10;
        else if (point >= 'A' && point <= 'Z') value = point - 'A' + 10;
        else if (point >= 0x660 && point < 0x66a) value = point - 0x660;
        else if (point >= 0x6f0 && point < 0x6fa) value = point - 0x6f0;
        return value < radix ? value : -1;
    }

    public static int getNumericValue(char letter) { return digit(letter, 36); }
    public static int getNumericValue(int point) { return digit(point, 36); }

    public static char forDigit(int digit, int radix) {
        if (digit < 0 || digit >= radix || radix > 36) return '\0';
        return (char) (digit < 10 ? '0' + digit : 'a' + digit - 10);
    }

    public static boolean isHighSurrogate(char unit) { return unit >= 0xd800 && unit < 0xdc00; }
    public static boolean isLowSurrogate(char unit) { return unit >= 0xdc00 && unit < 0xe000; }
    public static boolean isSurrogate(char unit) { return unit >= 0xd800 && unit < 0xe000; }
    public static boolean isSurrogatePair(char a, char b) { return isHighSurrogate(a) && isLowSurrogate(b); }
    public static boolean isSupplementaryCodePoint(int point) { return point >= 0x10000 && point <= 0x10ffff; }
    public static boolean isBmpCodePoint(int point) { return point >>> 16 == 0; }
    public static boolean isValidCodePoint(int point) { return point >= 0 && point <= 0x10ffff; }
    public static int charCount(int point) { return point >= 0x10000 ? 2 : 1; }
    public static char highSurrogate(int point) { return (char) (0xd800 + (point - 0x10000 >> 10)); }
    public static char lowSurrogate(int point) { return (char) (0xdc00 + (point & 0x3ff)); }
    public static char reverseBytes(char unit) { return (char) (unit << 8 | unit >> 8); }

    public static int toCodePoint(char high, char low) {
        return 0x10000 + (high - 0xd800 << 10) + low - 0xdc00;
    }

    public static boolean isIdentifierIgnorable(char c) { return isIdentifierIgnorable((int) c); }
    public static boolean isIdentifierIgnorable(int c) { return c <= 8 || c >= 0xe && c <= 0x1b || c >= 0x7f && c <= 0x9f || getType(c) == 16; }

    public static char[] toChars(int point) {
        if (!isValidCodePoint(point)) throw new IllegalArgumentException("Not a valid Unicode code point: 0x" + Integer.toHexString(point));
        if (point < 0x10000) return new char[] {(char) point};
        return new char[] {(char) (0xd800 + (point - 0x10000 >> 10)), (char) (0xdc00 + (point - 0x10000 & 0x3ff))};
    }

    public static int toChars(int point, char[] out, int at) {
        char[] units = toChars(point);
        for (int i = 0; i < units.length; i++) out[at + i] = units[i];
        return units.length;
    }

    public static int codePointAt(CharSequence text, int index) {
        char high = text.charAt(index);
        if (isHighSurrogate(high) && index + 1 < text.length()) {
            char low = text.charAt(index + 1);
            if (isLowSurrogate(low)) return toCodePoint(high, low);
        }
        return high;
    }

    public static int codePointAt(char[] text, int index) {
        return codePointAt(text, index, text.length);
    }

    public static int codePointAt(char[] text, int index, int end) {
        return index + 1 < end && isSurrogatePair(text[index], text[index + 1])
            ? toCodePoint(text[index], text[index + 1]) : text[index];
    }

    public static int codePointBefore(CharSequence text, int index) {
        return text.toString().codePointBefore(index);
    }

    public static int codePointCount(CharSequence text, int start, int end) {
        int count = 0;
        for (int i = start; i < end; i++) {
            count++;
            if (i + 1 < end && isSurrogatePair(text.charAt(i), text.charAt(i + 1))) i++;
        }
        return count;
    }

    public static int offsetByCodePoints(CharSequence text, int index, int count) {
        for (; count > 0; count--) index += charCount(codePointAt(text, index));
        for (; count < 0; count++) index -= charCount(codePointBefore(text, index));
        return index;
    }
}
