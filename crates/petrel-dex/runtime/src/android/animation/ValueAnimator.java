// SPDX-License-Identifier: GPL-3.0-or-later
package android.animation;

import android.os.Looper;
import android.os.SystemClock;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import java.util.ArrayList;
import java.util.HashMap;

public class ValueAnimator extends Animator implements Clock.Moving {
    public static final int RESTART = 1, REVERSE = 2, INFINITE = -1;

    public interface AnimatorUpdateListener {
        void onAnimationUpdate(ValueAnimator animation);
    }

    public interface DurationScaleChangeListener {
        void onChanged(float scale);
    }

    private static final TimeInterpolator PACE = new AccelerateDecelerateInterpolator();
    private static float speed = 1;
    private static final ArrayList<DurationScaleChangeListener> SPEEDS = new ArrayList<>();

    PropertyValuesHolder[] values;
    private HashMap<String, PropertyValuesHolder> named;
    private ArrayList<AnimatorUpdateListener> updates;
    private TimeInterpolator pace = PACE;
    private long duration = 300, delay;
    private int repeat, mode = RESTART;
    private float ownSpeed = -1;

    private boolean started, running, back, led, ready;
    /** The time of the clock at which it began, or -1 before the first picture; and how far it is without the delay. */
    private long base = -1, place, stopped = -1;
    /** Where it was put before it began, or -1. */
    private long put = -1;
    private int round;
    private float part;

    public static void setDurationScale(float scale) {
        speed = scale;
        for (DurationScaleChangeListener one : new ArrayList<>(SPEEDS)) one.onChanged(scale);
    }

    public static float getDurationScale() { return speed; }
    public static boolean registerDurationScaleChangeListener(DurationScaleChangeListener listener) { return SPEEDS.add(listener); }
    public static boolean unregisterDurationScaleChangeListener(DurationScaleChangeListener listener) { return SPEEDS.remove(listener); }
    public static boolean areAnimatorsEnabled() { return speed != 0; }

    public ValueAnimator() {}

    public static ValueAnimator ofInt(int... values) {
        ValueAnimator out = new ValueAnimator();
        out.setIntValues(values);
        return out;
    }

    public static ValueAnimator ofArgb(int... values) {
        ValueAnimator out = ofInt(values);
        out.setEvaluator(ArgbEvaluator.getInstance());
        return out;
    }

    public static ValueAnimator ofFloat(float... values) {
        ValueAnimator out = new ValueAnimator();
        out.setFloatValues(values);
        return out;
    }

    public static ValueAnimator ofPropertyValuesHolder(PropertyValuesHolder... values) {
        ValueAnimator out = new ValueAnimator();
        out.setValues(values);
        return out;
    }

    public static ValueAnimator ofObject(TypeEvaluator evaluator, Object... values) {
        ValueAnimator out = new ValueAnimator();
        out.setObjectValues(values);
        out.setEvaluator(evaluator);
        return out;
    }

    private boolean none() { return values == null || values.length == 0; }

    public void setIntValues(int... values) {
        if (values == null || values.length == 0) return;
        if (none()) setValues(PropertyValuesHolder.ofInt("", values));
        else this.values[0].setIntValues(values);
        ready = false;
    }

    public void setFloatValues(float... values) {
        if (values == null || values.length == 0) return;
        if (none()) setValues(PropertyValuesHolder.ofFloat("", values));
        else this.values[0].setFloatValues(values);
        ready = false;
    }

    public void setObjectValues(Object... values) {
        if (values == null || values.length == 0) return;
        if (none()) setValues(PropertyValuesHolder.ofObject("", null, values));
        else this.values[0].setObjectValues(values);
        ready = false;
    }

    public void setValues(PropertyValuesHolder... values) {
        this.values = values;
        named = null;
        ready = false;
    }

    public PropertyValuesHolder[] getValues() { return values; }

    public ValueAnimator setDuration(long duration) {
        if (duration < 0) throw new IllegalArgumentException("Animators cannot have negative duration: " + duration);
        this.duration = duration;
        return this;
    }

