// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

import java.util.stream.IntStream;
import java.util.stream.Stream;

public class Arrays {
    private Arrays() {}

    /** An array as a list that keeps its size. */
    private static final class Items<E> extends AbstractList<E> implements RandomAccess, java.io.Serializable {
        private final E[] items;

        Items(E[] items) {
            this.items = Objects.requireNonNull(items);
        }

        public int size() { return items.length; }
        public E get(int index) { return items[index]; }
        public Object[] toArray() { return copyOf(items, items.length, Object[].class); }

        public E set(int index, E item) {
            E old = items[index];
            items[index] = item;
            return old;
        }
    }

    public static <T> List<T> asList(T... items) {
        return new Items<T>(items);
    }

    private static void check(int length, int start, int end) {
        if (start > end) throw new IllegalArgumentException("start > end: " + start + " > " + end);
        if (start < 0 || end > length) {
            throw new ArrayIndexOutOfBoundsException("length=" + length + "; from " + start + " to " + end);
        }
    }

    public static <T> T[] copyOf(T[] from, int length) {
        return (T[]) copyOf(from, length, from.getClass());
    }

    public static <T, U> T[] copyOf(U[] from, int length, Class<? extends T[]> type) {
        T[] out = (T[]) java.lang.reflect.Array.newInstance(type.getComponentType(), length);
        System.arraycopy(from, 0, out, 0, Math.min(from.length, length));
        return out;
    }

    public static <T> T[] copyOfRange(T[] from, int start, int end) {
        return (T[]) copyOfRange(from, start, end, from.getClass());
    }

    public static <T, U> T[] copyOfRange(U[] from, int start, int end, Class<? extends T[]> type) {
        if (start > end) throw new IllegalArgumentException(start + " > " + end);
        T[] out = (T[]) java.lang.reflect.Array.newInstance(type.getComponentType(), end - start);
        System.arraycopy(from, start, out, 0, Math.min(from.length - start, end - start));
        return out;
    }

    public static void sort(Object[] items) {
        sort(items, 0, items.length, null);
    }

    public static void sort(Object[] items, int start, int end) {
        sort(items, start, end, null);
    }

    public static <T> void sort(T[] items, Comparator<? super T> order) {
        sort(items, 0, items.length, order);
    }

    /** Merges longer and longer runs. Equal things stay in their order. */
    public static <T> void sort(T[] items, int start, int end, Comparator<? super T> order) {
        check(items.length, start, end);
        Comparator<Object> by = order == null ? Comparator.petrelNatural() : (Comparator<Object>) order;
        int count = end - start;
        Object[] from = new Object[count], to = new Object[count];
        System.arraycopy(items, start, from, 0, count);
        for (int low = 0; low < count; low += 8) {
            int high = Math.min(low + 8, count);
            for (int i = low + 1; i < high; i++) {
                Object item = from[i];
                int j = i;
                while (j > low && by.compare(from[j - 1], item) > 0) {
                    from[j] = from[j - 1];
                    j--;
                }
                from[j] = item;
            }
        }
        for (int run = 8; run < count; run *= 2) {
            for (int low = 0; low < count; low += run * 2) {
                int middle = Math.min(low + run, count), high = Math.min(low + run * 2, count);
                if (middle == high || by.compare(from[middle - 1], from[middle]) <= 0) {
                    System.arraycopy(from, low, to, low, high - low);
                    continue;
                }
                int i = low, j = middle;
                for (int k = low; k < high; k++) {
                    boolean left = j >= high || i < middle && by.compare(from[i], from[j]) <= 0;
                    to[k] = left ? from[i++] : from[j++];
                }
            }
            Object[] swap = from;
            from = to;
            to = swap;
        }
        System.arraycopy(from, 0, items, start, count);
    }

    @SuppressWarnings({"unchecked", "rawtypes"}) public static int binarySearch(Object[] items, int start, int end, Object key) { return binarySearch(items, start, end, key, (Comparator) Comparator.naturalOrder()); }

    public static <T> int binarySearch(T[] items, int start, int end, T key, Comparator<? super T> order) {
        int at = Collections.binarySearch(asList(items).subList(start, end), key, order);
        return at < 0 ? at - start : at + start;
    }

    public static int binarySearch(Object[] items, Object key) {
        return Collections.binarySearch(asList(items), key, null);
    }

    public static <T> int binarySearch(T[] items, T key, Comparator<? super T> order) {
        return Collections.binarySearch(asList(items), key, order);
    }

    public static boolean equals(Object[] a, Object[] b) {
        if (a == b) return true;
        if (a == null || b == null || a.length != b.length) return false;
        for (int i = 0; i < a.length; i++) if (!Objects.equals(a[i], b[i])) return false;
        return true;
    }

    public static int hashCode(Object[] items) {
        if (items == null) return 0;
        int hash = 1;
        for (Object item : items) hash = 31 * hash + Objects.hashCode(item);
        return hash;
    }

    public static String toString(Object[] items) {
        return items == null ? "null" : asList(items).toString();
    }

    public static void fill(Object[] items, Object value) {
        fill(items, 0, items.length, value);
    }

    public static void fill(Object[] items, int start, int end, Object value) {
        check(items.length, start, end);
        for (int i = start; i < end; i++) items[i] = value;
    }

    public static boolean deepEquals(Object[] a, Object[] b) {
        if (a == b) return true;
        if (a == null || b == null || a.length != b.length) return false;
        for (int i = 0; i < a.length; i++) if (!deep(a[i], b[i])) return false;
        return true;
    }

