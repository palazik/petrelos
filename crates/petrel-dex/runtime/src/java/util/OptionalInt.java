// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public final class OptionalInt {
    private static final OptionalInt EMPTY = new OptionalInt(false, 0);

    private final boolean present;
    private final int value;

    private OptionalInt(boolean present, int value) {
        this.present = present;
        this.value = value;
    }

    public static OptionalInt empty() { return EMPTY; }
    public static OptionalInt of(int value) { return new OptionalInt(true, value); }
    public boolean isPresent() { return present; }
    public int orElse(int other) { return present ? value : other; }

    public int getAsInt() {
        if (!present) throw new NoSuchElementException("No value present");
        return value;
    }

    public void ifPresent(java.util.function.IntConsumer action) {
        if (present) action.accept(value);
    }

    public String toString() {
        return present ? "OptionalInt[" + value + "]" : "OptionalInt.empty";
    }
    public boolean isEmpty() { return !present; }
    public void ifPresentOrElse(java.util.function.IntConsumer action, Runnable other) { if (present) action.accept(value); else other.run(); }
    public java.util.stream.IntStream stream() { return present ? java.util.stream.IntStream.of(value) : java.util.stream.IntStream.empty(); }
    public int orElseGet(java.util.function.IntSupplier other) { return present ? value : other.getAsInt(); }
    public int orElseThrow() { return getAsInt(); }
    public <X extends Throwable> int orElseThrow(java.util.function.Supplier<? extends X> error) throws X { if (!present) throw error.get(); return value; }
    public boolean equals(Object other) { return other instanceof OptionalInt && ((OptionalInt) other).present == present && ((OptionalInt) other).value == value; }
    public int hashCode() { return present ? value : 0; }
}
