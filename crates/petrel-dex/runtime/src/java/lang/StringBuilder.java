// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang;

/** Text that can change. Its letters are kept by the machine. */
public final class StringBuilder implements java.io.Serializable, Appendable, CharSequence, Comparable<StringBuilder> {
    public StringBuilder() {}

    public StringBuilder(int capacity) {
        if (capacity < 0) throw new NegativeArraySizeException(String.valueOf(capacity));
    }

    public StringBuilder(String text) {
        append(text.toString());
    }

    public StringBuilder(CharSequence text) {
        append(text.toString());
    }

    private native String copy();
    private native void add(char[] units, int start, int count);
    private native void splice(int start, int end, String text);
    private native void turn();

    public native int length();
    public native char charAt(int index);
    public native int indexOf(String text, int from);
    public native int lastIndexOf(String text, int from);
    public native String substring(int start, int end);
    public native void getChars(int start, int end, char[] out, int at);
    public native void setCharAt(int index, char letter);
    public native void setLength(int length);
    public native StringBuilder append(String text);
    public native StringBuilder append(char letter);
    public native StringBuilder append(int value);
    public native StringBuilder append(long value);

    public String toString() {
        return copy();
    }

    public int compareTo(StringBuilder other) {
        return toString().compareTo(other.toString());
    }

    public StringBuilder append(Object value) {
        return append(String.valueOf(value));
    }

    public StringBuilder append(CharSequence text) {
        return append(String.valueOf(text));
    }

    public StringBuilder append(StringBuffer text) {
        return append(String.valueOf(text));
    }

    public StringBuilder append(CharSequence text, int start, int end) {
        return append(String.valueOf(text).substring(start, end));
    }

    public StringBuilder append(char[] units) {
        add(units, 0, units.length);
        return this;
    }

    public StringBuilder append(char[] units, int start, int count) {
        add(units, start, count);
        return this;
    }

    public StringBuilder append(boolean value) {
        return append(value ? "true" : "false");
    }

    public StringBuilder append(float value) {
        return append(Float.toString(value));
    }

    public StringBuilder append(double value) {
        return append(Double.toString(value));
    }

    public StringBuilder appendCodePoint(int point) {
        if (point < 0x10000) return append((char) point);
        return append(Character.highSurrogate(point)).append(Character.lowSurrogate(point));
    }

    private void checkPlace(int at) {
        if (at < 0 || at > length()) {
            throw new StringIndexOutOfBoundsException("length=" + length() + "; index=" + at);
        }
    }

    public StringBuilder insert(int at, String text) {
        checkPlace(at);
        splice(at, at, String.valueOf(text));
        return this;
    }

    public StringBuilder insert(int at, Object value) { return insert(at, String.valueOf(value)); }
    public StringBuilder insert(int at, CharSequence text) { return insert(at, String.valueOf(text)); }
    public StringBuilder insert(int at, char[] units) { return insert(at, String.valueOf(units)); }
    public StringBuilder insert(int at, CharSequence text, int from, int to) { return insert(at, String.valueOf(text).substring(from, to)); }
    public StringBuilder insert(int at, char[] units, int from, int count) { return insert(at, new String(units, from, count)); }
    public StringBuilder insert(int at, char value) { return insert(at, String.valueOf(value)); }
    public StringBuilder insert(int at, boolean value) { return insert(at, String.valueOf(value)); }
    public StringBuilder insert(int at, int value) { return insert(at, String.valueOf(value)); }
    public StringBuilder insert(int at, long value) { return insert(at, String.valueOf(value)); }
    public StringBuilder insert(int at, float value) { return insert(at, String.valueOf(value)); }
    public StringBuilder insert(int at, double value) { return insert(at, String.valueOf(value)); }

    public StringBuilder delete(int start, int end) {
        splice(start, Math.min(end, length()), "");
        return this;
    }

    public StringBuilder deleteCharAt(int at) {
        splice(at, at + 1, "");
        return this;
    }

    public StringBuilder replace(int start, int end, String text) {
        splice(start, Math.min(end, length()), text);
        return this;
    }

    public StringBuilder reverse() {
        turn();
        return this;
    }

    public int indexOf(String text) {
        return indexOf(text, 0);
    }

    public int lastIndexOf(String text) {
        return lastIndexOf(text, length());
    }

    public String substring(int start) {
        return substring(start, length());
    }

    public CharSequence subSequence(int start, int end) {
        return substring(start, end);
    }

    public int offsetByCodePoints(int index, int count) { return toString().offsetByCodePoints(index, count); }
    public int codePointAt(int index) {
        return toString().codePointAt(index);
    }

    public int codePointCount(int start, int end) {
        return toString().codePointCount(start, end);
    }

    public int capacity() {
        return Math.max(16, length());
    }

    public void ensureCapacity(int capacity) {}

    public void trimToSize() {}
}
