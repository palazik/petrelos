// SPDX-License-Identifier: GPL-3.0-or-later
package android.util;

import java.util.LinkedHashMap;
import java.util.Map;

/** Forgets what was not used for the longest time. */
public class LruCache<K, V> {
    private final LinkedHashMap<K, V> map = new LinkedHashMap<>(0, 0.75f, true);
    private int size, most, hits, misses;

    public LruCache(int most) {
        if (most <= 0) throw new IllegalArgumentException("maxSize <= 0");
        this.most = most;
    }

    protected int sizeOf(K key, V value) { return 1; }
    protected V create(K key) { return null; }
    protected void entryRemoved(boolean evicted, K key, V old, V value) {}

    public final V get(K key) {
        V value = map.get(key);
        if (value != null) {
            hits++;
            return value;
        }
        misses++;
        value = create(key);
        if (value != null) put(key, value);
        return value;
    }

    public final V put(K key, V value) {
        size += sizeOf(key, value);
        V old = map.put(key, value);
        if (old != null) {
            size -= sizeOf(key, old);
            entryRemoved(false, key, old, value);
        }
        trimToSize(most);
        return old;
    }

    public void trimToSize(int most) {
        while (size > most && !map.isEmpty()) {
            Map.Entry<K, V> first = map.entrySet().iterator().next();
            map.remove(first.getKey());
            size -= sizeOf(first.getKey(), first.getValue());
            entryRemoved(true, first.getKey(), first.getValue(), null);
        }
    }

    public final V remove(K key) {
        V old = map.remove(key);
        if (old != null) {
            size -= sizeOf(key, old);
            entryRemoved(false, key, old, null);
        }
        return old;
    }

    public void resize(int most) {
        this.most = most;
        trimToSize(most);
    }

    public final void evictAll() { trimToSize(-1); }
    public final int size() { return size; }
    public final int maxSize() { return most; }
    public final int hitCount() { return hits; }
    public final int missCount() { return misses; }
    public final Map<K, V> snapshot() { return new LinkedHashMap<>(map); }
}
