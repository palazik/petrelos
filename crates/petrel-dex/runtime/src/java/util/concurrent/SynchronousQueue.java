// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

/** Hands things over one at a time. The giver does not wait for the taker here. */
public class SynchronousQueue<E> extends LinkedBlockingDeque<E> {
    public SynchronousQueue() {
        super(1);
    }

    public SynchronousQueue(boolean fair) {
        this();
    }
}
