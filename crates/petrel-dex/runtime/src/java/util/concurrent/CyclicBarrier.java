// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

public class CyclicBarrier {
    private final int parties;
    private final Runnable action;
    private int waiting, round;

    public CyclicBarrier(int parties) {
        this(parties, null);
    }

    public CyclicBarrier(int parties, Runnable action) {
        this.parties = parties;
        this.action = action;
    }

    public synchronized int await() throws InterruptedException, BrokenBarrierException {
        int mine = round, place = parties - ++waiting;
        if (place == 0) {
            if (action != null) action.run();
            waiting = 0;
            round++;
            notifyAll();
        }
        while (round == mine) wait();
        return place;
    }

    public int getParties() { return parties; }
}
