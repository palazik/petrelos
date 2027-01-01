// SPDX-License-Identifier: GPL-3.0-or-later
package android.animation;

public class IntArrayEvaluator implements TypeEvaluator<int[]> {
    private final int[] out;

    public IntArrayEvaluator() {
        this(null);
    }

    public IntArrayEvaluator(int[] reuse) {
        out = reuse;
    }

    public int[] evaluate(float part, int[] from, int[] to) {
        int[] all = out == null ? new int[from.length] : out;
        for (int i = 0; i < all.length; i++) all[i] = (int) (from[i] + part * (to[i] - from[i]));
        return all;
    }
}
