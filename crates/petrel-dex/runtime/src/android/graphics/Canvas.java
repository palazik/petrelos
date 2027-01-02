// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics;

import petrel.Draw;
import petrel.Missing;
import petrel.Peer;

public class Canvas {
    public static final int MATRIX_SAVE_FLAG = 1, CLIP_SAVE_FLAG = 2, HAS_ALPHA_LAYER_SAVE_FLAG = 4,
        FULL_COLOR_LAYER_SAVE_FLAG = 8, CLIP_TO_LAYER_SAVE_FLAG = 16, ALL_SAVE_FLAG = 31;

    public enum EdgeType { BW, AA }
    public enum VertexMode { TRIANGLES, TRIANGLE_STRIP, TRIANGLE_FAN }

    /** Not for apps: what the machine gets. */
    public Peer petrel;
    private static final Paint PLAIN = new Paint(Paint.FILTER_BITMAP_FLAG);
    private Bitmap bitmap;
    private int width, height;
    private int density = android.content.res.Resources.petrelDensity();

    public Canvas() {
        petrel = Draw.onScreen(0, 0);
    }

    public Canvas(Bitmap bitmap) {
        setBitmap(bitmap);
    }

    public static Canvas petrelOn(Peer peer, int width, int height) {
        Canvas out = new Canvas();
        out.petrel = peer;
        out.width = width;
        out.height = height;
        return out;
    }

    /** Begins a list for the screen. */
    public void petrelShow(int width, int height) {
        petrel = Draw.onScreen(width, height);
        this.width = width;
        this.height = height;
    }

    /** Begins to remember something of this size. */
    public void petrelStart(int width, int height) {
        petrel = Draw.tape(width, height);
        this.width = width;
        this.height = height;
    }

    /** Draws what was remembered on another canvas. */
    public void petrelPlay(Canvas on) {
        RenderNode.petrelSettle();
        Draw.play(on.petrel, petrel);
    }


    public void petrelFade(float alpha) { if (alpha < 1) Draw.fade(petrel, alpha); }

    public void setBitmap(Bitmap bitmap) {
        if (bitmap == null) {
            petrel = Draw.onScreen(0, 0);
            width = height = 0;
            return;
        }
        if (!bitmap.isMutable()) throw new IllegalStateException("Immutable bitmap passed to Canvas constructor");
        this.bitmap = bitmap;
        petrel = Draw.onPicture(bitmap.petrel);
        width = bitmap.getWidth();
        height = bitmap.getHeight();
    }

    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public int getDensity() { return density; }
    public void setDensity(int density) { this.density = density; }
    public boolean isHardwareAccelerated() { return false; }
    public boolean isOpaque() { return bitmap == null || !bitmap.hasAlpha(); }
    public int getMaximumBitmapWidth() { return 4096; }
    public int getMaximumBitmapHeight() { return 4096; }
    public DrawFilter getDrawFilter() { return null; }
    public void setDrawFilter(DrawFilter filter) {}
    public void enableZ() {}
    public void disableZ() {}

    public int save() { return Draw.save(petrel); }
    public int save(int flags) { return save(); }
    public int getSaveCount() { return Draw.depth(petrel); }
    public void restore() { if (!Draw.restore(petrel)) throw new IllegalStateException("Underflow in restore - more restores than saves"); }
    public void restoreToCount(int count) { while (getSaveCount() > Math.max(1, count)) Draw.restore(petrel); }

    private int layer(float[] box, Paint paint) {
        int count = getSaveCount();
        Draw.layer(petrel, box, paint == null ? null : paint.petrel, paint == null ? null : paint.petrelMore());
        return count;
    }

    private int layer(float[] box, int alpha) {
        if (alpha >= 255) return layer(box, null);
        Paint paint = new Paint();
        paint.setAlpha(Math.max(0, alpha));
        return layer(box, paint);
    }