    private static boolean deep(Object a, Object b) {
        if (a == null || b == null || !a.getClass().isArray()) return Objects.equals(a, b);
        if (a instanceof Object[] && b instanceof Object[]) return deepEquals((Object[]) a, (Object[]) b);
        if (a instanceof int[] && b instanceof int[]) return equals((int[]) a, (int[]) b);
        if (a instanceof long[] && b instanceof long[]) return equals((long[]) a, (long[]) b);
        if (a instanceof short[] && b instanceof short[]) return equals((short[]) a, (short[]) b);
        if (a instanceof byte[] && b instanceof byte[]) return equals((byte[]) a, (byte[]) b);
        if (a instanceof char[] && b instanceof char[]) return equals((char[]) a, (char[]) b);
        if (a instanceof float[] && b instanceof float[]) return equals((float[]) a, (float[]) b);
        if (a instanceof double[] && b instanceof double[]) return equals((double[]) a, (double[]) b);
        if (a instanceof boolean[] && b instanceof boolean[]) return equals((boolean[]) a, (boolean[]) b);
        return false;
    }

    public static int deepHashCode(Object[] items) {
        if (items == null) return 0;
        int hash = 1;
        for (Object item : items) hash = 31 * hash + deepHash(item);
        return hash;
    }

    private static int deepHash(Object item) {
        if (item instanceof Object[]) return deepHashCode((Object[]) item);
        if (item instanceof int[]) return hashCode((int[]) item);
        if (item instanceof long[]) return hashCode((long[]) item);
        if (item instanceof short[]) return hashCode((short[]) item);
        if (item instanceof byte[]) return hashCode((byte[]) item);
        if (item instanceof char[]) return hashCode((char[]) item);
        if (item instanceof float[]) return hashCode((float[]) item);
        if (item instanceof double[]) return hashCode((double[]) item);
        if (item instanceof boolean[]) return hashCode((boolean[]) item);
        return Objects.hashCode(item);
    }

    public static String deepToString(Object[] items) {
        if (items == null) return "null";
        StringBuilder out = new StringBuilder("[");
        for (int i = 0; i < items.length; i++) out.append(i > 0 ? ", " : "").append(deepText(items[i]));
        return out.append(']').toString();
    }

    private static String deepText(Object item) {
        if (item instanceof Object[]) return deepToString((Object[]) item);
        if (item instanceof int[]) return toString((int[]) item);
        if (item instanceof long[]) return toString((long[]) item);
        if (item instanceof short[]) return toString((short[]) item);
        if (item instanceof byte[]) return toString((byte[]) item);
        if (item instanceof char[]) return toString((char[]) item);
        if (item instanceof float[]) return toString((float[]) item);
        if (item instanceof double[]) return toString((double[]) item);
        if (item instanceof boolean[]) return toString((boolean[]) item);
        return String.valueOf(item);
    }

    public static <T> Stream<T> stream(T[] items) {
        return asList(items).stream();
    }

    public static <T> Stream<T> stream(T[] items, int start, int end) {
        return asList(items).subList(start, end).stream();
    }

    public static IntStream stream(int[] items) {
        return IntStream.of(items);
    }

    public static <T> void setAll(T[] items, java.util.function.IntFunction<? extends T> make) {
        for (int i = 0; i < items.length; i++) items[i] = make.apply(i);
    }

    public static int[] copyOf(int[] from, int length) {
        return copyOfRange(from, 0, length);
    }

    public static int[] copyOfRange(int[] from, int start, int end) {
        if (start > end) throw new IllegalArgumentException(start + " > " + end);
        int[] out = new int[end - start];
        System.arraycopy(from, start, out, 0, Math.min(from.length - start, end - start));
        return out;
    }

    public static void fill(int[] items, int value) {
        fill(items, 0, items.length, value);
    }

    /** Fills a little, and then copies more and more of it. */
    public static void fill(int[] items, int start, int end, int value) {
        check(items.length, start, end);
        int done = Math.min(end, start + 8);
        for (int i = start; i < done; i++) items[i] = value;
        while (done < end) {
            int count = Math.min(done - start, end - done);
            System.arraycopy(items, start, items, done, count);
            done += count;
        }
    }

    public static boolean equals(int[] a, int[] b) {
        if (a == b) return true;
        if (a == null || b == null || a.length != b.length) return false;
        for (int i = 0; i < a.length; i++) if (a[i] != b[i]) return false;
        return true;
    }

    public static int hashCode(int[] items) {
        if (items == null) return 0;
        int hash = 1;
        for (int item : items) hash = 31 * hash + Integer.hashCode(item);
        return hash;
    }

    public static String toString(int[] items) {
        if (items == null) return "null";
        StringBuilder out = new StringBuilder("[");
        for (int i = 0; i < items.length; i++) out.append(i > 0 ? ", " : "").append(items[i]);
        return out.append(']').toString();
    }

    public static void sort(int[] items) {
        sort(items, 0, items.length);
    }

    public static void sort(int[] items, int start, int end) {
        check(items.length, start, end);
        petrel.Sort.sort(items, start, end);
    }

    public static int binarySearch(int[] items, int key) {
        return binarySearch(items, 0, items.length, key);
    }

    public static int binarySearch(int[] items, int start, int end, int key) {
        int low = start, high = end - 1;
        while (low <= high) {
            int middle = low + high >>> 1;
            int side = Integer.compare(items[middle], key);
            if (side == 0) return middle;
            if (side < 0) low = middle + 1;
            else high = middle - 1;
        }
        return -low - 1;
    }

    public static long[] copyOf(long[] from, int length) {
        return copyOfRange(from, 0, length);
    }

    public static long[] copyOfRange(long[] from, int start, int end) {
        if (start > end) throw new IllegalArgumentException(start + " > " + end);
        long[] out = new long[end - start];
        System.arraycopy(from, start, out, 0, Math.min(from.length - start, end - start));
        return out;
    }

    public static void fill(long[] items, long value) {
        fill(items, 0, items.length, value);
    }

    /** Fills a little, and then copies more and more of it. */
    public static void fill(long[] items, int start, int end, long value) {
        check(items.length, start, end);
        int done = Math.min(end, start + 8);
        for (int i = start; i < done; i++) items[i] = value;
        while (done < end) {
            int count = Math.min(done - start, end - done);
            System.arraycopy(items, start, items, done, count);
            done += count;
        }
    }

