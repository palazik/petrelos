// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import java.io.IOException;
import java.lang.ref.WeakReference;
import java.util.ArrayList;

/** The internet, as the host gives it to the app. The Rust side is `src/vm/native/net.rs`. Times are those of `Host.now`, and -1 is never. */
public final class Net {
    /** So many connections may be open before somebody looks for those that nobody has any more. */
    private static final int MANY = 24;
    private static final ArrayList<Held> HELD = new ArrayList<>();

    private static final class Held extends WeakReference<Object> {
        final int line;
        Held(Object owner, int line) {
            super(owner);
            this.line = line;
        }
    }

    private Net() {}

    /** Many apps never close what they opened. Once the owner is gone, this line can go as well. */
    public static synchronized void hold(Object owner, int line) { HELD.add(new Held(owner, line)); }

    /** Before another one is opened. */
    public static synchronized void tidy() {
        if (HELD.size() >= MANY) System.gc();
        for (int i = HELD.size() - 1; i >= 0; i--) {
            if (HELD.get(i).get() == null) close(HELD.remove(i).line);
        }
    }

    public static synchronized void drop(int line) {
        for (int i = HELD.size() - 1; i >= 0; i--) if (HELD.get(i).line == line) HELD.remove(i);
        close(line);
    }

    /** Asks for the addresses of a name, and waits for them. */
    public static native int find(String name) throws IOException;
    public static native String[] found(int line, long until) throws IOException;

    public static native int open(String address, int port, int millis) throws IOException;
    /** Waits for the connection, and gives the port on this side. */
    public static native int opened(int line, long until) throws IOException;
    public static native void secure(int line, String name) throws IOException;
    /** Waits until it is safe, and says how: the protocol and the cipher. */
    public static native String[] secured(int line, long until) throws IOException;
    /** The certificates of the other side, one by one, and then null. */
    public static native byte[] certificate(int line, int which) throws IOException;
    public static native int available(int line) throws IOException;
    public static native int read(int line, byte[] out, int start, int count, long until) throws IOException;
    public static native int write(int line, byte[] from, int start, int count) throws IOException;
    public static native void done(int line) throws IOException;
    public static native void close(int line);

    public static long until(int millis) { return millis <= 0 ? -1 : Host.now() + millis; }

    /** Android forbids this, and apps that do it expect to be told. */
    public static void notOnMain() {
        if (Thread.currentThread() == Main.thread) throw new android.os.NetworkOnMainThreadException();
    }
}
