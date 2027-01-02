// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

/** A bit for every constant of an enum. */
public class EnumSet<E extends Enum<E>> extends AbstractSet<E> implements Cloneable, java.io.Serializable {
    private final Class<E> type;
    private final E[] all;
    private final long[] bits;

    private EnumSet(Class<E> type, E[] all, long[] bits) {
        this.type = type;
        this.all = all;
        this.bits = bits;
    }

    public static <E extends Enum<E>> EnumSet<E> noneOf(Class<E> type) {
        E[] all = type.getEnumConstants();
        if (all == null) throw new ClassCastException(type + " not an enum");
        return new EnumSet<>(type, all, new long[all.length + 63 >> 6]);
    }

    public static <E extends Enum<E>> EnumSet<E> allOf(Class<E> type) {
        EnumSet<E> out = noneOf(type);
        out.fill(0, out.all.length);
        return out;
    }

    private void fill(int from, int to) { for (int i = from; i < to; i++) bits[i >> 6] |= 1L << i; }

    public static <E extends Enum<E>> EnumSet<E> copyOf(EnumSet<E> other) { return other.clone(); }

    public static <E extends Enum<E>> EnumSet<E> copyOf(Collection<E> other) {
        if (other instanceof EnumSet) return ((EnumSet<E>) other).clone();
        if (other.isEmpty()) throw new IllegalArgumentException("Collection is empty");
        EnumSet<E> out = noneOf(other.iterator().next().getDeclaringClass());
        out.addAll(other);
        return out;
    }

    public static <E extends Enum<E>> EnumSet<E> complementOf(EnumSet<E> other) {
        EnumSet<E> out = allOf(other.type);
        for (int i = 0; i < out.bits.length; i++) out.bits[i] &= ~other.bits[i];
        return out;
    }

    public static <E extends Enum<E>> EnumSet<E> of(E a) { EnumSet<E> out = noneOf(a.getDeclaringClass()); out.add(a); return out; }
    public static <E extends Enum<E>> EnumSet<E> of(E a, E b) { EnumSet<E> out = of(a); out.add(b); return out; }
    public static <E extends Enum<E>> EnumSet<E> of(E a, E b, E c) { EnumSet<E> out = of(a, b); out.add(c); return out; }
    public static <E extends Enum<E>> EnumSet<E> of(E a, E b, E c, E d) { EnumSet<E> out = of(a, b, c); out.add(d); return out; }
    public static <E extends Enum<E>> EnumSet<E> of(E a, E b, E c, E d, E e) { EnumSet<E> out = of(a, b, c, d); out.add(e); return out; }

    @SafeVarargs public static <E extends Enum<E>> EnumSet<E> of(E first, E... more) {
        EnumSet<E> out = of(first);
        for (E one : more) out.add(one);
        return out;
    }

    public static <E extends Enum<E>> EnumSet<E> range(E from, E to) {
        if (from.compareTo(to) > 0) throw new IllegalArgumentException(from + " > " + to);
        EnumSet<E> out = noneOf(from.getDeclaringClass());
        out.fill(from.ordinal(), to.ordinal() + 1);
        return out;
    }

    public int size() {
        int count = 0;
        for (long word : bits) count += Long.bitCount(word);
        return count;
    }

    private int place(Object item) { return item instanceof Enum && ((Enum<?>) item).getDeclaringClass() == type ? ((Enum<?>) item).ordinal() : -1; }
    private boolean has(int i) { return i >= 0 && (bits[i >> 6] & 1L << i) != 0; }
    public boolean contains(Object item) { return has(place(item)); }

    public boolean add(E item) {
        int i = place(Objects.requireNonNull(item));
        if (i < 0) throw new ClassCastException(item.getClass() + " != " + type);
        if (has(i)) return false;
        bits[i >> 6] |= 1L << i;
        return true;
    }

    public boolean remove(Object item) {
        int i = place(item);
        if (!has(i)) return false;
        bits[i >> 6] &= ~(1L << i);
        return true;
    }

    public void clear() { Arrays.fill(bits, 0); }

    public Iterator<E> iterator() {
        return new Iterator<E>() {
            private int next, last = -1;
            public boolean hasNext() { while (next < all.length && !has(next)) next++; return next < all.length; }
            public E next() { if (!hasNext()) throw new NoSuchElementException(); return all[last = next++]; }

            public void remove() {
                if (last < 0) throw new IllegalStateException();
                bits[last >> 6] &= ~(1L << last);
                last = -1;
            }
        };
    }

    public EnumSet<E> clone() { return new EnumSet<>(type, all, bits.clone()); }
}
