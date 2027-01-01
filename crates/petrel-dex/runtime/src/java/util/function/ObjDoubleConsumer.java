// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.function;

@FunctionalInterface
public interface ObjDoubleConsumer<T> {
    void accept(T a, double b);
}
