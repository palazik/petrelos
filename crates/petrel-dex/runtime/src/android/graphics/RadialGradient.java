// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

public class RadialGradient extends Shader {
    private final int[] built;

    public RadialGradient(float x, float y, float radius, int[] colors, float[] places, TileMode tile) {
        if (radius <= 0) throw new IllegalArgumentException("radius must be > 0");
        built = build(2, tile, tile, x, y, radius, 0, colors, places);
    }

    public RadialGradient(float x, float y, float radius, int from, int to, TileMode tile) {
        this(x, y, radius, new int[] {from, to}, null, tile);
    }

    int[] make() { return built; }
}
