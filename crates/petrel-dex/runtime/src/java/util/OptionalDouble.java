// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public final class OptionalDouble {
    private static final OptionalDouble EMPTY = new OptionalDouble(false, 0);

    private final boolean present;
    private final double value;

    private OptionalDouble(boolean present, double value) {
        this.present = present;
        this.value = value;
    }

    public static OptionalDouble empty() { return EMPTY; }
    public static OptionalDouble of(double value) { return new OptionalDouble(true, value); }
    public boolean isPresent() { return present; }
    public double orElse(double other) { return present ? value : other; }

    public double getAsDouble() {
        if (!present) throw new NoSuchElementException("No value present");
        return value;
    }

    public void ifPresent(java.util.function.DoubleConsumer action) {
        if (present) action.accept(value);
    }

    public String toString() {
        return present ? "OptionalDouble[" + value + "]" : "OptionalDouble.empty";
    }
    public boolean isEmpty() { return !isPresent(); }
    public void ifPresentOrElse(java.util.function.DoubleConsumer action, Runnable other) { if (isPresent()) action.accept(getAsDouble()); else other.run(); }
    public java.util.stream.DoubleStream stream() { return isPresent() ? java.util.stream.DoubleStream.of(getAsDouble()) : java.util.stream.DoubleStream.empty(); }
    public double orElseGet(java.util.function.DoubleSupplier other) { return isPresent() ? getAsDouble() : other.getAsDouble(); }
    public double orElseThrow() { return getAsDouble(); }
    public <X extends Throwable> double orElseThrow(java.util.function.Supplier<? extends X> error) throws X { if (!isPresent()) throw error.get(); return getAsDouble(); }
    public boolean equals(Object other) { return other instanceof OptionalDouble && ((OptionalDouble) other).isPresent() == isPresent() && Double.compare(((OptionalDouble) other).orElse(0), orElse(0)) == 0; }
    public int hashCode() { return isPresent() ? Double.hashCode(getAsDouble()) : 0; }
}
