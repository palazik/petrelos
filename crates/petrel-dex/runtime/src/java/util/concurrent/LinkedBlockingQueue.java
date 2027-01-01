// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

public class LinkedBlockingQueue<E> extends LinkedBlockingDeque<E> {
    public LinkedBlockingQueue() {}

    public LinkedBlockingQueue(int most) {
        super(most);
    }

    public LinkedBlockingQueue(java.util.Collection<? extends E> other) {
        super(other);
    }
}
