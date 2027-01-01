// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public abstract class TimerTask implements Runnable {
    long at, period;
    boolean over, known;

    protected TimerTask() {}

    public abstract void run();

    public boolean cancel() {
        boolean was = known && !over;
        over = true;
        return was;
    }

    public long scheduledExecutionTime() {
        return at;
    }
}
