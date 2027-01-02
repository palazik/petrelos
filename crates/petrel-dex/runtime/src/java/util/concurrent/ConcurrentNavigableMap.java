// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

import java.util.NavigableMap;
import java.util.NavigableSet;

public interface ConcurrentNavigableMap<K, V> extends ConcurrentMap<K, V>, NavigableMap<K, V> {
    NavigableSet<K> keySet();
    NavigableSet<K> navigableKeySet();
    NavigableSet<K> descendingKeySet();
    ConcurrentNavigableMap<K, V> descendingMap();
    ConcurrentNavigableMap<K, V> subMap(K from, boolean with, K to, boolean and);
    ConcurrentNavigableMap<K, V> headMap(K to, boolean and);
    ConcurrentNavigableMap<K, V> tailMap(K from, boolean with);
    ConcurrentNavigableMap<K, V> subMap(K from, K to);
    ConcurrentNavigableMap<K, V> headMap(K to);
    ConcurrentNavigableMap<K, V> tailMap(K from);
}
