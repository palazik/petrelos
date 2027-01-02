// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public final class OptionalLong {
    private static final OptionalLong EMPTY = new OptionalLong(false, 0);

    private final boolean present;
    private final long value;

    private OptionalLong(boolean present, long value) {
        this.present = present;
        this.value = value;
    }

    public static OptionalLong empty() { return EMPTY; }
    public static OptionalLong of(long value) { return new OptionalLong(true, value); }
    public boolean isPresent() { return present; }
    public long orElse(long other) { return present ? value : other; }

    public long getAsLong() {
        if (!present) throw new NoSuchElementException("No value present");
        return value;
    }

    public void ifPresent(java.util.function.LongConsumer action) {
        if (present) action.accept(value);
    }

    public String toString() {
        return present ? "OptionalLong[" + value + "]" : "OptionalLong.empty";
    }
    public boolean isEmpty() { return !isPresent(); }
    public void ifPresentOrElse(java.util.function.LongConsumer action, Runnable other) { if (isPresent()) action.accept(getAsLong()); else other.run(); }
    public java.util.stream.LongStream stream() { return isPresent() ? java.util.stream.LongStream.of(getAsLong()) : java.util.stream.LongStream.empty(); }
    public long orElseGet(java.util.function.LongSupplier other) { return isPresent() ? getAsLong() : other.getAsLong(); }
    public long orElseThrow() { return getAsLong(); }
    public <X extends Throwable> long orElseThrow(java.util.function.Supplier<? extends X> error) throws X { if (!isPresent()) throw error.get(); return getAsLong(); }
    public boolean equals(Object other) { return other instanceof OptionalLong && ((OptionalLong) other).isPresent() == isPresent() && ((OptionalLong) other).orElse(0) == orElse(0); }
    public int hashCode() { return isPresent() ? Long.hashCode(getAsLong()) : 0; }
}
