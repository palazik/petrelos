// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio;

public class CharBuffer extends Buffer implements Comparable<CharBuffer>, Appendable, CharSequence, Readable {
    private final char[] items;
    private final int start;
    private final boolean fixed;

    private CharBuffer(char[] items, int start, int capacity, boolean fixed) {
        super(capacity);
        this.items = items;
        this.start = start;
        this.fixed = fixed;
    }

    public static CharBuffer allocate(int capacity) { return wrap(new char[capacity]); }
    public static CharBuffer wrap(char[] items) { return new CharBuffer(items, 0, items.length, false); }
    public static CharBuffer wrap(CharSequence text) { return wrap(text, 0, text.length()); }

    public static CharBuffer wrap(char[] items, int start, int count) {
        CharBuffer out = wrap(items);
        out.limit(start + count);
        out.position(start);
        return out;
    }

    public static CharBuffer wrap(CharSequence text, int start, int end) {
        CharBuffer out = new CharBuffer(text.toString().toCharArray(), 0, text.length(), true);
        out.limit(end);
        out.position(start);
        return out;
    }

    private void check() {
        if (fixed) throw new ReadOnlyBufferException();
    }

    public char get() { return items[start + take(1)]; }
    public char get(int index) { return items[start + at(index, 1)]; }
    public CharBuffer get(char[] out) { return get(out, 0, out.length); }

    public CharBuffer get(char[] out, int from, int count) {
        System.arraycopy(items, start + take(count), out, from, count);
        return this;
    }

    public CharBuffer put(char value) {
        check();
        items[start + give(1)] = value;
        return this;
    }

    public CharBuffer put(int index, char value) {
        check();
        items[start + at(index, 1)] = value;
        return this;
    }

    public final CharBuffer put(char[] in) { return put(in, 0, in.length); }

    public CharBuffer put(char[] in, int from, int count) {
        check();
        System.arraycopy(in, from, items, start + give(count), count);
        return this;
    }

    public CharBuffer put(CharBuffer in) {
        int count = in.remaining();
        put(in.items, in.start + in.position, count);
        in.position += count;
        return this;
    }

    public final CharBuffer put(String text) { return put(text.toCharArray()); }
    public CharBuffer append(CharSequence text) { return put(String.valueOf(text)); }
    public CharBuffer append(CharSequence text, int from, int end) { return put(text.subSequence(from, end).toString()); }
    public CharBuffer append(char c) { return put(c); }

    private CharBuffer copy(boolean fixed) {
        CharBuffer out = new CharBuffer(items, start, capacity, fixed);
        out.limit = limit;
        out.position = position;
        return out;
    }

    public CharBuffer duplicate() { return copy(fixed); }
    public CharBuffer asReadOnlyBuffer() { return copy(true); }
    public CharBuffer slice() { return new CharBuffer(items, start + position, remaining(), fixed); }

    public CharBuffer compact() {
        int rest = remaining();
        System.arraycopy(items, start + position, items, start, rest);
        clear();
        position = rest;
        return this;
    }

    public int read(CharBuffer out) {
        int count = Math.min(remaining(), out.remaining());
        if (!hasRemaining()) return -1;
        for (int i = 0; i < count; i++) out.put(get());
        return count;
    }

    public boolean isReadOnly() { return fixed; }
    public final boolean hasArray() { return !fixed; }
    public final int arrayOffset() { return start; }

    public final char[] array() {
        check();
        return items;
    }

    public final int length() { return remaining(); }
    public final char charAt(int index) { return get(position + index); }
    public boolean isEmpty() { return !hasRemaining(); }

    public CharBuffer subSequence(int from, int end) {
        CharBuffer out = duplicate();
        out.limit(position + end);
        out.position(position + from);
        return out;
    }

    public String toString() { return new String(items, start + position, remaining()); }
    public int compareTo(CharBuffer other) { return toString().compareTo(other.toString()); }
    public boolean equals(Object other) { return other instanceof CharBuffer && compareTo((CharBuffer) other) == 0; }
    public int hashCode() { return toString().hashCode(); }
    public CharBuffer position(int place) {
        super.position(place);
        return this;
    }

    public CharBuffer limit(int place) {
        super.limit(place);
        return this;
    }

    public CharBuffer mark() {
        super.mark();
        return this;
    }

    public CharBuffer reset() {
        super.reset();
        return this;
    }

    public CharBuffer clear() {
        super.clear();
        return this;
    }

    public CharBuffer flip() {
        super.flip();
        return this;
    }

    public CharBuffer rewind() {
        super.rewind();
        return this;
    }

    public CharBuffer slice(int from, int length) {
        java.util.Objects.checkFromIndexSize(from, length, limit);
        return new CharBuffer(items, start + from, length, fixed);
    }

    public CharBuffer get(int index, char[] out) { return get(index, out, 0, out.length); }
    public CharBuffer put(int index, char[] in) { return put(index, in, 0, in.length); }

    public CharBuffer get(int index, char[] out, int from, int length) {
        java.util.Objects.checkFromIndexSize(index, length, limit);
        duplicate().limit(limit).position(index).get(out, from, length);
        return this;
    }

    public CharBuffer put(int index, char[] in, int from, int length) {
        java.util.Objects.checkFromIndexSize(index, length, limit);
        duplicate().limit(limit).position(index).put(in, from, length);
        return this;
    }

    public CharBuffer put(int index, CharBuffer in, int from, int length) {
        java.util.Objects.checkFromIndexSize(index, length, limit);
        duplicate().limit(limit).position(index).put(in.slice(from, length));
        return this;
    }

    public int mismatch(CharBuffer other) {
        int count = Math.min(remaining(), other.remaining());
        for (int i = 0; i < count; i++) if (Character.compare(get(position + i), other.get(other.position + i)) != 0) return i;
        return remaining() == other.remaining() ? -1 : count;
    }

    public ByteOrder order() { return ByteOrder.nativeOrder(); }
    public CharBuffer put(String text, int from, int to) { return put(text.substring(from, to)); }
}
