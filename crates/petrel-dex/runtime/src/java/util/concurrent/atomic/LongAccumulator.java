// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent.atomic;

import java.util.function.LongBinaryOperator;

public class LongAccumulator extends Number {
    private final LongBinaryOperator how;
    private final long first;
    private long value;

    public LongAccumulator(LongBinaryOperator how, long first) {
        this.how = how;
        this.first = value = first;
    }

    public synchronized void accumulate(long x) { value = how.applyAsLong(value, x); }
    public synchronized long get() { return value; }
    public synchronized void reset() { value = first; }

    public synchronized long getThenReset() {
        long out = value;
        value = first;
        return out;
    }

    public String toString() { return Long.toString(get()); }
    public long longValue() { return get(); }
    public int intValue() { return (int) get(); }
    public float floatValue() { return get(); }
    public double doubleValue() { return get(); }
}
