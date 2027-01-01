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
}
