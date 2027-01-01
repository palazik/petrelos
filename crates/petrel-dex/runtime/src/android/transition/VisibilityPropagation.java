// SPDX-License-Identifier: GPL-3.0-or-later
package android.transition;

import android.view.View;

public abstract class VisibilityPropagation extends TransitionPropagation {
    private static final String SHOWN = "petrel:propagation.visibility", CENTER = "petrel:propagation.center";
    private static final String[] KEYS = {SHOWN, CENTER};

    public void captureValues(TransitionValues values) {
        View view = values.view;
        int[] at = new int[2];
        view.getLocationOnScreen(at);
        at[0] += Math.round(view.getTranslationX()) + view.getWidth() / 2;
        at[1] += Math.round(view.getTranslationY()) + view.getHeight() / 2;
        values.values.put(SHOWN, view.getVisibility());
        values.values.put(CENTER, at);
    }

    public String[] getPropagationProperties() { return KEYS; }

    public int getViewVisibility(TransitionValues values) {
        Object out = values == null ? null : values.values.get(SHOWN);
        return out == null ? View.GONE : (Integer) out;
    }

    private static int center(TransitionValues values, int which) {
        Object at = values == null ? null : values.values.get(CENTER);
        return at == null ? -1 : ((int[]) at)[which];
    }

    public int getViewX(TransitionValues values) { return center(values, 0); }
    public int getViewY(TransitionValues values) { return center(values, 1); }
}
