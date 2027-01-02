// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio;

/** Numbers in an array, or the bytes of a byte buffer seen as numbers. */
public class ShortBuffer extends Buffer implements Comparable<ShortBuffer> {
    private final short[] items;
    private final ByteBuffer bytes;
    private final int start;

    ShortBuffer(short[] items, ByteBuffer bytes, int start, int capacity) {
        super(capacity);
        this.items = items;
        this.bytes = bytes;
        this.start = start;
    }

    public static ShortBuffer allocate(int capacity) { return wrap(new short[capacity]); }
    public static ShortBuffer wrap(short[] items) { return new ShortBuffer(items, null, 0, items.length); }

    public static ShortBuffer wrap(short[] items, int start, int count) {
        ShortBuffer out = wrap(items);
        out.limit(start + count);
        out.position(start);
        return out;
    }

    private short read(int at) { return bytes == null ? items[start + at] : bytes.getShort(start + at * 2); }

    private void write(int at, short value) {
        if (bytes == null) items[start + at] = value;
        else bytes.putShort(start + at * 2, value);
    }

    public short get() { return read(take(1)); }
    public short get(int index) { return read(at(index, 1)); }

    public ShortBuffer put(short value) {
        write(give(1), value);
        return this;
    }

    public ShortBuffer put(int index, short value) {
        write(at(index, 1), value);
        return this;
    }

    public ShortBuffer get(short[] out) { return get(out, 0, out.length); }

    public ShortBuffer get(short[] out, int from, int count) {
        int at = take(count);
        for (int i = 0; i < count; i++) out[from + i] = read(at + i);
        return this;
    }

    public ShortBuffer put(short[] in) { return put(in, 0, in.length); }

    public ShortBuffer put(short[] in, int from, int count) {
        int at = give(count);
        for (int i = 0; i < count; i++) write(at + i, in[from + i]);
        return this;
    }

    public ShortBuffer put(ShortBuffer in) {
        while (in.hasRemaining()) put(in.get());
        return this;
    }

    public ShortBuffer duplicate() {
        ShortBuffer out = new ShortBuffer(items, bytes, start, capacity);
        out.limit = limit;
        out.position = position;
        return out;
    }

    public ShortBuffer slice() { return new ShortBuffer(items, bytes, start + position * (bytes == null ? 1 : 2), remaining()); }
    public ShortBuffer asReadOnlyBuffer() { return duplicate(); }
    public boolean isReadOnly() { return false; }
    public boolean hasArray() { return items != null; }
    public int arrayOffset() { return start; }

    public short[] array() {
        if (items == null) throw new UnsupportedOperationException();
        return items;
    }

    public int compareTo(ShortBuffer other) {
        int count = Math.min(remaining(), other.remaining());
        for (int i = 0; i < count; i++) {
            int side = Short.compare(get(position + i), other.get(other.position + i));
            if (side != 0) return side;
        }
        return remaining() - other.remaining();
    }
    public ShortBuffer position(int place) {
        super.position(place);
        return this;
    }

    public ShortBuffer limit(int place) {
        super.limit(place);
        return this;
    }

    public ShortBuffer mark() {
        super.mark();
        return this;
    }

    public ShortBuffer reset() {
        super.reset();
        return this;
    }

    public ShortBuffer clear() {
        super.clear();
        return this;
    }

    public ShortBuffer flip() {
        super.flip();
        return this;
    }

    public ShortBuffer rewind() {
        super.rewind();
        return this;
    }

    public ShortBuffer slice(int from, int length) {
        java.util.Objects.checkFromIndexSize(from, length, limit);
        return new ShortBuffer(items, bytes, start + from * (bytes == null ? 1 : 2), length);
    }

    public ShortBuffer get(int index, short[] out) { return get(index, out, 0, out.length); }
    public ShortBuffer put(int index, short[] in) { return put(index, in, 0, in.length); }

    public ShortBuffer get(int index, short[] out, int from, int length) {
        java.util.Objects.checkFromIndexSize(index, length, limit);
        duplicate().limit(limit).position(index).get(out, from, length);
        return this;
    }

    public ShortBuffer put(int index, short[] in, int from, int length) {
        java.util.Objects.checkFromIndexSize(index, length, limit);
        duplicate().limit(limit).position(index).put(in, from, length);
        return this;
    }

    public ShortBuffer put(int index, ShortBuffer in, int from, int length) {
        java.util.Objects.checkFromIndexSize(index, length, limit);
        duplicate().limit(limit).position(index).put(in.slice(from, length));
        return this;
    }

    public int mismatch(ShortBuffer other) {
        int count = Math.min(remaining(), other.remaining());
        for (int i = 0; i < count; i++) if (Short.compare(get(position + i), other.get(other.position + i)) != 0) return i;
        return remaining() == other.remaining() ? -1 : count;
    }

    public boolean equals(Object other) { return other instanceof ShortBuffer && remaining() == ((ShortBuffer) other).remaining() && compareTo((ShortBuffer) other) == 0; }

    public int hashCode() {
        int hash = 1;
        for (int i = limit - 1; i >= position; i--) hash = 31 * hash + (int) get(i);
        return hash;
    }

    public String toString() { return (bytes == null ? "java.nio.HeapShortBuffer" : "java.nio.ByteBufferAsShortBuffer" + (bytes.order() == ByteOrder.LITTLE_ENDIAN ? "L" : "B")) + "[pos=" + position + " lim=" + limit + " cap=" + capacity + "]"; }

    public ByteOrder order() { return bytes == null ? ByteOrder.nativeOrder() : bytes.order(); }

    public ShortBuffer compact() {
        int count = remaining();
        for (int i = 0; i < count; i++) write(i, read(position + i));
        clear();
        return position(count);
    }
}