    public void overrideDurationScale(float scale) { ownSpeed = scale; }
    private float speed() { return ownSpeed >= 0 ? ownSpeed : speed; }
    public long getDuration() { return duration; }
    public long getTotalDuration() { return repeat == INFINITE ? DURATION_INFINITE : delay + length(); }
    long length() { return repeat == INFINITE ? DURATION_INFINITE : duration * (repeat + 1); }

    public void setCurrentPlayTime(long time) {
        prepare();
        long all = length();
        time = Math.max(0, all >= 0 ? Math.min(all, time) : time);
        if (running) {
            float speed = speed();
            base = SystemClock.uptimeMillis() - (long) ((time + delay) * (speed <= 0 ? 1 : speed));
        } else {
            put = time;
        }
        show(time);
    }

    public void setCurrentFraction(float fraction) { setCurrentPlayTime((long) (Math.max(0, fraction) * duration)); }
    public long getCurrentPlayTime() { return running || put >= 0 ? place : 0; }
    public long getStartDelay() { return delay; }
    public void setStartDelay(long delay) { this.delay = Math.max(0, delay); }
    public static long getFrameDelay() { return 10; }
    public static void setFrameDelay(long delay) {}
    public Object getAnimatedValue() { return none() ? null : values[0].value(); }

    public Object getAnimatedValue(String name) {
        if (named == null) {
            named = new HashMap<>();
            if (values != null) for (PropertyValuesHolder one : values) named.put(one.getPropertyName(), one);
        }
        PropertyValuesHolder one = named.get(name);
        return one == null ? null : one.value();
    }

    public void setRepeatCount(int count) { repeat = count; }
    public int getRepeatCount() { return repeat; }
    public void setRepeatMode(int mode) { this.mode = mode; }
    public int getRepeatMode() { return mode; }

    public void addUpdateListener(AnimatorUpdateListener listener) {
        if (updates == null) updates = new ArrayList<>();
        updates.add(listener);
    }

    public void removeAllUpdateListeners() { updates = null; }

    public void removeUpdateListener(AnimatorUpdateListener listener) {
        if (updates == null) return;
        updates.remove(listener);
        if (updates.isEmpty()) updates = null;
    }

    public void setInterpolator(TimeInterpolator pace) { this.pace = pace != null ? pace : new LinearInterpolator(); }
    public TimeInterpolator getInterpolator() { return pace; }
    public void setEvaluator(TypeEvaluator evaluator) { if (evaluator != null && !none()) values[0].setEvaluator(evaluator); }

    /** Before the first value is needed. */
    void prepare() {
        if (ready) return;
        ready = true;
        if (values != null) for (PropertyValuesHolder one : values) one.init();
    }

    final void unprepare() { ready = false; }
    final boolean prepared() { return ready; }

    /** How far the round is that is shown at a time, before the pace. */
    private float fraction(long time) {
        long rounds = duration > 0 ? time / duration : repeat == INFINITE ? 0 : repeat;
        float part = duration > 0 ? (float) (time % duration) / duration : 1;
        if (repeat != INFINITE && (duration == 0 || time >= duration * (repeat + 1))) {
            rounds = repeat;
            part = 1;
        }
        round = (int) Math.min(rounds, Integer.MAX_VALUE);
        if (back) {
            part = 1 - part;
            if (repeat != INFINITE) rounds = repeat - rounds;
        }
        return mode == REVERSE && rounds % 2 == 1 ? 1 - part : part;
    }

    private void show(long time) {
        place = time;
        animateValue(fraction(time));
    }

    void animateValue(float fraction) {
        part = pace.getInterpolation(fraction);
        if (values != null) for (PropertyValuesHolder one : values) one.go(part);
        if (updates == null) return;
        for (int i = 0; updates != null && i < updates.size(); i++) updates.get(i).onAnimationUpdate(this);
    }

    public float getAnimatedFraction() { return part; }

    private void go(boolean back) {
        if (Looper.myLooper() == null) throw new android.util.AndroidRuntimeException("Animators may only be run on Looper threads");
        this.back = back;
        started = true;
        running = paused = led = false;
        base = stopped = -1;
        place = 0;
        round = 0;
        Clock.get().add(this);
        if (delay == 0 || put >= 0 || back) {
            open();
            if (!started) return;
            long from = Math.max(0, put);
            show(from);
            if (from > 0) base = SystemClock.uptimeMillis() - (long) ((from + delay) * (speed() <= 0 ? 1 : speed()));
        }
        put = -1;
    }

