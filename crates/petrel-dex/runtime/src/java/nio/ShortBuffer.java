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
}
