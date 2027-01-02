// SPDX-License-Identifier: GPL-3.0-or-later
package java.time.temporal;

@FunctionalInterface
public interface TemporalAdjuster {
    Temporal adjustInto(Temporal temporal);
}
