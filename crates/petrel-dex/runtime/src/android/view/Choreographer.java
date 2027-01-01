// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import java.util.ArrayList;

/** Calls those that want to do something for the next frame. */
public final class Choreographer {
    public interface FrameCallback { void doFrame(long nanos); }
    public interface VsyncCallback {}

    private static final class Entry {
        final Runnable task;
        final FrameCallback frame;
        final long when;

        Entry(Runnable task, FrameCallback frame, long when) {
            this.task = task;
            this.frame = frame;
            this.when = when;
        }
    }

    private static final Choreographer ONE = new Choreographer();
    private ArrayList<Entry> all = new ArrayList<>(), spare = new ArrayList<>();

    private Choreographer() {}
    public static Choreographer getInstance() { return ONE; }
    public static Choreographer getSfInstance() { return ONE; }
    public static long getFrameDelay() { return 8; }
    public static void setFrameDelay(long delay) {}

    public void postFrameCallback(FrameCallback one) { postFrameCallbackDelayed(one, 0); }
    public void postFrameCallbackDelayed(FrameCallback one, long delay) { add(new Entry(null, one, petrel.Host.now() + delay)); }
    public void petrelPost(Runnable task, Object token, long delay) { add(new Entry(task, null, petrel.Host.now() + delay)); }

    private synchronized void add(Entry one) {
        all.add(one);
        petrel.Screen.wantFrame(one.when);
    }

    public synchronized void removeFrameCallback(FrameCallback one) { all.removeIf(entry -> entry.frame == one); }
    public synchronized void petrelRemove(Runnable task) { if (!all.isEmpty()) all.removeIf(entry -> entry.task == task); }

    /** When somebody wants the next frame, or a time that never comes. */
    public synchronized long petrelNext() {
        long next = Long.MAX_VALUE;
        for (int i = 0; i < all.size(); i++) next = Math.min(next, all.get(i).when);
        return next;
    }

    public void petrelRun(long now) {
        ArrayList<Entry> due;
        synchronized (this) {
            if (all.isEmpty()) return;
            due = all;
            all = spare;
            spare = null;
        }
        long nanos = now * 1000000;
        for (int i = 0; i < due.size(); i++) {
            Entry one = due.get(i);
            if (one.when > now) add(one);
            else if (one.frame != null) one.frame.doFrame(nanos);
            else one.task.run();
        }
        due.clear();
        synchronized (this) { spare = due; }
    }
}
