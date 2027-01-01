// SPDX-License-Identifier: GPL-3.0-or-later
package android.util;

public abstract class Property<T, V> {
    private final String name;
    private final Class<V> type;

    public Property(Class<V> type, String name) {
        this.type = type;
        this.name = name;
    }

    public static <T, V> Property<T, V> of(Class<T> owner, Class<V> type, String name) {
        final java.lang.reflect.Method get = petrel.Access.getter(owner, name);
        final java.lang.reflect.Method set = petrel.Access.setter(owner, name, type);
        return new Property<T, V>(type, name) {
            public V get(T object) { return (V) petrel.Access.call(get, object); }
            public void set(T object, V value) { petrel.Access.call(set, object, value); }
        };
    }

    public boolean isReadOnly() { return false; }
    public void set(T object, V value) { throw new UnsupportedOperationException("Property " + name + " is read-only"); }
    public abstract V get(T object);
    public String getName() { return name; }
    public Class<V> getType() { return type; }
}
