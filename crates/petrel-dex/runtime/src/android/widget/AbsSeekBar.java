// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.graphics.BlendMode;
import android.graphics.Canvas;
import android.graphics.PorterDuff;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.util.AttributeSet;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.accessibility.AccessibilityNodeInfo;
import petrel.Tint;

public abstract class AbsSeekBar extends ProgressBar {
    private static final int[] LOOK = {android.R.attr.thumb, android.R.attr.thumbTint, android.R.attr.thumbTintMode, android.R.attr.thumbOffset,
        android.R.attr.splitTrack, android.R.attr.tickMark, android.R.attr.tickMarkTint, android.R.attr.tickMarkTintMode, android.R.attr.disabledAlpha};
    private static final int NO_ALPHA = 0xff;

    /** Whether a finger may change it; a rating that only shows something may not be touched. */
    boolean mIsUserSeekable = true;
    float mTouchProgressOffset;
    private Drawable thumb, tick;
    private final Tint thumbTint = new Tint(), tickTint = new Tint();
    private final Rect inner = new Rect();
    private int offset, increment = 1, slop;
    private boolean split, dragging, built;
    private float faint, downX;

    public AbsSeekBar(Context context) { this(context, null); }
    public AbsSeekBar(Context context, AttributeSet attrs) { this(context, attrs, 0); }
    public AbsSeekBar(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0); }

    public AbsSeekBar(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK, defStyleAttr, defStyleRes);
        built = true;
        thumbTint.read(a, 1, 2);
        tickTint.read(a, 6, 7);
        setThumb(a.getDrawable(0));
        setTickMark(a.getDrawable(5));
        split = a.getBoolean(4, false);
        offset = a.getDimensionPixelOffset(3, offset);
        faint = a.getFloat(8, 0.5f);
        a.recycle();
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
        pace();
    }

    public void setThumb(Drawable thumb) {
        Drawable old = this.thumb;
        boolean other = old != null && old != thumb;
        if (other) old.setCallback(null);
        if (thumb != null) {
            thumb.setCallback(this);
            // Half of it may stand out of the track at each end.
            offset = thumb.getIntrinsicWidth() / 2;
            if (other && (thumb.getIntrinsicWidth() != old.getIntrinsicWidth() || thumb.getIntrinsicHeight() != old.getIntrinsicHeight())) requestLayout();
        }
        this.thumb = thumb;
        colorThumb();
        invalidate();
        if (other) {
            place(getWidth(), getHeight());
            if (thumb != null && thumb.isStateful()) thumb.setState(getDrawableState());
        }
    }

    public Drawable getThumb() { return thumb; }

    private void colorThumb() {
        thumb = thumbTint.on(thumb, this);
        if (thumb != null) thumb.setCallback(this);
    }

    private void colorTick() {
        tick = tickTint.on(tick, this);
        if (tick != null) tick.setCallback(this);
    }

    public void setThumbTintList(ColorStateList tint) { thumbTint.list = tint; colorThumb(); }
    public ColorStateList getThumbTintList() { return thumbTint.list; }
    public void setThumbTintMode(PorterDuff.Mode tintMode) { thumbTint.mode = tintMode; colorThumb(); }
    public void setThumbTintBlendMode(BlendMode blendMode) { setThumbTintMode(Tint.old(blendMode)); }
    public PorterDuff.Mode getThumbTintMode() { return thumbTint.mode; }
    public BlendMode getThumbTintBlendMode() { return thumbTint.blend(); }
    public int getThumbOffset() { return offset; }
    public void setThumbOffset(int thumbOffset) { offset = thumbOffset; invalidate(); }
    public void setSplitTrack(boolean splitTrack) { split = splitTrack; invalidate(); }
    public boolean getSplitTrack() { return split; }

    public void setTickMark(Drawable tickMark) {
        if (tick != null) tick.setCallback(null);
        tick = tickMark;
        if (tick != null) {
            tick.setCallback(this);
            if (tick.isStateful()) tick.setState(getDrawableState());
            colorTick();
        }
        invalidate();
    }

    public Drawable getTickMark() { return tick; }
    public void setTickMarkTintList(ColorStateList tint) { tickTint.list = tint; colorTick(); }
    public ColorStateList getTickMarkTintList() { return tickTint.list; }
    public void setTickMarkTintMode(PorterDuff.Mode tintMode) { tickTint.mode = tintMode; colorTick(); }
    public void setTickMarkTintBlendMode(BlendMode blendMode) { setTickMarkTintMode(Tint.old(blendMode)); }
    public PorterDuff.Mode getTickMarkTintMode() { return tickTint.mode; }
    public BlendMode getTickMarkTintBlendMode() { return tickTint.blend(); }
    public void setKeyProgressIncrement(int increment) { this.increment = increment < 0 ? -increment : increment; }
    public int getKeyProgressIncrement() { return increment; }

    /** With more than 20 steps to go a key goes several at once. */
    private void pace() {
        int range = getMax() - getMin();
        if (built && (increment == 0 || range / increment > 20)) setKeyProgressIncrement(Math.max(1, Math.round(range / 20f)));
    }

    @Override public synchronized void setMin(int min) { super.setMin(min); pace(); }
    @Override public synchronized void setMax(int max) { super.setMax(max); pace(); }

    @Override protected boolean verifyDrawable(Drawable who) { return who != null && (who == thumb || who == tick) || super.verifyDrawable(who); }

    @Override public void jumpDrawablesToCurrentState() {
        super.jumpDrawablesToCurrentState();
        if (thumb != null) thumb.jumpToCurrentState();
        if (tick != null) tick.jumpToCurrentState();
    }

    @Override protected void drawableStateChanged() {
        super.drawableStateChanged();
        if (!built) return;
        Drawable bar = getProgressDrawable();
        if (bar != null && faint < 1) bar.setAlpha(isEnabled() ? NO_ALPHA : (int) (NO_ALPHA * faint));
        int[] state = getDrawableState();
        boolean changed = thumb != null && thumb.isStateful() && thumb.setState(state);
        changed |= tick != null && tick.isStateful() && tick.setState(state);
        if (changed) invalidate();
    }

    @Override public void drawableHotspotChanged(float x, float y) {
        super.drawableHotspotChanged(x, y);
        if (thumb != null) thumb.setHotspot(x, y);
    }

    // ---- Where things are

    @Override void onVisualProgressChanged(int id, float scale) {
        if (built && id == android.R.id.progress && thumb != null) {
            move(getWidth(), thumb, scale, Integer.MIN_VALUE);
            invalidate();
        }
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        place(w, h);
    }

    private void place(int w, int h) {
        int room = h - getPaddingTop() - getPaddingBottom(), track = Math.min(getMaxHeight(), room);
        int high = thumb == null ? 0 : thumb.getIntrinsicHeight(), trackTop, thumbTop;
        if (high > track) {
            int top = (room - high) / 2;
            trackTop = top + (high - track) / 2;
            thumbTop = top;
        } else {
            trackTop = (room - track) / 2;
            thumbTop = trackTop + (track - high) / 2;
        }
        Drawable bar = getCurrentDrawable();
        if (bar != null) bar.setBounds(0, trackTop, w - getPaddingLeft() - getPaddingRight(), trackTop + track);
        if (thumb != null) move(w, thumb, part(), thumbTop);
    }

    private float part() {
        int range = getMax() - getMin();
        return range > 0 ? (getProgress() - getMin()) / (float) range : 0;
    }

    private void move(int w, Drawable thumb, float scale, int top) {
        int wide = thumb.getIntrinsicWidth(), high = thumb.getIntrinsicHeight();
        int room = w - getPaddingLeft() - getPaddingRight() - wide + 2 * offset, left = (int) (scale * room + 0.5f), bottom;
        if (top == Integer.MIN_VALUE) {
            Rect old = thumb.getBounds();
            top = old.top;
            bottom = old.bottom;
        } else {
            bottom = top + high;
        }
        Drawable background = getBackground();
        if (background != null) {
            int x = getPaddingLeft() - offset, y = getPaddingTop();
            background.setHotspotBounds(left + x, top + y, left + wide + x, bottom + y);
        }
        thumb.setBounds(left, top, left + wide, bottom);
    }

    // ---- Drawing

    @Override protected synchronized void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (thumb == null) return;
        int saved = canvas.save();
        canvas.translate(getPaddingLeft() - offset, getPaddingTop());
        thumb.draw(canvas);
        canvas.restoreToCount(saved);
    }

    @Override void drawTrack(Canvas canvas) {
        if (thumb != null && split) {
            inner.set(thumb.getBounds());
            inner.offset(getPaddingLeft() - offset, getPaddingTop());
            int saved = canvas.save();
            canvas.clipOutRect(inner);
            super.drawTrack(canvas);
            drawTickMarks(canvas);
            canvas.restoreToCount(saved);
        } else {
            super.drawTrack(canvas);
            drawTickMarks(canvas);
        }
    }

    protected void drawTickMarks(Canvas canvas) {
        int count = getMax() - getMin();
        if (tick == null || count <= 1) return;
        int wide = tick.getIntrinsicWidth(), high = tick.getIntrinsicHeight(), halfX = wide >= 0 ? wide / 2 : 1, halfY = high >= 0 ? high / 2 : 1;
        tick.setBounds(-halfX, -halfY, halfX, halfY);
        float gap = (getWidth() - getPaddingLeft() - getPaddingRight()) / (float) count;
        int saved = canvas.save();
        canvas.translate(getPaddingLeft(), getHeight() / 2);
        for (int i = 0; i <= count; i++) {
            tick.draw(canvas);
            canvas.translate(gap, 0);
        }
        canvas.restoreToCount(saved);
    }

    @Override protected synchronized void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        Drawable d = getCurrentDrawable();
        int thumbHigh = thumb == null ? 0 : thumb.getIntrinsicHeight(), wide = 0, high = 0;
        if (d != null) {
            wide = Math.max(mMinWidth, Math.min(mMaxWidth, d.getIntrinsicWidth()));
            high = Math.max(thumbHigh, Math.max(mMinHeight, Math.min(mMaxHeight, d.getIntrinsicHeight())));
        }
        setMeasuredDimension(resolveSizeAndState(wide + getPaddingLeft() + getPaddingRight(), widthMeasureSpec, 0),
            resolveSizeAndState(high + getPaddingTop() + getPaddingBottom(), heightMeasureSpec, 0));
    }

    // ---- The finger

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (!mIsUserSeekable || !isEnabled()) return false;
        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                // In something that scrolls it is not clear yet what the finger wants.
                if (isInScrollingContainer()) downX = event.getX();
                else begin(event);
                break;
            case MotionEvent.ACTION_MOVE:
                if (dragging) track(event);
                else if (Math.abs(event.getX() - downX) > slop) begin(event);
                break;
            case MotionEvent.ACTION_UP:
                if (dragging) {
                    track(event);
                    onStopTrackingTouch();
                    setPressed(false);
                } else {
                    onStartTrackingTouch();
                    track(event);
                    onStopTrackingTouch();
                }
                invalidate();
                break;
            case MotionEvent.ACTION_CANCEL:
                if (dragging) {
                    onStopTrackingTouch();
                    setPressed(false);
                }
                invalidate();
                break;
            default:
        }
        return true;
    }

    private void begin(MotionEvent event) {
        setPressed(true);
        invalidate();
        onStartTrackingTouch();
        track(event);
        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
    }

    private void track(MotionEvent event) {
        int x = Math.round(event.getX()), width = getWidth(), room = width - getPaddingLeft() - getPaddingRight();
        float scale, more = 0;
        if (x < getPaddingLeft()) {
            scale = 0;
        } else if (x > width - getPaddingRight()) {
            scale = 1;
        } else {
            scale = room == 0 ? 0 : (x - getPaddingLeft()) / (float) room;
            more = mTouchProgressOffset;
        }
        drawableHotspotChanged(x, event.getY());
        setProgressInternal(Math.round(more + scale * (getMax() - getMin()) + getMin()), true, false);
    }

    void onStartTrackingTouch() { dragging = true; }
    void onStopTrackingTouch() { dragging = false; }
    void onKeyChange() {}

    @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (isEnabled()) {
            int by = increment;
            switch (keyCode) {
                case KeyEvent.KEYCODE_DPAD_LEFT:
                case KeyEvent.KEYCODE_MINUS:
                    by = -by;
                case KeyEvent.KEYCODE_DPAD_RIGHT:
                case KeyEvent.KEYCODE_PLUS:
                case KeyEvent.KEYCODE_EQUALS:
                    if (setProgressInternal(getProgress() + by, true, true)) {
                        onKeyChange();
                        return true;
                    }
                    break;
                default:
            }
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override public CharSequence getAccessibilityClassName() { return "android.widget.AbsSeekBar"; }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        if (!isEnabled() || !mIsUserSeekable) return;
        info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS);
        if (getProgress() > getMin()) info.addAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD);
        if (getProgress() < getMax()) info.addAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD);
    }

    @Override public boolean performAccessibilityAction(int action, Bundle arguments) {
        if (super.performAccessibilityAction(action, arguments)) return true;
        if (!isEnabled() || !mIsUserSeekable) return false;
        boolean back = action == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD;
        if (back || action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) {
            int by = Math.max(1, Math.round((getMax() - getMin()) / 20f));
            if (!setProgressInternal(getProgress() + (back ? -by : by), true, true)) return false;
            onKeyChange();
            return true;
        }
        String value = AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE;
        return action == AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.getId() && arguments != null && arguments.containsKey(value)
            && setProgressInternal((int) arguments.getFloat(value), true, true);
    }
}
