// SPDX-License-Identifier: GPL-3.0-or-later
package android.animation;

import java.util.ArrayList;

public abstract class Animator implements Cloneable {
    public static final long DURATION_INFINITE = -1;

    public interface AnimatorListener {
        default void onAnimationStart(Animator animation, boolean isReverse) { onAnimationStart(animation); }
        default void onAnimationEnd(Animator animation, boolean isReverse) { onAnimationEnd(animation); }
        void onAnimationStart(Animator animation);
        void onAnimationEnd(Animator animation);
        void onAnimationCancel(Animator animation);
        void onAnimationRepeat(Animator animation);
    }

    public interface AnimatorPauseListener {
        void onAnimationPause(Animator animation);
        void onAnimationResume(Animator animation);
    }

    static final int START = 0, END = 1, CANCEL = 2, REPEAT = 3;

    ArrayList<AnimatorListener> listeners;
    ArrayList<AnimatorPauseListener> pauses;
    boolean paused;
    private int changes;

    public static void setBackgroundPauseDelay(long delay) {}
    public static long getBackgroundPauseDelay() { return 1000; }
    public static void setAnimatorPausingEnabled(boolean on) {}

    public void start() {}
    public void cancel() {}
    public void end() {}

    public void pause() {
        if (!isStarted() || paused) return;
        paused = true;
        if (pauses != null) for (AnimatorPauseListener one : new ArrayList<>(pauses)) one.onAnimationPause(this);
    }

    public void resume() {
        if (!paused) return;
        paused = false;
        if (pauses != null) for (AnimatorPauseListener one : new ArrayList<>(pauses)) one.onAnimationResume(this);
    }

    public boolean isPaused() { return paused; }
    public abstract long getStartDelay();
    public abstract void setStartDelay(long delay);
    public abstract Animator setDuration(long duration);
    public abstract long getDuration();

    public long getTotalDuration() {
        long duration = getDuration();
        return duration == DURATION_INFINITE ? duration : getStartDelay() + duration;
    }

    public abstract void setInterpolator(TimeInterpolator pace);
    public TimeInterpolator getInterpolator() { return null; }
    public abstract boolean isRunning();
    public boolean isStarted() { return isRunning(); }

    public void addListener(AnimatorListener listener) {
        if (listeners == null) listeners = new ArrayList<>();
        listeners.add(listener);
    }

    public void removeListener(AnimatorListener listener) {
        if (listeners == null) return;
        listeners.remove(listener);
        if (listeners.isEmpty()) listeners = null;
    }

    public ArrayList<AnimatorListener> getListeners() { return listeners; }

    public void addPauseListener(AnimatorPauseListener listener) {
        if (pauses == null) pauses = new ArrayList<>();
        pauses.add(listener);
    }

    public void removePauseListener(AnimatorPauseListener listener) {
        if (pauses == null) return;
        pauses.remove(listener);
        if (pauses.isEmpty()) pauses = null;
    }

    public void removeAllListeners() { listeners = null; pauses = null; }

    /** Tells the listeners; they may remove themselves while they hear it. */
    final void tell(int what, boolean back) {
        if (listeners == null) return;
        for (Object one : listeners.toArray()) {
            AnimatorListener listener = (AnimatorListener) one;
            if (what == START) listener.onAnimationStart(this, back);
            else if (what == END) listener.onAnimationEnd(this, back);
            else if (what == CANCEL) listener.onAnimationCancel(this);
            else listener.onAnimationRepeat(this);
        }
    }

    public int getChangingConfigurations() { return changes; }
    public void setChangingConfigurations(int configs) { changes = configs; }
    public void appendChangingConfigurations(int configs) { changes |= configs; }

    public Animator clone() {
        try {
            Animator out = (Animator) super.clone();
            if (listeners != null) out.listeners = new ArrayList<>(listeners);
            if (pauses != null) out.pauses = new ArrayList<>(pauses);
            out.paused = false;
            return out;
        } catch (CloneNotSupportedException e) {
            throw new AssertionError(e);
        }
    }

    public void setupStartValues() {}
    public void setupEndValues() {}
    public void setTarget(Object target) {}
    public boolean canReverse() { return false; }
    public void reverse() { throw new IllegalStateException("Reverse is not supported"); }
    public void setAllowRunningAsynchronously(boolean on) {}

    // What a set needs to lead another one. One that somebody else wrote is only started, and asked whether it is over.

    /** How long it goes without its delay, or -1 if it has no end. */
    long length() { return getDuration(); }

    void begin(boolean back) { start(); }
    /** Goes to a time after its beginning. True once it is over, and then everybody was told. */
    boolean pulse(long time) { return !isStarted(); }
    /** Shows how it is at that time, and tells nobody. */
    void seek(long time, boolean back) {}
}
