// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang.ref;

/** Nothing ever comes out of it. */
public class ReferenceQueue<T> {
    public Reference<? extends T> poll() {
        return null;
    }

    public Reference<? extends T> remove() throws InterruptedException {
        for (;;) Thread.sleep(1 << 30);
    }

    public Reference<? extends T> remove(long millis) throws InterruptedException {
        Thread.sleep(millis);
        return null;
    }
}
