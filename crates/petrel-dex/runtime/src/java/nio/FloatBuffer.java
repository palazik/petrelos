// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio;

/** Numbers in an array, or the bytes of a byte buffer seen as numbers. */
public class FloatBuffer extends Buffer implements Comparable<FloatBuffer> {
    private final float[] items;
    private final ByteBuffer bytes;
    private final int start;

    FloatBuffer(float[] items, ByteBuffer bytes, int start, int capacity) {
        super(capacity);
        this.items = items;
        this.bytes = bytes;
        this.start = start;
    }

    public static FloatBuffer allocate(int capacity) { return wrap(new float[capacity]); }
    public static FloatBuffer wrap(float[] items) { return new FloatBuffer(items, null, 0, items.length); }

    public static FloatBuffer wrap(float[] items, int start, int count) {
        FloatBuffer out = wrap(items);
        out.limit(start + count);
        out.position(start);
        return out;
    }

    private float read(int at) { return bytes == null ? items[start + at] : bytes.getFloat(start + at * 4); }

    private void write(int at, float value) {
        if (bytes == null) items[start + at] = value;
        else bytes.putFloat(start + at * 4, value);
    }

    public float get() { return read(take(1)); }
    public float get(int index) { return read(at(index, 1)); }

    public FloatBuffer put(float value) {
        write(give(1), value);
        return this;
    }

    public FloatBuffer put(int index, float value) {
        write(at(index, 1), value);
        return this;
    }

    public FloatBuffer get(float[] out) { return get(out, 0, out.length); }

    public FloatBuffer get(float[] out, int from, int count) {
        int at = take(count);
        for (int i = 0; i < count; i++) out[from + i] = read(at + i);
        return this;
    }

    public FloatBuffer put(float[] in) { return put(in, 0, in.length); }

    public FloatBuffer put(float[] in, int from, int count) {
        int at = give(count);
        for (int i = 0; i < count; i++) write(at + i, in[from + i]);
        return this;
    }

    public FloatBuffer put(FloatBuffer in) {
        while (in.hasRemaining()) put(in.get());
        return this;
    }

    public FloatBuffer duplicate() {
        FloatBuffer out = new FloatBuffer(items, bytes, start, capacity);
        out.limit = limit;
        out.position = position;
        return out;
    }

    public FloatBuffer slice() { return new FloatBuffer(items, bytes, start + position * (bytes == null ? 1 : 4), remaining()); }
    public FloatBuffer asReadOnlyBuffer() { return duplicate(); }
    public boolean isReadOnly() { return false; }
    public boolean hasArray() { return items != null; }
    public int arrayOffset() { return start; }

    public float[] array() {
        if (items == null) throw new UnsupportedOperationException();
        return items;
    }

    public int compareTo(FloatBuffer other) {
        int count = Math.min(remaining(), other.remaining());
        for (int i = 0; i < count; i++) {
            int side = Float.compare(get(position + i), other.get(other.position + i));
            if (side != 0) return side;
        }
        return remaining() - other.remaining();
    }
    public FloatBuffer position(int place) {
        super.position(place);
        return this;
    }

    public FloatBuffer limit(int place) {
        super.limit(place);
        return this;
    }

    public FloatBuffer mark() {
        super.mark();
        return this;
    }

    public FloatBuffer reset() {
        super.reset();
        return this;
    }

    public FloatBuffer clear() {
        super.clear();
        return this;
    }

    public FloatBuffer flip() {
        super.flip();
        return this;
    }

    public FloatBuffer rewind() {
        super.rewind();
        return this;
    }

    public FloatBuffer slice(int from, int length) {
        java.util.Objects.checkFromIndexSize(from, length, limit);
        return new FloatBuffer(items, bytes, start + from * (bytes == null ? 1 : 4), length);
    }

    public FloatBuffer get(int index, float[] out) { return get(index, out, 0, out.length); }
    public FloatBuffer put(int index, float[] in) { return put(index, in, 0, in.length); }

    public FloatBuffer get(int index, float[] out, int from, int length) {
        java.util.Objects.checkFromIndexSize(index, length, limit);
        duplicate().limit(limit).position(index).get(out, from, length);
        return this;
    }

    public FloatBuffer put(int index, float[] in, int from, int length) {
        java.util.Objects.checkFromIndexSize(index, length, limit);
        duplicate().limit(limit).position(index).put(in, from, length);
        return this;
    }

    public FloatBuffer put(int index, FloatBuffer in, int from, int length) {
        java.util.Objects.checkFromIndexSize(index, length, limit);
        duplicate().limit(limit).position(index).put(in.slice(from, length));
        return this;
    }

    public int mismatch(FloatBuffer other) {
        int count = Math.min(remaining(), other.remaining());
        for (int i = 0; i < count; i++) if (Float.compare(get(position + i), other.get(other.position + i)) != 0) return i;
        return remaining() == other.remaining() ? -1 : count;
    }

    public boolean equals(Object other) { return other instanceof FloatBuffer && remaining() == ((FloatBuffer) other).remaining() && compareTo((FloatBuffer) other) == 0; }

    public int hashCode() {
        int hash = 1;
        for (int i = limit - 1; i >= position; i--) hash = 31 * hash + (int) get(i);
        return hash;
    }

    public String toString() { return (bytes == null ? "java.nio.HeapFloatBuffer" : "java.nio.ByteBufferAsFloatBuffer" + (bytes.order() == ByteOrder.LITTLE_ENDIAN ? "L" : "B")) + "[pos=" + position + " lim=" + limit + " cap=" + capacity + "]"; }

    public ByteOrder order() { return bytes == null ? ByteOrder.nativeOrder() : bytes.order(); }

    public FloatBuffer compact() {
        int count = remaining();
        for (int i = 0; i < count; i++) write(i, read(position + i));
        clear();
        return position(count);
    }
}
