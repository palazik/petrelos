// SPDX-License-Identifier: GPL-3.0-or-later
package java.time.temporal;

@FunctionalInterface
public interface TemporalQuery<R> {
    R queryFrom(TemporalAccessor temporal);
}
