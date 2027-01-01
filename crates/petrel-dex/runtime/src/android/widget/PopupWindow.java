// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.IBinder;
import android.transition.Transition;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.WindowManager;
import petrel.Host;
import petrel.Looks;

public class PopupWindow {
    public interface OnDismissListener {
        void onDismiss();
    }

    public static final int INPUT_METHOD_FROM_FOCUSABLE = 0, INPUT_METHOD_NEEDED = 1, INPUT_METHOD_NOT_NEEDED = 2;
    private static final int[] LOOK = {android.R.attr.popupBackground, android.R.attr.popupElevation, android.R.attr.overlapAnchor,
        android.R.attr.popupAnimationStyle};
    private static final int[] ABOVE = {android.R.attr.state_above_anchor};
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT, FULL = ViewGroup.LayoutParams.MATCH_PARENT;

    private Context context;
    private WindowManager windows;
    private View content;
    private Decor decor;
    private Back back;
    private Drawable background;
    private int width = WRAP, height = WRAP, widthMode, heightMode, animation = -1, inputMethod, softInput = WindowManager.LayoutParams.SOFT_INPUT_STATE_UNCHANGED;
    private int type = WindowManager.LayoutParams.TYPE_APPLICATION_PANEL;
    private boolean showing, dropDown, above, leaving, focusable, touchable = true, outside, clips = true, clipsToScreen, split = true, modal = true;
    private boolean layoutInScreen, insetDecor, attachedInDecor = true, mOverlapAnchor, scrollsAnchor = true;
    private float elevation;
    private Transition enter, exit;
    private Rect epicenter;
    private View.OnTouchListener interceptor;
    private OnDismissListener listener;

    private View anchor, root;
    private int offsetX, offsetY, place;
    private final int[] at = new int[2];
    private final ViewTreeObserver.OnScrollChangedListener scrolled = this::follow;
    private final View.OnLayoutChangeListener laidOut = (v, l, t, r, b, l2, t2, r2, b2) -> follow();
    /** A popup has nothing to say without the window it belongs to. */
    private final View.OnAttachStateChangeListener gone = new View.OnAttachStateChangeListener() {
        @Override public void onViewAttachedToWindow(View v) {}
        @Override public void onViewDetachedFromWindow(View v) { dismiss(); }
    };

