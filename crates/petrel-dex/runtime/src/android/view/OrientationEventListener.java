// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.content.Context;

/** Tells how the phone is held. Apps get no sensor for that here, and can ask before they wait for it. */
public abstract class OrientationEventListener {
    public static final int ORIENTATION_UNKNOWN = -1;

    public OrientationEventListener(Context context) {}
    public OrientationEventListener(Context context, int rate) {}
    public void enable() {}
    public void disable() {}
    public boolean canDetectOrientation() { return false; }
    public abstract void onOrientationChanged(int orientation);
}
