// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.graphics.BlendMode;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Icon;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextPaint;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.ViewConfiguration;
import android.view.animation.AnimationUtils;
import petrel.Host;
import petrel.Looks;
import petrel.Tint;

public class Switch extends CompoundButton {
    private static final int[] LOOK = {android.R.attr.thumb, android.R.attr.track, android.R.attr.textOn, android.R.attr.textOff,
        android.R.attr.showText, android.R.attr.thumbTextPadding, android.R.attr.switchMinWidth, android.R.attr.switchPadding,
        android.R.attr.splitTrack, android.R.attr.thumbTint, android.R.attr.thumbTintMode, android.R.attr.trackTint, android.R.attr.trackTintMode,
        android.R.attr.switchTextAppearance};
    private static final int[] LETTERS = {android.R.attr.textColor, android.R.attr.textSize, android.R.attr.typeface, android.R.attr.textStyle};
    private static final long TIME = 180;

    private Drawable thumb, track;
    private final Tint thumbTint = new Tint(), trackTint = new Tint();
    private int textPadding, minWidth, padding;
    private boolean split, showText, built;
    private CharSequence on = "ON", off = "OFF";
    private final TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private ColorStateList letters;
    private final Rect inner = new Rect();

    private int width, height, thumbWidth, left, top, right, bottom;
    /** Where the thumb is, from 0 to 1, and where it was when it began to move by itself. */
    private float at, from;
    private long since;
    private boolean moves, held, dragged;
    private float touchX, touchY;
    private VelocityTracker speed;
    private final int slop, fast;
    private final Runnable step = this::step;

