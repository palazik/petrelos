// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

public class ColorMatrixColorFilter extends ColorFilter {
    final float[] values;

    public ColorMatrixColorFilter(ColorMatrix matrix) {
        this(matrix.getArray());
    }

    public ColorMatrixColorFilter(float[] values) {
        this.values = values.clone();
    }
}
