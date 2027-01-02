// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent.atomic;

import java.util.function.DoubleBinaryOperator;

public class DoubleAccumulator extends Number {
    private final DoubleBinaryOperator how;
    private final double first;
    private double value;

    public DoubleAccumulator(DoubleBinaryOperator how, double first) {
        this.how = how;
        this.first = value = first;
    }

    public synchronized void accumulate(double x) { value = how.applyAsDouble(value, x); }
    public synchronized double get() { return value; }
    public synchronized void reset() { value = first; }

    public synchronized double getThenReset() {
        double out = value;
        value = first;
        return out;
    }

    public String toString() { return Double.toString(get()); }
    public long longValue() { return (long) get(); }
    public int intValue() { return (int) get(); }
    public float floatValue() { return (float) get(); }
    public double doubleValue() { return get(); }
}
