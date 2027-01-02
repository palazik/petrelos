// SPDX-License-Identifier: GPL-3.0-or-later
package java.time.temporal;

public interface Temporal extends TemporalAccessor {
    boolean isSupported(TemporalUnit unit);
    Temporal with(TemporalField field, long value);
    Temporal plus(long count, TemporalUnit unit);
    long until(Temporal end, TemporalUnit unit);

    default Temporal with(TemporalAdjuster adjuster) { return adjuster.adjustInto(this); }
    default Temporal plus(TemporalAmount amount) { return amount.addTo(this); }
    default Temporal minus(TemporalAmount amount) { return amount.subtractFrom(this); }
    default Temporal minus(long count, TemporalUnit unit) { return count == Long.MIN_VALUE ? plus(Long.MAX_VALUE, unit).plus(1, unit) : plus(-count, unit); }
}
