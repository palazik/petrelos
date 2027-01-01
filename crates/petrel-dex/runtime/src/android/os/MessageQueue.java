// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

import java.util.ArrayList;

/** What a thread still has to do, in order of its time. */
public final class MessageQueue {
    public interface IdleHandler {
        boolean queueIdle();
    }

    final ArrayList<Message> all = new ArrayList<>();
    private final ArrayList<IdleHandler> idle = new ArrayList<>();
    private final boolean main;
    boolean over;

    MessageQueue(boolean main) {
        this.main = main;
    }

    public synchronized void addIdleHandler(IdleHandler one) {
        idle.add(one);
        wake();
    }

    public synchronized void removeIdleHandler(IdleHandler one) { idle.remove(one); }
    public synchronized boolean isIdle() { return all.isEmpty() || all.get(0).when > SystemClock.uptimeMillis(); }

    private void wake() {
        if (main) petrel.Host.wake();
        else notifyAll();
    }

    synchronized boolean add(Message message, long when) {
        if (over) return false;
        message.when = when;
        int at = all.size();
        while (at > 0 && all.get(at - 1).when > when) at--;
        all.add(at, message);
        wake();
        return true;
    }

    /** The next message whose time has come, or null. */
    synchronized Message next(long now) {
        return all.isEmpty() || all.get(0).when > now ? null : all.remove(0);
    }

    /** When there is something to do, or a time that never comes. */
    public synchronized long petrelNext() {
        if (!idle.isEmpty()) return 0;
        return all.isEmpty() ? Long.MAX_VALUE : all.get(0).when;
    }

    /** Tells those that wait for a quiet moment. True if there were any. */
    public boolean petrelIdle() {
        ArrayList<IdleHandler> told;
        synchronized (this) {
            if (idle.isEmpty() || !isIdle()) return false;
            told = new ArrayList<>(idle);
        }
        for (IdleHandler one : told) if (!one.queueIdle()) removeIdleHandler(one);
        // Those that want to be told again are, when there was something else to do.
        return true;
    }

    /** Does the next thing whose time has come. False if there was none. */
    public boolean petrelRun(long now) {
        Message message = next(now);
        if (message == null) return false;
        message.target.dispatchMessage(message);
        return true;
    }

    synchronized void remove(java.util.function.Predicate<Message> test) { all.removeIf(test); }

    synchronized boolean has(java.util.function.Predicate<Message> test) {
        for (Message one : all) if (test.test(one)) return true;
        return false;
    }

    synchronized void waitFor(long now) {
        long next = petrelNext();
        try {
            if (next > now) wait(next == Long.MAX_VALUE ? 0 : next - now);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            Thread.interrupted();
        }
    }

    synchronized void quit(boolean safely) {
        over = true;
        long now = SystemClock.uptimeMillis();
        all.removeIf(message -> !safely || message.when > now);
        notifyAll();
    }
}
