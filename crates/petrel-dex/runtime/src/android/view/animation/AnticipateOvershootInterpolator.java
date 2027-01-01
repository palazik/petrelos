// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.animation;

import android.content.Context;
import android.util.AttributeSet;

public class AnticipateOvershootInterpolator extends BaseInterpolator {
    private final float tension;

    public AnticipateOvershootInterpolator() {
        this(2);
    }

    public AnticipateOvershootInterpolator(float tension) {
        this(tension, 1.5f);
    }

    public AnticipateOvershootInterpolator(float tension, float extraTension) {
        this.tension = tension * extraTension;
    }

    private AnticipateOvershootInterpolator(float[] both) {
        this(both[0], both[1]);
    }

    public AnticipateOvershootInterpolator(Context context, AttributeSet set) {
        this(more(context, set));
    }

    private static float[] more(Context context, AttributeSet set) {
        return new float[] {Paces.read(context, set, 2, android.R.attr.tension)[0], Paces.read(context, set, 1.5f, android.R.attr.extraTension)[0]};
    }

    public float getInterpolation(float t) { return t < 0.5f ? Paces.pull(2 * t, tension) / 2 : 1 - Paces.pull(2 - 2 * t, tension) / 2; }
}
