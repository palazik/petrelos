// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.ClipDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.accessibility.AccessibilityNodeInfo;
import petrel.Looks;

public class RatingBar extends AbsSeekBar {
    public interface OnRatingBarChangeListener {
        void onRatingChanged(RatingBar ratingBar, float rating, boolean fromUser);
    }

    private static final int[] LOOK = {android.R.attr.numStars, android.R.attr.isIndicator, android.R.attr.rating, android.R.attr.stepSize,
        android.R.attr.progressDrawable, android.R.attr.focusable};

    private int stars = 5, startProgress;
    private OnRatingBarChangeListener listener;

    public RatingBar(Context context) { this(context, null); }
    public RatingBar(Context context, AttributeSet attrs) { this(context, attrs, android.R.attr.ratingBarStyle); }
    public RatingBar(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0); }

    public RatingBar(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK, defStyleAttr, defStyleRes);
        boolean small = Looks.ours(context, attrs, defStyleAttr, defStyleRes, android.R.attr.ratingBarStyleSmall),
            sign = Looks.ours(context, attrs, defStyleAttr, defStyleRes, android.R.attr.ratingBarStyleIndicator);
        if ((small || sign || Looks.ours(context, attrs, defStyleAttr, defStyleRes, android.R.attr.ratingBarStyle)) && !a.hasValue(4) && !Looks.said(attrs, android.R.attr.progressDrawable)) {
            int size = Looks.dp(small ? 18 : sign ? 32 : 44);
            mSampleWidth = size;
            mMinHeight = mMaxHeight = size;
            int plain = Looks.faint(Looks.color(context, android.R.attr.colorControlNormal, 0xff808080), 0.3f), accent = Looks.accent(context);
            LayerDrawable row = new LayerDrawable(new Drawable[] {new Stars(plain, size), new ClipDrawable(new Stars(plain, size), Gravity.LEFT,
                ClipDrawable.HORIZONTAL), new ClipDrawable(new Stars(accent, size), Gravity.LEFT, ClipDrawable.HORIZONTAL)});
            row.setId(0, android.R.id.background);
            row.setId(1, android.R.id.secondaryProgress);
            row.setId(2, android.R.id.progress);
            setProgressDrawable(row);
        }
        int count = a.getInt(0, stars);
        setIsIndicator(a.getBoolean(1, small || sign || !mIsUserSeekable));
        if (isIndicator() && !a.hasValue(5)) setFocusable(false);
        float rating = a.getFloat(2, -1), step = a.getFloat(3, -1);
        a.recycle();
        if (count > 0 && count != stars) setNumStars(count);
        setStepSize(step >= 0 ? step : 0.5f);
        if (rating >= 0) setRating(rating);
        // A touch anywhere on a star means the whole of it.
        mTouchProgressOffset = 0.6f;
    }

    public void setOnRatingBarChangeListener(OnRatingBarChangeListener listener) { this.listener = listener; }
    public OnRatingBarChangeListener getOnRatingBarChangeListener() { return listener; }

    public void setIsIndicator(boolean isIndicator) {
        mIsUserSeekable = !isIndicator;
        setFocusable(!isIndicator);
    }

    public boolean isIndicator() { return !mIsUserSeekable; }

    public void setNumStars(int numStars) {
        if (numStars <= 0) return;
        stars = numStars;
        requestLayout();
    }

    public int getNumStars() { return stars; }
    public void setRating(float rating) { setProgress(Math.round(rating * perStar())); }
    public float getRating() { return getProgress() / perStar(); }

    public void setStepSize(float stepSize) {
        if (stepSize <= 0) return;
        float most = stars / stepSize;
        int progress = (int) (most / getMax() * getProgress());
        setMax((int) most);
        setProgress(progress);
    }

    public float getStepSize() { return (float) stars / getMax(); }
    private float perStar() { return stars > 0 ? (float) getMax() / stars : 1; }

    @Override void onProgressRefresh(float scale, boolean fromUser, int progress) {
        super.onProgressRefresh(scale, fromUser, progress);
        if (stars == 0) return;
        whole(progress);
        if (!fromUser) tell(false);
    }

    /** The second layer lights the whole star that the rating is in. */
    private void whole(int progress) {
        float per = perStar();
        if (per > 0) setSecondaryProgress((int) (Math.ceil(progress / per) * per));
    }

    private void tell(boolean fromUser) { if (listener != null) listener.onRatingChanged(this, getRating(), fromUser); }

    @Override protected synchronized void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        if (mSampleWidth <= 0) return;
        int width = mSampleWidth * stars + getPaddingLeft() + getPaddingRight();
        setMeasuredDimension(resolveSizeAndState(width, widthMeasureSpec, 0), getMeasuredHeight());
    }

    @Override void onStartTrackingTouch() {
        startProgress = getProgress();
        super.onStartTrackingTouch();
    }

    /** A rating is told when the finger has gone. */
    @Override void onStopTrackingTouch() {
        super.onStopTrackingTouch();
        if (getProgress() != startProgress) tell(true);
    }

    @Override void onKeyChange() {
        super.onKeyChange();
        tell(true);
    }

    @Override public synchronized void setMax(int max) { if (max > 0) super.setMax(max); }
    @Override public CharSequence getAccessibilityClassName() { return "android.widget.RatingBar"; }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        float[] half = {getRating(), getMax() / perStar()};
        info.setRangeInfo(AccessibilityNodeInfo.RangeInfo.obtain(AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_FLOAT, 0, half[1], half[0]));
    }

    /** One star next to the other. */
    private static final class Stars extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path star = new Path();
        private final int color, size;
        private int alpha = 255;

        Stars(int color, int size) {
            this.color = color;
            this.size = size;
            double turn = Math.PI / 5;
            float middle = size / 2f, far = size * 0.42f, near = far * 0.5f;
            for (int i = 0; i < 10; i++) {
                float r = i % 2 == 0 ? far : near, x = middle + (float) Math.sin(i * turn) * r, y = middle * 1.05f - (float) Math.cos(i * turn) * r;
                if (i == 0) star.moveTo(x, y);
                else star.lineTo(x, y);
            }
            star.close();
            paint.setStyle(Paint.Style.FILL_AND_STROKE);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setStrokeWidth(size * 0.06f);
            paint.setColor(color);
        }

        @Override public void draw(Canvas canvas) {
            int left = getBounds().left, count = getBounds().width() / size, saved = canvas.save();
            canvas.translate(left, getBounds().top + (getBounds().height() - size) / 2f);
            for (int i = 0; i < count; i++) {
                canvas.drawPath(star, paint);
                canvas.translate(size, 0);
            }
            canvas.restoreToCount(saved);
        }

        @Override public int getIntrinsicWidth() { return size; }
        @Override public int getIntrinsicHeight() { return size; }
        @Override public void setAlpha(int alpha) { this.alpha = alpha; paint.setColor(Looks.faint(color, alpha / 255f)); invalidateSelf(); }
        @Override public int getAlpha() { return alpha; }
        @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); invalidateSelf(); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        @Override public void setTintList(android.content.res.ColorStateList tint) { paint.setColor(tint == null ? color : tint.getDefaultColor()); invalidateSelf(); }
    }
}
