// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio;

/** Numbers in an array, or the bytes of a byte buffer seen as numbers. */
public class IntBuffer extends Buffer implements Comparable<IntBuffer> {
    private final int[] items;
    private final ByteBuffer bytes;
    private final int start;

    IntBuffer(int[] items, ByteBuffer bytes, int start, int capacity) {
        super(capacity);
        this.items = items;
        this.bytes = bytes;
        this.start = start;
    }

    public static IntBuffer allocate(int capacity) { return wrap(new int[capacity]); }
    public static IntBuffer wrap(int[] items) { return new IntBuffer(items, null, 0, items.length); }

    public static IntBuffer wrap(int[] items, int start, int count) {
        IntBuffer out = wrap(items);
        out.limit(start + count);
        out.position(start);
        return out;
    }

    private int read(int at) { return bytes == null ? items[start + at] : bytes.getInt(start + at * 4); }

    private void write(int at, int value) {
        if (bytes == null) items[start + at] = value;
        else bytes.putInt(start + at * 4, value);
    }

    public int get() { return read(take(1)); }
    public int get(int index) { return read(at(index, 1)); }

    public IntBuffer put(int value) {
        write(give(1), value);
        return this;
    }

    public IntBuffer put(int index, int value) {
        write(at(index, 1), value);
        return this;
    }

    public IntBuffer get(int[] out) { return get(out, 0, out.length); }

    public IntBuffer get(int[] out, int from, int count) {
        int at = take(count);
        for (int i = 0; i < count; i++) out[from + i] = read(at + i);
        return this;
    }

    public IntBuffer put(int[] in) { return put(in, 0, in.length); }

    public IntBuffer put(int[] in, int from, int count) {
        int at = give(count);
        for (int i = 0; i < count; i++) write(at + i, in[from + i]);
        return this;
    }

    public IntBuffer put(IntBuffer in) {
        while (in.hasRemaining()) put(in.get());
        return this;
    }

    public IntBuffer duplicate() {
        IntBuffer out = new IntBuffer(items, bytes, start, capacity);
        out.limit = limit;
        out.position = position;
        return out;
    }

    public IntBuffer slice() { return new IntBuffer(items, bytes, start + position * (bytes == null ? 1 : 4), remaining()); }
    public IntBuffer asReadOnlyBuffer() { return duplicate(); }
    public boolean isReadOnly() { return false; }
    public boolean hasArray() { return items != null; }
    public int arrayOffset() { return start; }

    public int[] array() {
        if (items == null) throw new UnsupportedOperationException();
        return items;
    }

    public int compareTo(IntBuffer other) {
        int count = Math.min(remaining(), other.remaining());
        for (int i = 0; i < count; i++) {
            int side = Integer.compare(get(position + i), other.get(other.position + i));
            if (side != 0) return side;
        }
        return remaining() - other.remaining();
    }
    public IntBuffer position(int place) {
        super.position(place);
        return this;
    }

    public IntBuffer limit(int place) {
        super.limit(place);
        return this;
    }

    public IntBuffer mark() {
        super.mark();
        return this;
    }

    public IntBuffer reset() {
        super.reset();
        return this;
    }

    public IntBuffer clear() {
        super.clear();
        return this;
    }

    public IntBuffer flip() {
        super.flip();
        return this;
    }

    public IntBuffer rewind() {
        super.rewind();
        return this;
    }

    public IntBuffer slice(int from, int length) {
        java.util.Objects.checkFromIndexSize(from, length, limit);
        return new IntBuffer(items, bytes, start + from * (bytes == null ? 1 : 4), length);
    }

    public IntBuffer get(int index, int[] out) { return get(index, out, 0, out.length); }
    public IntBuffer put(int index, int[] in) { return put(index, in, 0, in.length); }

    public IntBuffer get(int index, int[] out, int from, int length) {
        java.util.Objects.checkFromIndexSize(index, length, limit);
        duplicate().limit(limit).position(index).get(out, from, length);
        return this;
    }

    public IntBuffer put(int index, int[] in, int from, int length) {
        java.util.Objects.checkFromIndexSize(index, length, limit);
        duplicate().limit(limit).position(index).put(in, from, length);
        return this;
    }

    public IntBuffer put(int index, IntBuffer in, int from, int length) {
        java.util.Objects.checkFromIndexSize(index, length, limit);
        duplicate().limit(limit).position(index).put(in.slice(from, length));
        return this;
    }

    public int mismatch(IntBuffer other) {
        int count = Math.min(remaining(), other.remaining());
        for (int i = 0; i < count; i++) if (Integer.compare(get(position + i), other.get(other.position + i)) != 0) return i;
        return remaining() == other.remaining() ? -1 : count;
    }

    public boolean equals(Object other) { return other instanceof IntBuffer && remaining() == ((IntBuffer) other).remaining() && compareTo((IntBuffer) other) == 0; }

    public int hashCode() {
        int hash = 1;
        for (int i = limit - 1; i >= position; i--) hash = 31 * hash + (int) get(i);
        return hash;
    }

    public String toString() { return (bytes == null ? "java.nio.HeapIntBuffer" : "java.nio.ByteBufferAsIntBuffer" + (bytes.order() == ByteOrder.LITTLE_ENDIAN ? "L" : "B")) + "[pos=" + position + " lim=" + limit + " cap=" + capacity + "]"; }

    public ByteOrder order() { return bytes == null ? ByteOrder.nativeOrder() : bytes.order(); }

    public IntBuffer compact() {
        int count = remaining();
        for (int i = 0; i < count; i++) write(i, read(position + i));
        clear();
        return position(count);
    }
}
