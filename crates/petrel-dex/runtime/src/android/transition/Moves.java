// SPDX-License-Identifier: GPL-3.0-or-later
package android.transition;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.TimeInterpolator;
import android.animation.ValueAnimator;
import android.graphics.PathMeasure;
import android.view.View;

/** Animations along the path of a transition. */
final class Moves {
    private Moves() {}

    /** Moves the view by its translation, and puts that back when it is over. */
    static Animator shift(View view, float fromX, float fromY, float toX, float toY, Transition by, TimeInterpolator pace) {
        float restX = view.getTranslationX(), restY = view.getTranslationY();
        if (fromX == toX && fromY == toY) return null;
        view.setTranslationX(fromX);
        view.setTranslationY(fromY);
        PathMeasure way = new PathMeasure(by.getPathMotion().getPath(fromX, fromY, toX, toY), false);
        float[] at = new float[2];
        ValueAnimator out = ValueAnimator.ofFloat(0, 1);
        out.setInterpolator(pace);
        out.addUpdateListener(animation -> {
            way.getPosTan(way.getLength() * animation.getAnimatedFraction(), at, null);
            view.setTranslationX(at[0]);
            view.setTranslationY(at[1]);
        });
        out.addListener(new AnimatorListenerAdapter() {
            public void onAnimationEnd(Animator animation) {
                view.setTranslationX(restX);
                view.setTranslationY(restY);
            }
        });
        return out;
    }
}
