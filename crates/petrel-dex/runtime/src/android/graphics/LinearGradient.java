// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

public class LinearGradient extends Shader {
    private final int[] built;

    public LinearGradient(float x, float y, float x2, float y2, int[] colors, float[] places, TileMode tile) {
        built = build(1, tile, tile, x, y, x2, y2, colors, places);
    }

    public LinearGradient(float x, float y, float x2, float y2, int from, int to, TileMode tile) {
        this(x, y, x2, y2, new int[] {from, to}, null, tile);
    }

    int[] make() { return built; }
}
