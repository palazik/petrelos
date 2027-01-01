// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import android.content.Context;
import android.graphics.Canvas;
import android.view.Choreographer;
import android.view.Display;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import java.util.ArrayList;

/** All windows of the app, one above the other, and when they are drawn. */
public final class Screen {
    private Screen() {}

    private static final Display DISPLAY = new Display();
    /** From back to front. */
    static final ArrayList<ViewRoot> ROOTS = new ArrayList<>();
    /** Windows that are on their way out. */
    private static final ArrayList<ViewRoot> LEAVING = new ArrayList<>();
    private static volatile boolean dirty = true;
    private static ViewRoot touched;
    private static long downTime;
    private static boolean fingerDown;

    public static Display display() { return DISPLAY; }

    public static WindowManager manager(Context context) { return new Manager(); }

    private static final class Manager implements WindowManager {
        public Display getDefaultDisplay() { return DISPLAY; }

        public void addView(View view, ViewGroup.LayoutParams params) {
            if (find(view) != null) throw new IllegalStateException("View " + view + " has already been added to the window manager.");
            ViewRoot root = new ViewRoot(view, (WindowManager.LayoutParams) params);
            int at = ROOTS.size();
            // Dialogs and menus stay above activities.
            while (at > 0 && ROOTS.get(at - 1).params.type > root.params.type && root.params.type < WindowManager.LayoutParams.FIRST_SUB_WINDOW) at--;
            ROOTS.add(at, root);
            root.attach();
            focusMoves();
            changed();
        }

        public void updateViewLayout(View view, ViewGroup.LayoutParams params) {
            view.setLayoutParams(params);
            ViewRoot root = find(view);
            if (root == null) throw new IllegalArgumentException("View=" + view + " not attached to window manager");
            if (root.params != params) root.params.copyFrom((WindowManager.LayoutParams) params);
            root.requestLayout();
            focusMoves();
        }

        public void removeView(View view) {
            ViewRoot root = find(view);
            if (root == null) throw new IllegalArgumentException("View=" + view + " not attached to window manager");
            ROOTS.remove(root);
            if (touched == root) touched = null;
            if (root.leaves(ROOTS.isEmpty())) LEAVING.add(root);
            root.detach();
            focusMoves();
            changed();
        }

        public void removeViewImmediate(View view) { removeView(view); }
    }

    static ViewRoot find(View view) {
        for (int i = 0; i < ROOTS.size(); i++) if (ROOTS.get(i).view == view) return ROOTS.get(i);
        return null;
    }

    /** The one that gets keys and text. */
    static ViewRoot front() {
        for (int i = ROOTS.size() - 1; i >= 0; i--) {
            ViewRoot root = ROOTS.get(i);
            if ((root.params.flags & WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) == 0 && root.view.getVisibility() == View.VISIBLE) return root;
        }
        return null;
    }

    private static void focusMoves() {
        ViewRoot front = front();
        for (Object one : ROOTS.toArray()) ((ViewRoot) one).focus(one == front);
    }

    /** It is as wide now as it was high. */
    static void turned() {
        for (Object one : ROOTS.toArray()) ((ViewRoot) one).askInsets();
        LEAVING.clear();
        changed();
    }

    public static void changed() {
        if (dirty) return;
        dirty = true;
        if (Thread.currentThread() != Main.thread) Host.wake();
    }

    public static void wantFrame(long when) { if (Thread.currentThread() != Main.thread) Host.wake(); }

    /** Two frames are never closer than this, so that an app which always wants one more cannot stop the clock. */
    private static final int GAP = 4;
    private static long last = -GAP;

    /** When the next frame is due, or a time that never comes. */
    static long next() {
        long next = dirty ? 0 : Choreographer.getInstance().petrelNext();
        return next == Long.MAX_VALUE ? next : Math.max(next, last + GAP);
    }

    /** Draws everything that is there, if something has changed. */
    static void frame(long now) {
        if (now < last + GAP) return;
        if (Choreographer.getInstance().petrelNext() <= now) last = now;
        Choreographer.getInstance().petrelRun(now);
        if (!dirty) return;
        last = now;
        boolean again = false;
        for (Object one : ROOTS.toArray()) again |= ((ViewRoot) one).prepare(now);
        if (again) return;
        dirty = false;
        int width = Host.width(), height = Host.height(), first = 0;
        for (int i = ROOTS.size() - 1; i > 0 && first == 0; i--) if (ROOTS.get(i).covers(width, height)) first = i;
        Canvas canvas = new Canvas();
        canvas.petrelStart(width, height);
        boolean moves = false;
        for (int i = first; i < ROOTS.size(); i++) moves |= ROOTS.get(i).draw(canvas, now);
        for (int i = LEAVING.size() - 1; i >= 0; i--) {
            if (LEAVING.get(i).draw(canvas, now)) moves = true;
            else LEAVING.remove(i);
        }
        Draw.show(canvas.petrel);
        if (moves) Choreographer.getInstance().petrelPost(Screen::changed, null, 0);
    }

    // ---- What people do

    static void touch(int kind, float x, float y) {
        int action = kind == Host.DOWN ? MotionEvent.ACTION_DOWN : kind == Host.UP ? MotionEvent.ACTION_UP : kind == Host.MOVE ? MotionEvent.ACTION_MOVE : MotionEvent.ACTION_CANCEL;
        long now = Host.now();
        if (action == MotionEvent.ACTION_DOWN) {
            downTime = now;
            touched = null;
            for (int i = ROOTS.size() - 1; i >= 0 && touched == null; i--) {
                ViewRoot root = ROOTS.get(i);
                int flags = root.params.flags;
                if ((flags & WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) != 0 || root.view.getVisibility() != View.VISIBLE) continue;
                boolean inside = x >= root.x && y >= root.y && x < root.x + root.view.getWidth() && y < root.y + root.view.getHeight();
                boolean modal = (flags & (WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)) == 0;
                if (inside || modal) {
                    touched = root;
                } else if ((flags & WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH) != 0) {
                    send(root, MotionEvent.ACTION_OUTSIDE, now, x, y);
                }
            }
        }
        fingerDown = action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE && fingerDown;
        if (touched != null) send(touched, action, now, x, y);
        if (!fingerDown) touched = null;
    }

    private static final int[] ID = {0};
    private static final float[] PX = {0}, PY = {0};

    private static void send(ViewRoot root, int action, long now, float x, float y) {
        PX[0] = x;
        PY[0] = y;
        MotionEvent event = MotionEvent.petrel(downTime, now, action, 1, ID, PX, PY, root.x, root.y);
        root.touch(event);
        event.recycle();
    }

    static void key(int code) {
        ViewRoot root = front();
        long now = Host.now();
        if (root == null) return;
        root.key(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0));
        if (ROOTS.contains(root)) root.key(new KeyEvent(now, now, KeyEvent.ACTION_UP, code, 0));
    }

    static void type(String text) { if (front() != null) front().type(text); }

    /** The size of the screen has changed. */
    static void resized() { for (ViewRoot root : ROOTS) root.requestLayout(); }
}
