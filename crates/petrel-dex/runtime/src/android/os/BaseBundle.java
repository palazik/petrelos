// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

import java.util.HashMap;
import java.util.Set;

/** Values by name. */
public class BaseBundle {
    final HashMap<String, Object> map = new HashMap<>();

    BaseBundle() {}

    public int size() { return map.size(); }
    public boolean isEmpty() { return map.isEmpty(); }
    public void clear() { map.clear(); }
    public boolean containsKey(String key) { return map.containsKey(key); }
    public Object get(String key) { return map.get(key); }
    public void remove(String key) { map.remove(key); }
    public Set<String> keySet() { return map.keySet(); }
    public String toString() { return "Bundle[" + map + "]"; }

    public String getString(String key, String or) {
        String value = getString(key);
        return value == null ? or : value;
    }

    public void putString(String key, String value) { map.put(key, value); }
    public String getString(String key) { return map.get(key) instanceof String ? (String) map.get(key) : null; }
    public void putStringArray(String key, String[] value) { map.put(key, value); }
    public String[] getStringArray(String key) { return map.get(key) instanceof String[] ? (String[]) map.get(key) : null; }
    public void putBooleanArray(String key, boolean[] value) { map.put(key, value); }
    public boolean[] getBooleanArray(String key) { return map.get(key) instanceof boolean[] ? (boolean[]) map.get(key) : null; }
    public void putIntArray(String key, int[] value) { map.put(key, value); }
    public int[] getIntArray(String key) { return map.get(key) instanceof int[] ? (int[]) map.get(key) : null; }
    public void putLongArray(String key, long[] value) { map.put(key, value); }
    public long[] getLongArray(String key) { return map.get(key) instanceof long[] ? (long[]) map.get(key) : null; }
    public void putDoubleArray(String key, double[] value) { map.put(key, value); }
    public double[] getDoubleArray(String key) { return map.get(key) instanceof double[] ? (double[]) map.get(key) : null; }

    public void putBoolean(String key, boolean value) { map.put(key, value); }
    public boolean getBoolean(String key) { return getBoolean(key, false); }

    public boolean getBoolean(String key, boolean or) {
        Object value = map.get(key);
        return value instanceof Boolean ? (Boolean) value : or;
    }

    public void putInt(String key, int value) { map.put(key, value); }
    public int getInt(String key) { return getInt(key, 0); }

    public int getInt(String key, int or) {
        Object value = map.get(key);
        return value instanceof Integer ? (Integer) value : or;
    }

    public void putLong(String key, long value) { map.put(key, value); }
    public long getLong(String key) { return getLong(key, 0); }

    public long getLong(String key, long or) {
        Object value = map.get(key);
        return value instanceof Long ? (Long) value : or;
    }

    public void putDouble(String key, double value) { map.put(key, value); }
    public double getDouble(String key) { return getDouble(key, 0); }

    public double getDouble(String key, double or) {
        Object value = map.get(key);
        return value instanceof Double ? (Double) value : or;
    }
}
