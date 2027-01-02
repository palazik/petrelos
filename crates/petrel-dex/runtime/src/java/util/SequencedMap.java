// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public interface SequencedMap<K, V> extends Map<K, V> {
    SequencedMap<K, V> reversed();
    default Entry<K, V> firstEntry() { return Turned.first(entrySet().iterator(), false); }
    default Entry<K, V> lastEntry() { return Turned.first(reversed().entrySet().iterator(), false); }
    default Entry<K, V> pollFirstEntry() { return Turned.first(entrySet().iterator(), true); }
    default Entry<K, V> pollLastEntry() { return Turned.first(reversed().entrySet().iterator(), true); }
    default V putFirst(K key, V value) { throw new UnsupportedOperationException(); }
    default V putLast(K key, V value) { throw new UnsupportedOperationException(); }
    default SequencedSet<K> sequencedKeySet() { return new Turned.Around<>(keySet(), () -> reversed().keySet().iterator(), false); }
    default SequencedCollection<V> sequencedValues() { return new Turned.Values<>(values(), () -> reversed().values().iterator(), false); }
    default SequencedSet<Entry<K, V>> sequencedEntrySet() { return new Turned.Around<>(entrySet(), () -> reversed().entrySet().iterator(), false); }
}
