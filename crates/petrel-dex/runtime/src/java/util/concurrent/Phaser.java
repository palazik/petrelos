// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

/** Threads that wait for each other, again and again, and may come and go. */
public class Phaser {
    private final Phaser parent;
    private int phase, parties, missing;
    private boolean ended;

    public Phaser() { this(null, 0); }
    public Phaser(int parties) { this(null, parties); }
    public Phaser(Phaser parent) { this(parent, 0); }

    public Phaser(Phaser parent, int parties) {
        if (parties < 0 || parties > 0xffff) throw new IllegalArgumentException("Illegal number of parties");
        this.parent = parent;
        this.parties = missing = parties;
        if (parent != null && parties > 0) phase = parent.register();
    }

    public int register() { return bulkRegister(1); }

    public synchronized int bulkRegister(int count) {
        if (count < 0) throw new IllegalArgumentException();
        if (ended) return getPhase();
        if (parent != null && parties == 0 && count > 0) phase = parent.register();
        parties += count;
        missing += count;
        return phase;
    }

    private void next() {
        boolean over = onAdvance(phase, parties);
        phase = phase + 1 & Integer.MAX_VALUE;
        missing = parties;
        if (over) ended = true;
        notifyAll();
    }

    private synchronized int came(boolean leaves) {
        if (ended) return getPhase();
        if (missing <= 0) throw new IllegalStateException("Attempted arrival of unregistered party for " + this);
        int now = phase;
        if (leaves) parties--;
        if (--missing == 0) {
            if (parent == null) {
                next();
            } else {
                if (parties == 0) parent.arriveAndDeregister();
                else parent.arrive();
                missing = parties;
            }
        }
        return now;
    }

    public int arrive() { return came(false); }
    public int arriveAndDeregister() { return came(true); }
    public int arriveAndAwaitAdvance() { int now = came(false); return now < 0 ? now : awaitAdvance(now); }

    private int wait(int from, boolean stops, long end) throws InterruptedException, TimeoutException {
        if (from < 0) return from;
        Phaser root = getRoot();
        boolean hurt = false;
        synchronized (root) {
            while (!root.ended && root.phase == from) {
                long rest = end == 0 ? 0 : end - System.nanoTime();
                if (end != 0 && rest <= 0) throw new TimeoutException();
                try {
                    root.wait(rest / 1000000, (int) (rest % 1000000));
                } catch (InterruptedException e) {
                    if (stops) throw e;
                    hurt = true;
                }
            }
            if (root != this) phase = root.phase;
        }
        if (hurt) Thread.currentThread().interrupt();
        return getPhase();
    }

    public int awaitAdvance(int from) {
        try {
            return wait(from, false, 0);
        } catch (InterruptedException | TimeoutException e) {
            throw new AssertionError(e);
        }
    }

    public int awaitAdvanceInterruptibly(int from) throws InterruptedException {
        try {
            return wait(from, true, 0);
        } catch (TimeoutException e) {
            throw new AssertionError(e);
        }
    }

    public int awaitAdvanceInterruptibly(int from, long time, TimeUnit unit) throws InterruptedException, TimeoutException {
        long end = System.nanoTime() + unit.toNanos(time);
        return wait(from, true, end == 0 ? 1 : end);
    }

    public void forceTermination() {
        Phaser root = getRoot();
        synchronized (root) {
            root.ended = true;
            root.notifyAll();
        }
    }

    public final int getPhase() {
        Phaser root = getRoot();
        return root.ended ? root.phase | Integer.MIN_VALUE : root.phase;
    }

    public int getRegisteredParties() { return parties; }
    public int getArrivedParties() { return parties - missing; }
    public int getUnarrivedParties() { return missing; }
    public Phaser getParent() { return parent; }
    public Phaser getRoot() { return parent == null ? this : parent.getRoot(); }
    public boolean isTerminated() { return getRoot().ended; }
    protected boolean onAdvance(int phase, int parties) { return parties == 0; }
    public String toString() { return super.toString() + "[phase = " + getPhase() + " parties = " + parties + " arrived = " + getArrivedParties() + "]"; }
}
