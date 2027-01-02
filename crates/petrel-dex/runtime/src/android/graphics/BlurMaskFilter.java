// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

public class BlurMaskFilter extends MaskFilter {
    public enum Blur { NORMAL, SOLID, OUTER, INNER }

    final float radius;
    final Blur kind;

    public BlurMaskFilter(float radius, Blur kind) {
        if (radius <= 0) throw new IllegalArgumentException("radius <= 0");
        this.radius = radius;
        this.kind = kind;
    }
}
