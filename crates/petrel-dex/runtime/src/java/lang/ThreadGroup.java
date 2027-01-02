// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang;

import java.util.ArrayList;
import java.util.List;

public class ThreadGroup implements Thread.UncaughtExceptionHandler {
    private static final ThreadGroup SYSTEM = new ThreadGroup("system", null, Thread.MAX_PRIORITY);
    static final ThreadGroup MAIN = new ThreadGroup(SYSTEM, "main");

    private final String name;
    private final ThreadGroup parent;
    private final ArrayList<ThreadGroup> inside = new ArrayList<>();
    private int most;
    private boolean daemon;

    private ThreadGroup(String name, ThreadGroup parent, int most) {
        this.name = name;
        this.parent = parent;
        this.most = most;
    }

    public ThreadGroup(String name) { this(Thread.currentThread().getThreadGroup(), name); }

    public ThreadGroup(ThreadGroup parent, String name) {
        this(name, parent, parent.most);
        daemon = parent.daemon;
        synchronized (parent.inside) { parent.inside.add(this); }
    }

    public final String getName() { return name; }
    public final ThreadGroup getParent() { return parent; }
    public final int getMaxPriority() { return most; }

    public final void setMaxPriority(int most) {
        if (most < Thread.MIN_PRIORITY || most > Thread.MAX_PRIORITY) return;
        this.most = parent == null ? most : Math.min(most, parent.most);
        for (ThreadGroup one : groups(false)) one.setMaxPriority(most);
    }

    public final boolean isDaemon() { return daemon; }
    public final void setDaemon(boolean on) { daemon = on; }
    public boolean isDestroyed() { return false; }
    public final void destroy() {}
    public final void checkAccess() {}

    public final boolean parentOf(ThreadGroup other) {
        for (; other != null; other = other.parent) if (other == this) return true;
        return false;
    }

    private List<Thread> threads(boolean deep) {
        ArrayList<Thread> out = new ArrayList<>();
        for (Thread one : Thread.petrelAll()) {
            ThreadGroup group = one.getThreadGroup();
            if (group == this || deep && parentOf(group)) out.add(one);
        }
        return out;
    }

    private List<ThreadGroup> groups(boolean deep) {
        ArrayList<ThreadGroup> out;
        synchronized (inside) { out = new ArrayList<>(inside); }
        if (deep) for (ThreadGroup one : new ArrayList<>(out)) out.addAll(one.groups(true));
        return out;
    }

    private static <T> int give(List<T> all, T[] out) {
        int count = Math.min(all.size(), out.length);
        for (int i = 0; i < count; i++) out[i] = all.get(i);
        return count;
    }

    public int activeCount() { return threads(true).size(); }
    public int activeGroupCount() { return groups(true).size(); }
    public int enumerate(Thread[] out) { return enumerate(out, true); }
    public int enumerate(Thread[] out, boolean deep) { return give(threads(deep), out); }
    public int enumerate(ThreadGroup[] out) { return enumerate(out, true); }
    public int enumerate(ThreadGroup[] out, boolean deep) { return give(groups(deep), out); }
    public final void interrupt() { for (Thread one : threads(true)) one.interrupt(); }
    @Deprecated public final void stop() { throw new UnsupportedOperationException(); }
    @Deprecated public final void suspend() { throw new UnsupportedOperationException(); }
    @Deprecated public final void resume() { throw new UnsupportedOperationException(); }
    public void list() { list(""); }

    private void list(String start) {
        System.out.println(start + this);
        for (Thread one : threads(false)) System.out.println(start + "    " + one);
        for (ThreadGroup one : groups(false)) one.list(start + "    ");
    }

    public void uncaughtException(Thread thread, Throwable error) {
        if (parent != null) {
            parent.uncaughtException(thread, error);
            return;
        }
        Thread.UncaughtExceptionHandler any = Thread.getDefaultUncaughtExceptionHandler();
        if (any != null) any.uncaughtException(thread, error);
        else petrel.Main.failed(error, false);
    }

    public String toString() { return getClass().getName() + "[name=" + name + ",maxpri=" + most + "]"; }
}
