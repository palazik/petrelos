// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

public class LightingColorFilter extends ColorMatrixColorFilter {
    public LightingColorFilter(int times, int plus) {
        super(new float[] {
            Color.red(times) / 255f, 0, 0, 0, Color.red(plus),
            0, Color.green(times) / 255f, 0, 0, Color.green(plus),
            0, 0, Color.blue(times) / 255f, 0, Color.blue(plus),
            0, 0, 0, 1, 0});
    }
}
