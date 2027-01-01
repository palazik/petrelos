// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.animation;

import android.content.Context;
import android.util.AttributeSet;

public class LinearInterpolator extends BaseInterpolator {
    public LinearInterpolator() {}
    public LinearInterpolator(Context context, AttributeSet set) {}
    public float getInterpolation(float t) { return t; }
}