    public static boolean equals(long[] a, long[] b) {
        if (a == b) return true;
        if (a == null || b == null || a.length != b.length) return false;
        for (int i = 0; i < a.length; i++) if (a[i] != b[i]) return false;
        return true;
    }

    public static int hashCode(long[] items) {
        if (items == null) return 0;
        int hash = 1;
        for (long item : items) hash = 31 * hash + Long.hashCode(item);
        return hash;
    }

    public static String toString(long[] items) {
        if (items == null) return "null";
        StringBuilder out = new StringBuilder("[");
        for (int i = 0; i < items.length; i++) out.append(i > 0 ? ", " : "").append(items[i]);
        return out.append(']').toString();
    }

    public static void sort(long[] items) {
        sort(items, 0, items.length);
    }

    public static void sort(long[] items, int start, int end) {
        check(items.length, start, end);
        petrel.Sort.sort(items, start, end);
    }

    public static int binarySearch(long[] items, long key) {
        return binarySearch(items, 0, items.length, key);
    }

    public static int binarySearch(long[] items, int start, int end, long key) {
        int low = start, high = end - 1;
        while (low <= high) {
            int middle = low + high >>> 1;
            int side = Long.compare(items[middle], key);
            if (side == 0) return middle;
            if (side < 0) low = middle + 1;
            else high = middle - 1;
        }
        return -low - 1;
    }

    public static short[] copyOf(short[] from, int length) {
        return copyOfRange(from, 0, length);
    }

    public static short[] copyOfRange(short[] from, int start, int end) {
        if (start > end) throw new IllegalArgumentException(start + " > " + end);
        short[] out = new short[end - start];
        System.arraycopy(from, start, out, 0, Math.min(from.length - start, end - start));
        return out;
    }

    public static void fill(short[] items, short value) {
        fill(items, 0, items.length, value);
    }

    /** Fills a little, and then copies more and more of it. */
    public static void fill(short[] items, int start, int end, short value) {
        check(items.length, start, end);
        int done = Math.min(end, start + 8);
        for (int i = start; i < done; i++) items[i] = value;
        while (done < end) {
            int count = Math.min(done - start, end - done);
            System.arraycopy(items, start, items, done, count);
            done += count;
        }
    }

    public static boolean equals(short[] a, short[] b) {
        if (a == b) return true;
        if (a == null || b == null || a.length != b.length) return false;
        for (int i = 0; i < a.length; i++) if (a[i] != b[i]) return false;
        return true;
    }

    public static int hashCode(short[] items) {
        if (items == null) return 0;
        int hash = 1;
        for (short item : items) hash = 31 * hash + Short.hashCode(item);
        return hash;
    }

    public static String toString(short[] items) {
        if (items == null) return "null";
        StringBuilder out = new StringBuilder("[");
        for (int i = 0; i < items.length; i++) out.append(i > 0 ? ", " : "").append(items[i]);
        return out.append(']').toString();
    }

    public static void sort(short[] items) {
        sort(items, 0, items.length);
    }

    public static void sort(short[] items, int start, int end) {
        check(items.length, start, end);
        petrel.Sort.sort(items, start, end);
    }

    public static int binarySearch(short[] items, short key) {
        return binarySearch(items, 0, items.length, key);
    }

    public static int binarySearch(short[] items, int start, int end, short key) {
        int low = start, high = end - 1;
        while (low <= high) {
            int middle = low + high >>> 1;
            int side = Short.compare(items[middle], key);
            if (side == 0) return middle;
            if (side < 0) low = middle + 1;
            else high = middle - 1;
        }
        return -low - 1;
    }

    public static byte[] copyOf(byte[] from, int length) {
        return copyOfRange(from, 0, length);
    }

    public static byte[] copyOfRange(byte[] from, int start, int end) {
        if (start > end) throw new IllegalArgumentException(start + " > " + end);
        byte[] out = new byte[end - start];
        System.arraycopy(from, start, out, 0, Math.min(from.length - start, end - start));
        return out;
    }

    public static void fill(byte[] items, byte value) {
        fill(items, 0, items.length, value);
    }

    /** Fills a little, and then copies more and more of it. */
    public static void fill(byte[] items, int start, int end, byte value) {
        check(items.length, start, end);
        int done = Math.min(end, start + 8);
        for (int i = start; i < done; i++) items[i] = value;
        while (done < end) {
            int count = Math.min(done - start, end - done);
            System.arraycopy(items, start, items, done, count);
            done += count;
        }
    }

    public static boolean equals(byte[] a, byte[] b) {
        if (a == b) return true;
        if (a == null || b == null || a.length != b.length) return false;
        for (int i = 0; i < a.length; i++) if (a[i] != b[i]) return false;
        return true;
    }

    public static int hashCode(byte[] items) {
        if (items == null) return 0;
        int hash = 1;
        for (byte item : items) hash = 31 * hash + Byte.hashCode(item);
        return hash;
    }

    public static String toString(byte[] items) {
        if (items == null) return "null";
        StringBuilder out = new StringBuilder("[");
        for (int i = 0; i < items.length; i++) out.append(i > 0 ? ", " : "").append(items[i]);
        return out.append(']').toString();
    }

    public static void sort(byte[] items) {
        sort(items, 0, items.length);
    }

    public static void sort(byte[] items, int start, int end) {
        check(items.length, start, end);
        petrel.Sort.sort(items, start, end);
    }

    public static int binarySearch(byte[] items, byte key) {
        return binarySearch(items, 0, items.length, key);
    }

    public static int binarySearch(byte[] items, int start, int end, byte key) {
        int low = start, high = end - 1;
        while (low <= high) {
            int middle = low + high >>> 1;
            int side = Byte.compare(items[middle], key);
            if (side == 0) return middle;
            if (side < 0) low = middle + 1;
            else high = middle - 1;
        }
        return -low - 1;
    }

    public static char[] copyOf(char[] from, int length) {
        return copyOfRange(from, 0, length);
    }

