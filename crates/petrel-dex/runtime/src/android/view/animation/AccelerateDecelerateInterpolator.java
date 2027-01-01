// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.animation;

import android.content.Context;
import android.util.AttributeSet;

public class AccelerateDecelerateInterpolator extends BaseInterpolator {
    public AccelerateDecelerateInterpolator() {}
    public AccelerateDecelerateInterpolator(Context context, AttributeSet set) {}
    public float getInterpolation(float t) { return (float) (0.5 - Math.cos(t * Math.PI) / 2); }
}
