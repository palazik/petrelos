// SPDX-License-Identifier: GPL-3.0-or-later
package android.animation;

import android.os.SystemClock;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

/** Several animations, together or one after another. It leads all of them on one time line. */
public final class AnimatorSet extends Animator implements Clock.Moving {
    private static final long NEVER = Long.MAX_VALUE / 4;

    private static final class Node {
        final Animator one;
        /** What begins together with it, and what has to end before. */
        final ArrayList<Node> with = new ArrayList<>(), after = new ArrayList<>();
        long wait;
        long from, to;
        boolean placed, placing, begun, over;

        Node(Animator one) {
            this.one = one;
        }
    }

    public class Builder {
        private final Node node;

        Builder(Node node) {
            this.node = node;
        }

        public Builder with(Animator one) {
            Node other = node(one);
            node.with.add(other);
            other.with.add(node);
            return this;
        }

        public Builder before(Animator one) {
            node(one).after.add(node);
            return this;
        }

        public Builder after(Animator one) {
            node.after.add(node(one));
            return this;
        }

        public Builder after(long delay) {
            node.wait = Math.max(node.wait, delay);
            return this;
        }
    }

    private ArrayList<Node> nodes = new ArrayList<>();
    private ArrayList<Node> order;
    private long delay, duration = -1, all;
    private TimeInterpolator pace;
    private boolean started, running, back, led;
    private long base = -1, place, stopped = -1, put = -1;

    public AnimatorSet() {}

    private Node node(Animator one) {
        for (Node node : nodes) if (node.one == one) return node;
        Node out = new Node(one);
        nodes.add(out);
        order = null;
        return out;
    }

    public void playTogether(Animator... items) {
        if (items == null || items.length == 0) return;
        Builder first = play(items[0]);
        for (int i = 1; i < items.length; i++) first.with(items[i]);
    }

    public void playTogether(Collection<Animator> items) { if (items != null) playTogether(items.toArray(new Animator[0])); }

    public void playSequentially(Animator... items) {
        if (items == null) return;
        if (items.length == 1) play(items[0]);
        for (int i = 0; i < items.length - 1; i++) play(items[i]).before(items[i + 1]);
    }

    public void playSequentially(List<Animator> items) { if (items != null) playSequentially(items.toArray(new Animator[0])); }

    public ArrayList<Animator> getChildAnimations() {
        ArrayList<Animator> out = new ArrayList<>();
        for (Node node : nodes) out.add(node.one);
        return out;
    }

    public Builder play(Animator one) {
        if (one == null) return null;
        order = null;
        return new Builder(node(one));
    }

    public void setTarget(Object target) {
        for (Node node : nodes) if (node.one instanceof AnimatorSet || node.one instanceof ObjectAnimator) node.one.setTarget(target);
    }

    public void setInterpolator(TimeInterpolator pace) { this.pace = pace; }
    public TimeInterpolator getInterpolator() { return pace; }
    public long getStartDelay() { return delay; }
    public void setStartDelay(long delay) { this.delay = Math.max(0, delay); }
    public long getDuration() { return duration; }

    public AnimatorSet setDuration(long duration) {
        if (duration < 0) throw new IllegalArgumentException("duration must be a value of zero or greater");
        this.duration = duration;
        order = null;
        return this;
    }

    public void setupStartValues() { for (Node node : nodes) node.one.setupStartValues(); }
    public void setupEndValues() { for (Node node : nodes) node.one.setupEndValues(); }

    /** When each of them begins and ends. */
    private void plan() {
        for (Node node : nodes) {
            if (duration >= 0) node.one.setDuration(duration);
            if (pace != null) node.one.setInterpolator(pace);
            node.placed = node.placing = false;
        }
        all = 0;
        for (Node node : nodes) {
            place(node);
            all = Math.max(all, node.to);
        }
        order = new ArrayList<>(nodes);
        Collections.sort(order, (a, b) -> Long.compare(a.from, b.from));
    }