    public static char[] copyOfRange(char[] from, int start, int end) {
        if (start > end) throw new IllegalArgumentException(start + " > " + end);
        char[] out = new char[end - start];
        System.arraycopy(from, start, out, 0, Math.min(from.length - start, end - start));
        return out;
    }

    public static void fill(char[] items, char value) {
        fill(items, 0, items.length, value);
    }

    /** Fills a little, and then copies more and more of it. */
    public static void fill(char[] items, int start, int end, char value) {
        check(items.length, start, end);
        int done = Math.min(end, start + 8);
        for (int i = start; i < done; i++) items[i] = value;
        while (done < end) {
            int count = Math.min(done - start, end - done);
            System.arraycopy(items, start, items, done, count);
            done += count;
        }
    }

    public static boolean equals(char[] a, char[] b) {
        if (a == b) return true;
        if (a == null || b == null || a.length != b.length) return false;
        for (int i = 0; i < a.length; i++) if (a[i] != b[i]) return false;
        return true;
    }

    public static int hashCode(char[] items) {
        if (items == null) return 0;
        int hash = 1;
        for (char item : items) hash = 31 * hash + Character.hashCode(item);
        return hash;
    }

    public static String toString(char[] items) {
        if (items == null) return "null";
        StringBuilder out = new StringBuilder("[");
        for (int i = 0; i < items.length; i++) out.append(i > 0 ? ", " : "").append(items[i]);
        return out.append(']').toString();
    }

    public static void sort(char[] items) {
        sort(items, 0, items.length);
    }

    public static void sort(char[] items, int start, int end) {
        check(items.length, start, end);
        petrel.Sort.sort(items, start, end);
    }

    public static int binarySearch(char[] items, char key) {
        return binarySearch(items, 0, items.length, key);
    }

    public static int binarySearch(char[] items, int start, int end, char key) {
        int low = start, high = end - 1;
        while (low <= high) {
            int middle = low + high >>> 1;
            int side = Character.compare(items[middle], key);
            if (side == 0) return middle;
            if (side < 0) low = middle + 1;
            else high = middle - 1;
        }
        return -low - 1;
    }

    public static float[] copyOf(float[] from, int length) {
        return copyOfRange(from, 0, length);
    }

    public static float[] copyOfRange(float[] from, int start, int end) {
        if (start > end) throw new IllegalArgumentException(start + " > " + end);
        float[] out = new float[end - start];
        System.arraycopy(from, start, out, 0, Math.min(from.length - start, end - start));
        return out;
    }

    public static void fill(float[] items, float value) {
        fill(items, 0, items.length, value);
    }

    /** Fills a little, and then copies more and more of it. */
    public static void fill(float[] items, int start, int end, float value) {
        check(items.length, start, end);
        int done = Math.min(end, start + 8);
        for (int i = start; i < done; i++) items[i] = value;
        while (done < end) {
            int count = Math.min(done - start, end - done);
            System.arraycopy(items, start, items, done, count);
            done += count;
        }
    }

    public static boolean equals(float[] a, float[] b) {
        if (a == b) return true;
        if (a == null || b == null || a.length != b.length) return false;
        for (int i = 0; i < a.length; i++) if (Float.compare(a[i], b[i]) != 0) return false;
        return true;
    }

    public static int hashCode(float[] items) {
        if (items == null) return 0;
        int hash = 1;
        for (float item : items) hash = 31 * hash + Float.hashCode(item);
        return hash;
    }

    public static String toString(float[] items) {
        if (items == null) return "null";
        StringBuilder out = new StringBuilder("[");
        for (int i = 0; i < items.length; i++) out.append(i > 0 ? ", " : "").append(items[i]);
        return out.append(']').toString();
    }

    public static void sort(float[] items) {
        sort(items, 0, items.length);
    }

    public static void sort(float[] items, int start, int end) {
        check(items.length, start, end);
        petrel.Sort.sort(items, start, end);
    }

    public static int binarySearch(float[] items, float key) {
        return binarySearch(items, 0, items.length, key);
    }

    public static int binarySearch(float[] items, int start, int end, float key) {
        int low = start, high = end - 1;
        while (low <= high) {
            int middle = low + high >>> 1;
            int side = Float.compare(items[middle], key);
            if (side == 0) return middle;
            if (side < 0) low = middle + 1;
            else high = middle - 1;
        }
        return -low - 1;
    }

    public static double[] copyOf(double[] from, int length) {
        return copyOfRange(from, 0, length);
    }

    public static double[] copyOfRange(double[] from, int start, int end) {
        if (start > end) throw new IllegalArgumentException(start + " > " + end);
        double[] out = new double[end - start];
        System.arraycopy(from, start, out, 0, Math.min(from.length - start, end - start));
        return out;
    }

    public static void fill(double[] items, double value) {
        fill(items, 0, items.length, value);
    }

    /** Fills a little, and then copies more and more of it. */
    public static void fill(double[] items, int start, int end, double value) {
        check(items.length, start, end);
        int done = Math.min(end, start + 8);
        for (int i = start; i < done; i++) items[i] = value;
        while (done < end) {
            int count = Math.min(done - start, end - done);
            System.arraycopy(items, start, items, done, count);
            done += count;
        }
    }

    public static boolean equals(double[] a, double[] b) {
        if (a == b) return true;
        if (a == null || b == null || a.length != b.length) return false;
        for (int i = 0; i < a.length; i++) if (Double.compare(a[i], b[i]) != 0) return false;
        return true;
    }

    public static int hashCode(double[] items) {
        if (items == null) return 0;
        int hash = 1;
        for (double item : items) hash = 31 * hash + Double.hashCode(item);
        return hash;
    }

    public static String toString(double[] items) {
        if (items == null) return "null";
        StringBuilder out = new StringBuilder("[");
        for (int i = 0; i < items.length; i++) out.append(i > 0 ? ", " : "").append(items[i]);
        return out.append(']').toString();
    }

    public static void sort(double[] items) {
        sort(items, 0, items.length);
    }

    public static void sort(double[] items, int start, int end) {
        check(items.length, start, end);
        petrel.Sort.sort(items, start, end);
    }

