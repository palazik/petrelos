// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.graphics.BlendMode;
import android.graphics.Canvas;
import android.graphics.PorterDuff;
import android.graphics.Shader;
import android.graphics.drawable.Animatable;
import android.graphics.drawable.AnimationDrawable;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ClipDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Looper;
import android.os.Parcel;
import android.os.Parcelable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.AnimationUtils;
import android.view.animation.Interpolator;
import android.view.animation.LinearInterpolator;
import petrel.Looks;
import petrel.Tint;

public class ProgressBar extends View {
    private static final int[] LOOK = {android.R.attr.max, android.R.attr.progress, android.R.attr.secondaryProgress, android.R.attr.indeterminate,
        android.R.attr.indeterminateOnly, android.R.attr.indeterminateDrawable, android.R.attr.progressDrawable, android.R.attr.indeterminateDuration,
        android.R.attr.indeterminateBehavior, android.R.attr.minWidth, android.R.attr.maxWidth, android.R.attr.minHeight, android.R.attr.maxHeight,
        android.R.attr.interpolator, android.R.attr.min, android.R.attr.mirrorForRtl, android.R.attr.progressTint, android.R.attr.progressTintMode,
        android.R.attr.progressBackgroundTint, android.R.attr.progressBackgroundTintMode, android.R.attr.secondaryProgressTint,
        android.R.attr.secondaryProgressTintMode, android.R.attr.indeterminateTint, android.R.attr.indeterminateTintMode};
    private static final int FULL = 10000;
    private static final long GLIDE = 80;

    int mMinWidth, mMaxWidth, mMinHeight, mMaxHeight;
    /** The width of one picture that is repeated, as the stars of a rating are. */
    int mSampleWidth;
    private int min, max = 100, progress, secondary, duration = 4000, behavior = 1;
    private boolean endless, onlyEndless, mirrors, built, runs, turns, attached, seen, waitsForRefresh;
    private Drawable endlessPicture, picture, current;
    private Interpolator pace;
    private long began;
    private final Tint[] tints = {new Tint(), new Tint(), new Tint(), new Tint()};
    private static final int BAR = 0, BACK = 1, SECOND = 2, ENDLESS = 3;
    /** The part that can be seen, which may still be on its way to the real one. */
    private float shown, glideFrom;
    private long glideBegan;
    private boolean glides;
    private final Runnable refresh = this::refreshAll, glide = this::glide;

