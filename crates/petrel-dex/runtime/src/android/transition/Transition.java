// SPDX-License-Identifier: GPL-3.0-or-later
package android.transition;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.TimeInterpolator;
import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Path;
import android.graphics.Rect;
import android.util.ArrayMap;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AnimationUtils;
import android.widget.ListView;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Looks at the views before and after a change, and animates from one to the other.
 *
 * Only the one that is at the top of a set walks through the views; all in the set read the same values.
 */
public abstract class Transition implements Cloneable {
    public static final int MATCH_INSTANCE = 1, MATCH_NAME = 2, MATCH_ID = 3, MATCH_ITEM_ID = 4;
    private static final int[] LOOK = {android.R.attr.duration, android.R.attr.startDelay, android.R.attr.interpolator, android.R.attr.matchOrder};
    private static final String[] MATCHES = {"", "instance", "name", "id", "itemId"};
    private static final PathMotion STRAIGHT = new PathMotion() {
        public Path getPath(float startX, float startY, float endX, float endY) {
            Path out = new Path();
            out.moveTo(startX, startY);
            out.lineTo(endX, endY);
            return out;
        }
    };

    public interface TransitionListener {
        void onTransitionStart(Transition transition);
        void onTransitionEnd(Transition transition);
        void onTransitionCancel(Transition transition);
        void onTransitionPause(Transition transition);
        void onTransitionResume(Transition transition);
    }

    public abstract static class EpicenterCallback {
        public abstract Rect onGetEpicenter(Transition transition);
    }

    /** One animation of any transition that goes on now. */
    static final class Running {
        final Animator animator;
        final View view;
        final String name;
        final TransitionValues values;
        final Transition by;
        final ViewGroup root;

        Running(Animator animator, View view, TransitionValues values, Transition by, ViewGroup root) {
            this.animator = animator;
            this.view = view;
            this.values = values;
            this.by = by;
            this.root = root;
            name = by.getName();
        }
    }

    static final ArrayList<Running> RUNNING = new ArrayList<>();

    private long duration = -1, delay = -1;
    private TimeInterpolator pace;
    private int[] order = {MATCH_NAME, MATCH_INSTANCE, MATCH_ID, MATCH_ITEM_ID};
    /** Numbers, views, names and classes. */
    private ArrayList<Integer> ids = new ArrayList<>();
    private ArrayList<View> views = new ArrayList<>();
    private ArrayList<String> names;
    private ArrayList<Class> types;
    private ArrayList<Object> without = new ArrayList<>(), withoutChildren = new ArrayList<>();
    private ArrayList<TransitionListener> listeners = new ArrayList<>();
    private ArrayList<Animator> animators = new ArrayList<>();
    private EpicenterCallback epicenter;
    private PathMotion motion = STRAIGHT;
    private TransitionPropagation propagation;
    private ArrayMap<String, String> otherNames;
    private int under;
    private boolean paused, over;
    Seen before = new Seen(), after = new Seen();
    TransitionSet parent;

    public Transition() {}

