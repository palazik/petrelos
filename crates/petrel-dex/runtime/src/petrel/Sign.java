// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

/** One of our icons: lines on a field of 24 by 24. */
final class Sign extends Drawable {
    private final String lines;
    private final int color;
    private final float size, density;
    private final boolean full;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Path path;
    private ColorStateList tint;
    private PorterDuff.Mode mode = PorterDuff.Mode.SRC_IN;
    private ColorFilter filter;
    private int alpha = 255;
    private boolean mirrored;

    /** `size` in points; `full` is also filled. */
    Sign(String lines, int color, float size, float density, boolean full) {
        this.lines = lines;
        this.color = color;
        this.size = size;
        this.density = density;
        this.full = full;
        paint.setStyle(full ? Paint.Style.FILL_AND_STROKE : Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
    }

    Sign mirrored() {
        mirrored = true;
        return this;
    }

    private final ConstantState state = new ConstantState() {
        public Drawable newDrawable() {
            Sign out = new Sign(lines, color, size, density, full);
            out.mirrored = mirrored;
            return out;
        }

        public int getChangingConfigurations() { return 0; }
    };

    public ConstantState getConstantState() { return state; }

    protected void onBoundsChange(Rect box) {
        float scale = Math.min(box.width(), box.height()) / 24f;
        Matrix matrix = new Matrix();
        matrix.setScale(scale, scale);
        matrix.postTranslate((box.width() - 24 * scale) / 2, (box.height() - 24 * scale) / 2);
        path = new Path();
        Path.petrelParse(lines).transform(matrix, path);
        paint.setStrokeWidth(1.8f * scale);
    }

    public void draw(Canvas canvas) {
        if (path == null) return;
        Rect box = getBounds();
        paint.setColor(color);
        if (filter == null && tint != null) {
            paint.setColorFilter(new PorterDuffColorFilter(tint.getColorForState(getState(), tint.getDefaultColor()), mode));
        } else {
            paint.setColorFilter(filter);
        }
        int there = paint.getAlpha() * alpha / 255;
        // One that cannot be used is there only faintly.
        if (tint == null && off()) there = there * 2 / 5;
        paint.setAlpha(there);
        canvas.save();
        canvas.translate(box.left, box.top);
        if (mirrored && getLayoutDirection() == 1) canvas.scale(-1, 1, box.width() / 2f, 0);
        canvas.drawPath(path, paint);
        canvas.restore();
    }

    private boolean off() {
        boolean any = false;
        for (int one : getState()) {
            if (one == android.R.attr.state_enabled) return false;
            any |= one != 0;
        }
        return any;
    }

    public boolean isStateful() { return true; }
    protected boolean onStateChange(int[] now) { invalidateSelf(); return true; }
    public void setAlpha(int alpha) { this.alpha = alpha; invalidateSelf(); }
    public int getAlpha() { return alpha; }
    public void setColorFilter(ColorFilter filter) { this.filter = filter; invalidateSelf(); }
    public ColorFilter getColorFilter() { return filter; }
    public void setTintList(ColorStateList tint) { this.tint = tint; invalidateSelf(); }
    public void setTintMode(PorterDuff.Mode mode) { this.mode = mode; invalidateSelf(); }
    public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    public int getIntrinsicWidth() { return Math.round(size * density); }
    public int getIntrinsicHeight() { return getIntrinsicWidth(); }
}
