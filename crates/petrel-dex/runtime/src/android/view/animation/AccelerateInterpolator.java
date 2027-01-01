// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.animation;

import android.content.Context;
import android.util.AttributeSet;

public class AccelerateInterpolator extends BaseInterpolator {
    private final float factor;

    public AccelerateInterpolator() {
        this(1);
    }

    public AccelerateInterpolator(float factor) {
        this.factor = factor;
    }

    public AccelerateInterpolator(Context context, AttributeSet set) {
        this(Paces.read(context, set, 1, android.R.attr.factor)[0]);
    }

    public float getInterpolation(float t) { return factor == 1 ? t * t : (float) Math.pow(t, 2 * factor); }
}
