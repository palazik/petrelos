// SPDX-License-Identifier: GPL-3.0-or-later
package android.transition;

import android.util.ArrayMap;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import java.util.ArrayList;
import java.util.WeakHashMap;

public class TransitionManager {
    private static final WeakHashMap<ViewGroup, ArrayList<Transition>> RUNNING = new WeakHashMap<>();
    private static final ArrayList<ViewGroup> WAITING = new ArrayList<>();
    private static Transition usual = new AutoTransition();

    private final ArrayMap<Scene, Transition> to = new ArrayMap<>();
    private final ArrayMap<Scene, ArrayMap<Scene, Transition>> between = new ArrayMap<>();

    public void setDefaultTransition(Transition transition) { usual = transition; }
    public static Transition getDefaultTransition() { return usual; }
    public void setTransition(Scene scene, Transition transition) { to.put(scene, transition); }

    public void setTransition(Scene from, Scene scene, Transition transition) {
        ArrayMap<Scene, Transition> all = between.get(scene);
        if (all == null) between.put(scene, all = new ArrayMap<>());
        all.put(from, transition);
    }

    public Transition getTransition(Scene scene) {
        Scene now = scene.getSceneRoot() == null ? null : Scene.getCurrentScene(scene.getSceneRoot());
        ArrayMap<Scene, Transition> all = now == null ? null : between.get(scene);
        Transition out = all == null ? null : all.get(now);
        if (out == null) out = to.get(scene);
        return out != null ? out : usual;
    }

    public void transitionTo(Scene scene) { change(scene, getTransition(scene)); }
    public static void go(Scene scene) { change(scene, usual); }
    public static void go(Scene scene, Transition transition) { change(scene, transition); }

    private static void change(Scene scene, Transition transition) {
        ViewGroup root = scene.getSceneRoot();
        if (WAITING.contains(root)) return;
        Scene old = Scene.getCurrentScene(root);
        if (transition == null) {
            if (old != null) old.exit();
            scene.enter();
            return;
        }
        WAITING.add(root);
        Transition own = transition.clone();
        prepare(root, own);
        scene.enter();
        runBeforeDraw(root, own);
    }

    private static void prepare(ViewGroup root, Transition transition) {
        ArrayList<Transition> running = RUNNING.get(root);
        if (running != null) for (Transition one : running.toArray(new Transition[0])) one.pause(root);
        if (transition != null) transition.look(root, true);
        Scene old = Scene.getCurrentScene(root);
        if (old != null) old.exit();
    }

    /** The new places are known just before the next picture is drawn. */
    private static void runBeforeDraw(ViewGroup root, Transition transition) {
        if (transition == null) {
            WAITING.remove(root);
            return;
        }
        final class Wait implements ViewTreeObserver.OnPreDrawListener, View.OnAttachStateChangeListener {
            final ViewTreeObserver observer = root.getViewTreeObserver();

            void away() {
                (observer.isAlive() ? observer : root.getViewTreeObserver()).removeOnPreDrawListener(this);
                root.removeOnAttachStateChangeListener(this);
            }

            public void onViewAttachedToWindow(View view) {}

            public void onViewDetachedFromWindow(View view) {
                away();
                WAITING.remove(root);
                ArrayList<Transition> running = RUNNING.get(root);
                if (running != null) for (Transition one : running.toArray(new Transition[0])) one.resume(root);
            }

            public boolean onPreDraw() {
                away();
                if (!WAITING.remove(root)) return true;
                ArrayList<Transition> running = RUNNING.get(root);
                if (running == null) RUNNING.put(root, running = new ArrayList<>());
                Transition[] before = running.toArray(new Transition[0]);
                running.add(transition);
                transition.addListener(new TransitionListenerAdapter() {
                    public void onTransitionEnd(Transition over) {
                        ArrayList<Transition> all = RUNNING.get(root);
                        if (all != null) all.remove(transition);
                        over.removeListener(this);
                    }
                });
                transition.look(root, false);
                for (Transition one : before) one.resume(root);
                transition.play(root);
                return true;
            }
        }
        Wait wait = new Wait();
        root.addOnAttachStateChangeListener(wait);
        wait.observer.addOnPreDrawListener(wait);
        root.invalidate();
    }

    public static void beginDelayedTransition(ViewGroup root) { beginDelayedTransition(root, null); }

    public static void beginDelayedTransition(ViewGroup root, Transition transition) {
        if (WAITING.contains(root) || !root.isLaidOut()) return;
        WAITING.add(root);
        Transition own = (transition == null ? usual : transition).clone();
        prepare(root, own);
        Scene.setCurrentScene(root, null);
        runBeforeDraw(root, own);
    }

    public static void endTransitions(ViewGroup root) {
        WAITING.remove(root);
        ArrayList<Transition> running = RUNNING.get(root);
        if (running == null) return;
        Transition[] all = running.toArray(new Transition[0]);
        for (int i = all.length - 1; i >= 0; i--) all[i].finish(root);
    }
}