    public Switch(Context context) { this(context, null); }
    public Switch(Context context, AttributeSet attrs) { this(context, attrs, android.R.attr.switchStyle); }
    public Switch(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0); }

    public Switch(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
        fast = ViewConfiguration.get(context).getScaledMinimumFlingVelocity();
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK, defStyleAttr, defStyleRes);
        boolean plain = Looks.ours(context, attrs, defStyleAttr, defStyleRes, android.R.attr.switchStyle);
        thumb = a.getDrawable(0);
        track = a.getDrawable(1);
        boolean ours = plain && thumb == null && track == null && !Looks.said(attrs, android.R.attr.thumb) && !Looks.said(attrs, android.R.attr.track);
        if (ours) {
            thumb = knob();
            track = rail(context);
        }
        if (a.hasValue(2)) on = a.getText(2);
        if (a.hasValue(3)) off = a.getText(3);
        showText = a.getBoolean(4, false);
        textPadding = a.getDimensionPixelSize(5, 0);
        minWidth = a.getDimensionPixelSize(6, ours ? Looks.dp(48) : 0);
        padding = a.getDimensionPixelSize(7, plain ? Looks.dp(12) : 0);
        split = a.getBoolean(8, false);
        thumbTint.read(a, 9, 10);
        trackTint.read(a, 11, 12);
        thumb = thumbTint.on(thumb, this);
        track = trackTint.on(track, this);
        if (thumb != null) thumb.setCallback(this);
        if (track != null) track.setCallback(this);
        int appearance = a.getResourceId(13, 0);
        paint.setTextSize(Looks.dp(12));
        if (appearance != 0) setSwitchTextAppearance(context, appearance);
        a.recycle();
        built = true;
        at = isChecked() ? 1 : 0;
        refreshDrawableState();
    }

    private static Drawable round(int color, int width, int height) {
        GradientDrawable out = new GradientDrawable();
        out.setColor(color);
        out.setCornerRadius(height / 2f);
        out.setSize(width, height);
        return out;
    }

    private static Drawable knob() {
        int size = Looks.dp(22), room = Looks.dp(3);
        StateListDrawable out = new StateListDrawable();
        out.addState(new int[] {-android.R.attr.state_enabled}, new InsetDrawable(round(Host.dark() ? 0xff8a909a : 0xfff2f3f5, size, size), room));
        out.addState(new int[0], new InsetDrawable(round(0xffffffff, size, size), room));
        return out;
    }

    private static Drawable rail(Context context) {
        int accent = Looks.accent(context), plain = Looks.color(context, android.R.attr.colorControlNormal, 0xff808080);
        int width = Looks.dp(48), height = Looks.dp(28), gone = -android.R.attr.state_enabled, checked = android.R.attr.state_checked;
        StateListDrawable out = new StateListDrawable();
        out.addState(new int[] {gone, checked}, round(Looks.faint(accent, 0.35f), width, height));
        out.addState(new int[] {gone}, round(Looks.faint(plain, 0.2f), width, height));
        out.addState(new int[] {checked}, round(accent, width, height));
        out.addState(new int[0], round(Looks.faint(plain, 0.45f), width, height));
        return out;
    }

    // ---- Its looks

    public void setSwitchTextAppearance(Context context, int resid) {
        TypedArray a = context.obtainStyledAttributes(resid, LETTERS);
        letters = a.getColorStateList(0);
        int size = a.getDimensionPixelSize(1, 0), face = a.getInt(2, -1), style = a.getInt(3, 0);
        a.recycle();
        if (size != 0) paint.setTextSize(size);
        setSwitchTypeface(face == 1 ? Typeface.SANS_SERIF : face == 2 ? Typeface.SERIF : face == 3 ? Typeface.MONOSPACE : null, style);
        requestLayout();
    }

    public void setSwitchTypeface(Typeface tf, int style) { setSwitchTypeface(style > 0 || tf != null ? Typeface.create(tf, style) : null); }

    public void setSwitchTypeface(Typeface tf) {
        if (paint.getTypeface() == tf) return;
        paint.setTypeface(tf);
        requestLayout();
        invalidate();
    }

    public void setSwitchPadding(int pixels) { padding = pixels; requestLayout(); }
    public int getSwitchPadding() { return padding; }
    public void setSwitchMinWidth(int pixels) { minWidth = pixels; requestLayout(); }
    public int getSwitchMinWidth() { return minWidth; }
    public void setThumbTextPadding(int pixels) { textPadding = pixels; requestLayout(); }
    public int getThumbTextPadding() { return textPadding; }

    private Drawable swap(Drawable old, Drawable next) {
        if (old != null && old != next) old.setCallback(null);
        if (next != null) {
            next.setCallback(this);
            if (next.isStateful()) next.setState(getDrawableState());
        }
        requestLayout();
        invalidate();
        return next;
    }

    public void setTrackDrawable(Drawable track) { this.track = swap(this.track, trackTint.on(track, this)); }
    public void setTrackResource(int resId) { setTrackDrawable(getContext().getDrawable(resId)); }
    public Drawable getTrackDrawable() { return track; }
    public void setTrackIcon(Icon icon) { setTrackDrawable(icon == null ? null : icon.loadDrawable(getContext())); }
    public void setTrackTintList(ColorStateList tint) { trackTint.list = tint; setTrackDrawable(track); }
    public ColorStateList getTrackTintList() { return trackTint.list; }
    public void setTrackTintMode(PorterDuff.Mode tintMode) { trackTint.mode = tintMode; setTrackDrawable(track); }
    public void setTrackTintBlendMode(BlendMode blendMode) { setTrackTintMode(Tint.old(blendMode)); }
    public PorterDuff.Mode getTrackTintMode() { return trackTint.mode; }
    public BlendMode getTrackTintBlendMode() { return trackTint.blend(); }
    public void setThumbDrawable(Drawable thumb) { this.thumb = swap(this.thumb, thumbTint.on(thumb, this)); }
    public void setThumbResource(int resId) { setThumbDrawable(getContext().getDrawable(resId)); }
    public Drawable getThumbDrawable() { return thumb; }
    public void setThumbIcon(Icon icon) { setThumbDrawable(icon == null ? null : icon.loadDrawable(getContext())); }
    public void setThumbTintList(ColorStateList tint) { thumbTint.list = tint; setThumbDrawable(thumb); }
    public ColorStateList getThumbTintList() { return thumbTint.list; }
    public void setThumbTintMode(PorterDuff.Mode tintMode) { thumbTint.mode = tintMode; setThumbDrawable(thumb); }
    public void setThumbTintBlendMode(BlendMode blendMode) { setThumbTintMode(Tint.old(blendMode)); }
    public PorterDuff.Mode getThumbTintMode() { return thumbTint.mode; }
    public BlendMode getThumbTintBlendMode() { return thumbTint.blend(); }
    public void setSplitTrack(boolean splitTrack) { split = splitTrack; invalidate(); }
    public boolean getSplitTrack() { return split; }
    public CharSequence getTextOn() { return on; }
    public void setTextOn(CharSequence textOn) { on = textOn; requestLayout(); }
    public CharSequence getTextOff() { return off; }
    public void setTextOff(CharSequence textOff) { off = textOff; requestLayout(); }

    public void setShowText(boolean showText) {
        if (this.showText == showText) return;
        this.showText = showText;
        requestLayout();
    }

    public boolean getShowText() { return showText; }

    // ---- Its size

    private float wide(CharSequence text) { return text == null ? 0 : paint.measureText(text, 0, text.length()); }

    @Override public void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int words = showText ? (int) Math.ceil(Math.max(wide(on), wide(off))) + 2 * textPadding : 0, high = 0;
        thumbWidth = words;
        if (thumb != null) {
            thumb.getPadding(inner);
            thumbWidth = Math.max(words, thumb.getIntrinsicWidth() - inner.left - inner.right);
            high = thumb.getIntrinsicHeight();
        }
        int l = 0, r = 0;
        if (track != null) {
            track.getPadding(inner);
            l = inner.left;
            r = inner.right;
            high = Math.max(high, track.getIntrinsicHeight());
        }
        width = Math.max(minWidth, 2 * thumbWidth + l + r);
        height = high;
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        int tall = getMeasuredHeight();
        if (tall < high) setMeasuredDimension(getMeasuredWidthAndState(), Math.max(high, 0));
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        right = getWidth() - getPaddingRight();
        left = right - width;
        switch (getGravity() & Gravity.VERTICAL_GRAVITY_MASK) {
            case Gravity.CENTER_VERTICAL: top = (getPaddingTop() + getHeight() - getPaddingBottom()) / 2 - height / 2; break;
            case Gravity.BOTTOM: top = getHeight() - getPaddingBottom() - height; break;
            default: top = getPaddingTop();
        }
        bottom = top + height;
    }

    /** The way that the thumb can go. */
    private int range() {
        if (track == null) return 0;
        track.getPadding(inner);
        return width - thumbWidth - inner.left - inner.right;
    }

    // ---- The finger

    private boolean onThumb(float x, float y) {
        int start = left + Math.round(at * range());
        return thumb != null && y > top - slop && y < bottom + slop && x > start - slop && x < start + thumbWidth + slop;
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (speed == null) speed = VelocityTracker.obtain();
        speed.addMovement(event);
        float x = event.getX(), y = event.getY();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                held = isEnabled() && onThumb(x, y);
                dragged = false;
                touchX = x;
                touchY = y;
                break;
            case MotionEvent.ACTION_MOVE:
                if (held && !dragged) {
                    if (Math.abs(x - touchX) <= slop && Math.abs(y - touchY) <= slop) break;
                    dragged = true;
                    moves = false;
                    getParent().requestDisallowInterceptTouchEvent(true);
                    touchX = x;
                    return true;
                }
                if (dragged) {
                    int range = range();
                    float next = range == 0 ? x > touchX ? 1 : 0 : Math.max(0, Math.min(1, at + (x - touchX) / range));
                    if (next != at) {
                        touchX = x;
                        at = next;
                        invalidate();
                    }
                    return true;
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                held = false;
                if (dragged) {
                    dragged = false;
                    boolean before = isChecked(), next = before;
                    if (event.getActionMasked() == MotionEvent.ACTION_UP && isEnabled()) {
                        speed.computeCurrentVelocity(1000);
                        float way = speed.getXVelocity();
                        next = Math.abs(way) > fast ? way > 0 : at > 0.5f;
                    }
                    if (next != before) playSoundEffect(android.view.SoundEffectConstants.CLICK);
                    setChecked(next);
                    go();
                    // The view itself must not take this for a click.
                    MotionEvent cancel = MotionEvent.obtain(event);
                    cancel.setAction(MotionEvent.ACTION_CANCEL);
                    super.onTouchEvent(cancel);
                    cancel.recycle();
                    speed.clear();
                    return true;
                }
                speed.clear();
                break;
            default:
        }
        return super.onTouchEvent(event);
    }

    private void go() {
        float goal = isChecked() ? 1 : 0;
        if (at == goal) {
            moves = false;
            return;
        }
        from = at;
        since = AnimationUtils.currentAnimationTimeMillis();
        if (moves) return;
        moves = true;
        postOnAnimation(step);
    }

    private void step() {
        if (!moves) return;
        float goal = isChecked() ? 1 : 0, t = Math.min(1, Math.max(0, (AnimationUtils.currentAnimationTimeMillis() - since) / (float) TIME));
        float rest = 1 - t;
        at = from + (goal - from) * (1 - rest * rest * rest);
        invalidate();
        if (t < 1) {
            postOnAnimation(step);
        } else {
            at = goal;
            moves = false;
        }
    }

    @Override protected CharSequence getButtonStateDescription() { return isChecked() ? on == null ? "ON" : on : off == null ? "OFF" : off; }

    @Override public void setChecked(boolean checked) {
        super.setChecked(checked);
        if (!built) return;
        if (isAttachedToWindow() && isLaidOut()) {
            if (!dragged) go();
        } else {
            moves = false;
            at = isChecked() ? 1 : 0;
            invalidate();
        }
    }

    // ---- Drawing

    @Override public void draw(Canvas canvas) {
        int start = left + Math.round(at * range());
        if (track != null) {
            track.getPadding(inner);
            start += inner.left;
            track.setBounds(left, top, right, bottom);
        }
        if (thumb != null) {
            thumb.getPadding(inner);
            thumb.setBounds(start - inner.left, top, start + thumbWidth + inner.right, bottom);
            Drawable background = getBackground();
            if (background != null) background.setHotspotBounds(start - inner.left, top, start + thumbWidth + inner.right, bottom);
        }
        super.draw(canvas);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (track != null) {
            if (split && thumb != null) {
                int saved = canvas.save();
                canvas.clipOutRect(thumb.getBounds());
                track.draw(canvas);
                canvas.restoreToCount(saved);
            } else {
                track.draw(canvas);
            }
        }
        if (thumb != null) thumb.draw(canvas);
        CharSequence text = showText ? at > 0.5f ? on : off : null;
        if (text == null) return;
        int[] state = getDrawableState();
        paint.setColor(letters != null ? letters.getColorForState(state, 0) : getCurrentTextColor());
        float middle = thumb != null ? thumb.getBounds().exactCenterX() : (left + right) / 2f;
        canvas.drawText(text, 0, text.length(), middle - wide(text) / 2, (top + bottom) / 2f - (paint.ascent() + paint.descent()) / 2, paint);
    }

    @Override public int getCompoundPaddingRight() {
        CharSequence text = getText();
        return super.getCompoundPaddingRight() + width + (text == null || text.length() == 0 ? 0 : padding);
    }

    @Override protected void drawableStateChanged() {
        super.drawableStateChanged();
        if (!built) return;
        int[] state = getDrawableState();
        boolean changed = thumb != null && thumb.isStateful() && thumb.setState(state);
        changed |= track != null && track.isStateful() && track.setState(state);
        if (changed) invalidate();
    }

    @Override public void drawableHotspotChanged(float x, float y) {
        super.drawableHotspotChanged(x, y);
        if (thumb != null) thumb.setHotspot(x, y);
        if (track != null) track.setHotspot(x, y);
    }

    @Override protected boolean verifyDrawable(Drawable who) { return super.verifyDrawable(who) || who != null && (who == thumb || who == track); }

    @Override public void jumpDrawablesToCurrentState() {
        super.jumpDrawablesToCurrentState();
        if (thumb != null) thumb.jumpToCurrentState();
        if (track != null) track.jumpToCurrentState();
        if (moves) {
            moves = false;
            at = isChecked() ? 1 : 0;
            invalidate();
        }
    }

    @Override public CharSequence getAccessibilityClassName() { return "android.widget.Switch"; }
}
