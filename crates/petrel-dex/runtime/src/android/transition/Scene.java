// SPDX-License-Identifier: GPL-3.0-or-later
package android.transition;

import android.content.Context;
import android.util.SparseArray;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import java.util.WeakHashMap;

/** One state of what is in a view. */
public final class Scene {
    private static final WeakHashMap<ViewGroup, Scene> NOW = new WeakHashMap<>();
    private static final WeakHashMap<ViewGroup, SparseArray<Scene>> MADE = new WeakHashMap<>();

    private final ViewGroup root;
    private Context context;
    private int layoutId;
    private View layout;
    private Runnable enter, exit;

    public static Scene getSceneForLayout(ViewGroup root, int layoutId, Context context) {
        SparseArray<Scene> all = MADE.get(root);
        if (all == null) MADE.put(root, all = new SparseArray<>());
        Scene out = all.get(layoutId);
        if (out == null) {
            out = new Scene(root);
            out.context = context;
            out.layoutId = layoutId;
            all.put(layoutId, out);
        }
        return out;
    }

    public Scene(ViewGroup sceneRoot) {
        root = sceneRoot;
    }

    public Scene(ViewGroup sceneRoot, View layout) {
        root = sceneRoot;
        this.layout = layout;
    }

    @Deprecated
    public Scene(ViewGroup sceneRoot, ViewGroup layout) {
        this(sceneRoot, (View) layout);
    }

    public ViewGroup getSceneRoot() { return root; }
    public void exit() { if (NOW.get(root) == this && exit != null) exit.run(); }

    public void enter() {
        if (layoutId > 0 || layout != null) {
            root.removeAllViews();
            if (layoutId > 0) LayoutInflater.from(context).inflate(layoutId, root);
            else root.addView(layout);
        }
        if (enter != null) enter.run();
        setCurrentScene(root, this);
    }

    static void setCurrentScene(ViewGroup root, Scene scene) {
        if (scene == null) NOW.remove(root);
        else NOW.put(root, scene);
    }

    public static Scene getCurrentScene(ViewGroup root) { return NOW.get(root); }
    public void setEnterAction(Runnable action) { enter = action; }
    public void setExitAction(Runnable action) { exit = action; }
}
