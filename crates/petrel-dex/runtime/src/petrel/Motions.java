// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import android.animation.Animator;
import android.animation.ObjectAnimator;
import android.content.Context;
import android.content.res.Resources;
import android.graphics.Path;
import android.util.TypedValue;
import android.view.animation.*;

/** The animations and paces that Android itself has, as we make them. */
public final class Motions {
    private static final String FIRST = "@petrel/";

    private Motions() {}

    /** The name of one of ours behind a number, or null if an app brought it. */
    public static String own(Resources res, int id) {
        TypedValue value = new TypedValue();
        res.getValue(id, value, true);
        String text = value.string == null ? "" : value.string.toString();
        return text.startsWith(FIRST) ? text.substring(FIRST.length()) : null;
    }

    private static int number(String name) { return Integer.parseInt(name.substring(name.lastIndexOf('/') + 1)); }

    private static Animation slide(float from, float to, float alpha, float alphaTo) {
        AnimationSet out = new AnimationSet(true);
        out.addAnimation(new TranslateAnimation(Animation.RELATIVE_TO_PARENT, from, Animation.RELATIVE_TO_PARENT, to, Animation.ABSOLUTE, 0, Animation.ABSOLUTE, 0));
        out.addAnimation(new AlphaAnimation(alpha, alphaTo));
        out.setInterpolator(pace(13));
        out.setDuration(300);
        return out;
    }

    private static Animation fade(float from, float to) {
        Animation out = new AlphaAnimation(from, to);
        out.setInterpolator(to > from ? pace(14) : pace(15));
        out.setDuration(220);
        return out;
    }

    /** An animation for views, or an animator: what the name stands for. */
    public static Object make(String name, Context context) {
        int number = number(name);
        if (name.contains("animator/")) {
            Animator out = number == 0 ? ObjectAnimator.ofFloat(null, "alpha", 0, 1) : ObjectAnimator.ofFloat(null, "alpha", 1, 0);
            out.setInterpolator(pace(number == 0 ? 14 : 15));
            return out.setDuration(220);
        }
        switch (number) {
            case 0: return fade(0, 1);
            case 1: return fade(1, 0);
            case 2: return slide(-0.5f, 0, 0, 1);
            case 3: return slide(0, 0.5f, 1, 0);
            default: return fade(number % 2 == 0 ? 0 : 1, number % 2 == 0 ? 1 : 0);
        }
    }

    public static Interpolator pace(String name) {
        int number = number(name);
        // The older ones have numbers between the animations.
        int[] old = {6, 0, 1, 7, 8, 9, 10, 11, 12};
        return pace(name.contains("motion/") ? number >= 4 && number < 13 ? old[number - 4] : 11 : number);
    }

    /** Two curves, one after the other: very quick at first, and then long and calm. */
    private static Interpolator emphasized() {
        Path path = new Path();
        path.cubicTo(0.05f, 0, 0.133333f, 0.06f, 0.166666f, 0.4f);
        path.cubicTo(0.208333f, 0.82f, 0.25f, 1, 1, 1);
        return new PathInterpolator(path);
    }

    private static Interpolator pace(int number) {
        switch (number) {
            case 0: return new AccelerateInterpolator();
            case 1: return new DecelerateInterpolator();
            case 2: return new AccelerateInterpolator(1.5f);
            case 3: return new DecelerateInterpolator(1.5f);
            case 4: return new AccelerateInterpolator(2.5f);
            case 5: return new DecelerateInterpolator(2.5f);
            case 6: return new AccelerateDecelerateInterpolator();
            case 7: return new AnticipateInterpolator();
            case 8: return new OvershootInterpolator();
            case 9: return new AnticipateOvershootInterpolator();
            case 10: return new BounceInterpolator();
            case 12: return new CycleInterpolator(1);
            case 13: return new PathInterpolator(0.4f, 0, 0.2f, 1);
            case 14: return new PathInterpolator(0, 0, 0.2f, 1);
            case 15: return new PathInterpolator(0.4f, 0, 1, 1);
            case 26: return emphasized();
            default: return new LinearInterpolator();
        }
    }
}
