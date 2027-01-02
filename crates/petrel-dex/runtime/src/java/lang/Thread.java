// SPDX-License-Identifier: GPL-3.0-or-later
package java.lang;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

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
    private static long ids = 1;
    /** Those that were started and did not end, without the first one. */
    private static final ArrayList<Thread> ALIVE = new ArrayList<>();
    private static UncaughtExceptionHandler anyHandler;

    private Runnable target;
    private String name;
    private int number;
    private long id;
    private int priority;
    private boolean daemon;
    private boolean started;
    private boolean over;
    private UncaughtExceptionHandler handler;
    private ThreadGroup group;
    private ClassLoader loader;
    private Object blocker;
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
        Thread maker = currentThread();
        this.target = target;
        this.group = group == null ? maker.getThreadGroup() : group;
        synchronized (ALIVE) {
            this.name = name == null ? "Thread-" + count++ : name;
            id = ++ids;
        }
        priority = Math.min(maker.getPriority(), this.group.getMaxPriority());
        daemon = maker.daemon;
        loader = maker.loader;
    }

    public Thread(ThreadGroup group, Runnable target, String name, long stack) { this(group, target, name); }
    public Thread(ThreadGroup group, Runnable target, String name, long stack, boolean inherits) { this(group, target, name); }

    public static native Thread currentThread();
    public static native boolean holdsLock(Object object);
    private static native int begin(Thread thread);
    private static native int self();
    private static native void rest(long millis);
    private static native boolean asked(int number, boolean forget);
    private static native void wake(int number);
    private static native void park(long millis);
    private static native void unpark(int number);
    private static native Thread first();
    private static native int[] trail(int number);
    /** 0: it can run, 1: it wants an object, 2: it waits, 3: it waits for some time. */
    private static native int pause(int number);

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
        synchronized (ALIVE) { ALIVE.remove(this); }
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
            if (started) throw new IllegalThreadStateException();
            started = true;
        }
        synchronized (ALIVE) { ALIVE.add(this); }
        boolean fine = false;
        try {
            number = begin(this);
            fine = true;
        } finally {
            if (!fine) synchronized (ALIVE) { ALIVE.remove(this); }
        }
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

    /** What a thread rests for, and maybe something new. */
    public static Object petrelBlocker(Thread thread, Object now, boolean set) {
        if (set) thread.blocker = now;
        return thread.blocker;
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
        if (millis < 0) throw new IllegalArgumentException("timeout value is negative");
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
        if (over) return State.TERMINATED;
        if (!isAlive()) return State.NEW;
        int why = pause(number);
        return why == 0 ? State.RUNNABLE : why == 1 ? State.BLOCKED : why == 2 ? State.WAITING : State.TIMED_WAITING;
    }

    public final String getName() {
        return isFirst() ? "main" : name;
    }

    public final void setName(String name) { if (name == null) throw new NullPointerException("name cannot be null"); this.name = name; }
    public final void setDaemon(boolean daemon) { if (isAlive()) throw new IllegalThreadStateException(); this.daemon = daemon; }
    public final boolean isDaemon() { return daemon; }

    public final void setPriority(int priority) {
        if (priority < MIN_PRIORITY || priority > MAX_PRIORITY) throw new IllegalArgumentException();
        if (!over) this.priority = Math.min(priority, getThreadGroup().getMaxPriority());
    }

    public final int getPriority() { return priority == 0 ? NORM_PRIORITY : priority; }
    public long getId() { return id == 0 ? 1 : id; }
    public final ThreadGroup getThreadGroup() { return over ? null : group == null ? ThreadGroup.MAIN : group; }
    public ClassLoader getContextClassLoader() { return loader == null ? ClassLoader.getSystemClassLoader() : loader; }
    public void setContextClassLoader(ClassLoader loader) { this.loader = loader; }

    public StackTraceElement[] getStackTrace() {
        if (this == currentThread()) return new Throwable().getStackTrace();
        return isAlive() ? Throwable.elements(trail(number), false) : new StackTraceElement[0];
    }

    public void setUncaughtExceptionHandler(UncaughtExceptionHandler handler) { this.handler = handler; }
    public UncaughtExceptionHandler getUncaughtExceptionHandler() { return handler != null ? handler : over ? null : getThreadGroup(); }
    public static void setDefaultUncaughtExceptionHandler(UncaughtExceptionHandler handler) { anyHandler = handler; }
    public static UncaughtExceptionHandler getDefaultUncaughtExceptionHandler() { return anyHandler; }
    public static void dumpStack() { new Throwable().printStackTrace(); }

    /** All that run or wait. */
    static ArrayList<Thread> petrelAll() {
        ArrayList<Thread> out = new ArrayList<>();
        out.add(first());
        synchronized (ALIVE) { out.addAll(ALIVE); }
        return out;
    }

    public static int activeCount() { return currentThread().getThreadGroup().activeCount(); }
    public final void checkAccess() {}

    @Deprecated public final void stop() { throw new UnsupportedOperationException(); }
    @Deprecated public final void suspend() { throw new UnsupportedOperationException(); }
    @Deprecated public final void resume() { throw new UnsupportedOperationException(); }
    @Deprecated public int countStackFrames() { throw new UnsupportedOperationException(); }

    public String toString() {
        ThreadGroup group = getThreadGroup();
        return "Thread[" + getName() + "," + getPriority() + "," + (group == null ? "" : group.getName()) + "]";
    }

    public static void sleep(java.time.Duration time) throws InterruptedException { if (!time.isNegative()) sleep(time.toMillis(), time.getNano() % 1000000); }
    public static void onSpinWait() { yield(); }
    public final void join(long millis, int nanos) throws InterruptedException { join(nanos > 0 ? millis + 1 : millis); }

    public static Map<Thread, StackTraceElement[]> getAllStackTraces() {
        Map<Thread, StackTraceElement[]> out = new LinkedHashMap<>();
        for (Thread one : petrelAll()) out.put(one, one.getStackTrace());
        return out;
    }

    public static int enumerate(Thread[] out) { return currentThread().getThreadGroup().enumerate(out); }

    public final boolean join(java.time.Duration time) throws InterruptedException {
        if (getState() == State.NEW) throw new IllegalThreadStateException("Thread not started");
        if (time.compareTo(java.time.Duration.ZERO) > 0) join(Math.max(1, time.toMillis()));
        return !isAlive();
    }

    public final long threadId() { return getId(); }
}
