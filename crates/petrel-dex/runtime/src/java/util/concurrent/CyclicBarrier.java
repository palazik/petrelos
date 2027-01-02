// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

public class CyclicBarrier {
    private static final class Round { boolean over, broken; }

    private final int parties;
    private final Runnable action;
    private int waiting;
    private Round round = new Round();

    public CyclicBarrier(int parties) { this(parties, null); }

    public CyclicBarrier(int parties, Runnable action) {
        if (parties <= 0) throw new IllegalArgumentException();
        this.parties = parties;
        this.action = action;
    }

    private void end(boolean broken) {
        if (broken) round.broken = true;
        else round.over = true;
        waiting = 0;
        if (!broken) round = new Round();
        notifyAll();
    }

    private synchronized int meet(long end) throws InterruptedException, BrokenBarrierException, TimeoutException {
        Round mine = round;
        if (mine.broken) throw new BrokenBarrierException();
        if (Thread.interrupted()) {
            end(true);
            throw new InterruptedException();
        }
        int place = parties - ++waiting;
        if (place == 0) {
            boolean fine = false;
            try {
                if (action != null) action.run();
                fine = true;
            } finally {
                end(!fine);
            }
            return 0;
        }
        while (!mine.over) {
            if (mine.broken) throw new BrokenBarrierException();
            long left = end == 0 ? 0 : end - System.nanoTime();
            if (end != 0 && left <= 0) {
                end(true);
                throw new TimeoutException();
            }
            try {
                wait(left / 1000000, (int) (left % 1000000));
            } catch (InterruptedException e) {
                if (!mine.over && !mine.broken) {
                    end(true);
                    throw e;
                }
                Thread.currentThread().interrupt();
            }
        }
        return place;
    }

    public int await() throws InterruptedException, BrokenBarrierException {
        try {
            return meet(0);
        } catch (TimeoutException e) {
            throw new AssertionError(e);
        }
    }

    public int await(long time, TimeUnit unit) throws InterruptedException, BrokenBarrierException, TimeoutException {
        long end = System.nanoTime() + unit.toNanos(time);
        return meet(end == 0 ? 1 : end);
    }

    public int getParties() { return parties; }
    public synchronized boolean isBroken() { return round.broken; }
    public synchronized int getNumberWaiting() { return waiting; }

    public synchronized void reset() {
        if (waiting > 0) round.broken = true;
        waiting = 0;
        round = new Round();
        notifyAll();
    }
}
