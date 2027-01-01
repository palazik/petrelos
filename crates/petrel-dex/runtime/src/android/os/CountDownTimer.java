// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

public abstract class CountDownTimer {
    private final long length, step;
    private long end;
    private boolean over;
    private final Handler handler = new Handler(Looper.myLooper() != null ? Looper.myLooper() : Looper.getMainLooper());

    public CountDownTimer(long length, long step) {
        this.length = length;
        this.step = step;
    }

    public abstract void onTick(long left);
    public abstract void onFinish();

    public final synchronized void cancel() {
        over = true;
        handler.removeCallbacksAndMessages(null);
    }

    public final synchronized CountDownTimer start() {
        over = false;
        end = SystemClock.elapsedRealtime() + length;
        if (length <= 0) onFinish();
        else handler.post(this::step);
        return this;
    }

    private synchronized void step() {
        if (over) return;
        long start = SystemClock.elapsedRealtime(), left = end - start;
        if (left <= 0) {
            onFinish();
            return;
        }
        onTick(left);
        long took = SystemClock.elapsedRealtime() - start, next = left < step ? left - took : step - took;
        while (next < 0) next += step;
        handler.postDelayed(this::step, next);
    }
}