    public Transition(Context context, AttributeSet attrs) {
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK);
        int time = a.getInt(0, -1), wait = a.getInt(1, -1), curve = a.getResourceId(2, 0);
        String matches = a.getString(3);
        a.recycle();
        if (time >= 0) setDuration(time);
        if (wait > 0) setStartDelay(wait);
        if (curve > 0) setInterpolator(AnimationUtils.loadInterpolator(context, curve));
        if (matches == null) return;
        ArrayList<Integer> all = new ArrayList<>();
        for (String one : matches.split(",")) {
            one = one.trim();
            if (one.isEmpty()) continue;
            int at = MATCHES.length - 1;
            while (at > 0 && !MATCHES[at].equalsIgnoreCase(one)) at--;
            if (at == 0) throw new android.view.InflateException("Unknown match type in matchOrder: '" + one + "'");
            if (!all.contains(at)) all.add(at);
        }
        int[] order = new int[all.size()];
        for (int i = 0; i < order.length; i++) order[i] = all.get(i);
        setMatchOrder(order);
    }

    public Transition setDuration(long duration) { this.duration = duration; return this; }
    public long getDuration() { return duration; }
    public Transition setStartDelay(long delay) { this.delay = delay; return this; }
    public long getStartDelay() { return delay; }
    public Transition setInterpolator(TimeInterpolator interpolator) { pace = interpolator; return this; }
    public TimeInterpolator getInterpolator() { return pace; }
    public String[] getTransitionProperties() { return null; }
    public Animator createAnimator(ViewGroup root, TransitionValues start, TransitionValues end) { return null; }
    public abstract void captureStartValues(TransitionValues values);
    public abstract void captureEndValues(TransitionValues values);

    public void setMatchOrder(int... matches) {
        if (matches == null || matches.length == 0) matches = new int[] {MATCH_NAME, MATCH_INSTANCE, MATCH_ID, MATCH_ITEM_ID};
        for (int i = 0; i < matches.length; i++) {
            if (matches[i] < MATCH_INSTANCE || matches[i] > MATCH_ITEM_ID) throw new IllegalArgumentException("matches contains invalid value");
            for (int k = 0; k < i; k++) if (matches[k] == matches[i]) throw new IllegalArgumentException("matches contains a duplicate value");
        }
        order = matches.clone();
    }

    private String nameOf(View view) { return view.getTransitionName(); }

    private static boolean in(ArrayList<Object> list, View view) {
        for (int i = 0; i < list.size(); i++) {
            Object one = list.get(i);
            if (one == view || one instanceof Integer && (Integer) one == view.getId() || one instanceof Class && ((Class) one).isInstance(view)
                || one instanceof String && one.equals(view.getTransitionName())) return true;
        }
        return false;
    }

    public boolean isValidTarget(View view) {
        if (view == null || in(without, view)) return false;
        if (ids.isEmpty() && views.isEmpty() && (names == null || names.isEmpty()) && (types == null || types.isEmpty())) return true;
        if (ids.contains(view.getId()) || views.contains(view) || names != null && names.contains(nameOf(view))) return true;
        for (int i = 0; types != null && i < types.size(); i++) if (types.get(i).isInstance(view)) return true;
        return false;
    }

    // ----- looking

    void look(ViewGroup root, boolean start) {
        Seen all = start ? before : after;
        all.clear();
        walk(root, all, start);
        for (View view : views) if (!all.containsKey(view)) take(view, all, start);
    }

    private void walk(View view, Seen all, boolean start) {
        if (in(without, view)) return;
        take(view, all, start);
        if (!(view instanceof ViewGroup) || in(withoutChildren, view)) return;
        ViewGroup group = (ViewGroup) view;
        for (int i = 0, n = group.getChildCount(); i < n; i++) walk(group.getChildAt(i), all, start);
    }

    private void take(View view, Seen all, boolean start) {
        if (!isValidTarget(view)) return;
        TransitionValues values = new TransitionValues(view);
        see(values, start);
        all.put(view, values);
    }

    void see(TransitionValues values, boolean start) {
        values.by.add(this);
        if (start) captureStartValues(values);
        else captureEndValues(values);
        if (propagation != null) propagation.captureValues(values);
    }

    /** What was seen of a view, by the whole set. */
    public TransitionValues getTransitionValues(View view, boolean start) { return parent != null ? parent.getTransitionValues(view, start) : (start ? before : after).get(view); }

    public boolean isTransitionRequired(TransitionValues start, TransitionValues end) {
        if (start == null || end == null) return false;
        String[] keys = getTransitionProperties();
        for (String key : keys != null ? keys : start.values.keySet().toArray(new String[0])) {
            Object a = start.values.get(key), b = end.values.get(key);
            if (a == null ? b != null : !a.equals(b)) return true;
        }
        return false;
    }

    // ----- playing

    private static Object itemKey(View view) {
        if (!(view.getParent() instanceof ListView)) return null;
        ListView list = (ListView) view.getParent();
        if (list.getAdapter() == null || !list.getAdapter().hasStableIds()) return null;
        int position = list.getPositionForView(view);
        return position < 0 ? null : (Object) list.getItemIdAtPosition(position);
    }

    private static Map<Object, View> keys(Seen views, int how) {
        HashMap<Object, View> out = new HashMap<>();
        for (View view : views.keySet()) {
            Object key = how == MATCH_NAME ? view.getTransitionName() : how == MATCH_ID ? view.getId() < 0 ? null : (Object) view.getId() : itemKey(view);
            if (key != null) out.put(key, out.containsKey(key) ? null : view);
        }
        return out;
    }

    void play(ViewGroup root) {
        ArrayList<TransitionValues> starts = new ArrayList<>(), ends = new ArrayList<>();
        Seen from = new Seen(), to = new Seen();
        from.putAll(before);
        to.putAll(after);
        for (int how : order) {
            if (how == MATCH_INSTANCE) {
                for (View view : from.keySet().toArray(new View[0])) {
                    if (!to.containsKey(view)) continue;
                    starts.add(from.remove(view));
                    ends.add(to.remove(view));
                }
                continue;
            }
            Map<Object, View> a = keys(from, how), b = keys(to, how);
            for (Map.Entry<Object, View> one : a.entrySet()) {
                Object key = one.getKey();
                if (how == MATCH_NAME && otherNames != null && otherNames.containsKey(key)) key = otherNames.get(key);
                View other = b.get(key);
                if (one.getValue() == null || other == null) continue;
                starts.add(from.remove(one.getValue()));
                ends.add(to.remove(other));
            }
        }
        for (TransitionValues one : from.values()) {
            starts.add(one);
            ends.add(null);
        }
        for (TransitionValues one : to.values()) {
            starts.add(null);
            ends.add(one);
        }
        // Those that go to where nothing is any more are stopped; the others go on.
        for (int i = RUNNING.size() - 1; i >= 0; i--) {
            if (i >= RUNNING.size()) continue;
            Running one = RUNNING.get(i);
            if (one.root != root) continue;
            TransitionValues start = before.get(one.view), end = after.get(one.view);
            if (start == null && end == null || !one.by.isTransitionRequired(one.values, end)) continue;
            if (one.animator.isRunning() || one.animator.isStarted()) one.animator.cancel();
            RUNNING.remove(one);
        }
        createAnimators(root, starts, ends);
        runAnimators();
    }

    void createAnimators(ViewGroup root, ArrayList<TransitionValues> starts, ArrayList<TransitionValues> ends) {
        long least = Long.MAX_VALUE;
        ArrayList<Long> waits = new ArrayList<>();
        String name = getName();
        for (int i = 0; i < starts.size(); i++) {
            TransitionValues start = starts.get(i), end = ends.get(i);
            if (start != null && !start.by.contains(this)) start = null;
            if (end != null && !end.by.contains(this)) end = null;
            if (start == null && end == null || start != null && end != null && !isTransitionRequired(start, end)) continue;
            TransitionValues now = end != null ? end : start;
            boolean already = false;
            for (Running one : RUNNING) already |= one.view == now.view && one.name.equals(name) && one.values.equals(now);
            Animator animator = already ? null : createAnimator(root, start, end);
            if (animator == null) continue;
            long wait = propagation == null ? 0 : propagation.getStartDelay(root, this, start, end);
            least = Math.min(least, wait);
            waits.add(wait);
            animators.add(animator);
            RUNNING.add(new Running(animator, now.view, now, this, root));
        }
        if (propagation == null) return;
        for (int i = 0; i < waits.size(); i++) animators.get(i).setStartDelay(waits.get(i) - least + animators.get(i).getStartDelay());
    }

    protected void runAnimators() {
        start();
        ArrayList<Animator> all = new ArrayList<>(animators);
        animators.clear();
        for (Animator one : all) {
            start();
            one.addListener(new AnimatorListenerAdapter() {
                public void onAnimationEnd(Animator animator) {
                    for (int i = RUNNING.size() - 1; i >= 0; i--) if (RUNNING.get(i).animator == animator) RUNNING.remove(i);
                }
            });
            animate(one);
        }
        end();
    }

    protected void animate(Animator animator) {
        if (animator == null) {
            end();
            return;
        }
        if (duration >= 0) animator.setDuration(duration);
        if (delay >= 0) animator.setStartDelay(delay + animator.getStartDelay());
        if (pace != null) animator.setInterpolator(pace);
        animator.addListener(new AnimatorListenerAdapter() {
            public void onAnimationEnd(Animator animation) {
                end();
                animation.removeListener(this);
            }
        });
        animator.start();
    }

    private static final int START = 0, END = 1, CANCEL = 2, PAUSE = 3, RESUME = 4;

    private void tell(int what) {
        for (TransitionListener one : listeners.toArray(new TransitionListener[0])) {
            switch (what) {
                case START: one.onTransitionStart(this); break;
                case END: one.onTransitionEnd(this); break;
                case CANCEL: one.onTransitionCancel(this); break;
                case PAUSE: one.onTransitionPause(this); break;
                default: one.onTransitionResume(this);
            }
        }
    }

    protected void start() {
        if (under++ == 0) {
            over = false;
            tell(START);
        }
    }

    protected void end() {
        if (--under != 0) return;
        over = true;
        tell(END);
        before.clear();
        after.clear();
    }

    private ArrayList<Running> mine(View root) {
        ArrayList<Running> out = new ArrayList<>();
        for (Running one : RUNNING) if (one.by == this && (root == null || one.root == root)) out.add(one);
        return out;
    }

    public void pause(View root) {
        if (over || paused) return;
        for (Running one : mine(root)) one.animator.pause();
        paused = true;
        tell(PAUSE);
    }

    public void resume(View root) {
        if (!paused) return;
        if (!over) {
            for (Running one : mine(root)) one.animator.resume();
            tell(RESUME);
        }
        paused = false;
    }

    protected void cancel() {
        for (Running one : mine(null)) one.animator.cancel();
        tell(CANCEL);
    }

    void finish(ViewGroup root) { for (Running one : mine(root)) one.animator.end(); }

    // ----- on what

    public Transition addTarget(int id) { if (id > 0) ids.add(id); return this; }

    public Transition addTarget(String name) {
        if (name == null) return this;
        if (names == null) names = new ArrayList<>();
        names.add(name);
        return this;
    }

    public Transition addTarget(Class type) {
        if (type == null) return this;
        if (types == null) types = new ArrayList<>();
        types.add(type);
        return this;
    }

    public Transition addTarget(View view) { views.add(view); return this; }
    public Transition removeTarget(int id) { ids.remove((Integer) id); return this; }
    public Transition removeTarget(String name) { if (names != null) names.remove(name); return this; }
    public Transition removeTarget(View view) { views.remove(view); return this; }
    public Transition removeTarget(Class type) { if (types != null) types.remove(type); return this; }

    private Transition mark(ArrayList<Object> list, Object what, boolean on) {
        if (what == null) return this;
        list.remove(what);
        if (on) list.add(what);
        return this;
    }

    public Transition excludeTarget(int id, boolean exclude) { return mark(without, id <= 0 ? null : (Object) id, exclude); }
    public Transition excludeTarget(String name, boolean exclude) { return mark(without, name, exclude); }
    public Transition excludeTarget(View view, boolean exclude) { return mark(without, view, exclude); }
    public Transition excludeTarget(Class type, boolean exclude) { return mark(without, type, exclude); }
    public Transition excludeChildren(int id, boolean exclude) { return mark(withoutChildren, id <= 0 ? null : (Object) id, exclude); }
    public Transition excludeChildren(View view, boolean exclude) { return mark(withoutChildren, view, exclude); }
    public Transition excludeChildren(Class type, boolean exclude) { return mark(withoutChildren, type, exclude); }
    public List<Integer> getTargetIds() { return ids; }
    public List<View> getTargets() { return views; }
    public List<String> getTargetNames() { return names; }
    public List<String> getTargetViewNames() { return names; }
    public List<Class> getTargetTypes() { return types; }

    public Transition addListener(TransitionListener listener) { listeners.add(listener); return this; }
    public Transition removeListener(TransitionListener listener) { listeners.remove(listener); return this; }
    public void setEpicenterCallback(EpicenterCallback callback) { epicenter = callback; }
    public EpicenterCallback getEpicenterCallback() { return epicenter; }
    public Rect getEpicenter() { return epicenter == null ? null : epicenter.onGetEpicenter(this); }
    public void setPathMotion(PathMotion pathMotion) { motion = pathMotion == null ? STRAIGHT : pathMotion; }
    public PathMotion getPathMotion() { return motion; }
    public void setPropagation(TransitionPropagation propagation) { this.propagation = propagation; }
    public TransitionPropagation getPropagation() { return propagation; }
    public boolean canRemoveViews() { return false; }
    public void setNameOverrides(ArrayMap<String, String> overrides) { otherNames = overrides; }
    public ArrayMap<String, String> getNameOverrides() { return otherNames; }
    public String getName() { return getClass().getName(); }

    public Transition clone() {
        try {
            Transition out = (Transition) super.clone();
            out.ids = new ArrayList<>(ids);
            out.views = new ArrayList<>(views);
            out.names = names == null ? null : new ArrayList<>(names);
            out.types = types == null ? null : new ArrayList<>(types);
            out.without = new ArrayList<>(without);
            out.withoutChildren = new ArrayList<>(withoutChildren);
            out.listeners = new ArrayList<>(listeners);
            out.animators = new ArrayList<>();
            out.before = new Seen();
            out.after = new Seen();
            out.under = 0;
            out.paused = out.over = false;
            return out;
        } catch (CloneNotSupportedException e) {
            throw new AssertionError(e);
        }
    }

    public String toString() {
        return getClass().getSimpleName() + "@" + Integer.toHexString(hashCode()) + ": " + (duration >= 0 ? "dur(" + duration + ") " : "") + (delay >= 0 ? "dly(" + delay + ") " : "")
            + (pace != null ? "interp(" + pace + ") " : "");
    }
}
