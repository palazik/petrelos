// SPDX-License-Identifier: GPL-3.0-or-later
package android.renderscript;

public final class ScriptIntrinsicBlur extends BaseObj {
    private Allocation in;
    private float radius = 5;

    private ScriptIntrinsicBlur() {}

    public static ScriptIntrinsicBlur create(RenderScript script, Element element) { return new ScriptIntrinsicBlur(); }
    public void setInput(Allocation in) { this.in = in; }

    public void setRadius(float radius) {
        if (radius <= 0 || radius > 25) throw new IllegalArgumentException("Radius out of range (0 < r <= 25).");
        this.radius = radius;
    }

    /** Two passes of an average come close to the real curve. */
    public void forEach(Allocation out) {
        int width = in.getType().getX(), height = Math.max(1, in.getType().getY()), reach = Math.max(1, Math.round(radius * 0.6f));
        int[] a = in.pixels.clone(), b = new int[a.length];
        for (int i = 0; i < 2; i++) {
            pass(a, b, width, height, reach);
            pass(b, a, height, width, reach);
        }
        System.arraycopy(a, 0, out.pixels, 0, a.length);
    }

    /** Averages along the lines and turns the picture over, so that the next pass does the columns. */
    private static void pass(int[] in, int[] out, int width, int height, int reach) {
        int count = 2 * reach + 1, last = width - 1;
        for (int y = 0; y < height; y++) {
            int line = y * width;
            // Two colours at a time in one number.
            long odd = 0, even = 0;
            for (int i = -reach; i <= reach; i++) {
                int color = in[line + Math.max(0, Math.min(i, last))];
                even += (long) (color >>> 16 & 255) << 32 | color & 255;
                odd += (long) (color >>> 24) << 32 | color >>> 8 & 255;
            }
            for (int x = 0, to = y; x < width; x++, to += height) {
                out[to] = (int) (odd >>> 32) / count << 24 | (int) (even >>> 32) / count << 16 | (int) odd / count << 8 | (int) even / count;
                int come = in[line + Math.min(x + reach + 1, last)], go = in[line + Math.max(x - reach, 0)];
                even += ((long) (come >>> 16 & 255) << 32 | come & 255) - ((long) (go >>> 16 & 255) << 32 | go & 255);
                odd += ((long) (come >>> 24) << 32 | come >>> 8 & 255) - ((long) (go >>> 24) << 32 | go >>> 8 & 255);
            }
        }
    }
}
