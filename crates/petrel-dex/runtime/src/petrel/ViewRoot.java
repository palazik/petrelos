// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import android.content.ClipData;
import android.graphics.Canvas;
import android.graphics.Point;
import android.graphics.Rect;
import android.os.Binder;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.view.ActionMode;
import android.view.Choreographer;
import android.view.ContextMenu;
import android.view.DragEvent;
import android.view.FocusFinder;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.ViewTreeObserver;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import java.util.ArrayList;

/** One window: the view at the top, where it is, and when it is measured and drawn. */
public final class ViewRoot implements ViewParent {
    private static final long COMES = 200, GOES = 130;

    public final View view;
    public final WindowManager.LayoutParams params;
    public final Handler handler = new Handler(Looper.getMainLooper());
    public final ViewTreeObserver observer = new ViewTreeObserver();
    public final IBinder token = new Binder();
    public final KeyEvent.DispatcherState keys = new KeyEvent.DispatcherState();
    public int x, y;
    public boolean inLayout, focused;
    /** The time of this frame, the same for everything in it. */
    public long time;
    private boolean layoutWanted = true, insetsWanted = true, attached, shown, seenInsets;
    private long came = -1, left = -1;
    private final ArrayList<View> again = new ArrayList<>();
    private Drag drag;

    ViewRoot(View view, WindowManager.LayoutParams params) {
        this.view = view;
        this.params = params;
        view.setLayoutParams(params);
    }

    void attach() {
        attached = true;
        view.petrelAttach(this, this);
        observer.petrelAttached(true);
    }

    void detach() {
        if (focused) focus(false);
        observer.petrelAttached(false);
        view.petrelDetach();
        attached = false;
        handler.removeCallbacksAndMessages(null);
        early = null;
    }

    private boolean isPanel() { return params.type >= WindowManager.LayoutParams.FIRST_SUB_WINDOW && params.type <= WindowManager.LayoutParams.LAST_SUB_WINDOW; }
    private boolean isSmall() { return view.getWidth() < Host.width() || view.getHeight() < Host.height(); }

    /** Whether it goes away in some steps. What it looked like is kept for that. */
    boolean leaves(boolean last) {
        if (!shown || last || view.getVisibility() != View.VISIBLE) return false;
        picture = new Canvas();
        picture.petrelStart(view.getWidth(), view.getHeight());
        view.draw(picture);
        left = Host.now();
        return true;
    }

    private Canvas picture;
    /** What waits for the first layout: an app asks there how large its views became. */
    private ArrayList<Runnable> early = new ArrayList<>(4);

    public void post(Runnable task) {
        synchronized (this) {
            if (early != null) {
                early.add(task);
                return;
            }
        }
        handler.post(task);
    }

    public void forget(Runnable task) {
        synchronized (this) {
            if (early != null) while (early.remove(task)) { }
        }
        handler.removeCallbacks(task);
    }

    private synchronized void begin() {
        for (Runnable one : early) handler.post(one);
        early = null;
    }

    public void dirty() { Screen.changed(); }
    private final Runnable next = () -> {
        ArrayList<View> all = new ArrayList<>(again);
        again.clear();
        for (int i = 0; i < all.size(); i++) all.get(i).petrelDirty();
    };

    /** A view wants to be drawn again in the next frame. */
    public void again(View view) {
        synchronized (again) {
            if (again.contains(view)) return;
            if (again.isEmpty()) Choreographer.getInstance().petrelPost(next, null, 0);
            again.add(view);
        }
    }

    public void wakeAt(View view, long when) {
        handler.removeCallbacksAndMessages(view);
        handler.postAtTime(view::petrelDirty, view, when + 1);
    }

    public void forget(View view) { again.remove(view); }
    /** An app that nobody sees hides its window, and on Android its views are told that it is gone. */
    public int visibility() { return attached && view.getVisibility() == View.VISIBLE ? View.VISIBLE : View.GONE; }

    // ---- A frame

    /** Measures and places everything. True if somebody wants to wait with drawing. */
    boolean prepare(long now) {
        time = now;
        for (int i = 0; layoutWanted && i < 3; i++) layout();
        if (observer.scrolled) observer.petrelScrolled();
        boolean wait = observer.dispatchOnPreDraw();
        if (layoutWanted) layout();
        if (wait) Choreographer.getInstance().petrelPost(Screen::changed, null, 0);
        return wait;
    }