    public static int binarySearch(double[] items, double key) {
        return binarySearch(items, 0, items.length, key);
    }

    public static int binarySearch(double[] items, int start, int end, double key) {
        int low = start, high = end - 1;
        while (low <= high) {
            int middle = low + high >>> 1;
            int side = Double.compare(items[middle], key);
            if (side == 0) return middle;
            if (side < 0) low = middle + 1;
            else high = middle - 1;
        }
        return -low - 1;
    }

    public static boolean[] copyOf(boolean[] from, int length) {
        return copyOfRange(from, 0, length);
    }

    public static boolean[] copyOfRange(boolean[] from, int start, int end) {
        if (start > end) throw new IllegalArgumentException(start + " > " + end);
        boolean[] out = new boolean[end - start];
        System.arraycopy(from, start, out, 0, Math.min(from.length - start, end - start));
        return out;
    }

    public static void fill(boolean[] items, boolean value) {
        fill(items, 0, items.length, value);
    }

    /** Fills a little, and then copies more and more of it. */
    public static void fill(boolean[] items, int start, int end, boolean value) {
        check(items.length, start, end);
        int done = Math.min(end, start + 8);
        for (int i = start; i < done; i++) items[i] = value;
        while (done < end) {
            int count = Math.min(done - start, end - done);
            System.arraycopy(items, start, items, done, count);
            done += count;
        }
    }

    public static boolean equals(boolean[] a, boolean[] b) {
        if (a == b) return true;
        if (a == null || b == null || a.length != b.length) return false;
        for (int i = 0; i < a.length; i++) if (a[i] != b[i]) return false;
        return true;
    }

    public static int hashCode(boolean[] items) {
        if (items == null) return 0;
        int hash = 1;
        for (boolean item : items) hash = 31 * hash + Boolean.hashCode(item);
        return hash;
    }

    public static String toString(boolean[] items) {
        if (items == null) return "null";
        StringBuilder out = new StringBuilder("[");
        for (int i = 0; i < items.length; i++) out.append(i > 0 ? ", " : "").append(items[i]);
        return out.append(']').toString();
    }
    public static void parallelSort(byte[] all) { sort(all); }
    public static void parallelSort(byte[] all, int from, int to) { sort(all, from, to); }
    public static void parallelSort(char[] all) { sort(all); }
    public static void parallelSort(char[] all, int from, int to) { sort(all, from, to); }
    public static void parallelSort(short[] all) { sort(all); }
    public static void parallelSort(short[] all, int from, int to) { sort(all, from, to); }
    public static void parallelSort(int[] all) { sort(all); }
    public static void parallelSort(int[] all, int from, int to) { sort(all, from, to); }
    public static void parallelSort(long[] all) { sort(all); }
    public static void parallelSort(long[] all, int from, int to) { sort(all, from, to); }
    public static void parallelSort(float[] all) { sort(all); }
    public static void parallelSort(float[] all, int from, int to) { sort(all, from, to); }
    public static void parallelSort(double[] all) { sort(all); }
    public static void parallelSort(double[] all, int from, int to) { sort(all, from, to); }
    public static <T extends Comparable<? super T>> void parallelSort(T[] all) { sort(all); }
    public static <T extends Comparable<? super T>> void parallelSort(T[] all, int from, int to) { sort(all, from, to); }
    public static <T> void parallelSort(T[] all, Comparator<? super T> order) { sort(all, order); }
    public static <T> void parallelSort(T[] all, int from, int to, Comparator<? super T> order) { sort(all, from, to, order); }
    public static <T> void parallelPrefix(T[] all, java.util.function.BinaryOperator<T> f) { parallelPrefix(all, 0, all.length, f); }
    public static <T> void parallelPrefix(T[] all, int from, int to, java.util.function.BinaryOperator<T> f) { Objects.requireNonNull(f); Objects.checkFromToIndex(from, to, all.length); for (int i = from + 1; i < to; i++) all[i] = f.apply(all[i - 1], all[i]); }
    public static void parallelPrefix(int[] all, java.util.function.IntBinaryOperator f) { parallelPrefix(all, 0, all.length, f); }
    public static void parallelPrefix(int[] all, int from, int to, java.util.function.IntBinaryOperator f) { Objects.requireNonNull(f); Objects.checkFromToIndex(from, to, all.length); for (int i = from + 1; i < to; i++) all[i] = f.applyAsInt(all[i - 1], all[i]); }
    public static void parallelPrefix(long[] all, java.util.function.LongBinaryOperator f) { parallelPrefix(all, 0, all.length, f); }
    public static void parallelPrefix(long[] all, int from, int to, java.util.function.LongBinaryOperator f) { Objects.requireNonNull(f); Objects.checkFromToIndex(from, to, all.length); for (int i = from + 1; i < to; i++) all[i] = f.applyAsLong(all[i - 1], all[i]); }
    public static void parallelPrefix(double[] all, java.util.function.DoubleBinaryOperator f) { parallelPrefix(all, 0, all.length, f); }
    public static void parallelPrefix(double[] all, int from, int to, java.util.function.DoubleBinaryOperator f) { Objects.requireNonNull(f); Objects.checkFromToIndex(from, to, all.length); for (int i = from + 1; i < to; i++) all[i] = f.applyAsDouble(all[i - 1], all[i]); }
    public static <T> Spliterator<T> spliterator(T[] all) { return Spliterators.spliterator(all, Spliterator.ORDERED | Spliterator.IMMUTABLE); }
    public static <T> Spliterator<T> spliterator(T[] all, int from, int to) { return Spliterators.spliterator(all, from, to, Spliterator.ORDERED | Spliterator.IMMUTABLE); }
    public static Spliterator.OfInt spliterator(int[] all) { return spliterator(all, 0, all.length); }
    public static Spliterator.OfInt spliterator(int[] all, int from, int to) { return Spliterators.spliterator(all, from, to, Spliterator.ORDERED | Spliterator.IMMUTABLE); }
    public static Spliterator.OfLong spliterator(long[] all) { return spliterator(all, 0, all.length); }
    public static Spliterator.OfLong spliterator(long[] all, int from, int to) { return Spliterators.spliterator(all, from, to, Spliterator.ORDERED | Spliterator.IMMUTABLE); }
    public static Spliterator.OfDouble spliterator(double[] all) { return spliterator(all, 0, all.length); }
    public static Spliterator.OfDouble spliterator(double[] all, int from, int to) { return Spliterators.spliterator(all, from, to, Spliterator.ORDERED | Spliterator.IMMUTABLE); }


