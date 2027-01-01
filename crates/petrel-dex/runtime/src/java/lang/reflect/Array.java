// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang.reflect;

import petrel.Members;

public final class Array {
    private Array() {}

    public static Object newInstance(Class<?> type, int length) {
        return Members.newArray(type, length);
    }

    public static Object newInstance(Class<?> type, int... lengths) {
        return make(type, lengths, 0);
    }

    private static Object make(Class<?> type, int[] lengths, int depth) {
        Class<?> part = type;
        for (int i = depth + 1; i < lengths.length; i++) part = Members.newArray(part, 0).getClass();
        Object out = Members.newArray(part, lengths[depth]);
        if (depth + 1 < lengths.length) {
            for (int i = 0; i < lengths[depth]; i++) ((Object[]) out)[i] = make(type, lengths, depth + 1);
        }
        return out;
    }

    private static IllegalArgumentException wrong() {
        return new IllegalArgumentException("Argument is not an array");
    }

    public static int getLength(Object array) {
        if (array instanceof Object[]) return ((Object[]) array).length;
        if (array instanceof int[]) return ((int[]) array).length;
        if (array instanceof byte[]) return ((byte[]) array).length;
        if (array instanceof char[]) return ((char[]) array).length;
        if (array instanceof long[]) return ((long[]) array).length;
        if (array instanceof float[]) return ((float[]) array).length;
        if (array instanceof double[]) return ((double[]) array).length;
        if (array instanceof boolean[]) return ((boolean[]) array).length;
        if (array instanceof short[]) return ((short[]) array).length;
        throw wrong();
    }

    public static Object get(Object array, int i) {
        if (array instanceof Object[]) return ((Object[]) array)[i];
        if (array instanceof int[]) return ((int[]) array)[i];
        if (array instanceof byte[]) return ((byte[]) array)[i];
        if (array instanceof char[]) return ((char[]) array)[i];
        if (array instanceof long[]) return ((long[]) array)[i];
        if (array instanceof float[]) return ((float[]) array)[i];
        if (array instanceof double[]) return ((double[]) array)[i];
        if (array instanceof boolean[]) return ((boolean[]) array)[i];
        if (array instanceof short[]) return ((short[]) array)[i];
        throw wrong();
    }

    public static void set(Object array, int i, Object value) {
        if (array instanceof Object[]) ((Object[]) array)[i] = value;
        else if (array instanceof int[]) ((int[]) array)[i] = ((Number) value).intValue();
        else if (array instanceof byte[]) ((byte[]) array)[i] = (Byte) value;
        else if (array instanceof char[]) ((char[]) array)[i] = (Character) value;
        else if (array instanceof long[]) ((long[]) array)[i] = ((Number) value).longValue();
        else if (array instanceof float[]) ((float[]) array)[i] = ((Number) value).floatValue();
        else if (array instanceof double[]) ((double[]) array)[i] = ((Number) value).doubleValue();
        else if (array instanceof boolean[]) ((boolean[]) array)[i] = (Boolean) value;
        else if (array instanceof short[]) ((short[]) array)[i] = (Short) value;
        else throw wrong();
    }

    public static int getInt(Object array, int i) { return ((Number) get(array, i)).intValue(); }
    public static void setInt(Object array, int i, int value) { set(array, i, value); }
}