    private void layout() {
        layoutWanted = false;
        inLayout = true;
        if (insetsWanted) {
            insetsWanted = false;
            view.dispatchApplyWindowInsets(insets());
        }
        int width = Host.width(), height = Host.height(), edge = params.width == -2 && !isPanel() ? Math.round(16 * Host.density()) : 0;
        view.measure(spec(params.width, width - 2 * edge), spec(params.height, height - 2 * edge));
        // Some views know only after the first look how large they want to be. Android looks twice as well.
        if (!shown) view.measure(spec(params.width, width - 2 * edge), spec(params.height, height - 2 * edge));
        int w = view.getMeasuredWidth(), h = view.getMeasuredHeight();
        int gravity = params.gravity == 0 ? isPanel() ? Gravity.TOP | Gravity.LEFT : Gravity.CENTER : params.gravity;
        Rect at = new Rect();
        Gravity.apply(gravity, w, h, new Rect(0, 0, width, height), params.x + Math.round(params.horizontalMargin * width), params.y + Math.round(params.verticalMargin * height), at);
        if ((params.flags & WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS) == 0) {
            if (at.right > width) at.offset(width - at.right, 0);
            if (at.bottom > height) at.offset(0, height - at.bottom);
            if (at.left < 0) at.offset(-at.left, 0);
            if (at.top < 0) at.offset(0, -at.top);
        }
        x = at.left;
        y = at.top;
        view.layout(0, 0, w, h);
        inLayout = false;
        if (!shown) {
            shown = true;
            if (params.softInputMode != 0 && (params.softInputMode & 15) == WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE && view.findFocus() != null) Keyboard.show(view.findFocus());
        }
        observer.dispatchOnGlobalLayout();
        if (early != null) begin();
        Screen.changed();
    }

    private static int spec(int size, int room) {
        return size >= 0 ? View.MeasureSpec.makeMeasureSpec(size, View.MeasureSpec.EXACTLY)
            : View.MeasureSpec.makeMeasureSpec(room, size == -1 ? View.MeasureSpec.EXACTLY : View.MeasureSpec.AT_MOST);
    }

    boolean covers(int width, int height) {
        return shown && came >= 0 && time - came > COMES && x <= 0 && y <= 0 && view.getWidth() >= width && view.getHeight() >= height && view.getVisibility() == View.VISIBLE
            && view.isOpaque() && params.alpha >= 1;
    }

    private static float ease(float t) { return 1 - (1 - t) * (1 - t) * (1 - t); }

    /** Draws the window. True while it comes or goes. */
    boolean draw(Canvas canvas, long now) {
        if (left < 0 && view.getVisibility() != View.VISIBLE) return false;
        // The very first window is opened by PetrelOS itself.
        if (came < 0) came = Screen.ROOTS.size() == 1 ? now - 2 * COMES : now;
        boolean goes = left >= 0;
        float t = Math.max(0, Math.min(1, goes ? 1 - (now - left) / (float) GOES : (now - came) / (float) COMES));
        if (goes && t <= 0) return false;
        t = ease(t);
        int width = view.getWidth(), height = view.getHeight();
        if ((params.flags & WindowManager.LayoutParams.FLAG_DIM_BEHIND) != 0) canvas.drawColor(Math.round(Math.min(0.6f, params.dimAmount) * t * 255) << 24);
        int count = canvas.save();
        canvas.translate(x, y);
        if (params.alpha < 1) canvas.petrelFade(params.alpha);
        if (t < 1) {
            canvas.petrelFade(t);
            if (isSmall()) canvas.scale(0.92f + 0.08f * t, 0.92f + 0.08f * t, width / 2f, isPanel() ? 0 : height / 2f);
            else canvas.translate(0, (1 - t) * 0.06f * height);
        }
        canvas.clipRect(0, 0, width, height);
        if (goes) picture.petrelPlay(canvas);
        else view.draw(canvas);
        canvas.restoreToCount(count);
        if (!goes) observer.dispatchOnDraw();
        if (drag != null) drag.draw(canvas);
        return goes || t < 1;
    }

    // ---- What people do

    void touch(MotionEvent event) {
        if (drag != null) {
            drag.move(event);
            return;
        }
        view.dispatchTouchEvent(event);
    }

    void key(KeyEvent event) { if (!view.dispatchKeyEventPreIme(event)) view.dispatchKeyEvent(event); }

    void type(String text) {
        View to = view.findFocus();
        if (to == null) return;
        InputConnection line = Keyboard.line(to);
        if (line == null) {
            for (int i = 0; i < text.length(); i++) if (KeyEvent.petrelCode(text.charAt(i)) != 0) Screen.key(KeyEvent.petrelCode(text.charAt(i)));
            return;
        }
        if (text.equals("\n")) {
            int action = Keyboard.info.imeOptions & (EditorInfo.IME_MASK_ACTION | EditorInfo.IME_FLAG_NO_ENTER_ACTION);
            boolean many = (Keyboard.info.inputType & android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0;
            if (!many && action != EditorInfo.IME_ACTION_NONE) {
                line.performEditorAction(action == EditorInfo.IME_ACTION_UNSPECIFIED ? EditorInfo.IME_ACTION_DONE : action);
                return;
            }
        }
        line.commitText(text, 1);
    }

    void focus(boolean has) {
        if (focused == has) return;
        focused = has;
        view.dispatchWindowFocusChanged(has);
        observer.petrelWindow(has);
        if (has) Keyboard.moved(view.findFocus());
        else keys.reset();
    }

    public View focus() { return view.findFocus(); }

    public void focusMoved(View old, View now) {
        View to = view.findFocus();
        observer.petrelFocus(old, now == null ? to : now);
        if (focused) Keyboard.moved(to);
    }

    public void visible(Rect out) { out.set(0, 0, Host.width(), Host.height()); }
    public WindowInsets insets() { return new WindowInsets(0, 0, 0, 0, false); }

    public void askInsets() {
        insetsWanted = true;
        requestLayout();
    }

    /** Something that a finger carries around. */
    private final class Drag {
        final View from;
        final ClipData data;
        final Object local;
        final View.DragShadowBuilder shadow;
        final Point size = new Point(), hold = new Point();
        float px = -1, py;

        Drag(View from, ClipData data, View.DragShadowBuilder shadow, Object local) {
            this.from = from;
            this.data = data;
            this.shadow = shadow;
            this.local = local;
            shadow.onProvideShadowMetrics(size, hold);
            tell(DragEvent.ACTION_DRAG_STARTED, false);
        }

        boolean tell(int action, boolean result) { return view.dispatchDragEvent(new DragEvent(action, px, py, data, local, result)); }

        void move(MotionEvent event) {
            px = event.getX();
            py = event.getY();
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_MOVE) tell(DragEvent.ACTION_DRAG_LOCATION, false);
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                boolean taken = action == MotionEvent.ACTION_UP && tell(DragEvent.ACTION_DROP, false);
                tell(DragEvent.ACTION_DRAG_ENDED, taken);
                drag = null;
            }
            dirty();
        }

