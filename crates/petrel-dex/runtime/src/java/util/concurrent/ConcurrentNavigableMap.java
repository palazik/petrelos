// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

public interface ConcurrentNavigableMap<K, V> extends ConcurrentMap<K, V>, java.util.NavigableMap<K, V> {
    java.util.NavigableSet<K> keySet();
}