    private static float[] numbers(RectF box) { return box == null ? null : new float[] {box.left, box.top, box.right, box.bottom}; }
    public int saveLayer(RectF box, Paint paint) { return layer(numbers(box), paint); }
    public int saveLayer(RectF box, Paint paint, int flags) { return layer(numbers(box), paint); }
    public int saveLayer(float l, float t, float r, float b, Paint paint) { return layer(new float[] {l, t, r, b}, paint); }
    public int saveLayer(float l, float t, float r, float b, Paint paint, int flags) { return saveLayer(l, t, r, b, paint); }
    public int saveLayerAlpha(RectF box, int alpha) { return layer(numbers(box), alpha); }
    public int saveLayerAlpha(RectF box, int alpha, int flags) { return layer(numbers(box), alpha); }
    public int saveLayerAlpha(float l, float t, float r, float b, int alpha) { return layer(new float[] {l, t, r, b}, alpha); }
    public int saveLayerAlpha(float l, float t, float r, float b, int alpha, int flags) { return saveLayerAlpha(l, t, r, b, alpha); }

    public void translate(float x, float y) { if (x != 0 || y != 0) Draw.translate(petrel, x, y); }
    public void concat(Matrix matrix) { if (matrix != null && !matrix.isIdentity()) Draw.concat(petrel, matrix.petrel); }

    public void scale(float x, float y) {
        Matrix matrix = new Matrix();
        matrix.setScale(x, y);
        concat(matrix);
    }

    public final void scale(float x, float y, float px, float py) {
        Matrix matrix = new Matrix();
        matrix.setScale(x, y, px, py);
        concat(matrix);
    }

    public void rotate(float degrees) { rotate(degrees, 0, 0); }

    public final void rotate(float degrees, float px, float py) {
        Matrix matrix = new Matrix();
        matrix.setRotate(degrees, px, py);
        concat(matrix);
    }

    public void skew(float x, float y) {
        Matrix matrix = new Matrix();
        matrix.setSkew(x, y);
        concat(matrix);
    }

    public void setMatrix(Matrix matrix) { Draw.setMatrix(petrel, (matrix == null ? new Matrix() : matrix).petrel); }
    public void getMatrix(Matrix out) { Draw.getMatrix(petrel, out.petrel); }

    public final Matrix getMatrix() {
        Matrix out = new Matrix();
        getMatrix(out);
        return out;
    }

    public boolean clipRect(float l, float t, float r, float b) { return Draw.clip(petrel, l, t, r, b); }
    public boolean clipRect(int l, int t, int r, int b) { return Draw.clip(petrel, l, t, r, b); }
    public boolean clipRect(Rect box) { return clipRect(box.left, box.top, box.right, box.bottom); }
    public boolean clipRect(RectF box) { return clipRect(box.left, box.top, box.right, box.bottom); }
    public boolean clipRect(Rect box, Region.Op op) { return clipRect(box.left, box.top, box.right, box.bottom, op); }
    public boolean clipRect(RectF box, Region.Op op) { return clipRect(box.left, box.top, box.right, box.bottom, op); }

    public boolean clipRect(float l, float t, float r, float b, Region.Op op) {
        return op == Region.Op.DIFFERENCE ? clipOutRect(l, t, r, b) : clipRect(l, t, r, b);
    }

    public boolean clipOutRect(float l, float t, float r, float b) {
        Path path = new Path();
        path.addRect(l, t, r, b, Path.Direction.CW);
        return clipOutPath(path);
    }

    public boolean clipOutRect(int l, int t, int r, int b) { return clipOutRect((float) l, t, r, b); }
    public boolean clipOutRect(Rect box) { return clipOutRect(box.left, box.top, box.right, box.bottom); }
    public boolean clipOutRect(RectF box) { return clipOutRect(box.left, box.top, box.right, box.bottom); }
    public boolean clipPath(Path path) { return Draw.clipPath(petrel, path.petrel, path.isInverseFillType()); }
    public boolean clipPath(Path path, Region.Op op) { return op == Region.Op.DIFFERENCE ? clipOutPath(path) : clipPath(path); }
    public boolean clipOutPath(Path path) { return Draw.clipPath(petrel, path.petrel, true); }

    private float[] bounds() {
        float[] out = new float[4];
        Draw.bounds(petrel, out);
        return out;
    }

    public boolean getClipBounds(Rect out) {
        float[] box = bounds();
        out.set((int) Math.floor(box[0]), (int) Math.floor(box[1]), (int) Math.ceil(box[2]), (int) Math.ceil(box[3]));
        return !out.isEmpty();
    }

    public final Rect getClipBounds() {
        Rect out = new Rect();
        getClipBounds(out);
        return out;
    }

