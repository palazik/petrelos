// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

public class HandlerThread extends Thread {
    private Looper looper;

    public HandlerThread(String name) {
        super(name);
    }

    public HandlerThread(String name, int priority) {
        super(name);
    }

    protected void onLooperPrepared() {}

    public void run() {
        Looper.prepare();
        synchronized (this) {
            looper = Looper.myLooper();
            notifyAll();
        }
        onLooperPrepared();
        Looper.loop();
    }

    public synchronized Looper getLooper() {
        while (isAlive() && looper == null) {
            try {
                wait();
            } catch (InterruptedException e) {
                // It starts all the same.
            }
        }
        return looper;
    }

    public boolean quit() {
        if (getLooper() == null) return false;
        looper.quit();
        return true;
    }

    public boolean quitSafely() {
        if (getLooper() == null) return false;
        looper.quitSafely();
        return true;
    }

    public int getThreadId() { return (int) getId(); }
}
