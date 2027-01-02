// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

import java.util.function.DoubleConsumer;

public class DoubleSummaryStatistics implements DoubleConsumer {
    private long count;
    /** The sum, what was lost in it by rounding, and the sum without any care, for infinite ones. */
    private double sum, lost, plain;
    private double min = Double.POSITIVE_INFINITY, max = Double.NEGATIVE_INFINITY;

    public DoubleSummaryStatistics() {}

    public DoubleSummaryStatistics(long count, double min, double max, double sum) {
        if (count < 0) throw new IllegalArgumentException("Negative count value");
        if (count == 0) return;
        if (min > max) throw new IllegalArgumentException("Minimum greater than maximum");
        this.count = count;
        this.min = min;
        this.max = max;
        this.sum = plain = sum;
    }

    private void add(double value) {
        double part = value - lost, next = sum + part;
        lost = next - sum - part;
        sum = next;
    }

    public void accept(double value) {
        count++;
        plain += value;
        add(value);
        min = Math.min(min, value);
        max = Math.max(max, value);
    }

    public void combine(DoubleSummaryStatistics other) {
        count += other.count;
        plain += other.plain;
        add(other.sum);
        add(-other.lost);
        min = Math.min(min, other.min);
        max = Math.max(max, other.max);
    }

    public final long getCount() { return count; }

    public final double getSum() {
        double out = sum - lost;
        return Double.isNaN(out) && Double.isInfinite(plain) ? plain : out;
    }

    public final double getMin() { return min; }
    public final double getMax() { return max; }
    public final double getAverage() { return count == 0 ? 0 : getSum() / count; }
    public String toString() { return String.format("DoubleSummaryStatistics{count=%d, sum=%f, min=%f, average=%f, max=%f}", count, getSum(), min, getAverage(), max); }
}