    public boolean quickReject(float l, float t, float r, float b) {
        float[] box = bounds();
        return l >= box[2] || t >= box[3] || r <= box[0] || b <= box[1];
    }

    public boolean quickReject(float l, float t, float r, float b, EdgeType type) { return quickReject(l, t, r, b); }
    public boolean quickReject(RectF box, EdgeType type) { return quickReject(box); }
    public boolean quickReject(RectF box) { return quickReject(box.left, box.top, box.right, box.bottom); }

    public boolean quickReject(Path path) { return quickReject(path, EdgeType.AA); }

    public boolean quickReject(Path path, EdgeType type) {
        RectF box = new RectF();
        path.computeBounds(box, false);
        return quickReject(box);
    }

    public void drawColor(long color) { drawColor(Color.toArgb(color)); }
    public void drawColor(long color, BlendMode mode) { drawColor(Color.toArgb(color), mode); }
    public void drawColor(int color) { Draw.color(petrel, color, 3); }
    public void drawColor(int color, PorterDuff.Mode mode) { Draw.color(petrel, color, mode.petrel); }
    public void drawColor(int color, BlendMode mode) { drawColor(color, mode.mode()); }
    public void drawRGB(int r, int g, int b) { drawColor(Color.rgb(r, g, b)); }
    public void drawARGB(int a, int r, int g, int b) { drawColor(Color.argb(a, r, g, b)); }

    public void drawPaint(Paint paint) {
        float[] box = bounds();
        Paint full = new Paint(paint);
        full.setStyle(Paint.Style.FILL);
        drawRect(box[0], box[1], box[2], box[3], full);
    }

    /** Lines that a path effect changes, and things out of focus, are drawn as paths. */
    private static boolean plain(Paint paint) { return paint.getPathEffect() == null && paint.blur() == null; }

    private static Paint shadow(Paint paint) {
        Paint out = new Paint(paint);
        out.clearShadowLayer();
        out.setShader(null);
        out.setColor(paint.shadow());
        out.setMaskFilter(null);
        return out;
    }

    public void drawPath(Path path, Paint paint) {
        if (paint.shadow() != 0) {
            Path moved = new Path(path);
            moved.offset(paint.shadowX(), paint.shadowY());
            Draw.soften(petrel, paint.getShadowLayerRadius());
            drawPath(moved, shadow(paint));
            Draw.soften(petrel, 0);
        }
        if (paint.getPathEffect() != null && paint.getStyle() != Paint.Style.FILL) path = paint.getPathEffect().change(path);
        BlurMaskFilter blur = paint.blur();
        if (blur != null) {
            boolean cut = blur.kind == BlurMaskFilter.Blur.INNER || blur.kind == BlurMaskFilter.Blur.OUTER;
            if (cut) {
                save();
                Draw.clipPath(petrel, path.petrel, blur.kind == BlurMaskFilter.Blur.OUTER);
            }
            Draw.soften(petrel, blur.radius);
            Draw.path(petrel, path.petrel, paint.petrel, paint.petrelMore());
            Draw.soften(petrel, 0);
            if (cut) restore();
            if (blur.kind != BlurMaskFilter.Blur.SOLID) return;
        }
        Draw.path(petrel, path.petrel, paint.petrel, paint.petrelMore());
    }

    public void drawRect(Rect box, Paint paint) { drawRect(box.left, box.top, box.right, box.bottom, paint); }
    public void drawRect(RectF box, Paint paint) { drawRect(box.left, box.top, box.right, box.bottom, paint); }
    public void drawRect(float l, float t, float r, float b, Paint paint) { box(l, t, r, b, 0, 0, paint); }
    public void drawRoundRect(RectF box, float rx, float ry, Paint paint) { box(box.left, box.top, box.right, box.bottom, rx, ry, paint); }
    public void drawRoundRect(float l, float t, float r, float b, float rx, float ry, Paint paint) { box(l, t, r, b, rx, ry, paint); }
    public void drawOval(RectF box, Paint paint) { drawOval(box.left, box.top, box.right, box.bottom, paint); }

