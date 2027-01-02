// SPDX-License-Identifier: GPL-3.0-or-later
package android.media;

import android.graphics.Bitmap;
import java.util.HashMap;

/** What is played, by the old numbers of `MediaMetadataRetriever`. */
public abstract class MediaMetadataEditor {
    public static final int BITMAP_KEY_ARTWORK = 100, RATING_KEY_BY_OTHERS = 101, RATING_KEY_BY_USER = 0x10000001;
    private static final int[] LONGS = {0, 8, 9, 14}, TEXTS = {1, 2, 3, 4, 5, 6, 7, 11, 13, 15};
    private final HashMap<Integer, Object> all = new HashMap<>();
    boolean applied;
    MediaMetadataEditor() {}
    public abstract void apply();
    /** A user can only rate, and nobody does so from outside of an app here. */
    public synchronized void addEditableKey(int key) { open(); }
    public synchronized void removeEditableKeys() { open(); }
    public synchronized void clear() { open(); all.clear(); }
    void take(MediaMetadataEditor from) { all.putAll(from.all); }
    void open() { if (applied) throw new IllegalStateException("Can't edit a previously applied MediaMetadataEditor"); }

    private static Class<?> kind(int key) {
        for (int one : LONGS) if (one == key) return Long.class;
        for (int one : TEXTS) if (one == key) return String.class;
        return key == BITMAP_KEY_ARTWORK ? Bitmap.class : key == RATING_KEY_BY_OTHERS || key == RATING_KEY_BY_USER ? Rating.class : null;
    }

    private static void check(int key, Class<?> type) { if (kind(key) != type) throw new IllegalArgumentException("Invalid type '" + type.getSimpleName() + "' for key " + key); }
    private MediaMetadataEditor put(int key, Class<?> type, Object value) { open(); check(key, type); all.put(key, value); return this; }
    public synchronized MediaMetadataEditor putString(int key, String value) { return put(key, String.class, value); }
    public synchronized MediaMetadataEditor putLong(int key, long value) { return put(key, Long.class, value); }
    public synchronized MediaMetadataEditor putBitmap(int key, Bitmap value) { return put(key, Bitmap.class, value); }

    public synchronized MediaMetadataEditor putObject(int key, Object value) {
        Class<?> type = kind(key);
        if (type == null) throw new IllegalArgumentException("Invalid key " + key);
        if (type == Long.class && value instanceof Number) value = ((Number) value).longValue();
        if (value != null && !type.isInstance(value)) throw new IllegalArgumentException("Not a " + type.getSimpleName() + " for key " + key);
        return put(key, type, value);
    }

    private Object get(int key, Object otherwise) { return all.containsKey(key) ? all.get(key) : otherwise; }
    public synchronized long getLong(int key, long otherwise) { check(key, Long.class); return (long) get(key, otherwise); }
    public synchronized String getString(int key, String otherwise) { check(key, String.class); return (String) get(key, otherwise); }
    public synchronized Bitmap getBitmap(int key, Bitmap otherwise) { check(key, Bitmap.class); return (Bitmap) get(key, otherwise); }
    public synchronized Object getObject(int key, Object otherwise) { if (kind(key) == null) throw new IllegalArgumentException("Invalid key " + key); return get(key, otherwise); }
}
