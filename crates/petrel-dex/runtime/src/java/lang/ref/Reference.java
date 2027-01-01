// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang.ref;

/** The machine frees the object of a weak reference if nobody else has it. */
public abstract class Reference<T> {
    private T referent;
    private ReferenceQueue<? super T> queue;

    Reference(T referent, ReferenceQueue<? super T> queue) {
        this.referent = referent;
        this.queue = queue;
    }

    public T get() { return referent; }
    public void clear() { referent = null; }
    public boolean isEnqueued() { return false; }
    public boolean enqueue() { return false; }
}