    private void box(float l, float t, float r, float b, float rx, float ry, Paint paint) {
        if (plain(paint)) {
            if (paint.shadow() != 0) {
                float x = paint.shadowX(), y = paint.shadowY();
                Draw.soften(petrel, paint.getShadowLayerRadius());
                box(l + x, t + y, r + x, b + y, rx, ry, shadow(paint));
                Draw.soften(petrel, 0);
            }
            Draw.box(petrel, Math.min(l, r), Math.min(t, b), Math.max(l, r), Math.max(t, b), rx, ry, paint.petrel, paint.petrelMore());
            return;
        }
        Path path = new Path();
        path.addRoundRect(l, t, r, b, rx, ry, Path.Direction.CW);
        drawPath(path, paint);
    }

    public void drawOval(float l, float t, float r, float b, Paint paint) {
        if (plain(paint) && Math.abs(Math.abs(r - l) - Math.abs(b - t)) < 0.01f) {
            box(l, t, r, b, Math.abs(r - l) / 2, Math.abs(b - t) / 2, paint);
            return;
        }
        Path path = new Path();
        path.addOval(l, t, r, b, Path.Direction.CW);
        drawPath(path, paint);
    }

    public void drawCircle(float x, float y, float radius, Paint paint) { if (radius > 0) drawOval(x - radius, y - radius, x + radius, y + radius, paint); }

    public void drawArc(RectF box, float start, float sweep, boolean center, Paint paint) { drawArc(box.left, box.top, box.right, box.bottom, start, sweep, center, paint); }

    public void drawArc(float l, float t, float r, float b, float start, float sweep, boolean center, Paint paint) {
        Path path = new Path();
        boolean wedge = center && Math.abs(sweep) < 360;
        if (wedge) path.moveTo((l + r) / 2, (t + b) / 2);
        Draw.addArc(path.petrel, l, t, r, b, start, sweep, wedge);
        if (wedge) path.close();
        drawPath(path, paint);
    }

    public void drawDoubleRoundRect(RectF outer, float[] radii, RectF inner, float[] innerRadii, Paint paint) {
        Path path = new Path();
        path.addRoundRect(outer, radii, Path.Direction.CW);
        path.addRoundRect(inner, innerRadii, Path.Direction.CCW);
        drawPath(path, paint);
    }

    public void drawDoubleRoundRect(RectF outer, float rx, float ry, RectF inner, float ix, float iy, Paint paint) {
        Path path = new Path();
        path.addRoundRect(outer, rx, ry, Path.Direction.CW);
        path.addRoundRect(inner, ix, iy, Path.Direction.CCW);
        drawPath(path, paint);
    }

    public void drawLine(float x, float y, float x2, float y2, Paint paint) {
        if (plain(paint)) {
            Draw.line(petrel, x, y, x2, y2, paint.petrel, paint.petrelMore());
            return;
        }
        Path path = new Path();
        path.moveTo(x, y);
        path.lineTo(x2, y2);
        Paint line = new Paint(paint);
        line.setStyle(Paint.Style.STROKE);
        drawPath(path, line);
    }

    public void drawLines(float[] p, Paint paint) { drawLines(p, 0, p.length, paint); }
    public void drawLines(float[] p, int start, int count, Paint paint) { for (int i = start; i + 3 < start + count; i += 4) drawLine(p[i], p[i + 1], p[i + 2], p[i + 3], paint); }
    public void drawPoints(float[] p, Paint paint) { drawPoints(p, 0, p.length, paint); }
    public void drawPoints(float[] p, int start, int count, Paint paint) { for (int i = start; i + 1 < start + count; i += 2) drawPoint(p[i], p[i + 1], paint); }

    public void drawPoint(float x, float y, Paint paint) {
        float half = Math.max(1, paint.getStrokeWidth()) / 2, round = paint.getStrokeCap() == Paint.Cap.ROUND ? half : 0;
        Paint full = new Paint(paint);
        full.setStyle(Paint.Style.FILL);
        box(x - half, y - half, x + half, y + half, round, round, full);
    }

    public void petrelDraw(Bitmap source, float l, float t, float r, float b, float l2, float t2, float r2, float b2, Paint paint) {
        if (source.isRecycled()) throw new RuntimeException("Canvas: trying to use a recycled bitmap " + source);
        if (paint == null) paint = PLAIN;
        Draw.picture(petrel, source.petrel, l, t, r, b, l2, t2, r2, b2, paint.petrel, paint.petrelMore());
    }

