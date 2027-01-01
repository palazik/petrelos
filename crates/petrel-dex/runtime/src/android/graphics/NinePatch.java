// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

import java.util.ArrayList;

/** A picture of which some rows and columns are drawn longer, as its file says. */
public class NinePatch {
    private final Bitmap bitmap;
    private final int[] columns, rows;
    final Rect padding;
    private Paint paint;

    private NinePatch(Bitmap bitmap, int[] columns, int[] rows, Rect padding) {
        this.bitmap = bitmap;
        this.columns = columns;
        this.rows = rows;
        this.padding = padding;
    }

    public NinePatch(Bitmap bitmap, byte[] chunk) {
        this(bitmap, chunk, null);
    }

    public NinePatch(Bitmap bitmap, byte[] chunk, String name) {
        this.bitmap = bitmap;
        columns = divisions(chunk, 32, chunk[1]);
        rows = divisions(chunk, 32 + 4 * chunk[1], chunk[2]);
        padding = new Rect(number(chunk, 12), number(chunk, 20), number(chunk, 16), number(chunk, 24));
    }

    public static boolean isNinePatchChunk(byte[] chunk) { return chunk != null && chunk.length >= 32; }

    private static int number(byte[] b, int at) {
        return at + 3 < b.length ? (b[at] & 255) << 24 | (b[at + 1] & 255) << 16 | (b[at + 2] & 255) << 8 | b[at + 3] & 255 : 0;
    }

    private static int[] divisions(byte[] chunk, int at, int count) {
        int[] out = new int[Math.max(0, count)];
        for (int i = 0; i < out.length; i++) out[i] = number(chunk, at + 4 * i);
        return out;
    }

    /** The part of a PNG file that says what may be stretched, or null. */
    public static byte[] petrelChunk(byte[] png) {
        for (int at = 8; at + 12 <= png.length; ) {
            int length = number(png, at);
            if (length < 0 || at + 12 + length > png.length) return null;
            if (png[at + 4] == 'n' && png[at + 5] == 'p' && png[at + 6] == 'T' && png[at + 7] == 'c') {
                return java.util.Arrays.copyOfRange(png, at + 8, at + 8 + length);
            }
            at += 12 + length;
        }
        return null;
    }

    public Bitmap getBitmap() { return bitmap; }
    public int getWidth() { return bitmap.getWidth(); }
    public int getHeight() { return bitmap.getHeight(); }
    public void setPaint(Paint paint) { this.paint = paint; }
    public void draw(Canvas canvas, Rect to) { draw(canvas, to, paint); }
    public void draw(Canvas canvas, RectF to) { draw(canvas, new Rect((int) to.left, (int) to.top, (int) to.right, (int) to.bottom), paint); }

    /** The borders of the parts in the picture, and where they come to lie. Every second part is stretched. */
    private static float[][] places(int[] divisions, int size, float start, float length, float scale) {
        ArrayList<Integer> from = new ArrayList<>();
        from.add(0);
        float stretched = 0;
        for (int i = 0; i < divisions.length; i++) {
            from.add(Math.min(size, divisions[i]));
            if (i % 2 == 1) stretched += divisions[i] - divisions[i - 1];
        }
        from.add(size);
        float fixed = (size - stretched) * scale, shrink = fixed > length ? length / fixed : 1;
        float rest = Math.max(0, length - fixed), at = start;
        float[][] out = new float[2][from.size()];
        for (int i = 0; i < from.size(); i++) {
            out[0][i] = from.get(i);
            if (i > 0) {
                float part = from.get(i) - from.get(i - 1);
                at += i % 2 == 0 && stretched > 0 ? rest * part / stretched : part * scale * shrink;
            }
            out[1][i] = at;
        }
        if (stretched == 0) for (int i = 0; i < from.size(); i++) out[1][i] = start + length * from.get(i) / size;
        return out;
    }

    public void draw(Canvas canvas, Rect to, Paint paint) { petrelDraw(canvas, to, paint, 1); }

    public void petrelDraw(Canvas canvas, Rect to, Paint paint, float scale) {
        float[][] x = places(columns, bitmap.getWidth(), to.left, to.width(), scale);
        float[][] y = places(rows, bitmap.getHeight(), to.top, to.height(), scale);
        for (int j = 1; j < y[0].length; j++) {
            for (int i = 1; i < x[0].length; i++) {
                if (x[0][i] <= x[0][i - 1] || y[0][j] <= y[0][j - 1] || x[1][i] <= x[1][i - 1] || y[1][j] <= y[1][j - 1]) continue;
                canvas.petrelDraw(bitmap, x[0][i - 1], y[0][j - 1], x[0][i], y[0][j], x[1][i - 1], y[1][j - 1], x[1][i], y[1][j], paint);
            }
        }
    }

    public Rect petrelPadding() { return padding; }
}
