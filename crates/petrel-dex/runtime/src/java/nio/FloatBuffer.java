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
}
