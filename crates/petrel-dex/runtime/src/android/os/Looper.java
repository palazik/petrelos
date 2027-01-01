// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

public final class Looper {
    private static final ThreadLocal<Looper> MINE = new ThreadLocal<>();
    private static Looper main;

    final MessageQueue queue;
    private final Thread thread = Thread.currentThread();

    private Looper(boolean main) {
        queue = new MessageQueue(main);
    }

    public static void prepare() {
        if (MINE.get() != null) throw new RuntimeException("Only one Looper may be created per thread");
        MINE.set(new Looper(false));
    }

    public static void prepareMainLooper() {
        main = new Looper(true);
        MINE.set(main);
    }

    public static Looper getMainLooper() { return main; }
    public static Looper myLooper() { return MINE.get(); }
    public static MessageQueue myQueue() { return myLooper().queue; }

    /** For threads of an app. The main one has a loop of its own, in `petrel.Main`. */
    public static void loop() {
        Looper me = myLooper();
        if (me == null) throw new RuntimeException("No Looper; Looper.prepare() wasn't called on this thread.");
        if (me == main) throw new IllegalStateException("the main thread is looping already");
        for (;;) {
            long now = SystemClock.uptimeMillis();
            if (me.queue.petrelRun(now)) continue;
            if (me.queue.over) return;
            if (!me.queue.petrelIdle()) me.queue.waitFor(now);
        }
    }

    public Thread getThread() { return thread; }
    public MessageQueue getQueue() { return queue; }
    public boolean isCurrentThread() { return Thread.currentThread() == thread; }
    public void quit() { queue.quit(false); }
    public void quitSafely() { queue.quit(true); }
    public void setMessageLogging(android.util.Printer printer) {}
    public String toString() { return "Looper (" + thread.getName() + ")"; }
}
