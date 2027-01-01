// SPDX-License-Identifier: GPL-3.0-or-later
package android.util;

public class ArraySet<E> extends java.util.LinkedHashSet<E> {
    public ArraySet() {}

    public ArraySet(int capacity) {}

    public E valueAt(int index) { return new java.util.ArrayList<>(this).get(index); }
}
