// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio;

public class ByteBuffer extends Buffer implements Comparable<ByteBuffer> {
    private final byte[] bytes;
    private final int start;
    private final boolean fixed;
    private boolean little, direct;
    /** Where it is, if it is memory of a library and not ours. Then there are no `bytes`. */
    private long address;

    ByteBuffer(byte[] bytes, int start, int capacity, boolean fixed) {
        super(capacity);
        this.bytes = bytes;
        this.start = start;
        this.fixed = fixed;
    }

    /** A buffer over the same memory, which begins this far behind the start of this one. */
    private ByteBuffer part(int from, int capacity, boolean fixed) {
        ByteBuffer out = new ByteBuffer(bytes, start + from, capacity, fixed);
        out.direct = direct;
        if (address != 0) out.address = address + from;
        return out;
    }

    private byte see(int at) {
        if (address == 0) return bytes[start + at];
        byte[] one = new byte[1];
        petrel.Jni.peek(address + at, one, 0, 1);
        return one[0];
    }

    private void set(int at, byte value) {
        if (address == 0) bytes[start + at] = value;
        else petrel.Jni.poke(address + at, new byte[] {value}, 0, 1);
    }

    private void read(int at, byte[] out, int from, int count) {
        if (address == 0) System.arraycopy(bytes, start + at, out, from, count);
        else petrel.Jni.peek(address + at, out, from, count);
    }

    private void write(int at, byte[] in, int from, int count) {
        if (address == 0) System.arraycopy(in, from, bytes, start + at, count);
        else petrel.Jni.poke(address + at, in, from, count);
    }

    public static ByteBuffer allocate(int capacity) {
        if (capacity < 0) throw new IllegalArgumentException("capacity < 0: " + capacity);
        return new ByteBuffer(new byte[capacity], 0, capacity, false);
    }

    
    public static ByteBuffer allocateDirect(int capacity) {
        ByteBuffer out = allocate(capacity);
        out.direct = true;
        return out;
    }

    public boolean isDirect() { return direct; }
    public static ByteBuffer wrap(byte[] bytes) { return new ByteBuffer(bytes, 0, bytes.length, false); }

    public static ByteBuffer wrap(byte[] bytes, int start, int count) {
        petrel.Files.check(bytes.length, start, count);
        ByteBuffer out = wrap(bytes);
        out.limit(start + count);
        out.position(start);
        return out;
    }

    public final ByteOrder order() { return little ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN; }

    public final ByteBuffer order(ByteOrder order) {
        little = order == ByteOrder.LITTLE_ENDIAN;
        return this;
    }

    private long number(int at, int size) {
        long value = 0;
        if (address != 0) {
            byte[] all = new byte[size];
            read(at, all, 0, size);
            for (int i = 0; i < size; i++) value = value << 8 | all[little ? size - 1 - i : i] & 255;
            return value;
        }
        for (int i = 0; i < size; i++) value = value << 8 | bytes[start + at + (little ? size - 1 - i : i)] & 255;
        return value;
    }

    private ByteBuffer number(int at, int size, long value) {
        check();
        if (address != 0) {
            byte[] all = new byte[size];
            for (int i = 0; i < size; i++, value >>= 8) all[little ? i : size - 1 - i] = (byte) value;
            write(at, all, 0, size);
            return this;
        }
        for (int i = 0; i < size; i++, value >>= 8) bytes[start + at + (little ? i : size - 1 - i)] = (byte) value;
        return this;
    }

    private void check() {
        if (fixed) throw new ReadOnlyBufferException();
    }

    public byte get() { return see(take(1)); }
    public byte get(int index) { return see(at(index, 1)); }
    public ByteBuffer get(byte[] out) { return get(out, 0, out.length); }

    public ByteBuffer get(byte[] out, int from, int count) {
        petrel.Files.check(out.length, from, count);
        read(take(count), out, from, count);
        return this;
    }

    public ByteBuffer put(byte value) {
        check();
        set(give(1), value);
        return this;
    }

    public ByteBuffer put(int index, byte value) {
        check();
        set(at(index, 1), value);
        return this;
    }

    public final ByteBuffer put(byte[] in) { return put(in, 0, in.length); }

    public ByteBuffer put(byte[] in, int from, int count) {
        check();
        petrel.Files.check(in.length, from, count);
        write(give(count), in, from, count);
        return this;
    }

    public ByteBuffer put(ByteBuffer in) {
        int count = in.remaining();
        if (in.address == 0) {
            put(in.bytes, in.start + in.position, count);
        } else {
            byte[] all = new byte[count];
            in.read(in.position, all, 0, count);
            put(all, 0, count);
        }
        in.position += count;
        return this;
    }

    public short getShort() { return (short) number(take(2), 2); }
    public short getShort(int index) { return (short) number(at(index, 2), 2); }
    public ByteBuffer putShort(short value) { return number(give(2), 2, value); }
    public ByteBuffer putShort(int index, short value) { return number(at(index, 2), 2, value); }

    public char getChar() { return (char) number(take(2), 2); }
    public char getChar(int index) { return (char) number(at(index, 2), 2); }
    public ByteBuffer putChar(char value) { return number(give(2), 2, value); }
    public ByteBuffer putChar(int index, char value) { return number(at(index, 2), 2, value); }

    public int getInt() { return (int) number(take(4), 4); }
    public int getInt(int index) { return (int) number(at(index, 4), 4); }
    public ByteBuffer putInt(int value) { return number(give(4), 4, value); }
    public ByteBuffer putInt(int index, int value) { return number(at(index, 4), 4, value); }

