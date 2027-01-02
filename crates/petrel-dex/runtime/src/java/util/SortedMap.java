// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public interface SortedMap<K, V> extends SequencedMap<K, V> {
    Comparator<? super K> comparator();
    SortedMap<K, V> subMap(K from, K to);
    SortedMap<K, V> headMap(K to);
    SortedMap<K, V> tailMap(K from);
    K firstKey();
    K lastKey();
    default V putFirst(K key, V value) { throw new UnsupportedOperationException(); }
    default V putLast(K key, V value) { throw new UnsupportedOperationException(); }

    default SortedMap<K, V> reversed() {
        TreeMap<K, V> out = new TreeMap<>(Collections.reverseOrder(comparator()));
        out.putAll(this);
        return Collections.unmodifiableSortedMap(out);
    }
}
