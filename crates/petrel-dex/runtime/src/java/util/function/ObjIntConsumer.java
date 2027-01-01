// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.function;

@FunctionalInterface
public interface ObjIntConsumer<T> {
    void accept(T a, int b);
}