    private static int differ(boolean[] a, int from, boolean[] b, int start, int count) {
        for (int i = 0; i < count; i++) if (a[from + i] != b[start + i]) return i;
        return -1;
    }

    public static int mismatch(boolean[] a, boolean[] b) { return a == b && a != null ? -1 : mismatch(a, 0, a.length, b, 0, b.length); }
    public static int mismatch(boolean[] a, int from, int to, boolean[] b, int start, int end) { check(a.length, from, to); check(b.length, start, end); return rest(differ(a, from, b, start, Math.min(to - from, end - start)), to - from, end - start); }
    public static boolean equals(boolean[] a, int from, int to, boolean[] b, int start, int end) { check(a.length, from, to); check(b.length, start, end); return to - from == end - start && differ(a, from, b, start, to - from) < 0; }
    public static int compare(boolean[] a, boolean[] b) { return a == b ? 0 : a == null ? -1 : b == null ? 1 : compare(a, 0, a.length, b, 0, b.length); }

    public static int compare(boolean[] a, int from, int to, boolean[] b, int start, int end) {
        check(a.length, from, to);
        check(b.length, start, end);
        int i = differ(a, from, b, start, Math.min(to - from, end - start));
        return i < 0 ? (to - from) - (end - start) : Boolean.compare(a[from + i], b[start + i]);
    }

    private static int differ(byte[] a, int from, byte[] b, int start, int count) {
        for (int i = 0; i < count; i++) if (a[from + i] != b[start + i]) return i;
        return -1;
    }

    public static int mismatch(byte[] a, byte[] b) { return a == b && a != null ? -1 : mismatch(a, 0, a.length, b, 0, b.length); }
    public static int mismatch(byte[] a, int from, int to, byte[] b, int start, int end) { check(a.length, from, to); check(b.length, start, end); return rest(differ(a, from, b, start, Math.min(to - from, end - start)), to - from, end - start); }
    public static boolean equals(byte[] a, int from, int to, byte[] b, int start, int end) { check(a.length, from, to); check(b.length, start, end); return to - from == end - start && differ(a, from, b, start, to - from) < 0; }
    public static int compare(byte[] a, byte[] b) { return a == b ? 0 : a == null ? -1 : b == null ? 1 : compare(a, 0, a.length, b, 0, b.length); }

    public static int compare(byte[] a, int from, int to, byte[] b, int start, int end) {
        check(a.length, from, to);
        check(b.length, start, end);
        int i = differ(a, from, b, start, Math.min(to - from, end - start));
        return i < 0 ? (to - from) - (end - start) : Byte.compare(a[from + i], b[start + i]);
    }

    public static int compareUnsigned(byte[] a, byte[] b) { return a == b ? 0 : a == null ? -1 : b == null ? 1 : compareUnsigned(a, 0, a.length, b, 0, b.length); }

    public static int compareUnsigned(byte[] a, int from, int to, byte[] b, int start, int end) {
        check(a.length, from, to);
        check(b.length, start, end);
        int i = differ(a, from, b, start, Math.min(to - from, end - start));
        return i < 0 ? (to - from) - (end - start) : Byte.compareUnsigned(a[from + i], b[start + i]);
    }

    private static int differ(char[] a, int from, char[] b, int start, int count) {
        for (int i = 0; i < count; i++) if (a[from + i] != b[start + i]) return i;
        return -1;
    }

    public static int mismatch(char[] a, char[] b) { return a == b && a != null ? -1 : mismatch(a, 0, a.length, b, 0, b.length); }
    public static int mismatch(char[] a, int from, int to, char[] b, int start, int end) { check(a.length, from, to); check(b.length, start, end); return rest(differ(a, from, b, start, Math.min(to - from, end - start)), to - from, end - start); }
    public static boolean equals(char[] a, int from, int to, char[] b, int start, int end) { check(a.length, from, to); check(b.length, start, end); return to - from == end - start && differ(a, from, b, start, to - from) < 0; }
    public static int compare(char[] a, char[] b) { return a == b ? 0 : a == null ? -1 : b == null ? 1 : compare(a, 0, a.length, b, 0, b.length); }

    public static int compare(char[] a, int from, int to, char[] b, int start, int end) {
        check(a.length, from, to);
        check(b.length, start, end);
        int i = differ(a, from, b, start, Math.min(to - from, end - start));
        return i < 0 ? (to - from) - (end - start) : Character.compare(a[from + i], b[start + i]);
    }

    private static int differ(short[] a, int from, short[] b, int start, int count) {
        for (int i = 0; i < count; i++) if (a[from + i] != b[start + i]) return i;
        return -1;
    }

    public static int mismatch(short[] a, short[] b) { return a == b && a != null ? -1 : mismatch(a, 0, a.length, b, 0, b.length); }
    public static int mismatch(short[] a, int from, int to, short[] b, int start, int end) { check(a.length, from, to); check(b.length, start, end); return rest(differ(a, from, b, start, Math.min(to - from, end - start)), to - from, end - start); }
    public static boolean equals(short[] a, int from, int to, short[] b, int start, int end) { check(a.length, from, to); check(b.length, start, end); return to - from == end - start && differ(a, from, b, start, to - from) < 0; }
    public static int compare(short[] a, short[] b) { return a == b ? 0 : a == null ? -1 : b == null ? 1 : compare(a, 0, a.length, b, 0, b.length); }