    public void drawBitmap(Bitmap source, float x, float y, Paint paint) {
        int w = source.getWidth(), h = source.getHeight();
        float wide = bitmap == null ? source.getScaledWidth(density) : w, high = bitmap == null ? source.getScaledHeight(density) : h;
        petrelDraw(source, 0, 0, w, h, x, y, x + wide, y + high, paint);
    }

    public void drawBitmap(Bitmap source, Rect from, RectF to, Paint paint) {
        if (from == null) petrelDraw(source, 0, 0, source.getWidth(), source.getHeight(), to.left, to.top, to.right, to.bottom, paint);
        else petrelDraw(source, from.left, from.top, from.right, from.bottom, to.left, to.top, to.right, to.bottom, paint);
    }

    public void drawBitmap(Bitmap source, Rect from, Rect to, Paint paint) { drawBitmap(source, from, new RectF(to), paint); }

    public void drawBitmap(Bitmap source, Matrix matrix, Paint paint) {
        save();
        concat(matrix);
        petrelDraw(source, 0, 0, source.getWidth(), source.getHeight(), 0, 0, source.getWidth(), source.getHeight(), paint);
        restore();
    }

    public void drawBitmap(int[] colors, int offset, int stride, float x, float y, int width, int height, boolean alpha, Paint paint) {
        Bitmap made = Bitmap.createBitmap(colors, offset, stride, width, height, alpha ? Bitmap.Config.ARGB_8888 : Bitmap.Config.RGB_565);
        petrelDraw(made, 0, 0, width, height, x, y, x + width, y + height, paint);
    }

    public void drawBitmap(int[] colors, int offset, int stride, int x, int y, int width, int height, boolean alpha, Paint paint) {
        drawBitmap(colors, offset, stride, (float) x, (float) y, width, height, alpha, paint);
    }

    public void drawBitmapMesh(Bitmap source, int w, int h, float[] vertices, int offset, int[] colors, int colorOffset, Paint paint) {
        throw new Missing("Canvas.drawBitmapMesh");
    }

    public void drawRenderNode(RenderNode node) {
        RenderNode.petrelSettle();
        Draw.playNode(petrel, node.peer);
    }

    public void drawPicture(Picture picture) {
        save();
        picture.draw(this);
        restore();
    }

    public void drawPicture(Picture picture, Rect to) { drawPicture(picture, new RectF(to)); }

    public void drawPicture(Picture picture, RectF to) {
        save();
        translate(to.left, to.top);
        if (picture.getWidth() > 0 && picture.getHeight() > 0) scale(to.width() / picture.getWidth(), to.height() / picture.getHeight());
        picture.draw(this);
        restore();
    }

    private void text(Object text, int start, int end, float x, float y, Paint paint) {
        if (paint.shadow() != 0) {
            Draw.soften(petrel, paint.getShadowLayerRadius());
            Draw.text(petrel, text, start, end, x + paint.shadowX(), y + paint.shadowY(), shadow(paint).petrel, null);
            Draw.soften(petrel, 0);
        }
        BlurMaskFilter blur = paint.blur();
        if (blur != null) {
            Draw.soften(petrel, blur.radius);
            Draw.text(petrel, text, start, end, x, y, paint.petrel, paint.petrelMore());
            Draw.soften(petrel, 0);
            if (blur.kind != BlurMaskFilter.Blur.SOLID) return;
        }
        Draw.text(petrel, text, start, end, x, y, paint.petrel, paint.petrelMore());
    }

    public void drawText(String text, float x, float y, Paint paint) { text(text, 0, text.length(), x, y, paint); }
    public void drawText(String text, int start, int end, float x, float y, Paint paint) { text(text, start, end, x, y, paint); }
    public void drawText(char[] text, int start, int count, float x, float y, Paint paint) { text(text, start, start + count, x, y, paint); }
    public void drawText(CharSequence text, int start, int end, float x, float y, Paint paint) { text(Paint.plain(text, start, end), 0, end - start, x, y, paint); }
    public void drawTextRun(CharSequence text, int start, int end, int from, int to, float x, float y, boolean rtl, Paint paint) { drawText(text, start, end, x, y, paint); }
    public void drawTextRun(char[] text, int start, int count, int from, int all, float x, float y, boolean rtl, Paint paint) { drawText(text, start, count, x, y, paint); }

