// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

public class ArrayBlockingQueue<E> extends LinkedBlockingDeque<E> {
    public ArrayBlockingQueue(int most) {
        super(most);
    }

    public ArrayBlockingQueue(int most, boolean fair) {
        super(most);
    }

    public ArrayBlockingQueue(int most, boolean fair, java.util.Collection<? extends E> first) {
        super(most);
        if (first.size() > most) throw new IllegalArgumentException();
        addAll(first);
    }
}