    public ProgressBar(Context context) { this(context, null); }
    public ProgressBar(Context context, AttributeSet attrs) { this(context, attrs, android.R.attr.progressBarStyle); }
    public ProgressBar(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0); }

    public ProgressBar(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        mMinWidth = mMinHeight = Looks.dp(24);
        mMaxWidth = mMaxHeight = Looks.dp(48);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK, defStyleAttr, defStyleRes);
        tints[BAR].read(a, 16, 17);
        tints[BACK].read(a, 18, 19);
        tints[SECOND].read(a, 20, 21);
        tints[ENDLESS].read(a, 22, 23);
        Drawable bar = a.getDrawable(6), wait = a.getDrawable(5);
        boolean turning = false, ours = this.getClass() == ProgressBar.class || Looks.ours(context, attrs, defStyleAttr, defStyleRes, android.R.attr.progressBarStyle)
            || Looks.ours(context, attrs, defStyleAttr, defStyleRes, android.R.attr.progressBarStyleHorizontal);
        if (ours && wait == null && !Looks.said(attrs, android.R.attr.indeterminateDrawable)) {
            turning = bar == null && !Looks.said(attrs, android.R.attr.progressDrawable);
            if (turning || bar != null) wait = Looks.picture(context, turning ? "wait" : "wait-bar");
        }
        duration = a.getInt(7, duration);
        behavior = a.getInt(8, behavior);
        mMinWidth = a.getDimensionPixelSize(9, mMinWidth);
        mMaxWidth = a.getDimensionPixelSize(10, mMaxWidth);
        mMinHeight = a.getDimensionPixelSize(11, mMinHeight);
        mMaxHeight = a.getDimensionPixelSize(12, mMaxHeight);
        if (bar != null) {
            if (tiles(bar)) setProgressDrawableTiled(bar);
            else setProgressDrawable(bar);
        }
        int way = a.getResourceId(13, 0);
        if (way != 0) setInterpolator(context, way);
        setMin(a.getInt(14, min));
        setMax(a.getInt(0, max));
        setProgress(a.getInt(1, progress));
        setSecondaryProgress(a.getInt(2, secondary));
        if (wait != null) {
            if (tiles(wait)) setIndeterminateDrawableTiled(wait);
            else setIndeterminateDrawable(wait);
        }
        onlyEndless = a.getBoolean(4, turning);
        mirrors = a.getBoolean(15, false);
        built = true;
        setIndeterminate(onlyEndless || a.getBoolean(3, endless));
        a.recycle();
    }

    public void setMinWidth(int minWidth) { mMinWidth = minWidth; requestLayout(); }
    public int getMinWidth() { return mMinWidth; }
    public void setMaxWidth(int maxWidth) { mMaxWidth = maxWidth; requestLayout(); }
    public int getMaxWidth() { return mMaxWidth; }
    public void setMinHeight(int minHeight) { mMinHeight = minHeight; requestLayout(); }
    public int getMinHeight() { return mMinHeight; }
    public void setMaxHeight(int maxHeight) { mMaxHeight = maxHeight; requestLayout(); }
    public int getMaxHeight() { return mMaxHeight; }

    // ---- Pictures that are repeated

    private static boolean tiles(Drawable d) {
        if (d instanceof BitmapDrawable) return true;
        if (!(d instanceof LayerDrawable)) return false;
        LayerDrawable layers = (LayerDrawable) d;
        for (int i = layers.getNumberOfLayers() - 1; i >= 0; i--) if (tiles(layers.getDrawable(i))) return true;
        return false;
    }

    private Drawable tile(Drawable d, boolean clip) {
        if (d instanceof LayerDrawable) {
            LayerDrawable layers = (LayerDrawable) d.mutate();
            for (int i = 0; i < layers.getNumberOfLayers(); i++) {
                int id = layers.getId(i);
                layers.setDrawable(i, tile(layers.getDrawable(i), id == android.R.id.progress || id == android.R.id.secondaryProgress));
            }
            return layers;
        }
        if (!(d instanceof BitmapDrawable)) return d;
        BitmapDrawable one = (BitmapDrawable) d.mutate();
        one.setTileModeXY(Shader.TileMode.REPEAT, Shader.TileMode.CLAMP);
        if (mSampleWidth <= 0) mSampleWidth = one.getIntrinsicWidth();
        return clip ? new ClipDrawable(one, Gravity.LEFT, ClipDrawable.HORIZONTAL) : one;
    }

    // ---- Endless or not

    public synchronized boolean isIndeterminate() { return endless; }

    public synchronized void setIndeterminate(boolean indeterminate) {
        if (onlyEndless && endless || indeterminate == endless) return;
        endless = indeterminate;
        if (indeterminate) {
            swap(endlessPicture);
            start();
        } else {
            swap(picture);
            stop();
        }
    }

    private void swap(Drawable next) {
        Drawable before = current;
        current = next;
        if (before == next) return;
        if (before != null) before.setVisible(false, false);
        if (next != null) next.setVisible(attached && getWindowVisibility() == VISIBLE && isShown(), false);
        invalidate();
    }

    public Drawable getIndeterminateDrawable() { return endlessPicture; }

    public void setIndeterminateDrawable(Drawable d) {
        if (endlessPicture == d) return;
        if (endlessPicture != null) {
            if (endless) stop();
            endlessPicture.setCallback(null);
            unscheduleDrawable(endlessPicture);
        }
        endlessPicture = d;
        if (d != null) {
            d.setCallback(this);
            if (d.isStateful()) d.setState(getDrawableState());
            colorEndless();
        }
        if (!endless) return;
        swap(endlessPicture);
        fit(getWidth(), getHeight());
        start();
        invalidate();
    }

    private void colorEndless() {
        Drawable next = tints[ENDLESS].on(endlessPicture, this);
        if (next == endlessPicture) return;
        next.setCallback(this);
        if (current == endlessPicture) current = next;
        endlessPicture = next;
    }

    public void setIndeterminateTintList(ColorStateList tint) { tints[ENDLESS].list = tint; colorEndless(); }
    public ColorStateList getIndeterminateTintList() { return tints[ENDLESS].list; }
    public void setIndeterminateTintMode(PorterDuff.Mode tintMode) { tints[ENDLESS].mode = tintMode; colorEndless(); }
    public void setIndeterminateTintBlendMode(BlendMode blendMode) { setIndeterminateTintMode(Tint.old(blendMode)); }
    public PorterDuff.Mode getIndeterminateTintMode() { return tints[ENDLESS].mode; }
    public BlendMode getIndeterminateTintBlendMode() { return tints[ENDLESS].blend(); }

    public void setIndeterminateDrawableTiled(Drawable d) {
        if (d instanceof AnimationDrawable) {
            AnimationDrawable from = (AnimationDrawable) d, to = new AnimationDrawable();
            to.setOneShot(from.isOneShot());
            for (int i = 0; i < from.getNumberOfFrames(); i++) {
                Drawable frame = tile(from.getFrame(i), true);
                frame.setLevel(FULL);
                to.addFrame(frame, from.getDuration(i));
            }
            to.setLevel(FULL);
            d = to;
        } else if (d != null) {
            d = tile(d, false);
        }
        setIndeterminateDrawable(d);
    }

    public Drawable getProgressDrawable() { return picture; }

    public void setProgressDrawable(Drawable d) {
        if (picture == d) return;
        if (picture != null) {
            picture.setCallback(null);
            unscheduleDrawable(picture);
        }
        picture = d;
        if (d != null) {
            d.setCallback(this);
            if (d.isStateful()) d.setState(getDrawableState());
            int high = d.getMinimumHeight();
            if (mMaxHeight < high) {
                mMaxHeight = high;
                requestLayout();
            }
            colorBar();
        }
        if (!endless) swap(picture);
        fit(getWidth(), getHeight());
        refreshAll();
    }

    public boolean getMirrorForRtl() { return mirrors; }

    private void colorBar() {
        if (picture == null) return;
        color(BAR, android.R.id.progress, true);
        color(BACK, android.R.id.background, false);
        color(SECOND, android.R.id.secondaryProgress, false);
    }

    private void color(int which, int id, boolean whole) {
        Tint tint = tints[which];
        if (picture == null || tint.list == null && tint.mode == null) return;
        Drawable part = null;
        picture = picture.mutate();
        picture.setCallback(this);
        if (!endless) current = picture;
        if (picture instanceof LayerDrawable) part = ((LayerDrawable) picture).findDrawableByLayerId(id);
        if (part == null && whole) part = picture;
        if (part != null) tint.on(part, this);
    }

    public void setProgressTintList(ColorStateList tint) { tints[BAR].list = tint; color(BAR, android.R.id.progress, true); }
    public ColorStateList getProgressTintList() { return tints[BAR].list; }
    public void setProgressTintMode(PorterDuff.Mode tintMode) { tints[BAR].mode = tintMode; color(BAR, android.R.id.progress, true); }
    public void setProgressTintBlendMode(BlendMode blendMode) { setProgressTintMode(Tint.old(blendMode)); }
    public PorterDuff.Mode getProgressTintMode() { return tints[BAR].mode; }
    public BlendMode getProgressTintBlendMode() { return tints[BAR].blend(); }
    public void setProgressBackgroundTintList(ColorStateList tint) { tints[BACK].list = tint; color(BACK, android.R.id.background, false); }
    public ColorStateList getProgressBackgroundTintList() { return tints[BACK].list; }
    public void setProgressBackgroundTintMode(PorterDuff.Mode tintMode) { tints[BACK].mode = tintMode; color(BACK, android.R.id.background, false); }
    public void setProgressBackgroundTintBlendMode(BlendMode blendMode) { setProgressBackgroundTintMode(Tint.old(blendMode)); }
    public PorterDuff.Mode getProgressBackgroundTintMode() { return tints[BACK].mode; }
    public BlendMode getProgressBackgroundTintBlendMode() { return tints[BACK].blend(); }
    public void setSecondaryProgressTintList(ColorStateList tint) { tints[SECOND].list = tint; color(SECOND, android.R.id.secondaryProgress, false); }
    public ColorStateList getSecondaryProgressTintList() { return tints[SECOND].list; }
    public void setSecondaryProgressTintMode(PorterDuff.Mode tintMode) { tints[SECOND].mode = tintMode; color(SECOND, android.R.id.secondaryProgress, false); }
    public void setSecondaryProgressTintBlendMode(BlendMode blendMode) { setSecondaryProgressTintMode(Tint.old(blendMode)); }
    public PorterDuff.Mode getSecondaryProgressTintMode() { return tints[SECOND].mode; }
    public BlendMode getSecondaryProgressTintBlendMode() { return tints[SECOND].blend(); }
    public void setProgressDrawableTiled(Drawable d) { setProgressDrawable(d == null ? null : tile(d, false)); }
    public Drawable getCurrentDrawable() { return current; }

    @Override protected boolean verifyDrawable(Drawable who) { return who != null && (who == picture || who == endlessPicture) || super.verifyDrawable(who); }

    @Override public void jumpDrawablesToCurrentState() {
        super.jumpDrawablesToCurrentState();
        if (picture != null) picture.jumpToCurrentState();
        if (endlessPicture != null) endlessPicture.jumpToCurrentState();
    }

    @Override public void postInvalidate() { if (built) super.postInvalidate(); }

    // ---- How far it is

    void onProgressRefresh(float scale, boolean fromUser, int progress) {}
    void onVisualProgressChanged(int id, float scale) {}

    private float part(int value) { return max > min ? (value - min) / (float) (max - min) : 0; }

    private void refreshAll() {
        waitsForRefresh = false;
        if (picture == null && !endless) return;
        show(android.R.id.secondaryProgress, part(secondary));
        glides = false;
        show(android.R.id.progress, part(progress));
        onProgressRefresh(part(progress), false, progress);
    }

    private void show(int id, float scale) {
        if (id == android.R.id.progress) shown = scale;
        Drawable layer = picture instanceof LayerDrawable ? ((LayerDrawable) picture).findDrawableByLayerId(id) : null;
        if (layer != null) layer.setLevel((int) (scale * FULL));
        else if (picture != null && (id == android.R.id.progress || !(picture instanceof LayerDrawable))) picture.setLevel((int) (scale * FULL));
        if (!endless) invalidate();
        onVisualProgressChanged(id, scale);
    }

    /** Work that other threads have done is shown by the one that draws. */
    private void changed(boolean user, boolean slowly) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            if (waitsForRefresh) return;
            waitsForRefresh = true;
            if (!post(refresh)) waitsForRefresh = false;
            return;
        }
        float goal = part(progress);
        if (slowly && attached) {
            glideFrom = shown;
            glideBegan = AnimationUtils.currentAnimationTimeMillis();
            if (!glides) postOnAnimation(glide);
            glides = true;
        } else {
            glides = false;
            show(android.R.id.progress, goal);
        }
        onProgressRefresh(goal, user, progress);
    }

    private void glide() {
        if (!glides) return;
        float t = Math.min(1, Math.max(0, (AnimationUtils.currentAnimationTimeMillis() - glideBegan) / (float) GLIDE));
        show(android.R.id.progress, glideFrom + (part(progress) - glideFrom) * (1 - (1 - t) * (1 - t)));
        if (t < 1) postOnAnimation(glide);
        else glides = false;
    }

    public synchronized void setProgress(int progress) { setProgressInternal(progress, false, false); }
    public void setProgress(int progress, boolean animate) { setProgressInternal(progress, false, animate); }

    synchronized boolean setProgressInternal(int progress, boolean fromUser, boolean animate) {
        if (endless) return false;
        progress = Math.max(min, Math.min(max, progress));
        if (progress == this.progress) return false;
        this.progress = progress;
        changed(fromUser, animate);
        return true;
    }

    public synchronized void setSecondaryProgress(int secondaryProgress) {
        if (endless) return;
        secondaryProgress = Math.max(min, Math.min(max, secondaryProgress));
        if (secondaryProgress == secondary) return;
        secondary = secondaryProgress;
        if (Looper.myLooper() == Looper.getMainLooper()) show(android.R.id.secondaryProgress, part(secondary));
        else changed(false, false);
    }

    public synchronized int getProgress() { return endless ? 0 : progress; }
    public synchronized int getSecondaryProgress() { return endless ? 0 : secondary; }
    public synchronized int getMin() { return min; }
    public synchronized int getMax() { return max; }

    public synchronized void setMin(int min) {
        min = Math.min(min, max);
        if (min == this.min) return;
        this.min = min;
        progress = Math.max(progress, min);
        secondary = Math.max(secondary, min);
        again();
    }

    public synchronized void setMax(int max) {
        max = Math.max(max, min);
        if (max == this.max) return;
        this.max = max;
        progress = Math.min(progress, max);
        secondary = Math.min(secondary, max);
        again();
    }

    private void again() {
        if (Looper.myLooper() == Looper.getMainLooper()) refreshAll();
        else changed(false, false);
    }

    public synchronized final void incrementProgressBy(int diff) { setProgress(progress + diff); }
    public synchronized final void incrementSecondaryProgressBy(int diff) { setSecondaryProgress(secondary + diff); }

    // ---- Moving without an end

    private void start() {
        if (!attached || !endless || endlessPicture == null || !seen || !isShown()) return;
        if (endlessPicture instanceof Animatable) {
            runs = true;
            turns = false;
            ((Animatable) endlessPicture).start();
        } else if (!turns) {
            turns = true;
            began = AnimationUtils.currentAnimationTimeMillis();
            if (pace == null) pace = new LinearInterpolator();
        }
        invalidate();
    }

    private void stop() {
        if (runs && endlessPicture instanceof Animatable) ((Animatable) endlessPicture).stop();
        runs = turns = false;
        invalidate();
    }

    public void setInterpolator(Context context, int resID) { setInterpolator(AnimationUtils.loadInterpolator(context, resID)); }
    public void setInterpolator(Interpolator interpolator) { pace = interpolator; }
    public Interpolator getInterpolator() { return pace; }

    @Override public void onVisibilityAggregated(boolean isVisible) {
        super.onVisibilityAggregated(isVisible);
        see(isVisible);
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        see(visibility == VISIBLE && isShown());
    }

    @Override protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        see(getWindowVisibility() == VISIBLE && isShown());
    }

    private void see(boolean isVisible) {
        if (isVisible == seen) return;
        seen = isVisible;
        if (endless) {
            if (isVisible) start();
            else stop();
        }
        if (current != null) current.setVisible(isVisible, false);
    }

    @Override public void invalidateDrawable(Drawable dr) { if (verifyDrawable(dr)) invalidate(); }
    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) { fit(w, h); }

    private void fit(int w, int h) {
        int right = w - getPaddingLeft() - getPaddingRight(), bottom = h - getPaddingTop() - getPaddingBottom(), left = 0, top = 0;
        if (picture != null) picture.setBounds(0, 0, right, bottom);
        if (endlessPicture == null) return;
        int wide = endlessPicture.getIntrinsicWidth(), high = endlessPicture.getIntrinsicHeight();
        // A circle stays a circle.
        if (onlyEndless && !(endlessPicture instanceof AnimationDrawable) && wide > 0 && high > 0 && right > 0 && bottom > 0) {
            float way = wide / (float) high;
            if (right > bottom * way) {
                int width = (int) (bottom * way);
                left = (right - width) / 2;
                right = left + width;
            } else {
                int height = (int) (right / way);
                top = (bottom - height) / 2;
                bottom = top + height;
            }
        }
        endlessPicture.setBounds(left, top, right, bottom);
    }

    @Override protected synchronized void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        drawTrack(canvas);
    }

    void drawTrack(Canvas canvas) {
        Drawable d = current;
        if (d == null) return;
        int saved = canvas.save();
        canvas.translate(getPaddingLeft(), getPaddingTop());
        if (endless && turns) {
            long time = AnimationUtils.currentAnimationTimeMillis() - began;
            float t = duration <= 0 ? 1 : time % duration / (float) duration;
            if (behavior == 2 && duration > 0 && time / duration % 2 == 1) t = 1 - t;
            d.setLevel((int) (pace.getInterpolation(t) * FULL));
            postInvalidateOnAnimation();
        }
        d.draw(canvas);
        canvas.restoreToCount(saved);
    }

    @Override protected synchronized void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int wide = 0, high = 0;
        if (current != null) {
            wide = Math.max(mMinWidth, Math.min(mMaxWidth, current.getIntrinsicWidth()));
            high = Math.max(mMinHeight, Math.min(mMaxHeight, current.getIntrinsicHeight()));
        }
        setMeasuredDimension(resolveSizeAndState(wide + getPaddingLeft() + getPaddingRight(), widthMeasureSpec, 0),
            resolveSizeAndState(high + getPaddingTop() + getPaddingBottom(), heightMeasureSpec, 0));
    }

    @Override protected void drawableStateChanged() {
        super.drawableStateChanged();
        int[] state = getDrawableState();
        boolean changed = picture != null && picture.isStateful() && picture.setState(state);
        changed |= endlessPicture != null && endlessPicture.isStateful() && endlessPicture.setState(state);
        if (changed) invalidate();
    }

    @Override public void drawableHotspotChanged(float x, float y) {
        super.drawableHotspotChanged(x, y);
        if (picture != null) picture.setHotspot(x, y);
        if (endlessPicture != null) endlessPicture.setHotspot(x, y);
    }

    static class SavedState extends BaseSavedState {
        int progress, secondary;

        SavedState(Parcelable superState) { super(superState); }

        private SavedState(Parcel in) {
            super(in);
            progress = in.readInt();
            secondary = in.readInt();
        }

        @Override public void writeToParcel(Parcel out, int flags) {
            super.writeToParcel(out, flags);
            out.writeInt(progress);
            out.writeInt(secondary);
        }

        public static final Parcelable.Creator<SavedState> CREATOR = new Parcelable.Creator<SavedState>() {
            @Override public SavedState createFromParcel(Parcel in) { return new SavedState(in); }
            @Override public SavedState[] newArray(int size) { return new SavedState[size]; }
        };
    }

    @Override public Parcelable onSaveInstanceState() {
        SavedState out = new SavedState(super.onSaveInstanceState());
        out.progress = progress;
        out.secondary = secondary;
        return out;
    }

    @Override public void onRestoreInstanceState(Parcelable state) {
        SavedState saved = (SavedState) state;
        super.onRestoreInstanceState(saved.getSuperState());
        setProgress(saved.progress);
        setSecondaryProgress(saved.secondary);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        attached = true;
        seen = isShown() && getWindowVisibility() == VISIBLE;
        if (current != null) current.setVisible(seen, false);
        if (endless) start();
    }

    @Override protected void onDetachedFromWindow() {
        if (endless) stop();
        removeCallbacks(refresh);
        removeCallbacks(glide);
        waitsForRefresh = glides = false;
        attached = seen = false;
        super.onDetachedFromWindow();
    }

    @Override public CharSequence getAccessibilityClassName() { return "android.widget.ProgressBar"; }

    @Override public void onInitializeAccessibilityEvent(AccessibilityEvent event) {
        super.onInitializeAccessibilityEvent(event);
        event.setItemCount(max - min);
        event.setCurrentItemIndex(progress);
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        if (!endless) info.setRangeInfo(AccessibilityNodeInfo.RangeInfo.obtain(AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_INT, min, max, progress));
    }

    public boolean isAnimating() { return endless && getWindowVisibility() == VISIBLE && isShown(); }
}
