// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.animation;

import android.content.Context;
import android.util.AttributeSet;

public class DecelerateInterpolator extends BaseInterpolator {
    private final float factor;

    public DecelerateInterpolator() {
        this(1);
    }

    public DecelerateInterpolator(float factor) {
        this.factor = factor;
    }

    public DecelerateInterpolator(Context context, AttributeSet set) {
        this(Paces.read(context, set, 1, android.R.attr.factor)[0]);
    }

    public float getInterpolation(float t) { return factor == 1 ? 1 - (1 - t) * (1 - t) : (float) (1 - Math.pow(1 - t, 2 * factor)); }
}
