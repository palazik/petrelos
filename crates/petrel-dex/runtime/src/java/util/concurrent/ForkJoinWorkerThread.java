// SPDX-License-Identifier: GPL-3.0-or-later
package java.util.concurrent;

public class ForkJoinWorkerThread extends Thread {
    final ForkJoinPool pool;

    protected ForkJoinWorkerThread(ForkJoinPool pool) {
        this.pool = pool;
        setDaemon(true);
    }

    public ForkJoinPool getPool() { return pool; }
    public int getPoolIndex() { return 0; }
    protected void onStart() {}
    protected void onTermination(Throwable error) {}

    public void run() {
        Throwable error = null;
        try {
            onStart();
            pool.work();
        } catch (Throwable e) {
            error = e;
        } finally {
            pool.left(this, error);
        }
    }
}
