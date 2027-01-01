// SPDX-License-Identifier: GPL-3.0-or-later
package android.animation;

/** Only says how much time has gone. */
public class TimeAnimator extends ValueAnimator {
    public interface TimeListener {
        void onTimeUpdate(TimeAnimator animation, long totalTime, long deltaTime);
    }

    private TimeListener listener;
    private long before = -1;

    public TimeAnimator() {
        setRepeatCount(INFINITE);
        setDuration(Long.MAX_VALUE / 8);
    }

    public void start() { before = -1; super.start(); }
    public void setTimeListener(TimeListener listener) { this.listener = listener; }

    void animateValue(float fraction) {
        long all = getCurrentPlayTime(), step = before < 0 ? 0 : all - before;
        before = all;
        if (listener != null) listener.onTimeUpdate(this, all, step);
    }

    public void setCurrentPlayTime(long time) {
        before = -1;
        super.setCurrentPlayTime(time);
    }
}
