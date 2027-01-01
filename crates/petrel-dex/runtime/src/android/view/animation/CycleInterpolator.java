// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.animation;

import android.content.Context;
import android.util.AttributeSet;

public class CycleInterpolator extends BaseInterpolator {
    private final float cycles;

    public CycleInterpolator(float cycles) {
        this.cycles = cycles;
    }

    public CycleInterpolator(Context context, AttributeSet set) {
        this(Paces.read(context, set, 1, android.R.attr.cycles)[0]);
    }

    public float getInterpolation(float t) { return (float) Math.sin(2 * cycles * Math.PI * t); }
}
