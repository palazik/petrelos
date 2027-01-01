// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.animation.AnimationUtils;

@Deprecated
public class SlidingDrawer extends ViewGroup {
    public interface OnDrawerOpenListener {
        void onDrawerOpened();
    }

    public interface OnDrawerCloseListener {
        void onDrawerClosed();
    }

    public interface OnDrawerScrollListener {
        void onScrollStarted();
        void onScrollEnded();
    }

    public static final int ORIENTATION_HORIZONTAL = 0, ORIENTATION_VERTICAL = 1;
    private static final int[] LOOK = {android.R.attr.orientation, android.R.attr.bottomOffset, android.R.attr.topOffset, android.R.attr.allowSingleTap,
        android.R.attr.animateOnClick, android.R.attr.handle, android.R.attr.content};

    private final boolean upright, taps, slides;
    private final int below, above, handleId, contentId;
    private View handle, content;
    /** 0 is shut and 1 is open. */
    private float part, from, goal;
    private long since;
    private int time;
    private boolean opened, locked, moves, drags, tapping;
    private float down, grab;
    private VelocityTracker speed;
    private OnDrawerOpenListener onOpen;
    private OnDrawerCloseListener onClose;
    private OnDrawerScrollListener onScroll;
    private final Runnable step = this::step;

    public SlidingDrawer(Context context, AttributeSet attrs) { this(context, attrs, 0); }
    public SlidingDrawer(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0); }

    public SlidingDrawer(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK, defStyleAttr, defStyleRes);
        upright = a.getInt(0, ORIENTATION_VERTICAL) == ORIENTATION_VERTICAL;
        below = (int) a.getDimension(1, 0);
        above = (int) a.getDimension(2, 0);
        taps = a.getBoolean(3, true);
        slides = a.getBoolean(4, true);
        handleId = a.getResourceId(5, 0);
        contentId = a.getResourceId(6, 0);
        a.recycle();
        if (handleId == 0) throw new IllegalArgumentException("The handle attribute is required and must refer to a valid child.");
        if (contentId == 0) throw new IllegalArgumentException("The content attribute is required and must refer to a valid child.");
        if (handleId == contentId) throw new IllegalArgumentException("The content and handle attributes must refer to different children.");
    }

    @Override protected void onFinishInflate() {
        handle = findViewById(handleId);
        if (handle == null) throw new IllegalArgumentException("The handle attribute is must refer to an existing child.");
        content = findViewById(contentId);
        if (content == null) throw new IllegalArgumentException("The content attribute is must refer to an existing child.");
        content.setVisibility(GONE);
        handle.setOnClickListener(view -> {
            if (locked) return;
            if (slides) animateToggle();
            else toggle();
        });
    }

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int wide = MeasureSpec.getSize(widthMeasureSpec), high = MeasureSpec.getSize(heightMeasureSpec);
        if (MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED || MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.UNSPECIFIED) {
            throw new RuntimeException("SlidingDrawer cannot have UNSPECIFIED dimensions");
        }
        measureChild(handle, widthMeasureSpec, heightMeasureSpec);
        int w = upright ? wide : wide - handle.getMeasuredWidth() - above, h = upright ? high - handle.getMeasuredHeight() - above : high;
        content.measure(MeasureSpec.makeMeasureSpec(Math.max(0, w), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(Math.max(0, h), MeasureSpec.EXACTLY));
        setMeasuredDimension(wide, high);
    }

    private int size() { return upright ? handle.getMeasuredHeight() : handle.getMeasuredWidth(); }
    /** How far the handle can go. */
    private int range() { return Math.max(1, (upright ? getHeight() : getWidth()) - size() + below - above); }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int wide = handle.getMeasuredWidth(), high = handle.getMeasuredHeight();
        // All is laid out as if open, and pushed from there without another layout.
        if (upright) {
            int x = (r - l - wide) / 2;
            content.layout(0, above + high, content.getMeasuredWidth(), above + high + content.getMeasuredHeight());
            handle.layout(x, above, x + wide, above + high);
        } else {
            int y = (b - t - high) / 2;
            content.layout(above + wide, 0, above + wide + content.getMeasuredWidth(), content.getMeasuredHeight());
            handle.layout(above, y, above + wide, y + high);
        }
        put();
    }

    private void put() {
        float away = (1 - part) * range();
        if (upright) {
            handle.setTranslationY(away);
            content.setTranslationY(away);
        } else {
            handle.setTranslationX(away);
            content.setTranslationX(away);
        }
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent event) {
        if (locked || event.getActionMasked() != MotionEvent.ACTION_DOWN) return false;
        float x = event.getX() - handle.getTranslationX(), y = event.getY() - handle.getTranslationY();
        if (!moves && (x < handle.getLeft() || x >= handle.getRight() || y < handle.getTop() || y >= handle.getBottom())) return false;
        begin(event);
        return true;
    }

    private void begin(MotionEvent event) {
        drags = tapping = true;
        moves = false;
        handle.setPressed(true);
        content.setVisibility(VISIBLE);
        if (onScroll != null) onScroll.onScrollStarted();
        down = upright ? event.getY() : event.getX();
        grab = down + part * range();
        if (speed == null) speed = VelocityTracker.obtain();
        speed.clear();
        speed.addMovement(event);
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (locked) return true;
        if (!drags) return super.onTouchEvent(event);
        speed.addMovement(event);
        float at = upright ? event.getY() : event.getX();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_MOVE:
                if (Math.abs(at - down) > ViewConfiguration.get(getContext()).getScaledTouchSlop()) tapping = false;
                if (tapping) break;
                part = Math.max(0, Math.min(1, (grab - at) / range()));
                put();
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                drags = false;
                handle.setPressed(false);
                if (tapping && taps && event.getActionMasked() == MotionEvent.ACTION_UP) {
                    playSoundEffect(android.view.SoundEffectConstants.CLICK);
                    if (slides) run(opened ? 0 : 1, 0);
                    else jump(!opened);
                    break;
                }
                speed.computeCurrentVelocity(1000);
                float way = upright ? speed.getYVelocity() : speed.getXVelocity(), fast = petrel.Looks.dp(200);
                run(Math.abs(way) > fast ? way < 0 ? 1 : 0 : part > 0.5f ? 1 : 0, Math.abs(way));
                break;
            default:
        }
        return true;
    }

    private void run(float to, float velocity) {
        from = part;
        goal = to;
        since = AnimationUtils.currentAnimationTimeMillis();
        time = velocity > 0 ? (int) Math.max(80, Math.min(300, Math.abs(to - part) * range() / velocity * 2000)) : 260;
        content.setVisibility(VISIBLE);
        if (moves) return;
        moves = true;
        postOnAnimation(step);
    }

    private void step() {
        if (!moves) return;
        float t = Math.min(1, Math.max(0, (AnimationUtils.currentAnimationTimeMillis() - since) / (float) time)), rest = 1 - t;
        part = from + (goal - from) * (1 - rest * rest * rest);
        put();
        if (t < 1) {
            postOnAnimation(step);
            return;
        }
        moves = false;
        if (onScroll != null) onScroll.onScrollEnded();
        settled(goal == 1);
    }

    private void settled(boolean open) {
        part = open ? 1 : 0;
        put();
        content.setVisibility(open ? VISIBLE : GONE);
        if (open == opened) return;
        opened = open;
        if (open && onOpen != null) onOpen.onDrawerOpened();
        if (!open && onClose != null) onClose.onDrawerClosed();
    }

    private void jump(boolean open) {
        moves = false;
        settled(open);
        invalidate();
        requestLayout();
    }

    public void toggle() { jump(!opened); }

    public void animateToggle() {
        if (opened) animateClose();
        else animateOpen();
    }

    public void open() { jump(true); }
    public void close() { jump(false); }

    private void slide(float to) {
        if (onScroll != null) onScroll.onScrollStarted();
        run(to, 0);
    }

    public void animateClose() { slide(0); }
    public void animateOpen() { slide(1); }
    public void setOnDrawerOpenListener(OnDrawerOpenListener onDrawerOpenListener) { onOpen = onDrawerOpenListener; }
    public void setOnDrawerCloseListener(OnDrawerCloseListener onDrawerCloseListener) { onClose = onDrawerCloseListener; }
    public void setOnDrawerScrollListener(OnDrawerScrollListener onDrawerScrollListener) { onScroll = onDrawerScrollListener; }
    public View getHandle() { return handle; }
    public View getContent() { return content; }
    public void unlock() { locked = false; }
    public void lock() { locked = true; }
    public boolean isOpened() { return opened; }
    public boolean isMoving() { return drags || moves; }
    @Override public CharSequence getAccessibilityClassName() { return "android.widget.SlidingDrawer"; }
}
