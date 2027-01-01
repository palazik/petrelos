// SPDX-License-Identifier: GPL-3.0-or-later
package android.animation;

public class FloatArrayEvaluator implements TypeEvaluator<float[]> {
    private final float[] out;

    public FloatArrayEvaluator() {
        this(null);
    }

    public FloatArrayEvaluator(float[] reuse) {
        out = reuse;
    }

    public float[] evaluate(float part, float[] from, float[] to) {
        float[] all = out == null ? new float[from.length] : out;
        for (int i = 0; i < all.length; i++) all[i] = from[i] + part * (to[i] - from[i]);
        return all;
    }
}