    private static void place(Node node) {
        if (node.placed || node.placing) return;
        // All that begin together wait for what any of them waits for.
        ArrayList<Node> group = new ArrayList<>();
        HashSet<Node> seen = new HashSet<>();
        group.add(node);
        seen.add(node);
        for (int i = 0; i < group.size(); i++) for (Node other : group.get(i).with) if (seen.add(other)) group.add(other);
        for (Node one : group) one.placing = true;
        long from = 0;
        for (Node one : group) {
            from = Math.max(from, one.wait);
            for (Node before : one.after) {
                if (seen.contains(before)) continue;
                place(before);
                from = Math.max(from, before.to + one.wait);
            }
        }
        for (Node one : group) {
            long length = one.one.length();
            one.from = Math.min(NEVER, from + one.one.getStartDelay());
            one.to = length < 0 || one.from >= NEVER ? NEVER : one.from + length;
            one.placing = false;
            one.placed = true;
        }
    }

    long length() {
        plan();
        return all >= NEVER ? DURATION_INFINITE : all;
    }

    public long getTotalDuration() {
        long length = length();
        return length < 0 ? length : length + delay;
    }

    private void go(boolean back) {
        plan();
        this.back = back;
        started = true;
        running = paused = led = false;
        base = stopped = -1;
        place = 0;
        for (Node node : nodes) node.begun = node.over = false;
        if (nodes.isEmpty()) {
            open();
            finish();
            return;
        }
        Clock.get().add(this);
        if (delay == 0 || put >= 0 || back) {
            open();
            long from = Math.max(0, put);
            if (from > 0) base = SystemClock.uptimeMillis() - (long) (from * scale());
            if (started) move(from, false);
        }
        put = -1;
    }

    private static float scale() { return ValueAnimator.getDurationScale() <= 0 ? 1 : ValueAnimator.getDurationScale(); }

    private void open() {
        running = true;
        tell(START, back);
    }

