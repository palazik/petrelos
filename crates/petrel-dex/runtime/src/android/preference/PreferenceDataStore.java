// SPDX-License-Identifier: GPL-3.0-or-later
package android.preference;

import java.util.Set;

public interface PreferenceDataStore {
    default void putString(String key, String value) { throw new UnsupportedOperationException("Not implemented on this data store"); }
    default void putStringSet(String key, Set<String> values) { throw new UnsupportedOperationException("Not implemented on this data store"); }
    default void putInt(String key, int value) { throw new UnsupportedOperationException("Not implemented on this data store"); }
    default void putLong(String key, long value) { throw new UnsupportedOperationException("Not implemented on this data store"); }
    default void putFloat(String key, float value) { throw new UnsupportedOperationException("Not implemented on this data store"); }
    default void putBoolean(String key, boolean value) { throw new UnsupportedOperationException("Not implemented on this data store"); }
    default String getString(String key, String otherwise) { return otherwise; }
    default Set<String> getStringSet(String key, Set<String> otherwise) { return otherwise; }
    default int getInt(String key, int otherwise) { return otherwise; }
    default long getLong(String key, long otherwise) { return otherwise; }
    default float getFloat(String key, float otherwise) { return otherwise; }
    default boolean getBoolean(String key, boolean otherwise) { return otherwise; }
}
