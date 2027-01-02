// SPDX-License-Identifier: GPL-3.0-or-later
package android.window;

/** One that wants to move along with the finger that goes back. */
public interface OnBackAnimationCallback extends OnBackInvokedCallback {
    default void onBackStarted(BackEvent event) {}
    default void onBackProgressed(BackEvent event) {}
    default void onBackCancelled() {}
}