    public static int compare(short[] a, int from, int to, short[] b, int start, int end) {
        check(a.length, from, to);
        check(b.length, start, end);
        int i = differ(a, from, b, start, Math.min(to - from, end - start));
        return i < 0 ? (to - from) - (end - start) : Short.compare(a[from + i], b[start + i]);
    }

    public static int compareUnsigned(short[] a, short[] b) { return a == b ? 0 : a == null ? -1 : b == null ? 1 : compareUnsigned(a, 0, a.length, b, 0, b.length); }

    public static int compareUnsigned(short[] a, int from, int to, short[] b, int start, int end) {
        check(a.length, from, to);
        check(b.length, start, end);
        int i = differ(a, from, b, start, Math.min(to - from, end - start));
        return i < 0 ? (to - from) - (end - start) : Short.compareUnsigned(a[from + i], b[start + i]);
    }

    private static int differ(int[] a, int from, int[] b, int start, int count) {
        for (int i = 0; i < count; i++) if (a[from + i] != b[start + i]) return i;
        return -1;
    }

    public static int mismatch(int[] a, int[] b) { return a == b && a != null ? -1 : mismatch(a, 0, a.length, b, 0, b.length); }
    public static int mismatch(int[] a, int from, int to, int[] b, int start, int end) { check(a.length, from, to); check(b.length, start, end); return rest(differ(a, from, b, start, Math.min(to - from, end - start)), to - from, end - start); }
    public static boolean equals(int[] a, int from, int to, int[] b, int start, int end) { check(a.length, from, to); check(b.length, start, end); return to - from == end - start && differ(a, from, b, start, to - from) < 0; }
    public static int compare(int[] a, int[] b) { return a == b ? 0 : a == null ? -1 : b == null ? 1 : compare(a, 0, a.length, b, 0, b.length); }

    public static int compare(int[] a, int from, int to, int[] b, int start, int end) {
        check(a.length, from, to);
        check(b.length, start, end);
        int i = differ(a, from, b, start, Math.min(to - from, end - start));
        return i < 0 ? (to - from) - (end - start) : Integer.compare(a[from + i], b[start + i]);
    }

    public static int compareUnsigned(int[] a, int[] b) { return a == b ? 0 : a == null ? -1 : b == null ? 1 : compareUnsigned(a, 0, a.length, b, 0, b.length); }

    public static int compareUnsigned(int[] a, int from, int to, int[] b, int start, int end) {
        check(a.length, from, to);
        check(b.length, start, end);
        int i = differ(a, from, b, start, Math.min(to - from, end - start));
        return i < 0 ? (to - from) - (end - start) : Integer.compareUnsigned(a[from + i], b[start + i]);
    }

    private static int differ(long[] a, int from, long[] b, int start, int count) {
        for (int i = 0; i < count; i++) if (a[from + i] != b[start + i]) return i;
        return -1;
    }

    public static int mismatch(long[] a, long[] b) { return a == b && a != null ? -1 : mismatch(a, 0, a.length, b, 0, b.length); }
    public static int mismatch(long[] a, int from, int to, long[] b, int start, int end) { check(a.length, from, to); check(b.length, start, end); return rest(differ(a, from, b, start, Math.min(to - from, end - start)), to - from, end - start); }
    public static boolean equals(long[] a, int from, int to, long[] b, int start, int end) { check(a.length, from, to); check(b.length, start, end); return to - from == end - start && differ(a, from, b, start, to - from) < 0; }
    public static int compare(long[] a, long[] b) { return a == b ? 0 : a == null ? -1 : b == null ? 1 : compare(a, 0, a.length, b, 0, b.length); }

    public static int compare(long[] a, int from, int to, long[] b, int start, int end) {
        check(a.length, from, to);
        check(b.length, start, end);
        int i = differ(a, from, b, start, Math.min(to - from, end - start));
        return i < 0 ? (to - from) - (end - start) : Long.compare(a[from + i], b[start + i]);
    }

    public static int compareUnsigned(long[] a, long[] b) { return a == b ? 0 : a == null ? -1 : b == null ? 1 : compareUnsigned(a, 0, a.length, b, 0, b.length); }

    public static int compareUnsigned(long[] a, int from, int to, long[] b, int start, int end) {
        check(a.length, from, to);
        check(b.length, start, end);
        int i = differ(a, from, b, start, Math.min(to - from, end - start));
        return i < 0 ? (to - from) - (end - start) : Long.compareUnsigned(a[from + i], b[start + i]);
    }

    private static int differ(float[] a, int from, float[] b, int start, int count) {
        for (int i = 0; i < count; i++) if (Float.compare(a[from + i], b[start + i]) != 0) return i;
        return -1;
    }

    public static int mismatch(float[] a, float[] b) { return a == b && a != null ? -1 : mismatch(a, 0, a.length, b, 0, b.length); }
    public static int mismatch(float[] a, int from, int to, float[] b, int start, int end) { check(a.length, from, to); check(b.length, start, end); return rest(differ(a, from, b, start, Math.min(to - from, end - start)), to - from, end - start); }
    public static boolean equals(float[] a, int from, int to, float[] b, int start, int end) { check(a.length, from, to); check(b.length, start, end); return to - from == end - start && differ(a, from, b, start, to - from) < 0; }
    public static int compare(float[] a, float[] b) { return a == b ? 0 : a == null ? -1 : b == null ? 1 : compare(a, 0, a.length, b, 0, b.length); }

    public static int compare(float[] a, int from, int to, float[] b, int start, int end) {
        check(a.length, from, to);
        check(b.length, start, end);
        int i = differ(a, from, b, start, Math.min(to - from, end - start));
        return i < 0 ? (to - from) - (end - start) : Float.compare(a[from + i], b[start + i]);
    }

    private static int differ(double[] a, int from, double[] b, int start, int count) {
        for (int i = 0; i < count; i++) if (Double.compare(a[from + i], b[start + i]) != 0) return i;
        return -1;
    }

