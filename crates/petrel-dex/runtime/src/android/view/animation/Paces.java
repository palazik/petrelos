// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.animation;

import android.content.Context;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.util.AttributeSet;

/** What the interpolators share. */
final class Paces {
    private Paces() {}

    /** Values from XML; with no context they are looked up without a theme. */
    static float[] read(Context context, AttributeSet set, float or, int... wanted) {
        float[] out = new float[wanted.length];
        TypedArray a = context.obtainStyledAttributes(set, wanted);
        for (int i = 0; i < out.length; i++) out[i] = a.getFloat(i, or);
        a.recycle();
        return out;
    }

    static String text(Context context, AttributeSet set, int wanted) {
        TypedArray a = context.obtainStyledAttributes(set, new int[] {wanted});
        String out = a.getString(0);
        a.recycle();
        return out;
    }

    /** First a bit back, and then there. */
    static float pull(float t, float tension) { return t * t * ((tension + 1) * t - tension); }
}
