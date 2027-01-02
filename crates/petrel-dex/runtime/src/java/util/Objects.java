// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

import java.util.function.Supplier;

public final class Objects {
    private Objects() {}

    public static boolean equals(Object a, Object b) { return a == b || a != null && a.equals(b); }
    public static int hashCode(Object object) { return object == null ? 0 : object.hashCode(); }
    public static int hash(Object... all) { return Arrays.hashCode(all); }
    public static String toString(Object object) { return String.valueOf(object); }
    public static String toString(Object object, String or) { return object == null ? or : object.toString(); }
    public static boolean isNull(Object object) { return object == null; }
    public static boolean nonNull(Object object) { return object != null; }
    public static <T> int compare(T a, T b, Comparator<? super T> order) { return a == b ? 0 : order.compare(a, b); }
    public static <T> T requireNonNullElse(T a, T b) { return a != null ? a : requireNonNull(b); }

    public static boolean deepEquals(Object a, Object b) {
        return a == b || a != null && b != null && Arrays.deepEquals(new Object[] {a}, new Object[] {b});
    }

    public static <T> T requireNonNull(T object) {
        if (object == null) throw new NullPointerException();
        return object;
    }

    public static <T> T requireNonNull(T object, String message) {
        if (object == null) throw new NullPointerException(message);
        return object;
    }

    public static <T> T requireNonNull(T object, Supplier<String> message) {
        if (object == null) throw new NullPointerException(message.get());
        return object;
    }

    public static int checkIndex(int index, int length) {
        if (index < 0 || index >= length) {
            throw new IndexOutOfBoundsException("Index " + index + " out of bounds for length " + length);
        }
        return index;
    }
    public static String toIdentityString(Object object) { return requireNonNull(object).getClass().getName() + "@" + Integer.toHexString(System.identityHashCode(object)); }

    public static <T> T requireNonNullElseGet(T object, Supplier<? extends T> other) { return object != null ? object : requireNonNull(requireNonNull(other, "supplier").get(), "supplier.get()"); }

    public static int checkFromToIndex(int from, int to, int length) {
        if (from < 0 || from > to || to > length) throw new IndexOutOfBoundsException("Range [" + from + ", " + to + ") out of bounds for length " + length);
        return from;
    }

    public static int checkFromIndexSize(int from, int size, int length) {
        if ((length | from | size) < 0 || size > length - from) throw new IndexOutOfBoundsException("Range [" + from + ", " + from + " + " + size + ") out of bounds for length " + length);
        return from;
    }

    public static long checkIndex(long index, long length) {
        if (index < 0 || index >= length) throw new IndexOutOfBoundsException("Index " + index + " out of bounds for length " + length);
        return index;
    }

    public static long checkFromToIndex(long from, long to, long length) {
        if (from < 0 || from > to || to > length) throw new IndexOutOfBoundsException("Range [" + from + ", " + to + ") out of bounds for length " + length);
        return from;
    }

    public static long checkFromIndexSize(long from, long size, long length) {
        if ((length | from | size) < 0 || size > length - from) throw new IndexOutOfBoundsException("Range [" + from + ", " + from + " + " + size + ") out of bounds for length " + length);
        return from;
    }
}
