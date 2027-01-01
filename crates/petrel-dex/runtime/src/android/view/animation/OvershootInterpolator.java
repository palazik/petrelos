// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.animation;

import android.content.Context;
import android.util.AttributeSet;

public class OvershootInterpolator extends BaseInterpolator {
    private final float tension;

    public OvershootInterpolator() {
        this(2);
    }

    public OvershootInterpolator(float tension) {
        this.tension = tension;
    }

    public OvershootInterpolator(Context context, AttributeSet set) {
        this(Paces.read(context, set, 2, android.R.attr.tension)[0]);
    }

    public float getInterpolation(float t) { return 1 - Paces.pull(1 - t, tension); }
}