    private void open() {
        prepare();
        running = true;
        tell(START, back);
    }

    public void start() { go(false); }

    public void frame(long now) {
        if (!started) {
            Clock.get().remove(this);
            return;
        }
        if (paused) {
            if (stopped < 0) stopped = now;
            return;
        }
        if (stopped >= 0) {
            if (base >= 0) base += now - stopped;
            stopped = -1;
        }
        // One that goes backwards has its delay after the end, which nobody sees.
        float speed = speed();
        if (base < 0) base = speed <= 0 ? now : now - (running ? (long) (delay * speed) : 0);
        long time = speed <= 0 ? Long.MAX_VALUE / 4 : (long) ((now - base) / speed) - delay;
        if (time < 0) return;
        if (!running) open();
        if (started) move(time);
    }

    /** Shows that time, and says so if another round has begun or if it is over. */
    private boolean move(long time) {
        long all = length();
        if (all < 0 && duration == 0) time = 0;
        boolean over = all >= 0 && time >= all;
        int before = round;
        if (over) time = all;
        place = time;
        float fraction = fraction(time);
        if (round > before && !over) tell(REPEAT, back);
        if (!started) return true;
        animateValue(fraction);
        if (over && started) finish();
        return over || !started;
    }

    private void finish() {
        boolean told = running;
        started = running = paused = false;
        base = -1;
        if (!led) Clock.get().remove(this);
        led = false;
        if (told) tell(END, back);
    }

    public void cancel() {
        if (!started) return;
        if (!running && listeners != null) tell(START, back);
        running = true;
        tell(CANCEL, back);
        if (started) finish();
    }

    public void end() {
        if (!started) go(false);
        if (!running) open();
        if (!started) return;
        long all = length();
        if (all >= 0) {
            round = repeat;
            show(all);
        } else {
            animateValue(mode == REVERSE || back ? 0 : 1);
        }
        if (started) finish();
    }

    public boolean isRunning() { return running; }
    public boolean isStarted() { return started; }

    public void reverse() {
        if (!running) {
            go(!back || !started);
            return;
        }
        // From where it is, the other way.
        long all = length(), time = all >= 0 ? all - place : duration == 0 ? 0 : duration - place % duration;
        back = !back;
        place = time;
        fraction(time);
        float speed = speed();
        base = SystemClock.uptimeMillis() - (long) ((time + delay) * (speed <= 0 ? 1 : speed));
    }

    public boolean canReverse() { return true; }
    public void commitAnimationFrame(long time) {}

    public boolean doAnimationFrame(long time) {
        frame(time);
        return !started;
    }

    void begin(boolean back) {
        if (started) cancel();
        this.back = back;
        started = led = true;
        running = paused = false;
        place = 0;
        round = 0;
        put = -1;
        open();
    }

    boolean pulse(long time) { return !started || move(time); }

    void seek(long time, boolean back) {
        prepare();
        boolean was = this.back;
        this.back = back;
        long all = length();
        show(all >= 0 ? Math.min(all, time) : time);
        this.back = was;
    }

    public ValueAnimator clone() {
        ValueAnimator out = (ValueAnimator) super.clone();
        out.updates = updates == null ? null : new ArrayList<>(updates);
        out.started = out.running = out.back = out.led = out.ready = false;
        out.base = out.stopped = out.put = -1;
        out.place = 0;
        out.named = null;
        if (values != null) {
            out.values = new PropertyValuesHolder[values.length];
            for (int i = 0; i < values.length; i++) out.values[i] = values[i].clone();
        }
        return out;
    }

    public static int getCurrentAnimationsCount() { return Clock.get().moving.size(); }

    public String toString() {
        StringBuilder out = new StringBuilder("ValueAnimator@").append(Integer.toHexString(hashCode()));
        if (values != null) for (PropertyValuesHolder one : values) out.append("\n    ").append(one);
        return out.toString();
    }
}
