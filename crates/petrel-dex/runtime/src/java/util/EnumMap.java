// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

/** A place for every constant of an enum. */
public class EnumMap<K extends Enum<K>, V> extends AbstractMap<K, V> implements java.io.Serializable, Cloneable {
    private static final Object NONE = new Object();
    private final Class<K> type;
    private final K[] keys;
    private Object[] values;
    private int size;

    public EnumMap(Class<K> type) {
        this.type = type;
        keys = type.getEnumConstants();
        values = new Object[keys.length];
        Arrays.fill(values, NONE);
    }

    public EnumMap(EnumMap<K, ? extends V> other) {
        type = other.type;
        keys = other.keys;
        values = other.values.clone();
        size = other.size;
    }

    public EnumMap(Map<K, ? extends V> other) { this(type(other)); putAll(other); }

    private static <K extends Enum<K>> Class<K> type(Map<K, ?> other) {
        if (other instanceof EnumMap) return ((EnumMap<K, ?>) other).type;
        if (other.isEmpty()) throw new IllegalArgumentException("Specified map is empty");
        return other.keySet().iterator().next().getDeclaringClass();
    }

    /** Where a key is, or -1 if it cannot be here. */
    private int place(Object key) { return key instanceof Enum && ((Enum<?>) key).getDeclaringClass() == type ? ((Enum<?>) key).ordinal() : -1; }
    private boolean has(int i) { return i >= 0 && values[i] != NONE; }
    public int size() { return size; }
    public boolean containsKey(Object key) { return has(place(key)); }

    public boolean containsValue(Object value) {
        for (Object one : values) if (one != NONE && Objects.equals(one, value)) return true;
        return false;
    }

    @SuppressWarnings("unchecked") public V get(Object key) {
        int i = place(key);
        return has(i) ? (V) values[i] : null;
    }

    @SuppressWarnings("unchecked") public V put(K key, V value) {
        int i = place(Objects.requireNonNull(key));
        if (i < 0) throw new ClassCastException(key.getClass() + " != " + type);
        Object old = values[i];
        values[i] = value;
        if (old != NONE) return (V) old;
        size++;
        return null;
    }

    @SuppressWarnings("unchecked") public V remove(Object key) {
        int i = place(key);
        if (!has(i)) return null;
        Object old = values[i];
        values[i] = NONE;
        size--;
        return (V) old;
    }

    public void clear() {
        Arrays.fill(values, NONE);
        size = 0;
    }

    private final class Pair extends SimpleEntry<K, V> {
        private final int at;
        @SuppressWarnings("unchecked") Pair(int at) { super(keys[at], (V) values[at]); this.at = at; }

        public V setValue(V value) {
            if (!has(at)) throw new IllegalStateException("Entry was removed");
            values[at] = value;
            return super.setValue(value);
        }
    }

    public Set<Entry<K, V>> entrySet() {
        return new AbstractSet<Entry<K, V>>() {
            public int size() { return size; }
            public void clear() { EnumMap.this.clear(); }
            public boolean contains(Object one) { return one instanceof Entry && containsKey(((Entry<?, ?>) one).getKey()) && Objects.equals(get(((Entry<?, ?>) one).getKey()), ((Entry<?, ?>) one).getValue()); }

            public Iterator<Entry<K, V>> iterator() {
                return new Iterator<Entry<K, V>>() {
                    private int next, last = -1;
                    public boolean hasNext() { while (next < values.length && !has(next)) next++; return next < values.length; }
                    public Entry<K, V> next() { if (!hasNext()) throw new NoSuchElementException(); return new Pair(last = next++); }

                    public void remove() {
                        if (last < 0) throw new IllegalStateException();
                        EnumMap.this.remove(keys[last]);
                        last = -1;
                    }
                };
            }
        };
    }

    public EnumMap<K, V> clone() { return new EnumMap<K, V>(this); }
}