    public static int mismatch(double[] a, double[] b) { return a == b && a != null ? -1 : mismatch(a, 0, a.length, b, 0, b.length); }
    public static int mismatch(double[] a, int from, int to, double[] b, int start, int end) { check(a.length, from, to); check(b.length, start, end); return rest(differ(a, from, b, start, Math.min(to - from, end - start)), to - from, end - start); }
    public static boolean equals(double[] a, int from, int to, double[] b, int start, int end) { check(a.length, from, to); check(b.length, start, end); return to - from == end - start && differ(a, from, b, start, to - from) < 0; }
    public static int compare(double[] a, double[] b) { return a == b ? 0 : a == null ? -1 : b == null ? 1 : compare(a, 0, a.length, b, 0, b.length); }

    public static int compare(double[] a, int from, int to, double[] b, int start, int end) {
        check(a.length, from, to);
        check(b.length, start, end);
        int i = differ(a, from, b, start, Math.min(to - from, end - start));
        return i < 0 ? (to - from) - (end - start) : Double.compare(a[from + i], b[start + i]);
    }

    /** Where two lists differ, if one may be longer. */
    private static int rest(int found, int a, int b) { return found < 0 && a != b ? Math.min(a, b) : found; }

    private static <T> int differ(T[] a, int from, T[] b, int start, int count, Comparator<? super T> order) {
        for (int i = 0; i < count; i++) if (order == null ? !Objects.equals(a[from + i], b[start + i]) : a[from + i] != b[start + i] && order.compare(a[from + i], b[start + i]) != 0) return i;
        return -1;
    }

    public static int mismatch(Object[] a, Object[] b) { return mismatch(a, 0, a.length, b, 0, b.length); }
    public static int mismatch(Object[] a, int from, int to, Object[] b, int start, int end) { check(a.length, from, to); check(b.length, start, end); return rest(differ(a, from, b, start, Math.min(to - from, end - start), null), to - from, end - start); }
    public static <T> int mismatch(T[] a, T[] b, Comparator<? super T> order) { return mismatch(a, 0, a.length, b, 0, b.length, order); }
    public static <T> int mismatch(T[] a, int from, int to, T[] b, int start, int end, Comparator<? super T> order) { Objects.requireNonNull(order); check(a.length, from, to); check(b.length, start, end); return rest(differ(a, from, b, start, Math.min(to - from, end - start), order), to - from, end - start); }
    public static boolean equals(Object[] a, int from, int to, Object[] b, int start, int end) { check(a.length, from, to); check(b.length, start, end); return to - from == end - start && differ(a, from, b, start, to - from, null) < 0; }
    public static <T> boolean equals(T[] a, T[] b, Comparator<? super T> order) { Objects.requireNonNull(order); return a == b || a != null && b != null && a.length == b.length && differ(a, 0, b, 0, a.length, order) < 0; }
    public static <T> boolean equals(T[] a, int from, int to, T[] b, int start, int end, Comparator<? super T> order) { Objects.requireNonNull(order); check(a.length, from, to); check(b.length, start, end); return to - from == end - start && differ(a, from, b, start, to - from, order) < 0; }
    public static <T extends Comparable<? super T>> int compare(T[] a, T[] b) { return a == b ? 0 : a == null ? -1 : b == null ? 1 : compare(a, 0, a.length, b, 0, b.length); }

    /** Nothing at all comes before everything else. */
    public static <T extends Comparable<? super T>> int compare(T[] a, int from, int to, T[] b, int start, int end) {
        return compare(a, from, to, b, start, end, (x, y) -> x == null ? -1 : y == null ? 1 : x.compareTo(y));
    }

    public static <T> int compare(T[] a, T[] b, Comparator<? super T> order) { Objects.requireNonNull(order); return a == b ? 0 : a == null ? -1 : b == null ? 1 : compare(a, 0, a.length, b, 0, b.length, order); }

    public static <T> int compare(T[] a, int from, int to, T[] b, int start, int end, Comparator<? super T> order) {
        Objects.requireNonNull(order);
        check(a.length, from, to);
        check(b.length, start, end);
        int i = differ(a, from, b, start, Math.min(to - from, end - start), order);
        return i < 0 ? (to - from) - (end - start) : order.compare(a[from + i], b[start + i]);
    }

    public static IntStream stream(int[] all, int from, int to) { return IntStream.petrelOf(java.util.Spliterators.iterator(spliterator(all, from, to))); }
    public static java.util.stream.LongStream stream(long[] all) { return stream(all, 0, all.length); }
    public static java.util.stream.LongStream stream(long[] all, int from, int to) { return java.util.stream.LongStream.petrelOf(java.util.Spliterators.iterator(spliterator(all, from, to))); }
    public static java.util.stream.DoubleStream stream(double[] all) { return stream(all, 0, all.length); }
    public static java.util.stream.DoubleStream stream(double[] all, int from, int to) { return java.util.stream.DoubleStream.petrelOf(java.util.Spliterators.iterator(spliterator(all, from, to))); }
    public static void setAll(int[] all, java.util.function.IntUnaryOperator make) { Objects.requireNonNull(make); for (int i = 0; i < all.length; i++) all[i] = make.applyAsInt(i); }
    public static void setAll(long[] all, java.util.function.IntToLongFunction make) { Objects.requireNonNull(make); for (int i = 0; i < all.length; i++) all[i] = make.applyAsLong(i); }
    public static void setAll(double[] all, java.util.function.IntToDoubleFunction make) { Objects.requireNonNull(make); for (int i = 0; i < all.length; i++) all[i] = make.applyAsDouble(i); }
    public static <T> void parallelSetAll(T[] all, java.util.function.IntFunction<? extends T> make) { setAll(all, make); }
    public static void parallelSetAll(int[] all, java.util.function.IntUnaryOperator make) { setAll(all, make); }
    public static void parallelSetAll(long[] all, java.util.function.IntToLongFunction make) { setAll(all, make); }
    public static void parallelSetAll(double[] all, java.util.function.IntToDoubleFunction make) { setAll(all, make); }
}
