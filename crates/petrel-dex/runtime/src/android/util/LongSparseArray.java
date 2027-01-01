// SPDX-License-Identifier: GPL-3.0-or-later
package android.util;

import java.util.Arrays;

/** Numbers in order, each with something that belongs to it. */
public class LongSparseArray<E> implements Cloneable {
    private long[] keys;
    private Object[] values;
    private int size;

    public LongSparseArray() {
        this(10);
    }

    public LongSparseArray(int capacity) {
        keys = new long[capacity + 1];
        values = new Object[capacity + 1];
    }

    public LongSparseArray<E> clone() {
        LongSparseArray<E> copy = new LongSparseArray<>();
        copy.keys = keys.clone();
        copy.values = values.clone();
        copy.size = size;
        return copy;
    }

    public int size() { return size; }
    public long keyAt(int index) { return keys[index]; }
    public E valueAt(int index) { return (E) values[index]; }
    public void setValueAt(int index, E value) { values[index] = value; }
    public int indexOfKey(long key) { return Arrays.binarySearch(keys, 0, size, key); }
    public boolean contains(long key) { return indexOfKey(key) >= 0; }
    public E get(long key) { return get(key, null); }
    public void delete(long key) { if (indexOfKey(key) >= 0) removeAt(indexOfKey(key)); }
    public void append(long key, E value) { put(key, value); }

    public E get(long key, E or) {
        int i = indexOfKey(key);
        return i < 0 ? or : (E) values[i];
    }

    public int indexOfValue(E value) {
        for (int i = 0; i < size; i++) if (values[i] == value) return i;
        return -1;
    }

    public void put(long key, E value) {
        int i = indexOfKey(key);
        if (i >= 0) {
            values[i] = value;
            return;
        }
        i = -i - 1;
        if (size == keys.length) {
            keys = Arrays.copyOf(keys, size * 2);
            values = Arrays.copyOf(values, size * 2);
        }
        System.arraycopy(keys, i, keys, i + 1, size - i);
        System.arraycopy(values, i, values, i + 1, size - i);
        keys[i] = key;
        values[i] = value;
        size++;
    }

    public void removeAt(int index) {
        if (index < 0 || index >= size) throw new ArrayIndexOutOfBoundsException("index=" + index);
        System.arraycopy(keys, index + 1, keys, index, size - index - 1);
        System.arraycopy(values, index + 1, values, index, size - index - 1);
        size--;
        values[size] = null;
    }

    public void clear() {
        Arrays.fill(values, 0, size, null);
        size = 0;
    }

    public void remove(long key) { delete(key); }

    public String toString() {
        StringBuilder out = new StringBuilder("{");
        for (int i = 0; i < size; i++) out.append(i > 0 ? ", " : "").append(keys[i]).append('=').append(values[i]);
        return out.append('}').toString();
    }
}