    /** Each triangle in one colour, the middle of those at its corners; pictures are not bent. */
    public void drawVertices(VertexMode mode, int count, float[] places, int at, float[] texture, int textureAt, int[] colors, int colorAt, short[] order, int orderAt, int orderCount, Paint paint) {
        int n = order != null ? orderCount : count / 2;
        Path path = new Path();
        Paint how = colors == null ? paint : new Paint(paint);
        for (int i = 0; i + 2 < n; i += mode == VertexMode.TRIANGLES ? 3 : 1) {
            int a = mode == VertexMode.TRIANGLE_FAN ? 0 : i, b = i + 1, c = i + 2;
            if (order != null) {
                a = order[orderAt + a] & 0xffff;
                b = order[orderAt + b] & 0xffff;
                c = order[orderAt + c] & 0xffff;
            }
            path.rewind();
            path.moveTo(places[at + 2 * a], places[at + 2 * a + 1]);
            path.lineTo(places[at + 2 * b], places[at + 2 * b + 1]);
            path.lineTo(places[at + 2 * c], places[at + 2 * c + 1]);
            path.close();
            if (colors != null) {
                int x = colors[colorAt + a], y = colors[colorAt + b], z = colors[colorAt + c], mixed = 0;
                for (int shift = 0; shift < 32; shift += 8) mixed |= ((x >>> shift & 255) + (y >>> shift & 255) + (z >>> shift & 255)) / 3 << shift;
                how.setColor(mixed);
            }
            drawPath(path, how);
        }
    }

    public void drawPosText(char[] text, int start, int count, float[] places, Paint paint) { drawPosText(new String(text, start, count), places, paint); }
    public void drawPatch(NinePatch patch, RectF to, Paint paint) { patch.draw(this, new Rect((int) to.left, (int) to.top, (int) to.right, (int) to.bottom), paint); }

    public void drawPosText(String text, float[] places, Paint paint) {
        for (int i = 0; i < text.length(); i++) drawText(text, i, i + 1, places[2 * i], places[2 * i + 1], paint);
    }

    /** Each letter is turned as the path goes at its middle. */
    public void drawTextOnPath(String text, Path path, float along, float beside, Paint paint) {
        PathMeasure measure = new PathMeasure(path, false);
        float whole = paint.measureText(text), at = along;
        if (paint.getTextAlign() == Paint.Align.CENTER) at += (measure.getLength() - whole) / 2;
        if (paint.getTextAlign() == Paint.Align.RIGHT) at += measure.getLength() - whole;
        Paint each = new Paint(paint);
        each.setTextAlign(Paint.Align.CENTER);
        Matrix matrix = new Matrix();
        for (int i = 0; i < text.length(); i++) {
            float width = paint.measureText(text, i, i + 1), middle = at + width / 2;
            at += width;
            if (middle < 0 || middle > measure.getLength()) continue;
            measure.getMatrix(middle, matrix, 3);
            save();
            concat(matrix);
            text(text, i, i + 1, 0, beside, each);
            restore();
        }
    }

    public void drawTextOnPath(char[] text, int start, int count, Path path, float along, float beside, Paint paint) {
        drawTextOnPath(new String(text, start, count), path, along, beside, paint);
    }

    public void drawPatch(NinePatch patch, Rect to, Paint paint) { patch.draw(this, to, paint); }
    /** A sign's number is the code of its letter, see `PositionedGlyphs`. */
    public void drawGlyphs(int[] signs, int firstSign, float[] places, int firstPlace, int count, android.graphics.fonts.Font font, Paint paint) {
        Paint with = new Paint(paint);
        android.graphics.fonts.FontStyle style = font.getStyle();
        boolean bold = style.getWeight() >= 600, slant = style.getSlant() != 0;
        with.setTypeface(Typeface.defaultFromStyle((bold ? Typeface.BOLD : 0) | (slant ? Typeface.ITALIC : 0)));
        with.setTextAlign(Paint.Align.LEFT);
        for (int i = 0; i < count; i++) drawText(new String(Character.toChars(signs[firstSign + i])), places[firstPlace + 2 * i], places[firstPlace + 2 * i + 1], with);
    }

    public void drawTextRun(android.graphics.text.MeasuredText text, int start, int end, int from, int to, float x, float y, boolean rtl, Paint paint) {
        char[] all = text.petrelText();
        drawTextRun(all, start, end - start, from, to - from, x, y, rtl, paint);
    }
}
