// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang;

public class ThreadGroup implements Thread.UncaughtExceptionHandler {
    private final String name;

    public ThreadGroup(String name) {
        this.name = name;
    }

    public final String getName() { return name; }
    public int activeCount() { return 1; }

    public void uncaughtException(Thread thread, Throwable error) {
        Thread.UncaughtExceptionHandler any = Thread.getDefaultUncaughtExceptionHandler();
        if (any != null) any.uncaughtException(thread, error);
        else petrel.Main.failed(error, false);
    }
    public ThreadGroup(ThreadGroup parent, String name) { this(name); }
    public final ThreadGroup getParent() { return null; }
    public final int getMaxPriority() { return Thread.MAX_PRIORITY; }
    public final void setMaxPriority(int most) {}
    public final boolean isDaemon() { return false; }
    public final void setDaemon(boolean on) {}
    public boolean isDestroyed() { return false; }
    public final void destroy() {}
    public final void interrupt() {}
    public final void checkAccess() {}
    public final boolean parentOf(ThreadGroup other) { return other == this; }
    public int activeGroupCount() { return 0; }
    public int enumerate(Thread[] out) { if (out.length == 0) return 0; out[0] = Thread.currentThread(); return 1; }
    public int enumerate(Thread[] out, boolean deep) { return enumerate(out); }
    public int enumerate(ThreadGroup[] out) { return 0; }
    public int enumerate(ThreadGroup[] out, boolean deep) { return 0; }
    public String toString() { return getClass().getName() + "[name=" + name + ",maxpri=10]"; }
}