    public long getLong() { return number(take(8), 8); }
    public long getLong(int index) { return number(at(index, 8), 8); }
    public ByteBuffer putLong(long value) { return number(give(8), 8, value); }
    public ByteBuffer putLong(int index, long value) { return number(at(index, 8), 8, value); }

    public float getFloat() { return Float.intBitsToFloat(getInt()); }
    public float getFloat(int index) { return Float.intBitsToFloat(getInt(index)); }
    public ByteBuffer putFloat(float value) { return putInt(Float.floatToRawIntBits(value)); }
    public ByteBuffer putFloat(int index, float value) { return putInt(index, Float.floatToRawIntBits(value)); }

    public double getDouble() { return Double.longBitsToDouble(getLong()); }
    public double getDouble(int index) { return Double.longBitsToDouble(getLong(index)); }
    public ByteBuffer putDouble(double value) { return putLong(Double.doubleToRawLongBits(value)); }
    public ByteBuffer putDouble(int index, double value) { return putLong(index, Double.doubleToRawLongBits(value)); }

    public IntBuffer asIntBuffer() { return new IntBuffer(null, whole(), position, remaining() / 4); }
    public FloatBuffer asFloatBuffer() { return new FloatBuffer(null, whole(), position, remaining() / 4); }
    public ShortBuffer asShortBuffer() { return new ShortBuffer(null, whole(), position, remaining() / 2); }
    public LongBuffer asLongBuffer() { return new LongBuffer(null, whole(), position, remaining() / 8); }
    public DoubleBuffer asDoubleBuffer() { return new DoubleBuffer(null, whole(), position, remaining() / 8); }

    public CharBuffer asCharBuffer() {
        char[] out = new char[remaining() / 2];
        for (int i = 0; i < out.length; i++) out[i] = getChar(position + i * 2);
        return CharBuffer.wrap(out).asReadOnlyBuffer();
    }

    /** All of it, in the same order of bytes, for a view. */
    private ByteBuffer whole() {
        ByteBuffer out = part(0, capacity, fixed);
        out.little = little;
        return out;
    }

    public ByteBuffer duplicate() { return copy(fixed); }
    public ByteBuffer asReadOnlyBuffer() { return copy(true); }

    private ByteBuffer copy(boolean fixed) {
        ByteBuffer out = part(0, capacity, fixed);
        out.limit = limit;
        out.position = position;
        out.mark = mark;
        return out;
    }

    public ByteBuffer slice() { return part(position, remaining(), fixed); }

    public ByteBuffer compact() {
        check();
        int rest = remaining();
        if (address == 0) {
            System.arraycopy(bytes, start + position, bytes, start, rest);
        } else {
            byte[] all = new byte[rest];
            read(position, all, 0, rest);
            write(0, all, 0, rest);
        }
        clear();
        position = rest;
        return this;
    }

    public boolean isReadOnly() { return fixed; }
    public final boolean hasArray() { return !fixed && address == 0; }
    public final int arrayOffset() { return start; }

    public final byte[] array() {
        check();
        if (address != 0) throw new UnsupportedOperationException();
        return bytes;
    }

    public int compareTo(ByteBuffer other) {
        int count = Math.min(remaining(), other.remaining());
        for (int i = 0; i < count; i++) {
            int side = get(position + i) - other.get(other.position + i);
            if (side != 0) return side;
        }
        return remaining() - other.remaining();
    }

    public boolean equals(Object other) {
        return other instanceof ByteBuffer && compareTo((ByteBuffer) other) == 0;
    }

    public int hashCode() {
        int hash = 1;
        for (int i = limit - 1; i >= position; i--) hash = 31 * hash + get(i);
        return hash;
    }

    public String toString() {
        return (direct ? "java.nio.DirectByteBuffer" : "java.nio.HeapByteBuffer") + (fixed ? "R" : "") + "[pos=" + position + " lim=" + limit + " cap=" + capacity + "]";
    }
    public ByteBuffer position(int place) {
        super.position(place);
        return this;
    }

    public ByteBuffer limit(int place) {
        super.limit(place);
        return this;
    }

    public ByteBuffer mark() {
        super.mark();
        return this;
    }

    public ByteBuffer reset() {
        super.reset();
        return this;
    }

    public ByteBuffer clear() {
        super.clear();
        return this;
    }

    public ByteBuffer flip() {
        super.flip();
        return this;
    }

    public ByteBuffer rewind() {
        super.rewind();
        return this;
    }

    public ByteBuffer slice(int from, int length) {
        java.util.Objects.checkFromIndexSize(from, length, limit);
        return part(from, length, fixed);
    }

    public ByteBuffer get(int index, byte[] out) { return get(index, out, 0, out.length); }
    public ByteBuffer put(int index, byte[] in) { return put(index, in, 0, in.length); }

    public ByteBuffer get(int index, byte[] out, int from, int length) {
        java.util.Objects.checkFromIndexSize(index, length, limit);
        duplicate().limit(limit).position(index).get(out, from, length);
        return this;
    }

    public ByteBuffer put(int index, byte[] in, int from, int length) {
        java.util.Objects.checkFromIndexSize(index, length, limit);
        duplicate().limit(limit).position(index).put(in, from, length);
        return this;
    }

    public ByteBuffer put(int index, ByteBuffer in, int from, int length) {
        java.util.Objects.checkFromIndexSize(index, length, limit);
        duplicate().limit(limit).position(index).put(in.slice(from, length));
        return this;
    }

    public int mismatch(ByteBuffer other) {
        int count = Math.min(remaining(), other.remaining());
        for (int i = 0; i < count; i++) if (Byte.compare(get(position + i), other.get(other.position + i)) != 0) return i;
        return remaining() == other.remaining() ? -1 : count;
    }
}
