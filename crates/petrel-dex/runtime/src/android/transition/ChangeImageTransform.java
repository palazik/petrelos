// SPDX-License-Identifier: GPL-3.0-or-later
package android.transition;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Matrix;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;

/** Goes from one way a picture fits into its view to another. */
public class ChangeImageTransform extends Transition {
    private static final String MATRIX = "petrel:image.matrix", BOUNDS = "petrel:image.bounds";
    private static final String[] KEYS = {MATRIX, BOUNDS};

    public ChangeImageTransform() {}

    public ChangeImageTransform(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    private static void take(TransitionValues values) {
        if (!(values.view instanceof ImageView) || values.view.getVisibility() != View.VISIBLE) return;
        ImageView view = (ImageView) values.view;
        Drawable picture = view.getDrawable();
        int w = view.getWidth() - view.getPaddingLeft() - view.getPaddingRight(), h = view.getHeight() - view.getPaddingTop() - view.getPaddingBottom();
        if (picture == null || w <= 0 || h <= 0) return;
        int wide = picture.getIntrinsicWidth(), high = picture.getIntrinsicHeight();
        Matrix matrix = new Matrix(view.getImageMatrix());
        if (view.getScaleType() == ImageView.ScaleType.FIT_XY && wide > 0 && high > 0) matrix.setScale((float) w / wide, (float) h / high);
        values.values.put(MATRIX, matrix);
        values.values.put(BOUNDS, new Rect(view.getLeft(), view.getTop(), view.getRight(), view.getBottom()));
    }

    public void captureStartValues(TransitionValues values) { take(values); }
    public void captureEndValues(TransitionValues values) { take(values); }
    public String[] getTransitionProperties() { return KEYS; }

    public Animator createAnimator(ViewGroup root, TransitionValues start, TransitionValues end) {
        Matrix a = start == null ? null : (Matrix) start.values.get(MATRIX), b = end == null ? null : (Matrix) end.values.get(MATRIX);
        if (a == null || b == null || a.equals(b)) return null;
        ImageView view = (ImageView) end.view;
        float[] from = new float[9], to = new float[9], now = new float[9];
        a.getValues(from);
        b.getValues(to);
        Matrix shown = new Matrix(a);
        view.animateTransform(shown);
        ValueAnimator out = ValueAnimator.ofFloat(0, 1);
        out.addUpdateListener(animation -> {
            float f = animation.getAnimatedFraction();
            for (int i = 0; i < 9; i++) now[i] = from[i] + (to[i] - from[i]) * f;
            shown.setValues(now);
            view.animateTransform(shown);
        });
        out.addListener(new AnimatorListenerAdapter() {
            public void onAnimationEnd(Animator animation) { view.animateTransform(null); }
        });
        return out;
    }
}
