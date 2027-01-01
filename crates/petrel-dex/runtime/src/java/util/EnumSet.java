// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public class EnumSet<E extends Enum<E>> extends TreeSet<E> {
    private Class<E> type;

    private EnumSet() {}

    public static <E extends Enum<E>> EnumSet<E> noneOf(Class<E> type) {
        EnumSet<E> out = new EnumSet<>();
        out.type = type;
        return out;
    }

    public static <E extends Enum<E>> EnumSet<E> allOf(Class<E> type) {
        return copyOf(Arrays.asList(type.getEnumConstants()));
    }

    public static <E extends Enum<E>> EnumSet<E> copyOf(Collection<E> other) {
        EnumSet<E> out = new EnumSet<>();
        out.addAll(other);
        return out;
    }

    public static <E extends Enum<E>> EnumSet<E> copyOf(EnumSet<E> other) {
        EnumSet<E> out = copyOf((Collection<E>) other);
        out.type = other.type;
        return out;
    }

    public static <E extends Enum<E>> EnumSet<E> complementOf(EnumSet<E> other) {
        EnumSet<E> out = new EnumSet<>();
        out.type = other.type != null ? other.type : other.first().getDeclaringClass();
        for (E item : out.type.getEnumConstants()) {
            if (!other.contains(item)) out.add(item);
        }
        return out;
    }

    public static <E extends Enum<E>> EnumSet<E> of(E first, E... more) {
        EnumSet<E> out = copyOf(Arrays.asList(more));
        out.add(first);
        return out;
    }

    public static <E extends Enum<E>> EnumSet<E> of(E a) { return copyOf(Collections.singleton(a)); }
    public static <E extends Enum<E>> EnumSet<E> of(E a, E b) { return copyOf(List.of(a, b)); }
    public static <E extends Enum<E>> EnumSet<E> of(E a, E b, E c) { return copyOf(List.of(a, b, c)); }
    public static <E extends Enum<E>> EnumSet<E> of(E a, E b, E c, E d) { return copyOf(List.of(a, b, c, d)); }

    public static <E extends Enum<E>> EnumSet<E> range(E from, E to) {
        EnumSet<E> out = new EnumSet<>();
        for (E item : from.getDeclaringClass().getEnumConstants()) {
            if (item.compareTo(from) >= 0 && item.compareTo(to) <= 0) out.add(item);
        }
        return out;
    }

    public EnumSet<E> clone() {
        return copyOf((Collection<E>) this);
    }
}
