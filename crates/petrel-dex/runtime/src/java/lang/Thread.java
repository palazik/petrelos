// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang;

import java.util.HashMap;

/** A thread. The machine lets them take turns. */
public class Thread implements Runnable {
    public enum State { NEW, RUNNABLE, BLOCKED, WAITING, TIMED_WAITING, TERMINATED }

    public interface UncaughtExceptionHandler {
        void uncaughtException(Thread thread, Throwable error);
    }

    public static final int MIN_PRIORITY = 1;
    public static final int NORM_PRIORITY = 5;
    public static final int MAX_PRIORITY = 10;

    private static int count;
    private static UncaughtExceptionHandler anyHandler;

    private Runnable target;
    private String name;
    private int number;
    private int priority;
    private boolean daemon;
    private boolean started;
    private boolean over;
    private UncaughtExceptionHandler handler;
    HashMap<ThreadLocal<?>, Object> locals;

    public Thread() {
        this(null, null, null);
    }

    public Thread(Runnable target) {
        this(null, target, null);
    }

    public Thread(String name) {
        this(null, null, name);
    }

    public Thread(Runnable target, String name) {
        this(null, target, name);
    }

    public Thread(ThreadGroup group, Runnable target) {
        this(group, target, null);
    }

    public Thread(ThreadGroup group, String name) {
        this(group, null, name);
    }

    public Thread(ThreadGroup group, Runnable target, String name) {
        this.target = target;
        this.name = name == null ? "Thread-" + count++ : name;
        priority = NORM_PRIORITY;
    }

    public Thread(ThreadGroup group, Runnable target, String name, long stack) {
        this(group, target, name);
    }

    public static native Thread currentThread();
    public static native boolean holdsLock(Object object);
    private static native int begin(Thread thread);
    private static native int self();
    private static native void rest(long millis);
    private static native boolean asked(int number, boolean forget);
    private static native void wake(int number);
    private static native void park(long millis);
    private static native void unpark(int number);

    /** Where the machine starts. */
    private void main() {
        try {
            run();
        } catch (Throwable error) {
            getUncaughtExceptionHandler().uncaughtException(this, error);
        }
        petrelOver();
    }

    /** Not for apps: this stands for a thread that a library has made, and runs already. */
    public void petrelGuest(String name) {
        this.name = name;
        priority = NORM_PRIORITY;
        started = true;
        number = self();
    }

    public void petrelOver() {
        synchronized (this) {
            over = true;
            notifyAll();
        }
    }

    public void run() {
        if (target != null) target.run();
    }

    public void start() {
        synchronized (this) {
            if (started) throw new IllegalThreadStateException("Thread already started");
            started = true;
        }
        number = begin(this);
    }

    public static void sleep(long millis) throws InterruptedException {
        if (millis < 0) throw new IllegalArgumentException("millis < 0: " + millis);
        checkInterrupt();
        rest(millis);
        checkInterrupt();
    }

    public static void sleep(long millis, int nanos) throws InterruptedException {
        sleep(millis + (nanos > 0 ? 1 : 0));
    }

    public static void yield() {
        rest(0);
    }

    static void checkInterrupt() throws InterruptedException {
        if (interrupted()) throw new InterruptedException();
    }

    /** Rests until another thread says that this one may go on, or for some time. Below 0 is forever. */
    public static void petrelPark(long millis) {
        if (!asked(currentThread().number, false)) park(millis);
    }

    public static void petrelUnpark(Thread thread) {
        if (thread.isAlive()) unpark(thread.number);
    }

    public static boolean interrupted() {
        return asked(currentThread().number, true);
    }

    public boolean isInterrupted() {
        return isAlive() && asked(number, false);
    }

    public void interrupt() {
        if (isAlive()) wake(number);
    }

    public final void join() throws InterruptedException {
        join(0);
    }

    public final synchronized void join(long millis) throws InterruptedException {
        long end = petrel.Host.now() + millis;
        while (isAlive()) {
            long left = end - petrel.Host.now();
            if (millis > 0 && left <= 0) return;
            wait(millis > 0 ? left : 0);
        }
    }

    /** The first thread was made by the machine, and never started. */
    private boolean isFirst() {
        return number == 0 && !started && name == null || "main".equals(name);
    }

    public final boolean isAlive() {
        return (started || isFirst()) && !over;
    }

    public State getState() {
        return over ? State.TERMINATED : isAlive() ? State.RUNNABLE : State.NEW;
    }

    public final String getName() {
        return isFirst() ? "main" : name;
    }

    public final void setName(String name) { this.name = name; }
    public final void setDaemon(boolean daemon) { this.daemon = daemon; }
    public final boolean isDaemon() { return daemon; }
    public final void setPriority(int priority) { this.priority = priority; }
    public final int getPriority() { return priority == 0 ? NORM_PRIORITY : priority; }
    public long getId() { return number + 1; }
    public final ThreadGroup getThreadGroup() { return new ThreadGroup("main"); }
    public ClassLoader getContextClassLoader() { return ClassLoader.getSystemClassLoader(); }
    public void setContextClassLoader(ClassLoader loader) {}
    public StackTraceElement[] getStackTrace() { return new Throwable().getStackTrace(); }
    public void setUncaughtExceptionHandler(UncaughtExceptionHandler handler) { this.handler = handler; }
    public UncaughtExceptionHandler getUncaughtExceptionHandler() { return handler == null ? getThreadGroup() : handler; }
    public static void setDefaultUncaughtExceptionHandler(UncaughtExceptionHandler handler) { anyHandler = handler; }
    public static UncaughtExceptionHandler getDefaultUncaughtExceptionHandler() { return anyHandler; }
    public static void dumpStack() { new Throwable().printStackTrace(); }
    public static int activeCount() { return 1; }
    public final void checkAccess() {}

    @Deprecated
    public final void stop() {
        throw new UnsupportedOperationException();
    }

    public String toString() {
        return "Thread[" + getName() + "," + getPriority() + ",main]";
    }
    public static void sleep(java.time.Duration time) throws InterruptedException { if (!time.isNegative()) sleep(time.toMillis(), time.getNano() % 1000000); }
    public static void onSpinWait() { yield(); }
    public final void join(long millis, int nanos) throws InterruptedException { join(nanos > 0 ? millis + 1 : millis); }
    public static java.util.Map<Thread, StackTraceElement[]> getAllStackTraces() { java.util.Map<Thread, StackTraceElement[]> out = new java.util.HashMap<>(); out.put(currentThread(), currentThread().getStackTrace()); return out; }
    public static int enumerate(Thread[] out) { if (out.length == 0) return 0; out[0] = currentThread(); return 1; }
    public final long threadId() { return getId(); }
}
