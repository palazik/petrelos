// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.function;

@FunctionalInterface
public interface ToLongFunction<T> {
    long applyAsLong(T value);
}
