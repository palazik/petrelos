// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.os.CancellationSignal;
import android.view.animation.Interpolator;

public interface WindowInsetsController {
    public static final int APPEARANCE_OPAQUE_STATUS_BARS = 1, APPEARANCE_OPAQUE_NAVIGATION_BARS = 2,
        APPEARANCE_LOW_PROFILE_BARS = 4, APPEARANCE_LIGHT_STATUS_BARS = 8, APPEARANCE_LIGHT_NAVIGATION_BARS = 16,
        APPEARANCE_SEMI_TRANSPARENT_STATUS_BARS = 32, APPEARANCE_SEMI_TRANSPARENT_NAVIGATION_BARS = 64,
        APPEARANCE_TRANSPARENT_CAPTION_BAR_BACKGROUND = 128, APPEARANCE_LIGHT_CAPTION_BARS = 256,
        APPEARANCE_FORCE_LIGHT_NAVIGATION_BARS = 512, BEHAVIOR_SHOW_BARS_BY_TOUCH = 0, BEHAVIOR_DEFAULT = 1,
        BEHAVIOR_SHOW_BARS_BY_SWIPE = 1, BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE = 2;
    interface OnControllableInsetsChangedListener { void onControllableInsetsChanged(WindowInsetsController controller, int types); }
    void show(int types);
    void hide(int types);
    void controlWindowInsetsAnimation(int types, long time, Interpolator pace, CancellationSignal cancel, WindowInsetsAnimationControlListener listener);
    void setSystemBarsAppearance(int look, int mask);
    int getSystemBarsAppearance();
    void setSystemBarsBehavior(int behavior);
    int getSystemBarsBehavior();
    void addOnControllableInsetsChangedListener(OnControllableInsetsChangedListener one);
    void removeOnControllableInsetsChangedListener(OnControllableInsetsChangedListener one);
}
