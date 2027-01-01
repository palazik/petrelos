// SPDX-License-Identifier: GPL-3.0-or-later
package android.animation;

import android.graphics.Rect;

public class RectEvaluator implements TypeEvaluator<Rect> {
    private final Rect out;

    public RectEvaluator() {
        this(null);
    }

    public RectEvaluator(Rect reuse) {
        out = reuse;
    }

    public Rect evaluate(float part, Rect from, Rect to) {
        Rect all = out == null ? new Rect() : out;
        all.set(from.left + (int) ((to.left - from.left) * part), from.top + (int) ((to.top - from.top) * part),
            from.right + (int) ((to.right - from.right) * part), from.bottom + (int) ((to.bottom - from.bottom) * part));
        return all;
    }
}
