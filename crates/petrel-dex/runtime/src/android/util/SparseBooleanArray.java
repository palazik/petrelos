// SPDX-License-Identifier: GPL-3.0-or-later
package android.util;

import java.util.Arrays;

/** Numbers in order, each with something that belongs to it. */
public class SparseBooleanArray implements Cloneable {
    private int[] keys;
    private boolean[] values;
    private int size;

    public SparseBooleanArray() {
        this(10);
    }

    public SparseBooleanArray(int capacity) {
        keys = new int[capacity + 1];
        values = new boolean[capacity + 1];
    }

    public SparseBooleanArray clone() {
        SparseBooleanArray copy = new SparseBooleanArray();
        copy.keys = keys.clone();
        copy.values = values.clone();
        copy.size = size;
        return copy;
    }

    public int size() { return size; }
    public int keyAt(int index) { return keys[index]; }
    public boolean valueAt(int index) { return values[index]; }
    public void setValueAt(int index, boolean value) { values[index] = value; }
    public int indexOfKey(int key) { return Arrays.binarySearch(keys, 0, size, key); }
    public boolean contains(int key) { return indexOfKey(key) >= 0; }
    public boolean get(int key) { return get(key, false); }
    public void delete(int key) { if (indexOfKey(key) >= 0) removeAt(indexOfKey(key)); }
    public void append(int key, boolean value) { put(key, value); }

    public boolean get(int key, boolean or) {
        int i = indexOfKey(key);
        return i < 0 ? or : values[i];
    }

    public int indexOfValue(boolean value) {
        for (int i = 0; i < size; i++) if (values[i] == value) return i;
        return -1;
    }

    public void put(int key, boolean value) {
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
    }

    public void clear() {
        size = 0;
    }

    public String toString() {
        StringBuilder out = new StringBuilder("{");
        for (int i = 0; i < size; i++) out.append(i > 0 ? ", " : "").append(keys[i]).append('=').append(values[i]);
        return out.append('}').toString();
    }
}
