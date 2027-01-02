// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent.atomic;

public class LongAdder extends Number {
    private long value;

    public LongAdder() {}
    public synchronized void add(long x) { value += x; }
    public void increment() { add(1); }
    public void decrement() { add(-1); }
    public synchronized long sum() { return value; }
    public synchronized void reset() { value = 0; }

    public synchronized long sumThenReset() {
        long out = value;
        value = 0;
        return out;
    }

    public String toString() { return Long.toString(sum()); }
    public long longValue() { return sum(); }
    public int intValue() { return (int) sum(); }
    public float floatValue() { return sum(); }
    public double doubleValue() { return sum(); }
}
