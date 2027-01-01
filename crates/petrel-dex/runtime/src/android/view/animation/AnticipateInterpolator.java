// SPDX-License-Identifier: GPL-3.0-or-later
package android.view.animation;

import android.content.Context;
import android.util.AttributeSet;

public class AnticipateInterpolator extends BaseInterpolator {
    private final float tension;

    public AnticipateInterpolator() {
        this(2);
    }

    public AnticipateInterpolator(float tension) {
        this.tension = tension;
    }

    public AnticipateInterpolator(Context context, AttributeSet set) {
        this(Paces.read(context, set, 2, android.R.attr.tension)[0]);
    }

    public float getInterpolation(float t) { return Paces.pull(t, tension); }
}
