// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.WeakHashMap;

/** Settings of an app. They are read once from the store, and written there with every change. */
public final class Settings implements SharedPreferences {
    private static final HashMap<String, Settings> ALL = new HashMap<>();
    /** The kinds of numbers in the store. */
    private static final int TRUTH = 3, INT = 4, LONG = 5, FLOAT = 6;

    private final String group;
    private final HashMap<String, Object> map = new HashMap<>();
    private final WeakHashMap<OnSharedPreferenceChangeListener, Object> listeners = new WeakHashMap<>();

    private Settings(String group) {
        this.group = group;
        for (String key : Host.prefKeys(group)) {
            Object value = read(key);
            if (value != null) map.put(key, value);
        }
    }

    public static Settings of(String group) {
        synchronized (ALL) {
            Settings one = ALL.get(group);
            if (one == null) ALL.put(group, one = new Settings(group));
            return one;
        }
    }

    public static boolean delete(String group) {
        Settings one = of(group);
        one.edit().clear().commit();
        return true;
    }

    private Object read(String key) {
        long number = Host.prefNumber(group, key);
        switch (Host.prefKind(group, key)) {
            // From before the kinds were kept. Who asks says what it is.
            case 0: return new Old(number);
            case 1: return Host.prefTexts(group, key)[0];
            case 2: return new LinkedHashSet<>(Arrays.asList(Host.prefTexts(group, key)));
            case TRUTH: return number != 0;
            case INT: return (int) number;
            case LONG: return number;
            case FLOAT: return Float.intBitsToFloat((int) number);
        }
        return null;
    }

    private static final class Old {
        final long number;

        Old(long number) {
            this.number = number;
        }
    }

    private boolean write(String key, Object value) {
        if (value == null) return Host.setPref(group, key, -1, 0, null);
        if (value instanceof String) return Host.setPref(group, key, 1, 0, new String[] {(String) value});
        if (value instanceof Set) return Host.setPref(group, key, 2, 0, ((Set<String>) value).toArray(new String[0]));
        if (value instanceof Boolean) return Host.setPref(group, key, TRUTH, (Boolean) value ? 1 : 0, null);
        if (value instanceof Integer) return Host.setPref(group, key, INT, (Integer) value, null);
        if (value instanceof Long) return Host.setPref(group, key, LONG, (Long) value, null);
        if (value instanceof Float) return Host.setPref(group, key, FLOAT, Float.floatToRawIntBits((Float) value), null);
        return true;
    }

    private synchronized Object get(String key) { return map.get(key); }

    public synchronized Map<String, ?> getAll() {
        HashMap<String, Object> out = new HashMap<>(map);
        for (Map.Entry<String, Object> one : out.entrySet()) if (one.getValue() instanceof Old) one.setValue((int) ((Old) one.getValue()).number);
        return out;
    }

    public String getString(String key, String or) {
        String value = (String) get(key);
        return value == null ? or : value;
    }

    public Set<String> getStringSet(String key, Set<String> or) {
        Set<String> value = (Set<String>) get(key);
        return value == null ? or : value;
    }

    public int getInt(String key, int or) {
        Object value = get(key);
        return value == null ? or : value instanceof Old ? (int) ((Old) value).number : (Integer) value;
    }

    public long getLong(String key, long or) {
        Object value = get(key);
        return value == null ? or : value instanceof Old ? ((Old) value).number : (Long) value;
    }

    public float getFloat(String key, float or) {
        Object value = get(key);
        return value == null ? or : value instanceof Old ? Float.intBitsToFloat((int) ((Old) value).number) : (Float) value;
    }

    public boolean getBoolean(String key, boolean or) {
        Object value = get(key);
        return value == null ? or : value instanceof Old ? ((Old) value).number != 0 : (Boolean) value;
    }

    public synchronized boolean contains(String key) { return map.containsKey(key); }
    public Editor edit() { return new Change(); }

    public synchronized void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) { listeners.put(listener, map); }
    public synchronized void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) { listeners.remove(listener); }

    private final class Change implements Editor {
        private final HashMap<String, Object> changes = new HashMap<>();
        private boolean clear;

        /** What is set to nothing is removed. */
        private synchronized Editor put(String key, Object value) {
            changes.put(key, value);
            return this;
        }

        public Editor putString(String key, String value) { return put(key, value); }
        public Editor putStringSet(String key, Set<String> values) { return put(key, values == null ? null : new LinkedHashSet<>(values)); }
        public Editor putInt(String key, int value) { return put(key, value); }
        public Editor putLong(String key, long value) { return put(key, value); }
        public Editor putFloat(String key, float value) { return put(key, value); }
        public Editor putBoolean(String key, boolean value) { return put(key, value); }
        public Editor remove(String key) { return put(key, null); }

        public synchronized Editor clear() {
            clear = true;
            return this;
        }

        public void apply() { commit(); }

        public synchronized boolean commit() {
            ArrayList<String> changed = new ArrayList<>();
            ArrayList<OnSharedPreferenceChangeListener> told;
            boolean done = true;
            synchronized (Settings.this) {
                if (clear) {
                    for (String key : new ArrayList<>(map.keySet())) {
                        if (changes.containsKey(key) && changes.get(key) != null) continue;
                        map.remove(key);
                        done &= write(key, null);
                        changed.add(key);
                    }
                }
                clear = false;
                for (Map.Entry<String, Object> one : changes.entrySet()) {
                    String key = one.getKey();
                    Object value = one.getValue();
                    if (Objects.equals(map.get(key), value)) continue;
                    if (value == null) map.remove(key);
                    else map.put(key, value);
                    done &= write(key, value);
                    changed.add(key);
                }
                changes.clear();
                told = new ArrayList<>(listeners.keySet());
            }
            if (!done) Host.problem("No space left for the settings of this app");
            if (changed.isEmpty() || told.isEmpty()) return done;
            Runnable tell = () -> {
                for (String key : changed) for (OnSharedPreferenceChangeListener one : told) if (one != null) one.onSharedPreferenceChanged(Settings.this, key);
            };
            Looper main = Looper.getMainLooper();
            if (main == null || main.isCurrentThread()) tell.run();
            else new Handler(main).post(tell);
            return done;
        }
    }
}
