// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.animation;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;

public class AlphaAnimation extends Animation {
    private static final int[] LOOK = {android.R.attr.fromAlpha, android.R.attr.toAlpha};
    private final float from, to;

    public AlphaAnimation(Context context, AttributeSet set) {
        super(context, set);
        TypedArray a = context.obtainStyledAttributes(set, LOOK);
        from = a.getFloat(0, 1);
        to = a.getFloat(1, 1);
        a.recycle();
    }

    public AlphaAnimation(float from, float to) {
        this.from = from;
        this.to = to;
    }

    protected void applyTransformation(float time, Transformation out) { out.setAlpha(from + (to - from) * time); }
    public boolean willChangeTransformationMatrix() { return false; }
    public boolean willChangeBounds() { return false; }
    public boolean hasAlpha() { return true; }
}