        void draw(Canvas canvas) {
            if (px < 0) return;
            canvas.save();
            canvas.translate(x + px - hold.x, y + py - hold.y);
            canvas.saveLayerAlpha(null, 180);
            shadow.onDrawShadow(canvas);
            canvas.restore();
        }
    }

    public boolean startDrag(View from, ClipData data, View.DragShadowBuilder shadow, Object local) {
        if (drag != null) return false;
        long now = Host.now();
        MotionEvent cancel = MotionEvent.obtain(now, now, MotionEvent.ACTION_CANCEL, 0, 0, 0);
        view.dispatchTouchEvent(cancel);
        drag = new Drag(from, data, shadow, local);
        dirty();
        return true;
    }

    // ---- The parent of the view at the top

    public void requestLayout() {
        layoutWanted = true;
        Screen.changed();
    }

    public boolean isLayoutRequested() { return layoutWanted; }
    public void requestTransparentRegion(View child) {}
    public void invalidateChild(View child, Rect area) { Screen.changed(); }
    public ViewParent invalidateChildInParent(int[] location, Rect area) { Screen.changed(); return null; }
    public ViewParent getParent() { return null; }
    public void requestChildFocus(View child, View focused) {}
    public void recomputeViewAttributes(View child) {}
    public void clearChildFocus(View child) {}
    public boolean getChildVisibleRect(View child, Rect area, Point offset) { return area.intersect(0, 0, child.getWidth(), child.getHeight()); }
    public View focusSearch(View from, int direction) { return view instanceof ViewGroup ? FocusFinder.getInstance().findNextFocus((ViewGroup) view, from, direction) : null; }
    public void bringChildToFront(View child) {}
    public void focusableViewAvailable(View view) {}
    public boolean showContextMenuForChild(View view) { return false; }
    public void createContextMenu(ContextMenu menu) {}
    public ActionMode startActionModeForChild(View view, ActionMode.Callback callback) { return null; }
    public void childDrawableStateChanged(View child) {}
    public void requestDisallowInterceptTouchEvent(boolean disallow) {}
    public boolean requestChildRectangleOnScreen(View child, Rect area, boolean immediate) { return false; }
    public boolean requestSendAccessibilityEvent(View child, AccessibilityEvent event) { return false; }
    public void childHasTransientStateChanged(View child, boolean has) {}
    public void requestFitSystemWindows() { askInsets(); }
    public ViewParent getParentForAccessibility() { return null; }
    public void notifySubtreeAccessibilityStateChanged(View child, View source, int type) {}
    public boolean canResolveLayoutDirection() { return true; }
    public boolean isLayoutDirectionResolved() { return true; }
    public int getLayoutDirection() { return View.LAYOUT_DIRECTION_LTR; }
    public boolean canResolveTextDirection() { return true; }
    public boolean isTextDirectionResolved() { return true; }
    public int getTextDirection() { return View.TEXT_DIRECTION_FIRST_STRONG; }
    public boolean canResolveTextAlignment() { return true; }
    public boolean isTextAlignmentResolved() { return true; }
    public int getTextAlignment() { return View.TEXT_ALIGNMENT_GRAVITY; }
    public boolean onStartNestedScroll(View child, View target, int axes) { return false; }
    public void onNestedScrollAccepted(View child, View target, int axes) {}
    public void onStopNestedScroll(View target) {}
    public void onNestedScroll(View target, int dx, int dy, int restX, int restY) {}
    public void onNestedPreScroll(View target, int dx, int dy, int[] used) {}
    public boolean onNestedFling(View target, float vx, float vy, boolean used) { return false; }
    public boolean onNestedPreFling(View target, float vx, float vy) { return false; }
    public boolean onNestedPrePerformAccessibilityAction(View target, int action, Bundle arguments) { return false; }
}
