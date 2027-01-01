// SPDX-License-Identifier: GPL-3.0-or-later
package android.util;

public class ArrayMap<K, V> extends java.util.LinkedHashMap<K, V> {
    public ArrayMap() {}

    public ArrayMap(int capacity) {}

    private Entry<K, V> at(int index) { return new java.util.ArrayList<>(entrySet()).get(index); }
    public K keyAt(int index) { return at(index).getKey(); }
    public V valueAt(int index) { return at(index).getValue(); }
    public V removeAt(int index) { return remove(keyAt(index)); }
    public int indexOfKey(Object key) { return new java.util.ArrayList<>(keySet()).indexOf(key); }
}
