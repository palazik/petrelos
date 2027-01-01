// SPDX-License-Identifier: GPL-3.0-or-later
package android.transition;

import android.view.ViewGroup;

/** Says how much later one view begins than another. */
public abstract class TransitionPropagation {
    public abstract long getStartDelay(ViewGroup root, Transition transition, TransitionValues start, TransitionValues end);
    public abstract void captureValues(TransitionValues values);
    public abstract String[] getPropagationProperties();
}
