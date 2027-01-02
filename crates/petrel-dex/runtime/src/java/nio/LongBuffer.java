// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio;

/** Numbers in an array, or the bytes of a byte buffer seen as numbers. */
public class LongBuffer extends Buffer implements Comparable<LongBuffer> {
    private final long[] items;
    private final ByteBuffer bytes;
    private final int start;

    LongBuffer(long[] items, ByteBuffer bytes, int start, int capacity) {
        super(capacity);
        this.items = items;
        this.bytes = bytes;
        this.start = start;
    }

    public static LongBuffer allocate(int capacity) { return wrap(new long[capacity]); }
    public static LongBuffer wrap(long[] items) { return new LongBuffer(items, null, 0, items.length); }

    public static LongBuffer wrap(long[] items, int start, int count) {
        LongBuffer out = wrap(items);
        out.limit(start + count);
        out.position(start);
        return out;
    }

    private long read(int at) { return bytes == null ? items[start + at] : bytes.getLong(start + at * 8); }

    private void write(int at, long value) {
        if (bytes == null) items[start + at] = value;
        else bytes.putLong(start + at * 8, value);
    }

    public long get() { return read(take(1)); }
    public long get(int index) { return read(at(index, 1)); }

    public LongBuffer put(long value) {
        write(give(1), value);
        return this;
    }

    public LongBuffer put(int index, long value) {
        write(at(index, 1), value);
        return this;
    }

    public LongBuffer get(long[] out) { return get(out, 0, out.length); }

    public LongBuffer get(long[] out, int from, int count) {
        int at = take(count);
        for (int i = 0; i < count; i++) out[from + i] = read(at + i);
        return this;
    }

    public LongBuffer put(long[] in) { return put(in, 0, in.length); }

    public LongBuffer put(long[] in, int from, int count) {
        int at = give(count);
        for (int i = 0; i < count; i++) write(at + i, in[from + i]);
        return this;
    }

    public LongBuffer put(LongBuffer in) {
        while (in.hasRemaining()) put(in.get());
        return this;
    }

    public LongBuffer duplicate() {
        LongBuffer out = new LongBuffer(items, bytes, start, capacity);
        out.limit = limit;
        out.position = position;
        return out;
    }

    public LongBuffer slice() { return new LongBuffer(items, bytes, start + position * (bytes == null ? 1 : 8), remaining()); }
    public LongBuffer asReadOnlyBuffer() { return duplicate(); }
    public boolean isReadOnly() { return false; }
    public boolean hasArray() { return items != null; }
    public int arrayOffset() { return start; }

    public long[] array() {
        if (items == null) throw new UnsupportedOperationException();
        return items;
    }

    public int compareTo(LongBuffer other) {
        int count = Math.min(remaining(), other.remaining());
        for (int i = 0; i < count; i++) {
            int side = Long.compare(get(position + i), other.get(other.position + i));
            if (side != 0) return side;
        }
        return remaining() - other.remaining();
    }
    public LongBuffer position(int place) {
        super.position(place);
        return this;
    }

    public LongBuffer limit(int place) {
        super.limit(place);
        return this;
    }

    public LongBuffer mark() {
        super.mark();
        return this;
    }

    public LongBuffer reset() {
        super.reset();
        return this;
    }

    public LongBuffer clear() {
        super.clear();
        return this;
    }

    public LongBuffer flip() {
        super.flip();
        return this;
    }

    public LongBuffer rewind() {
        super.rewind();
        return this;
    }

    public LongBuffer slice(int from, int length) {
        java.util.Objects.checkFromIndexSize(from, length, limit);
        return new LongBuffer(items, bytes, start + from * (bytes == null ? 1 : 8), length);
    }

    public LongBuffer get(int index, long[] out) { return get(index, out, 0, out.length); }
    public LongBuffer put(int index, long[] in) { return put(index, in, 0, in.length); }

    public LongBuffer get(int index, long[] out, int from, int length) {
        java.util.Objects.checkFromIndexSize(index, length, limit);
        duplicate().limit(limit).position(index).get(out, from, length);
        return this;
    }

    public LongBuffer put(int index, long[] in, int from, int length) {
        java.util.Objects.checkFromIndexSize(index, length, limit);
        duplicate().limit(limit).position(index).put(in, from, length);
        return this;
    }

    public LongBuffer put(int index, LongBuffer in, int from, int length) {
        java.util.Objects.checkFromIndexSize(index, length, limit);
        duplicate().limit(limit).position(index).put(in.slice(from, length));
        return this;
    }

    public int mismatch(LongBuffer other) {
        int count = Math.min(remaining(), other.remaining());
        for (int i = 0; i < count; i++) if (Long.compare(get(position + i), other.get(other.position + i)) != 0) return i;
        return remaining() == other.remaining() ? -1 : count;
    }

    public boolean equals(Object other) { return other instanceof LongBuffer && remaining() == ((LongBuffer) other).remaining() && compareTo((LongBuffer) other) == 0; }

    public int hashCode() {
        int hash = 1;
        for (int i = limit - 1; i >= position; i--) hash = 31 * hash + (int) get(i);
        return hash;
    }

    public String toString() { return (bytes == null ? "java.nio.HeapLongBuffer" : "java.nio.ByteBufferAsLongBuffer" + (bytes.order() == ByteOrder.LITTLE_ENDIAN ? "L" : "B")) + "[pos=" + position + " lim=" + limit + " cap=" + capacity + "]"; }

    public ByteOrder order() { return bytes == null ? ByteOrder.nativeOrder() : bytes.order(); }

    public LongBuffer compact() {
        int count = remaining();
        for (int i = 0; i < count; i++) write(i, read(position + i));
        clear();
        return position(count);
    }
}