    public PopupWindow(Context context) { this(context, null); }
    public PopupWindow(Context context, AttributeSet attrs) { this(context, attrs, android.R.attr.popupWindowStyle); }
    public PopupWindow(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0); }

    public PopupWindow(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        this.context = context;
        windows = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK, defStyleAttr, defStyleRes);
        background = a.getDrawable(0);
        if (background == null && !Looks.said(attrs, android.R.attr.popupBackground)) background = Looks.picture(context, "popup");
        elevation = a.getDimension(1, 0);
        mOverlapAnchor = a.getBoolean(2, false);
        animation = a.getResourceId(3, -1);
        a.recycle();
    }

    public PopupWindow() { this(null, 0, 0); }
    public PopupWindow(View contentView) { this(contentView, 0, 0); }
    public PopupWindow(int width, int height) { this(null, width, height); }
    public PopupWindow(View contentView, int width, int height) { this(contentView, width, height, false); }

    public PopupWindow(View contentView, int width, int height, boolean focusable) {
        if (contentView != null) {
            context = contentView.getContext();
            windows = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
        }
        setContentView(contentView);
        setWidth(width);
        setHeight(height);
        setFocusable(focusable);
    }

    // ---- What it is like

    public void setEnterTransition(Transition enterTransition) { enter = enterTransition; }
    public Transition getEnterTransition() { return enter; }
    public void setExitTransition(Transition exitTransition) { exit = exitTransition; }
    public Transition getExitTransition() { return exit; }
    public Rect getEpicenterBounds() { return epicenter != null ? new Rect(epicenter) : null; }
    public void setEpicenterBounds(Rect bounds) { epicenter = bounds != null ? new Rect(bounds) : null; }
    public Drawable getBackground() { return background; }
    public void setBackgroundDrawable(Drawable background) { this.background = background; }
    public float getElevation() { return elevation; }
    public void setElevation(float elevation) { this.elevation = elevation; }
    public int getAnimationStyle() { return animation; }
    public void setIgnoreCheekPress() {}
    public void setAnimationStyle(int animationStyle) { animation = animationStyle; }
    public View getContentView() { return content; }

    public void setContentView(View contentView) {
        if (isShowing()) return;
        content = contentView;
        if (context == null && content != null) context = content.getContext();
        if (windows == null && context != null) windows = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
    }

    public void setTouchInterceptor(View.OnTouchListener l) { interceptor = l; }
    public boolean isFocusable() { return focusable; }
    public void setFocusable(boolean focusable) { this.focusable = focusable; }
    public int getInputMethodMode() { return inputMethod; }
    public void setInputMethodMode(int mode) { inputMethod = mode; }
    public void setSoftInputMode(int mode) { softInput = mode; }
    public int getSoftInputMode() { return softInput; }
    public boolean isTouchable() { return touchable; }
    public void setTouchable(boolean touchable) { this.touchable = touchable; }
    public boolean isOutsideTouchable() { return outside; }
    public void setOutsideTouchable(boolean touchable) { outside = touchable; }
    public boolean isClippingEnabled() { return clips; }
    public void setClippingEnabled(boolean enabled) { clips = enabled; }
    public boolean isClipToScreenEnabled() { return clipsToScreen; }
    public void setClipToScreenEnabled(boolean enabled) { clipsToScreen = enabled; }
    public boolean isClippedToScreen() { return clipsToScreen; }
    public void setIsClippedToScreen(boolean enabled) { clipsToScreen = enabled; }
    void setAllowScrollingAnchorParent(boolean enabled) { scrollsAnchor = enabled; }
    protected final boolean getAllowScrollingAnchorParent() { return scrollsAnchor; }
    public boolean isSplitTouchEnabled() { return split; }
    public void setSplitTouchEnabled(boolean enabled) { split = enabled; }
    public boolean isLayoutInScreenEnabled() { return layoutInScreen; }
    public void setLayoutInScreenEnabled(boolean enabled) { layoutInScreen = enabled; }
    public boolean isLaidOutInScreen() { return layoutInScreen; }
    public void setIsLaidOutInScreen(boolean enabled) { layoutInScreen = enabled; }
    public boolean isAttachedInDecor() { return attachedInDecor; }
    public void setAttachedInDecor(boolean enabled) { attachedInDecor = enabled; }
    public void setLayoutInsetDecor(boolean enabled) { insetDecor = enabled; }
    protected final boolean isLayoutInsetDecor() { return insetDecor; }
    public void setWindowLayoutType(int layoutType) { type = layoutType; }
    public int getWindowLayoutType() { return type; }
    public boolean isTouchModal() { return modal; }
    public void setTouchModal(boolean touchModal) { modal = touchModal; }

    @Deprecated
    public void setWindowLayoutMode(int widthSpec, int heightSpec) {
        widthMode = widthSpec;
        heightMode = heightSpec;
    }

    public int getHeight() { return height; }
    public void setHeight(int height) { this.height = height; }
    public int getWidth() { return width; }
    public void setWidth(int width) { this.width = width; }
    public void setOverlapAnchor(boolean overlapAnchor) { mOverlapAnchor = overlapAnchor; }
    public boolean getOverlapAnchor() { return mOverlapAnchor; }
    public boolean isShowing() { return showing; }
    protected final void setShowing(boolean isShowing) { showing = isShowing; }
    protected final void setDropDown(boolean isDropDown) { dropDown = isDropDown; }
    protected final void setTransitioningToDismiss(boolean transitioningToDismiss) { leaving = transitioningToDismiss; }
    protected final boolean isTransitioningToDismiss() { return leaving; }
    public boolean isAboveAnchor() { return above; }

    // ---- Showing

    public void showAtLocation(View parent, int gravity, int x, int y) {
        // The place is meant in the window of the parent, which may be a small one.
        if ((gravity & Gravity.VERTICAL_GRAVITY_MASK) == Gravity.TOP || gravity == Gravity.NO_GRAVITY) {
            parent.getLocationOnScreen(at);
            int left = at[0], top = at[1];
            parent.getLocationInWindow(at);
            x += left - at[0];
            y += top - at[1];
        }
        watch(parent.getRootView());
        showAtLocation(parent.getWindowToken(), gravity, x, y);
    }

    public void showAtLocation(IBinder token, int gravity, int x, int y) {
        if (isShowing() || content == null) return;
        detachAnchorOnly();
        showing = true;
        dropDown = false;
        WindowManager.LayoutParams p = createPopupLayoutParams(token);
        prepare();
        p.gravity = gravity != Gravity.NO_GRAVITY ? gravity : Gravity.TOP | Gravity.LEFT;
        p.x = x;
        p.y = y;
        windows.addView(decor, p);
    }

    public void showAsDropDown(View anchor) { showAsDropDown(anchor, 0, 0); }
    public void showAsDropDown(View anchor, int xoff, int yoff) { showAsDropDown(anchor, xoff, yoff, Gravity.TOP | Gravity.START); }

    public void showAsDropDown(View anchor, int xoff, int yoff, int gravity) {
        if (isShowing() || content == null) return;
        attachToAnchor(anchor, xoff, yoff, gravity);
        showing = dropDown = true;
        WindowManager.LayoutParams p = createPopupLayoutParams(anchor.getWindowToken());
        prepare();
        updateAboveAnchor(findDropDownPosition(anchor, p, xoff, yoff, p.width, p.height, gravity, scrollsAnchor));
        windows.addView(decor, p);
    }

    private void watch(View next) {
        if (root != null) root.removeOnAttachStateChangeListener(gone);
        root = next;
        if (root != null) root.addOnAttachStateChangeListener(gone);
    }

    private void prepare() {
        if (content == null || context == null || windows == null) {
            throw new IllegalStateException("You must specify a valid content view by calling setContentView() before attempting to show the popup.");
        }
        int wide = ViewGroup.LayoutParams.MATCH_PARENT;
        int high = content.getLayoutParams() != null && content.getLayoutParams().height == WRAP ? WRAP : FULL;
        if (content.getParent() instanceof ViewGroup) ((ViewGroup) content.getParent()).removeView(content);
        decor = new Decor(context);
        back = null;
        ViewGroup inner = decor;
        if (background != null) {
            back = new Back(context);
            back.setBackground(background);
            decor.addView(back, new FrameLayout.LayoutParams(wide, height == WRAP ? WRAP : FULL));
            inner = back;
        }
        inner.addView(content, new FrameLayout.LayoutParams(wide, high));
        decor.setElevation(elevation);
    }

    protected final WindowManager.LayoutParams createPopupLayoutParams(IBinder token) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams();
        p.gravity = Gravity.START | Gravity.TOP;
        p.flags = flags(p.flags);
        p.type = type;
        p.token = token;
        p.softInputMode = softInput;
        p.windowAnimations = Math.max(0, animation);
        p.format = background != null && background.getOpacity() == PixelFormat.OPAQUE ? PixelFormat.OPAQUE : PixelFormat.TRANSLUCENT;
        p.width = widthMode < 0 ? widthMode : width;
        p.height = heightMode < 0 ? heightMode : height;
        p.setTitle("PopupWindow:" + Integer.toHexString(hashCode()));
        return p;
    }

    private int flags(int flags) {
        flags &= ~(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
            | WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM | WindowManager.LayoutParams.FLAG_SPLIT_TOUCH
            | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL);
        if (!focusable) {
            flags |= WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
            if (inputMethod == INPUT_METHOD_NEEDED) flags |= WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM;
        } else if (inputMethod == INPUT_METHOD_NOT_NEEDED) {
            flags |= WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM;
        }
        if (!touchable) flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        if (outside) flags |= WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH;
        if (!clips || clipsToScreen) flags |= WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;
        if (split) flags |= WindowManager.LayoutParams.FLAG_SPLIT_TOUCH;
        if (layoutInScreen) flags |= WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;
        if (insetDecor) flags |= WindowManager.LayoutParams.FLAG_LAYOUT_INSET_DECOR;
        if (!modal) flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL;
        return flags;
    }

    /** Below the anchor if it fits there, else above it, else where there is more room. True if it is above. */
    protected boolean findDropDownPosition(View anchor, WindowManager.LayoutParams p, int xoff, int yoff, int width, int height, int gravity,
            boolean allowScroll) {
        anchor.getLocationOnScreen(at);
        int screenWidth = Host.width(), screenHeight = bottom(anchor), left = at[0], top = at[1], high = anchor.getHeight(), wide = anchor.getWidth();
        int w = width, h = height;
        if ((w < 0 || h < 0) && decor != null) {
            decor.measure(spec(w, screenWidth), spec(h, screenHeight));
            w = decor.getMeasuredWidth();
            h = decor.getMeasuredHeight();
        }
        int x = left + xoff, horizontal = Gravity.getAbsoluteGravity(gravity, anchor.getLayoutDirection()) & Gravity.HORIZONTAL_GRAVITY_MASK;
        if (horizontal == Gravity.RIGHT) x -= w - wide;
        else if (horizontal == Gravity.CENTER_HORIZONTAL) x -= (w - wide) / 2;
        if (clips) x = Math.max(0, Math.min(x, screenWidth - w));
        int below = (mOverlapAnchor ? top : top + high) + yoff, over = (mOverlapAnchor ? top + high : top) + yoff;
        boolean up = below + h > screenHeight && (over - h >= 0 || over > screenHeight - below);
        p.x = x;
        int room = up ? over : screenHeight - below;
        // What fits nowhere gets what is left.
        if (h > room && clips && room > 0) p.height = room;
        if (up) {
            p.gravity = Gravity.LEFT | Gravity.BOTTOM;
            p.y = Host.height() - over;
        } else {
            p.gravity = Gravity.LEFT | Gravity.TOP;
            p.y = below;
        }
        return up;
    }

    private static int spec(int size, int room) {
        return size >= 0 ? View.MeasureSpec.makeMeasureSpec(size, View.MeasureSpec.EXACTLY)
            : View.MeasureSpec.makeMeasureSpec(room, size == FULL ? View.MeasureSpec.EXACTLY : View.MeasureSpec.AT_MOST);
    }

    private final Rect seen = new Rect();

    private int bottom(View view) {
        view.getWindowVisibleDisplayFrame(seen);
        return seen.bottom > 0 ? Math.min(seen.bottom, Host.height()) : Host.height();
    }

    protected final void updateAboveAnchor(boolean aboveAnchor) {
        if (above == aboveAnchor) return;
        above = aboveAnchor;
        if (back != null) back.refreshDrawableState();
    }

    public int getMaxAvailableHeight(View anchor) { return getMaxAvailableHeight(anchor, 0); }
    public int getMaxAvailableHeight(View anchor, int yOffset) { return getMaxAvailableHeight(anchor, yOffset, false); }

    public int getMaxAvailableHeight(View anchor, int yOffset, boolean ignoreBottomDecorations) {
        anchor.getLocationOnScreen(at);
        int end = ignoreBottomDecorations ? Host.height() : bottom(anchor);
        int below = end - (at[1] + (mOverlapAnchor ? 0 : anchor.getHeight())) - yOffset, over = at[1] + yOffset;
        int room = Math.max(below, over);
        if (background != null && background.getPadding(seen)) room -= seen.top + seen.bottom;
        return room;
    }

    public void dismiss() {
        if (!isShowing() || leaving) return;
        showing = false;
        View old = decor;
        ViewGroup holder = content != null && content.getParent() instanceof ViewGroup ? (ViewGroup) content.getParent() : null;
        detachFromAnchor();
        watch(null);
        windows.removeViewImmediate(old);
        if (holder != null) holder.removeView(content);
        decor = null;
        back = null;
        if (listener != null) listener.onDismiss();
    }

    protected final Rect getTransitionEpicenter() { return getEpicenterBounds(); }
    public void setOnDismissListener(OnDismissListener onDismissListener) { listener = onDismissListener; }
    protected final OnDismissListener getOnDismissListener() { return listener; }

    // ---- Changing while it is there

    public void update() {
        if (!isShowing() || content == null) return;
        WindowManager.LayoutParams p = getDecorViewLayoutParams();
        int now = flags(p.flags);
        if (now == p.flags) return;
        p.flags = now;
        update(anchor, p);
    }

    protected void update(View anchor, WindowManager.LayoutParams params) { windows.updateViewLayout(decor, params); }

    public void update(int width, int height) {
        WindowManager.LayoutParams p = decor == null ? null : getDecorViewLayoutParams();
        if (p != null) update(p.x, p.y, width, height, false);
    }

    public void update(int x, int y, int width, int height) { update(x, y, width, height, false); }

    public void update(int x, int y, int width, int height, boolean force) {
        if (width >= 0) setWidth(width);
        if (height >= 0) setHeight(height);
        if (!isShowing() || content == null) return;
        WindowManager.LayoutParams p = getDecorViewLayoutParams();
        int wide = widthMode < 0 ? widthMode : this.width, high = heightMode < 0 ? heightMode : this.height, flags = flags(p.flags);
        if (width != -1) force |= p.width != wide;
        else wide = p.width;
        if (height != -1) force |= p.height != high;
        else high = p.height;
        if (!force && p.x == x && p.y == y && p.flags == flags) return;
        p.width = wide;
        p.height = high;
        p.x = x;
        p.y = y;
        p.flags = flags;
        update(anchor, p);
    }

    protected final boolean hasContentView() { return content != null; }
    protected final boolean hasDecorView() { return decor != null; }
    protected WindowManager.LayoutParams getDecorViewLayoutParams() { return (WindowManager.LayoutParams) decor.getLayoutParams(); }

    public void update(View anchor, int width, int height) { update(anchor, false, 0, 0, width, height); }
    public void update(View anchor, int xoff, int yoff, int width, int height) { update(anchor, true, xoff, yoff, width, height); }

    private void update(View next, boolean moves, int xoff, int yoff, int width, int height) {
        if (!isShowing() || content == null) return;
        if (anchor != next || moves && (offsetX != xoff || offsetY != yoff)) {
            if (moves) attachToAnchor(next, xoff, yoff, place);
            else attachToAnchor(next, offsetX, offsetY, place);
        }
        if (width >= 0) this.width = width;
        if (height >= 0) this.height = height;
        WindowManager.LayoutParams p = getDecorViewLayoutParams();
        int x = p.x, y = p.y, w = p.width, h = p.height, g = p.gravity, f = p.flags;
        p.width = widthMode < 0 ? widthMode : this.width;
        p.height = heightMode < 0 ? heightMode : this.height;
        p.flags = flags(p.flags);
        updateAboveAnchor(findDropDownPosition(next, p, offsetX, offsetY, p.width, p.height, place, scrollsAnchor));
        if (x != p.x || y != p.y || w != p.width || h != p.height || g != p.gravity || f != p.flags) update(next, p);
    }

    private void follow() {
        if (anchor == null || !showing || !dropDown || !anchor.isAttachedToWindow()) return;
        update(anchor, false, 0, 0, -1, -1);
    }

    private void detachAnchorOnly() {
        if (anchor == null) return;
        anchor.getViewTreeObserver().removeOnScrollChangedListener(scrolled);
        anchor.removeOnLayoutChangeListener(laidOut);
        anchor = null;
    }

    protected void detachFromAnchor() {
        detachAnchorOnly();
        watch(null);
    }

    protected void attachToAnchor(View anchor, int xoff, int yoff, int gravity) {
        detachFromAnchor();
        this.anchor = anchor;
        offsetX = xoff;
        offsetY = yoff;
        place = gravity;
        watch(anchor.getRootView());
        anchor.getViewTreeObserver().addOnScrollChangedListener(scrolled);
        anchor.addOnLayoutChangeListener(laidOut);
    }

    protected View getAnchor() { return anchor; }

    /** The whole window. It closes it when somebody goes back or touches elsewhere. */
    private final class Decor extends FrameLayout {
        Decor(Context context) { super(context); }

        @Override public boolean dispatchKeyEvent(KeyEvent event) {
            if (event.getKeyCode() == KeyEvent.KEYCODE_BACK) {
                KeyEvent.DispatcherState state = getKeyDispatcherState();
                if (state == null) return super.dispatchKeyEvent(event);
                if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                    state.startTracking(event, this);
                    return true;
                }
                if (event.getAction() == KeyEvent.ACTION_UP && state.isTracking(event) && !event.isCanceled()) {
                    dismiss();
                    return true;
                }
            }
            return super.dispatchKeyEvent(event);
        }

        @Override public boolean dispatchTouchEvent(MotionEvent event) {
            return interceptor != null && interceptor.onTouch(this, event) || super.dispatchTouchEvent(event);
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            float x = event.getX(), y = event.getY();
            boolean away = event.getAction() == MotionEvent.ACTION_DOWN && (x < 0 || x >= getWidth() || y < 0 || y >= getHeight());
            if (!away && event.getAction() != MotionEvent.ACTION_OUTSIDE) return super.onTouchEvent(event);
            dismiss();
            return true;
        }
    }

    private final class Back extends FrameLayout {
        Back(Context context) {
            super(context);
            setClipToOutline(true);
        }

        @Override protected int[] onCreateDrawableState(int extraSpace) {
            if (!above) return super.onCreateDrawableState(extraSpace);
            return mergeDrawableStates(super.onCreateDrawableState(extraSpace + 1), ABOVE);
        }
    }
}
