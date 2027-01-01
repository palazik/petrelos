// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang;

/** What all objects can do. */
public class Object {
    public Object() {}

    public final native Class<?> getClass();
    public native int hashCode();
    protected native Object clone() throws CloneNotSupportedException;
    public final native void notify();
    public final native void notifyAll();
    private native void hold(long millis);

    public boolean equals(Object other) {
        return this == other;
    }

    public String toString() {
        return getClass().getName() + "@" + Integer.toHexString(hashCode());
    }

    public final void wait() throws InterruptedException {
        wait(0);
    }

    public final void wait(long millis) throws InterruptedException {
        if (millis < 0) throw new IllegalArgumentException("timeout value is negative");
        Thread.checkInterrupt();
        hold(millis);
        Thread.checkInterrupt();
    }

    public final void wait(long millis, int nanos) throws InterruptedException {
        wait(nanos > 0 ? millis + 1 : millis);
    }

    protected void finalize() throws Throwable {}
}
