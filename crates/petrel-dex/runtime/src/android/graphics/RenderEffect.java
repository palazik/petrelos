// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

import java.util.Arrays;
import petrel.Missing;

/** What is done to everything that a view or a node has drawn, as a whole. */
public final class RenderEffect {
    /** Three numbers for each step, as `petrel.Draw.mixNode` takes them. */
    final int[] steps;
    final Object[] filters;

    private RenderEffect(int[] steps, Object[] filters) {
        this.steps = steps;
        this.filters = filters;
    }

    private static RenderEffect one(int kind, float x, float y, RenderEffect first) {
        return createChainEffect(new RenderEffect(new int[] {kind, Float.floatToRawIntBits(x), Float.floatToRawIntBits(y)}, new Object[0]), first);
    }

    public static RenderEffect createBlurEffect(float x, float y, Shader.TileMode edge) { return one(0, x, y, null); }
    public static RenderEffect createBlurEffect(float x, float y, RenderEffect first, Shader.TileMode edge) { return one(0, x, y, first); }
    public static RenderEffect createOffsetEffect(float x, float y) { return one(1, x, y, null); }
    public static RenderEffect createOffsetEffect(float x, float y, RenderEffect first) { return one(1, x, y, first); }
    public static RenderEffect createColorFilterEffect(ColorFilter filter) { return createColorFilterEffect(filter, null); }

    public static RenderEffect createColorFilterEffect(ColorFilter filter, RenderEffect first) {
        Paint paint = new Paint();
        paint.setColorFilter(filter);
        return createChainEffect(new RenderEffect(new int[] {2, 0, 0}, new Object[] {paint.petrel, paint.petrelMore()}), first);
    }

    public static RenderEffect createChainEffect(RenderEffect last, RenderEffect first) {
        if (first == null) return last;
        int[] steps = Arrays.copyOf(first.steps, first.steps.length + last.steps.length);
        Object[] filters = Arrays.copyOf(first.filters, first.filters.length + last.filters.length);
        System.arraycopy(last.steps, 0, steps, first.steps.length, last.steps.length);
        System.arraycopy(last.filters, 0, filters, first.filters.length, last.filters.length);
        for (int i = first.steps.length; i < steps.length; i += 3) if (steps[i] == 2) steps[i + 1] += first.filters.length;
        return new RenderEffect(steps, filters);
    }

    public static RenderEffect createBitmapEffect(Bitmap bitmap) { throw new Missing("RenderEffect.createBitmapEffect"); }
    public static RenderEffect createBitmapEffect(Bitmap bitmap, Rect from, Rect to) { return createBitmapEffect(bitmap); }
    public static RenderEffect createShaderEffect(Shader shader) { throw new Missing("RenderEffect.createShaderEffect"); }
    public static RenderEffect createBlendModeEffect(RenderEffect below, RenderEffect above, BlendMode mode) { throw new Missing("RenderEffect.createBlendModeEffect"); }
}