    public void start() { if (!started) go(false); }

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
        boolean still = ValueAnimator.getDurationScale() <= 0;
        if (base < 0) base = now + (running || still ? 0 : (long) (delay * scale()));
        if (now < base) return;
        if (!running) open();
        if (started) move(still ? NEVER - 1 : (long) ((now - base) / scale()), true);
    }

    /** Leads every one to that time. */
    private boolean move(long time, boolean end) {
        place = time;
        boolean over = true;
        for (int i = 0, n = order.size(); i < n && started; i++) {
            // Backwards the last one is the first.
            Node node = order.get(back ? n - 1 - i : i);
            if (node.over) continue;
            long from = back ? all - node.to : node.from;
            if (time < from) {
                over = false;
                continue;
            }
            if (!node.begun) {
                node.begun = true;
                node.one.begin(back);
            }
            if (!started) return true;
            if (!end && time == from && node.to > node.from) node.one.pulse(0);
            else node.over = node.one.pulse(time - from);
            over &= node.over;
        }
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
        if (!running) tell(START, back);
        running = true;
        tell(CANCEL, back);
        if (!started) return;
        for (Node node : new ArrayList<>(nodes)) if (node.begun && !node.over) node.one.cancel();
        if (started) finish();
    }

    public void end() {
        if (!started) go(false);
        if (!started) return;
        if (!running) open();
        for (int i = 0, n = order.size(); i < n && started; i++) {
            Node node = order.get(back ? n - 1 - i : i);
            if (node.over) continue;
            if (!node.begun) node.one.begin(back);
            node.begun = node.over = true;
            if (node.one.isStarted()) node.one.end();
        }
        if (started) finish();
    }

    public boolean isRunning() { return started && running; }
    public boolean isStarted() { return started; }

    public void pause() {
        boolean was = paused;
        super.pause();
        if (!was && paused) for (Node node : nodes) if (node.begun && !node.over) node.one.pause();
    }

    public void resume() {
        boolean was = paused;
        super.resume();
        if (was && !paused) for (Node node : nodes) if (node.begun && !node.over) node.one.resume();
    }

    public void setCurrentPlayTime(long time) {
        if (!started) plan();
        if (back && all >= NEVER) throw new UnsupportedOperationException("Error: Cannot seek in reverse in an infinite AnimatorSet");
        if (time < 0 || all < NEVER && time > all + delay) throw new UnsupportedOperationException("Error: Play time should always be in between 0 and duration.");
        time = Math.max(0, time - delay);
        if (running) {
            base = SystemClock.uptimeMillis() - (long) (time * scale());
            move(time, false);
            return;
        }
        put = time;
        place = time;
        seek(time, false);
    }

    public long getCurrentPlayTime() { return started || put >= 0 ? place : -1; }
    public boolean canReverse() { return length() >= 0; }

    public void reverse() {
        if (!canReverse()) throw new UnsupportedOperationException("Cannot reverse an infinite AnimatorSet");
        if (!running) {
            go(true);
            return;
        }
        // Each one that is on its way or over goes back from there.
        back = !back;
        long time = Math.max(0, all - place);
        for (Node node : nodes) {
            long from = back ? all - node.to : node.from;
            if (node.begun && !node.over) {
                if (node.one.isStarted()) node.one.reverse();
            } else {
                node.over = time >= (back ? all - node.from : node.to) && !node.begun;
                node.begun = node.over;
            }
            if (time < from) node.begun = node.over = false;
        }
        place = time;
        base = SystemClock.uptimeMillis() - (long) (time * scale());
    }

    public boolean doAnimationFrame(long time) {
        frame(time);
        return !started;
    }

    public void commitAnimationFrame(long time) {}

    void begin(boolean back) {
        if (started) cancel();
        plan();
        this.back = back;
        started = led = true;
        running = paused = false;
        place = 0;
        for (Node node : nodes) node.begun = node.over = false;
        open();
    }

    boolean pulse(long time) { return !started || move(time, true); }

    void seek(long time, boolean back) {
        if (order == null) plan();
        for (int i = 0, n = order.size(); i < n; i++) {
            Node node = order.get(back ? i : n - 1 - i);
            long from = back ? all - node.to : node.from;
            // What comes later shows its beginning first, so that what is there by now has the last word.
            if (time < from) node.one.seek(0, back);
        }
        for (int i = 0, n = order.size(); i < n; i++) {
            Node node = order.get(back ? n - 1 - i : i);
            long from = back ? all - node.to : node.from;
            if (time >= from) node.one.seek(time - from, back);
        }
    }

    public AnimatorSet clone() {
        AnimatorSet out = (AnimatorSet) super.clone();
        out.nodes = new ArrayList<>();
        out.order = null;
        out.started = out.running = out.back = out.led = false;
        out.base = out.stopped = out.put = -1;
        for (Node node : nodes) {
            Node copy = new Node(node.one.clone());
            copy.wait = node.wait;
            out.nodes.add(copy);
        }
        for (int i = 0; i < nodes.size(); i++) {
            Node from = nodes.get(i), to = out.nodes.get(i);
            for (Node other : from.with) to.with.add(out.nodes.get(nodes.indexOf(other)));
            for (Node other : from.after) to.after.add(out.nodes.get(nodes.indexOf(other)));
        }
        return out;
    }

    /** Whether nothing in here waits for something else. */
    public boolean shouldPlayTogether() {
        for (Node node : nodes) if (!node.after.isEmpty()) return false;
        return true;
    }

    public String toString() {
        StringBuilder out = new StringBuilder("AnimatorSet@").append(Integer.toHexString(hashCode())).append('{');
        for (Node node : nodes) out.append("\n    ").append(node.one);
        return out.append("\n}").toString();
    }
}
