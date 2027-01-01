// SPDX-License-Identifier: GPL-3.0-or-later
package android.animation;

import android.graphics.PointF;

public class PointFEvaluator implements TypeEvaluator<PointF> {
    private final PointF out;

    public PointFEvaluator() {
        this(null);
    }

    public PointFEvaluator(PointF reuse) {
        out = reuse;
    }

    public PointF evaluate(float part, PointF from, PointF to) {
        PointF all = out == null ? new PointF() : out;
        all.set(from.x + part * (to.x - from.x), from.y + part * (to.y - from.y));
        return all;
    }
}
