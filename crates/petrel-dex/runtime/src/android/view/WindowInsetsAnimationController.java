// SPDX-License-Identifier: GPL-3.0-or-later
package android.view;

import android.graphics.Insets;

/** Moves the bars or the keyboard with a finger. */
public interface WindowInsetsAnimationController {
    Insets getHiddenStateInsets();
    Insets getShownStateInsets();
    Insets getCurrentInsets();
    float getCurrentFraction();
    float getCurrentAlpha();
    int getTypes();
    void setInsetsAndAlpha(Insets insets, float alpha, float fraction);
    void finish(boolean shown);
    default boolean isReady() { return !isFinished() && !isCancelled(); }
    boolean isFinished();
    boolean isCancelled();
}
