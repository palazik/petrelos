// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.drawable;

import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.NinePatch;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.util.DisplayMetrics;
import java.io.IOException;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

public class NinePatchDrawable extends Drawable {
    private static final int[] LOOK = {android.R.attr.src, android.R.attr.dither, android.R.attr.autoMirrored, android.R.attr.tint, android.R.attr.tintMode,
        android.R.attr.alpha};

    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private NinePatch patch;
    private Rect padding;
    private int density = Resources.petrelDensity();
    private float scale = 1;
    private boolean mirrored;
    private ColorStateList tint;
    private PorterDuff.Mode mode = PorterDuff.Mode.SRC_IN;
    private PorterDuffColorFilter tinted;
    private ColorFilter filter;

    NinePatchDrawable() {}

    @Deprecated
    public NinePatchDrawable(Bitmap bitmap, byte[] chunk, Rect padding, String name) {
        this(null, bitmap, chunk, padding, name);
    }

    public NinePatchDrawable(Resources res, Bitmap bitmap, byte[] chunk, Rect padding, String name) {
        this(res, new NinePatch(bitmap, chunk, name));
        if (padding != null) this.padding = padding;
    }

    @Deprecated
    public NinePatchDrawable(NinePatch patch) {
        this(null, patch);
    }

    public NinePatchDrawable(Resources res, NinePatch patch) {
        if (res != null) density = res.getDisplayMetrics().densityDpi;
        show(patch);
    }

    private void show(NinePatch patch) {
        this.patch = patch;
        padding = patch.petrelPadding();
        size();
    }

    private void size() {
        int from = patch == null ? 0 : patch.getBitmap().getDensity();
        scale = from == 0 ? 1 : (float) density / from;
    }

    Drawable copy(Resources res) {
        NinePatchDrawable out = new NinePatchDrawable();
        out.patch = patch;
        out.padding = padding;
        out.density = res == null ? density : res.getDisplayMetrics().densityDpi;
        out.size();
        out.paint.set(paint);
        out.mirrored = mirrored;
        out.tint = tint;
        out.mode = mode;
        out.tinted = tinted;
        out.filter = filter;
        return out;
    }

    public ConstantState getConstantState() { return kept(); }
    public void setTargetDensity(Canvas canvas) { setTargetDensity(canvas.getDensity()); }
    public void setTargetDensity(DisplayMetrics metrics) { setTargetDensity(metrics.densityDpi); }

    public void setTargetDensity(int density) {
        if (density == 0) density = DisplayMetrics.DENSITY_DEFAULT;
        if (this.density == density) return;
        this.density = density;
        size();
        invalidateSelf();
    }

    public void draw(Canvas canvas) {
        if (patch == null) return;
        Rect box = getBounds();
        boolean turned = mirrored && getLayoutDirection() == 1;
        if (turned) {
            canvas.save();
            canvas.translate(box.left + box.right, 0);
            canvas.scale(-1, 1);
        }
        patch.petrelDraw(canvas, box, paint, scale);
        if (turned) canvas.restore();
    }

    public boolean getPadding(Rect out) {
        if (padding == null) return super.getPadding(out);
        out.set(Math.round(padding.left * scale), Math.round(padding.top * scale), Math.round(padding.right * scale), Math.round(padding.bottom * scale));
        return (out.left | out.top | out.right | out.bottom) != 0;
    }

    private void filters() {
        ColorFilter over = filter != null ? filter : tinted;
        if (paint.getColorFilter() != over) paint.setColorFilter(over);
        invalidateSelf();
    }

    public void setAlpha(int alpha) {
        if (paint.getAlpha() == alpha) return;
        own();
        paint.setAlpha(alpha);
        invalidateSelf();
    }

    public int getAlpha() { return paint.getAlpha(); }
    public ColorFilter getColorFilter() { return filter; }

    public void setColorFilter(ColorFilter filter) {
        own();
        this.filter = filter;
        filters();
    }

    public void setTintList(ColorStateList tint) {
        own();
        this.tint = tint;
        tinted = tint(tint, mode, getState());
        filters();
    }

    public void setTintMode(PorterDuff.Mode mode) {
        own();
        this.mode = mode;
        tinted = tint(tint, mode, getState());
        filters();
    }

    protected boolean onStateChange(int[] state) {
        if (tint == null || !tint.isStateful()) return false;
        tinted = tint(tint, mode, state);
        filters();
        return true;
    }

    public boolean isStateful() { return tint != null && tint.isStateful(); }
    public void setDither(boolean on) { paint.setDither(on); }
    public void setFilterBitmap(boolean on) { paint.setFilterBitmap(on); invalidateSelf(); }
    public boolean isFilterBitmap() { return paint.isFilterBitmap(); }
    public void setAutoMirrored(boolean on) { own(); mirrored = on; }
    public boolean isAutoMirrored() { return mirrored; }
    public Paint getPaint() { own(); return paint; }
    public int getIntrinsicWidth() { return patch == null ? -1 : Math.round(patch.getWidth() * scale); }
    public int getIntrinsicHeight() { return patch == null ? -1 : Math.round(patch.getHeight() * scale); }
    public int getOpacity() { return patch == null || patch.getBitmap().hasAlpha() || paint.getAlpha() < 255 ? PixelFormat.TRANSLUCENT : PixelFormat.OPAQUE; }

    public void getOutline(Outline outline) {
        outline.setRect(getBounds());
        outline.setAlpha(getAlpha() / 255f);
    }

    public void inflate(Resources res, XmlPullParser parser, AttributeSet set, Resources.Theme theme) throws XmlPullParserException, IOException {
        super.inflate(res, parser, set, theme);
        density = res.getDisplayMetrics().densityDpi;
        TypedArray a = obtainAttributes(res, theme, set, LOOK);
        try {
            if (a.hasValue(0)) {
                Drawable source = a.getDrawable(0);
                if (!(source instanceof NinePatchDrawable)) throw new XmlPullParserException(parser.getPositionDescription() + ": <nine-patch> requires a valid 9-patch source image");
                show(((NinePatchDrawable) source).patch);
            }
            paint.setDither(a.getBoolean(1, paint.isDither()));
            mirrored = a.getBoolean(2, mirrored);
            if (a.hasValue(3)) tint = a.getColorStateList(3);
            mode = parseTintMode(a.getInt(4, -1), mode);
            paint.setAlpha(Math.round(a.getFloat(5, 1) * 255));
        } finally {
            a.recycle();
        }
        tinted = tint(tint, mode, getState());
        filters();
    }
}
