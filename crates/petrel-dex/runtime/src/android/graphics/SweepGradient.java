// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

public class SweepGradient extends Shader {
    private final int[] built;

    public SweepGradient(float x, float y, int[] colors, float[] places) {
        built = build(3, TileMode.CLAMP, TileMode.CLAMP, x, y, 0, 0, colors, places);
    }

    public SweepGradient(float x, float y, long[] colors, float[] places) { this(x, y, ints(colors), places); }
    public SweepGradient(float x, float y, long from, long to) { this(x, y, Color.toArgb(from), Color.toArgb(to)); }
    public SweepGradient(float x, float y, int from, int to) {
        this(x, y, new int[] {from, to}, null);
    }

    int[] make() { return built; }
}
