// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.animation;

import android.content.Context;
import android.util.AttributeSet;

/** Falls down, and jumps three times, each time lower. */
public class BounceInterpolator extends BaseInterpolator {
    public BounceInterpolator() {}
    public BounceInterpolator(Context context, AttributeSet set) {}

    private static float arc(float from, float to, float height, float t) {
        float middle = (from + to) / 2, half = (to - from) / 2, x = (t - middle) / half;
        return 1 - height * (1 - x * x);
    }

    public float getInterpolation(float t) {
        if (t >= 1) return 1;
        float first = 0.3535f, second = 0.7408f, third = 0.9644f;
        if (t < first) return t * t / (first * first);
        return t < second ? arc(first, second, 0.3f, t) : t < third ? arc(second, third, 0.1f, t) : arc(third, 1, 0.02f, t);
    }
}
