// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.function;

@FunctionalInterface
public interface LongBinaryOperator {
    long applyAsLong(long a, long b);
}
