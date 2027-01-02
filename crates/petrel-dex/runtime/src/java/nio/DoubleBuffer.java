// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio;

/** Numbers in an array, or the bytes of a byte buffer seen as numbers. */
public class DoubleBuffer extends Buffer implements Comparable<DoubleBuffer> {
    private final double[] items;
    private final ByteBuffer bytes;
    private final int start;

    DoubleBuffer(double[] items, ByteBuffer bytes, int start, int capacity) {
        super(capacity);
        this.items = items;
        this.bytes = bytes;
        this.start = start;
    }

    public static DoubleBuffer allocate(int capacity) { return wrap(new double[capacity]); }
    public static DoubleBuffer wrap(double[] items) { return new DoubleBuffer(items, null, 0, items.length); }

    public static DoubleBuffer wrap(double[] items, int start, int count) {
        DoubleBuffer out = wrap(items);
        out.limit(start + count);
        out.position(start);
        return out;
    }

    private double read(int at) { return bytes == null ? items[start + at] : bytes.getDouble(start + at * 8); }

    private void write(int at, double value) {
        if (bytes == null) items[start + at] = value;
        else bytes.putDouble(start + at * 8, value);
    }

    public double get() { return read(take(1)); }
    public double get(int index) { return read(at(index, 1)); }

    public DoubleBuffer put(double value) {
        write(give(1), value);
        return this;
    }

    public DoubleBuffer put(int index, double value) {
        write(at(index, 1), value);
        return this;
    }

    public DoubleBuffer get(double[] out) { return get(out, 0, out.length); }

    public DoubleBuffer get(double[] out, int from, int count) {
        int at = take(count);
        for (int i = 0; i < count; i++) out[from + i] = read(at + i);
        return this;
    }

    public DoubleBuffer put(double[] in) { return put(in, 0, in.length); }

    public DoubleBuffer put(double[] in, int from, int count) {
        int at = give(count);
        for (int i = 0; i < count; i++) write(at + i, in[from + i]);
        return this;
    }

    public DoubleBuffer put(DoubleBuffer in) {
        while (in.hasRemaining()) put(in.get());
        return this;
    }

    public DoubleBuffer duplicate() {
        DoubleBuffer out = new DoubleBuffer(items, bytes, start, capacity);
        out.limit = limit;
        out.position = position;
        return out;
    }

    public DoubleBuffer slice() { return new DoubleBuffer(items, bytes, start + position * (bytes == null ? 1 : 8), remaining()); }
    public DoubleBuffer asReadOnlyBuffer() { return duplicate(); }
    public boolean isReadOnly() { return false; }
    public boolean hasArray() { return items != null; }
    public int arrayOffset() { return start; }

    public double[] array() {
        if (items == null) throw new UnsupportedOperationException();
        return items;
    }

    public int compareTo(DoubleBuffer other) {
        int count = Math.min(remaining(), other.remaining());
        for (int i = 0; i < count; i++) {
            int side = Double.compare(get(position + i), other.get(other.position + i));
            if (side != 0) return side;
        }
        return remaining() - other.remaining();
    }
    public DoubleBuffer position(int place) {
        super.position(place);
        return this;
    }

    public DoubleBuffer limit(int place) {
        super.limit(place);
        return this;
    }

    public DoubleBuffer mark() {
        super.mark();
        return this;
    }

    public DoubleBuffer reset() {
        super.reset();
        return this;
    }

    public DoubleBuffer clear() {
        super.clear();
        return this;
    }

    public DoubleBuffer flip() {
        super.flip();
        return this;
    }

    public DoubleBuffer rewind() {
        super.rewind();
        return this;
    }

    public DoubleBuffer slice(int from, int length) {
        java.util.Objects.checkFromIndexSize(from, length, limit);
        return new DoubleBuffer(items, bytes, start + from * (bytes == null ? 1 : 8), length);
    }

    public DoubleBuffer get(int index, double[] out) { return get(index, out, 0, out.length); }
    public DoubleBuffer put(int index, double[] in) { return put(index, in, 0, in.length); }

    public DoubleBuffer get(int index, double[] out, int from, int length) {
        java.util.Objects.checkFromIndexSize(index, length, limit);
        duplicate().limit(limit).position(index).get(out, from, length);
        return this;
    }

    public DoubleBuffer put(int index, double[] in, int from, int length) {
        java.util.Objects.checkFromIndexSize(index, length, limit);
        duplicate().limit(limit).position(index).put(in, from, length);
        return this;
    }

    public DoubleBuffer put(int index, DoubleBuffer in, int from, int length) {
        java.util.Objects.checkFromIndexSize(index, length, limit);
        duplicate().limit(limit).position(index).put(in.slice(from, length));
        return this;
    }

    public int mismatch(DoubleBuffer other) {
        int count = Math.min(remaining(), other.remaining());
        for (int i = 0; i < count; i++) if (Double.compare(get(position + i), other.get(other.position + i)) != 0) return i;
        return remaining() == other.remaining() ? -1 : count;
    }

    public boolean equals(Object other) { return other instanceof DoubleBuffer && remaining() == ((DoubleBuffer) other).remaining() && compareTo((DoubleBuffer) other) == 0; }

    public int hashCode() {
        int hash = 1;
        for (int i = limit - 1; i >= position; i--) hash = 31 * hash + (int) get(i);
        return hash;
    }

    public String toString() { return (bytes == null ? "java.nio.HeapDoubleBuffer" : "java.nio.ByteBufferAsDoubleBuffer" + (bytes.order() == ByteOrder.LITTLE_ENDIAN ? "L" : "B")) + "[pos=" + position + " lim=" + limit + " cap=" + capacity + "]"; }

    public ByteOrder order() { return bytes == null ? ByteOrder.nativeOrder() : bytes.order(); }

    public DoubleBuffer compact() {
        int count = remaining();
        for (int i = 0; i < count; i++) write(i, read(position + i));
        clear();
        return position(count);
    }
}
