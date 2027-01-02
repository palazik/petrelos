// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public class EnumMap<K extends Enum<K>, V> extends TreeMap<K, V> {
    public EnumMap(Class<K> type) {}

    public EnumMap(Map<K, ? extends V> other) {
        putAll(other);
    }

    public EnumMap<K, V> clone() {
        return new EnumMap<>(this);
    }
    @SuppressWarnings("unchecked") public EnumMap(EnumMap<K, ? extends V> other) { this((Map<K, ? extends V>) other); }
}
