// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang;

public class InheritableThreadLocal<T> extends ThreadLocal<T> {
    protected T childValue(T value) { return value; }
}
