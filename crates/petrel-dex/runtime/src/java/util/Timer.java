// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

/** Runs things later on a thread of its own. */
public class Timer {
    private final PriorityQueue<TimerTask> tasks = new PriorityQueue<>((a, b) -> Long.compare(a.at, b.at));
    private boolean over;

    public Timer() {
        this("Timer", false);
    }

    public Timer(boolean daemon) {
        this("Timer", daemon);
    }

    public Timer(String name) {
        this(name, false);
    }

    public Timer(String name, boolean daemon) {
        new Thread(this::work, name).start();
    }

    private void work() {
        for (;;) {
            TimerTask task;
            synchronized (tasks) {
                try {
                    while (!over && (tasks.isEmpty() || tasks.peek().at > System.currentTimeMillis())) {
                        tasks.wait(tasks.isEmpty() ? 0 : Math.max(1, tasks.peek().at - System.currentTimeMillis()));
                    }
                } catch (InterruptedException e) {
                    return;
                }
                if (over) return;
                task = tasks.poll();
                if (task.over) continue;
                if (task.period > 0) {
                    // What was missed is not done again and again.
                    task.at = Math.max(task.at + task.period, System.currentTimeMillis() + 1);
                    tasks.add(task);
                } else {
                    task.over = true;
                }
            }
            task.run();
        }
    }

    private void add(TimerTask task, long at, long period) {
        synchronized (tasks) {
            if (over || task.known) throw new IllegalStateException("Timer already cancelled.");
            task.known = true;
            task.at = at;
            task.period = period;
            tasks.add(task);
            tasks.notify();
        }
    }

    public void schedule(TimerTask task, long delay) { add(task, System.currentTimeMillis() + delay, 0); }
    public void schedule(TimerTask task, Date at) { add(task, at.getTime(), 0); }
    public void schedule(TimerTask task, Date at, long period) { add(task, at.getTime(), period); }
    public void scheduleAtFixedRate(TimerTask task, Date at, long period) { add(task, at.getTime(), period); }

    public void schedule(TimerTask task, long delay, long period) {
        if (delay < 0 || period <= 0) throw new IllegalArgumentException("Non-positive period.");
        add(task, System.currentTimeMillis() + delay, period);
    }

    public void scheduleAtFixedRate(TimerTask task, long delay, long period) {
        schedule(task, delay, period);
    }

    public void cancel() {
        synchronized (tasks) {
            over = true;
            tasks.clear();
            tasks.notify();
        }
    }

    public int purge() {
        synchronized (tasks) {
            int before = tasks.size();
            ArrayList<TimerTask> rest = new ArrayList<>();
            for (TimerTask task : tasks) if (!task.over) rest.add(task);
            tasks.clear();
            tasks.addAll(rest);
            return before - rest.size();
        }
    }
}
