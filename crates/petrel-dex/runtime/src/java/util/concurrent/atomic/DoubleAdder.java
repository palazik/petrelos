// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent.atomic;

public class DoubleAdder extends Number {
    private double value;

    public DoubleAdder() {}
    public synchronized void add(double x) { value += x; }
    public synchronized double sum() { return value; }
    public synchronized void reset() { value = 0; }

    public synchronized double sumThenReset() {
        double out = value;
        value = 0;
        return out;
    }

    public String toString() { return Double.toString(sum()); }
    public long longValue() { return (long) sum(); }
    public int intValue() { return (int) sum(); }
    public float floatValue() { return (float) sum(); }
    public double doubleValue() { return sum(); }
}
