// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public interface Queue<E> extends Collection<E> {
    boolean offer(E item);
    E remove();
    E poll();
    E element();
    E peek();
}
