// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio;

public abstract class Buffer {
    int position, limit, capacity, mark = -1;

    Buffer(int capacity) {
        this.capacity = limit = capacity;
    }

    public final int capacity() { return capacity; }
    public final int position() { return position; }
    public final int limit() { return limit; }
    public final int remaining() { return limit - position; }
    public final boolean hasRemaining() { return position < limit; }
    public abstract boolean isReadOnly();
    public abstract boolean hasArray();
    public abstract Object array();
    public abstract int arrayOffset();
    public boolean isDirect() { return false; }

    public Buffer position(int place) {
        if (place < 0 || place > limit) throw new IllegalArgumentException("Bad position " + place + "/" + limit);
        position = place;
        if (mark > place) mark = -1;
        return this;
    }

    public Buffer limit(int place) {
        if (place < 0 || place > capacity) throw new IllegalArgumentException("Bad limit " + place + "/" + capacity);
        limit = place;
        if (position > place) position = place;
        if (mark > place) mark = -1;
        return this;
    }

    public Buffer mark() {
        mark = position;
        return this;
    }

    public Buffer reset() {
        if (mark < 0) throw new IllegalStateException("Mark not set");
        position = mark;
        return this;
    }

    public Buffer clear() {
        position = 0;
        limit = capacity;
        mark = -1;
        return this;
    }

    public Buffer flip() {
        limit = position;
        position = 0;
        mark = -1;
        return this;
    }

    public Buffer rewind() {
        position = 0;
        mark = -1;
        return this;
    }

    final int at(int index, int size) {
        if (index < 0 || index > limit - size) throw new IndexOutOfBoundsException("index=" + index + ", limit=" + limit);
        return index;
    }

    final int take(int count) {
        if (limit - position < count) throw new BufferUnderflowException();
        int at = position;
        position += count;
        return at;
    }

    final int give(int count) {
        if (limit - position < count) throw new BufferOverflowException();
        int at = position;
        position += count;
        return at;
    }
    public abstract Buffer slice();
    public abstract Buffer slice(int index, int length);
    public abstract Buffer duplicate();
}
