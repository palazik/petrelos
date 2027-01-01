// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.drawable;

import android.content.res.Resources;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import java.io.IOException;
import java.util.ArrayList;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/** Shows a small film on its way from one state to another. */
public class AnimatedStateListDrawable extends StateListDrawable {
    private static final int[] ITEM = {android.R.attr.id, android.R.attr.drawable};
    private static final int[] WAY = {android.R.attr.fromId, android.R.attr.toId, android.R.attr.drawable, android.R.attr.reversible};

    /** From which id to which one there is a film. The films are children like the others, for a state that never comes. */
    static final class Ways {
        final ArrayList<Integer> ids = new ArrayList<>();
        /** From, to, child, whether backwards is fine. */
        final ArrayList<int[]> ways = new ArrayList<>();

        Ways copy(boolean own, Resources res) {
            Ways out = new Ways();
            out.ids.addAll(ids);
            out.ways.addAll(ways);
            return out;
        }

        int id(int child) { return child >= 0 && child < ids.size() ? ids.get(child) : 0; }

        void name(int child, int id) {
            while (ids.size() <= child) ids.add(0);
            ids.set(child, id);
        }
    }

    private static final int[] NEVER = {android.R.attr.state_enabled, -android.R.attr.state_enabled};

    private Animatable film;
    private int goal = -1, origin = -1;
    private boolean backwards;
    private Runnable end;

    public AnimatedStateListDrawable() {
        super(Held.MOVING);
        held().ways = new Ways();
    }

    public void addState(int[] states, Drawable one, int id) {
        if (one == null) throw new IllegalArgumentException("Drawable must not be null");
        int at = add(one, states);
        held().ways.name(at, id);
        onStateChange(getState());
    }

    public <T extends Drawable & Animatable> void addTransition(int from, int to, T film, boolean reversible) {
        if (film == null) throw new IllegalArgumentException("Transition drawable must not be null");
        way(from, to, film, reversible);
    }

    private void way(int from, int to, Drawable film, boolean reversible) {
        int at = add(film, NEVER);
        held().ways.ways.add(new int[] {from, to, at, reversible ? 1 : 0});
    }

    public boolean isStateful() { return true; }

    private int find(int from, int to) {
        ArrayList<int[]> ways = held().ways.ways;
        for (int i = 0; i < ways.size(); i++) if (ways.get(i)[0] == from && ways.get(i)[1] == to) return i;
        return -1;
    }

    protected boolean onStateChange(int[] state) {
        // While the first one's fields are made there is nothing to go to yet.
        if (held().ways == null) return false;
        int next = fitting(state);
        boolean changed = next != (film != null ? goal : getCurrentIndex()) && (move(next) || selectDrawable(next));
        Drawable shown = getCurrent();
        return shown != null && shown.setState(state) || changed;
    }

    private boolean move(int next) {
        int now = film != null ? goal : getCurrentIndex();
        if (film != null && next == origin && film instanceof AnimatedVectorDrawable && ((AnimatedVectorDrawable) film).canReverse()) {
            backwards = !backwards;
            ((AnimatedVectorDrawable) film).reverse();
            origin = goal;
            goal = next;
            return true;
        }
        quit();
        if (now < 0 || next < 0) return false;
        int from = held().ways.id(now), to = held().ways.id(next);
        if (from == 0 || to == 0) return false;
        int at = find(from, to);
        boolean back = false;
        if (at < 0 && (at = find(to, from)) >= 0) {
            back = held().ways.ways.get(at)[3] != 0;
            if (!back) return false;
        }
        if (at < 0) return false;
        int child = held().ways.ways.get(at)[2];
        Drawable picture = all.getChild(child);
        if (!(picture instanceof Animatable)) return false;
        selectDrawable(child);
        film = (Animatable) picture;
        origin = now;
        goal = next;
        backwards = back;
        play(picture, back);
        return true;
    }

    private void play(Drawable picture, boolean back) {
        long time;
        if (picture instanceof AnimationDrawable) {
            AnimationDrawable frames = (AnimationDrawable) picture;
            time = frames.getTotalDuration();
            frames.setOneShot(true);
            if (back) {
                Backwards run = new Backwards(frames);
                film = run;
                run.start();
            } else {
                frames.start();
            }
        } else {
            if (picture instanceof AnimatedVectorDrawable) {
                AnimatedVectorDrawable vector = (AnimatedVectorDrawable) picture;
                time = vector.getTotalDuration();
                vector.reset();
                if (back && vector.canReverse()) {
                    vector.reverse();
                } else {
                    vector.start();
                }
                // Its end is heard of from itself, as it can be turned around.
                vector.petrelEnd = this::arrive;
                return;
            }
            film.start();
            time = 300;
        }
        end = this::arrive;
        scheduleSelf(end, android.os.SystemClock.uptimeMillis() + time);
    }

    private final class Backwards implements Animatable, Runnable {
        private final AnimationDrawable frames;
        private int at;
        private boolean on;

        Backwards(AnimationDrawable frames) {
            this.frames = frames;
            at = frames.getNumberOfFrames();
        }

        public void start() { on = true; run(); }
        public void stop() { on = false; unscheduleSelf(this); }
        public boolean isRunning() { return on; }

        public void run() {
            if (!on || --at < 0) return;
            frames.selectDrawable(at);
            scheduleSelf(this, android.os.SystemClock.uptimeMillis() + frames.getDuration(at));
        }
    }

    /** The film is over: the real one comes. */
    private void arrive() {
        int next = goal;
        quit();
        selectDrawable(next);
        invalidateSelf();
    }

    private void quit() {
        if (film == null) return;
        if (film instanceof AnimatedVectorDrawable) ((AnimatedVectorDrawable) film).petrelEnd = null;
        if (end != null) unscheduleSelf(end);
        end = null;
        film.stop();
        film = null;
        goal = origin = -1;
    }

    public void jumpToCurrentState() {
        super.jumpToCurrentState();
        if (film == null) return;
        int next = goal;
        quit();
        selectDrawable(next);
    }

    public boolean setVisible(boolean visible, boolean restart) {
        boolean changed = super.setVisible(visible, restart);
        if (film != null && (changed || restart)) {
            if (visible) film.start();
            else jumpToCurrentState();
        }
        return changed;
    }

    public void inflate(Resources res, XmlPullParser parser, AttributeSet set, Resources.Theme theme) throws XmlPullParserException, IOException {
        head(res, parser, set, theme);
        for (int depth = parser.getDepth() + 1; inner(parser, depth); ) {
            if (parser.getName().equals("item")) {
                int[] states = states(set);
                TypedArray a = obtainAttributes(res, theme, set, ITEM);
                int id = a.getResourceId(0, 0);
                a.recycle();
                held().ways.name(add(item(res, parser, set, theme, "item"), states), id);
            } else if (parser.getName().equals("transition")) {
                TypedArray a = obtainAttributes(res, theme, set, WAY);
                int from = a.getResourceId(0, -1), to = a.getResourceId(1, -1);
                Drawable film = a.hasValue(2) ? a.getDrawable(2) : null;
                boolean back = a.getBoolean(3, false);
                a.recycle();
                way(from, to, film != null ? film : child(res, parser, set, theme, "transition"), back);
            }
        }
        onStateChange(getState());
    }
}
