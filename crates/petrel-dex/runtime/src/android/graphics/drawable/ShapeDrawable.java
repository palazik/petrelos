// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.drawable;

import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.Xfermode;
import android.graphics.drawable.shapes.Shape;
import android.util.AttributeSet;
import java.io.IOException;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

public class ShapeDrawable extends Drawable {
    public abstract static class ShaderFactory {
        public abstract Shader resize(int width, int height);
    }

    private static final int[] LOOK = {android.R.attr.color, android.R.attr.width, android.R.attr.height, android.R.attr.tint, android.R.attr.tintMode,
        android.R.attr.dither};
    private static final int[] PADDING = {android.R.attr.left, android.R.attr.top, android.R.attr.right, android.R.attr.bottom};

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private Shape shape;
    private ShaderFactory factory;
    private Rect padding;
    private int width, height, alpha = 255;
    private ColorStateList tint;
    private PorterDuff.Mode mode = PorterDuff.Mode.SRC_IN;
    private PorterDuffColorFilter tinted;

    public ShapeDrawable() {}

    public ShapeDrawable(Shape shape) {
        this.shape = shape;
    }

    Drawable copy(Resources res) {
        ShapeDrawable out = new ShapeDrawable();
        out.paint.set(paint);
        try {
            out.shape = shape == null ? null : shape.clone();
        } catch (CloneNotSupportedException e) {
            out.shape = shape;
        }
        out.factory = factory;
        out.padding = padding;
        out.width = width;
        out.height = height;
        out.alpha = alpha;
        out.tint = tint;
        out.mode = mode;
        out.tinted = tinted;
        return out;
    }

    public ConstantState getConstantState() { return kept(); }
    public Shape getShape() { return shape; }

    public void setShape(Shape shape) {
        this.shape = shape;
        resize();
    }

    public void setShaderFactory(ShaderFactory factory) { own(); this.factory = factory; }
    public ShaderFactory getShaderFactory() { return factory; }
    public Paint getPaint() { own(); return paint; }

    public void setPadding(int left, int top, int right, int bottom) {
        own();
        padding = (left | top | right | bottom) == 0 ? null : new Rect(left, top, right, bottom);
        invalidateSelf();
    }

    public void setPadding(Rect padding) {
        if (padding == null) setPadding(0, 0, 0, 0);
        else setPadding(padding.left, padding.top, padding.right, padding.bottom);
    }

    public void setIntrinsicWidth(int width) { own(); this.width = width; invalidateSelf(); }
    public void setIntrinsicHeight(int height) { own(); this.height = height; invalidateSelf(); }
    public int getIntrinsicWidth() { return width; }
    public int getIntrinsicHeight() { return height; }

    public boolean getPadding(Rect out) {
        if (padding == null) return super.getPadding(out);
        out.set(padding);
        return true;
    }

    protected void onDraw(Shape shape, Canvas canvas, Paint paint) { shape.draw(canvas, paint); }

    public void draw(Canvas canvas) {
        Rect box = getBounds();
        int before = paint.getAlpha();
        paint.setAlpha(before * (alpha + (alpha >> 7)) >> 8);
        if (paint.getAlpha() != 0 || paint.getXfermode() != null) {
            ColorFilter own = paint.getColorFilter();
            if (own == null && tinted != null) paint.setColorFilter(tinted);
            if (shape != null) {
                canvas.save();
                canvas.translate(box.left, box.top);
                onDraw(shape, canvas, paint);
                canvas.restore();
            } else {
                canvas.drawRect(box, paint);
            }
            if (own == null && tinted != null) paint.setColorFilter(null);
        }
        paint.setAlpha(before);
    }

    public void setAlpha(int alpha) { own(); this.alpha = alpha; invalidateSelf(); }
    public int getAlpha() { return alpha; }

    public void setTintList(ColorStateList tint) {
        own();
        this.tint = tint;
        tinted = tint(tint, mode, getState());
        invalidateSelf();
    }

    public void setTintMode(PorterDuff.Mode mode) {
        own();
        this.mode = mode;
        tinted = tint(tint, mode, getState());
        invalidateSelf();
    }

    public void setColorFilter(ColorFilter filter) { own(); paint.setColorFilter(filter); invalidateSelf(); }
    public ColorFilter getColorFilter() { return paint.getColorFilter(); }
    public void setXfermode(Xfermode mode) { own(); paint.setXfermode(mode); invalidateSelf(); }
    public int getOpacity() { return shape == null && paint.getXfermode() == null ? opacity(paint.getAlpha()) : PixelFormat.TRANSLUCENT; }
    public void setDither(boolean on) { paint.setDither(on); }

    private void resize() {
        own();
        Rect box = getBounds();
        if (shape != null) shape.resize(box.width(), box.height());
        if (factory != null) paint.setShader(factory.resize(box.width(), box.height()));
        invalidateSelf();
    }

    protected void onBoundsChange(Rect bounds) { resize(); }

    protected boolean onStateChange(int[] state) {
        if (tint == null || !tint.isStateful()) return false;
        tinted = tint(tint, mode, state);
        return true;
    }

    public boolean isStateful() { return tint != null && tint.isStateful(); }

    protected boolean inflateTag(String name, Resources res, XmlPullParser parser, AttributeSet set) {
        if (!"padding".equals(name)) return false;
        TypedArray a = res.obtainAttributes(set, PADDING);
        setPadding(a.getDimensionPixelOffset(0, 0), a.getDimensionPixelOffset(1, 0), a.getDimensionPixelOffset(2, 0), a.getDimensionPixelOffset(3, 0));
        a.recycle();
        return true;
    }

    public void inflate(Resources res, XmlPullParser parser, AttributeSet set, Resources.Theme theme) throws XmlPullParserException, IOException {
        super.inflate(res, parser, set, theme);
        TypedArray a = obtainAttributes(res, theme, set, LOOK);
        paint.setColor(a.getColor(0, paint.getColor()));
        width = (int) a.getDimension(1, width);
        height = (int) a.getDimension(2, height);
        if (a.hasValue(3)) tint = a.getColorStateList(3);
        mode = parseTintMode(a.getInt(4, -1), mode);
        a.recycle();
        for (int depth = parser.getDepth() + 1; inner(parser, depth); ) inflateTag(parser.getName(), res, parser, set);
        tinted = tint(tint, mode, getState());
    }

    public void getOutline(Outline outline) {
        if (shape == null) return;
        shape.getOutline(outline);
        outline.setAlpha(getAlpha() / 255f);
    }
}
