// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

public class ArrayBlockingQueue<E> extends LinkedBlockingDeque<E> {
    public ArrayBlockingQueue(int most) {
        super(most);
    }

    public ArrayBlockingQueue(int most, boolean fair) {
        super(most);
    }
}
