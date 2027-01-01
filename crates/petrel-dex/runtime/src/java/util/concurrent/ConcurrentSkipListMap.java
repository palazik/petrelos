// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

public class ConcurrentSkipListMap<K, V> extends java.util.TreeMap<K, V> implements ConcurrentNavigableMap<K, V> {
    public ConcurrentSkipListMap() {}

    public ConcurrentSkipListMap(java.util.Comparator<? super K> order) {
        super(order);
    }

    public java.util.NavigableSet<K> keySet() { return navigableKeySet(); }
}
