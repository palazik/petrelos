// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.drawable;

import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.Xfermode;
import android.util.AttributeSet;
import android.util.DisplayMetrics;
import android.view.Gravity;
import java.io.IOException;
import java.io.InputStream;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

public class BitmapDrawable extends Drawable {
    private static final int[] LOOK = {android.R.attr.src, android.R.attr.antialias, android.R.attr.filter, android.R.attr.dither, android.R.attr.gravity,
        android.R.attr.tileMode, android.R.attr.tileModeX, android.R.attr.tileModeY, android.R.attr.mipMap, android.R.attr.autoMirrored,
        android.R.attr.tint, android.R.attr.tintMode, android.R.attr.alpha};

    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    private final Rect place = new Rect();
    private Bitmap bitmap;
    private int density = Resources.petrelDensity(), width = -1, height = -1, gravity = Gravity.FILL;
    private Shader.TileMode tileX, tileY;
    private boolean mirrored, mipMap, placed;
    private ColorStateList tint;
    private PorterDuff.Mode mode = PorterDuff.Mode.SRC_IN;
    private PorterDuffColorFilter tinted;
    private ColorFilter filter;

    @Deprecated
    public BitmapDrawable() {}

    @Deprecated
    public BitmapDrawable(Resources res) {
        if (res != null) density = res.getDisplayMetrics().densityDpi;
    }

    @Deprecated
    public BitmapDrawable(Bitmap bitmap) {
        this(null, bitmap);
    }

    public BitmapDrawable(Resources res, Bitmap bitmap) {
        this(res);
        show(bitmap);
    }

    @Deprecated
    public BitmapDrawable(String path) {
        this(null, path);
    }

    public BitmapDrawable(Resources res, String path) {
        this(res, BitmapFactory.decodeFile(path));
    }

    @Deprecated
    public BitmapDrawable(InputStream in) {
        this(null, in);
    }

    public BitmapDrawable(Resources res, InputStream in) {
        this(res, BitmapFactory.decodeStream(in));
    }

    Drawable copy(Resources res) {
        BitmapDrawable out = new BitmapDrawable(res, bitmap);
        if (res == null) out.setTargetDensity(density);
        out.paint.set(paint);
        out.gravity = gravity;
        out.tileX = tileX;
        out.tileY = tileY;
        out.mirrored = mirrored;
        out.mipMap = mipMap;
        out.tint = tint;
        out.mode = mode;
        out.filter = filter;
        out.tinted = tinted;
        out.filters();
        return out;
    }

    public ConstantState getConstantState() { return kept(); }
    public final Paint getPaint() { own(); return paint; }
    public final Bitmap getBitmap() { return bitmap; }

    private void show(Bitmap bitmap) {
        this.bitmap = bitmap;
        if (paint.getShader() != null) paint.setShader(null);
        size();
    }

    public void setBitmap(Bitmap bitmap) {
        if (this.bitmap == bitmap) return;
        own();
        show(bitmap);
        invalidateSelf();
    }

    private void size() {
        width = bitmap == null ? -1 : bitmap.getScaledWidth(density);
        height = bitmap == null ? -1 : bitmap.getScaledHeight(density);
        placed = false;
    }

    public void setTargetDensity(Canvas canvas) { setTargetDensity(canvas.getDensity()); }
    public void setTargetDensity(DisplayMetrics metrics) { setTargetDensity(metrics.densityDpi); }

    public void setTargetDensity(int density) {
        if (density == 0) density = DisplayMetrics.DENSITY_DEFAULT;
        if (this.density == density) return;
        this.density = density;
        size();
        invalidateSelf();
    }

    private void changed() {
        own();
        placed = false;
        invalidateSelf();
    }

    public int getGravity() { return gravity; }

    public void setGravity(int gravity) {
        if (this.gravity == gravity) return;
        this.gravity = gravity;
        changed();
    }

    public void setMipMap(boolean on) { mipMap = on; }
    public boolean hasMipMap() { return mipMap; }
    public void setAntiAlias(boolean on) { paint.setAntiAlias(on); changed(); }
    public boolean hasAntiAlias() { return paint.isAntiAlias(); }
    public void setFilterBitmap(boolean on) { paint.setFilterBitmap(on); changed(); }
    public boolean isFilterBitmap() { return paint.isFilterBitmap(); }
    public void setDither(boolean on) { paint.setDither(on); }
    public Shader.TileMode getTileModeX() { return tileX; }
    public Shader.TileMode getTileModeY() { return tileY; }
    public void setTileModeX(Shader.TileMode mode) { setTileModeXY(mode, tileY); }
    public final void setTileModeY(Shader.TileMode mode) { setTileModeXY(tileX, mode); }

    public void setTileModeXY(Shader.TileMode x, Shader.TileMode y) {
        if (tileX == x && tileY == y) return;
        tileX = x;
        tileY = y;
        paint.setShader(null);
        changed();
    }

    public void setAutoMirrored(boolean on) {
        if (mirrored == on) return;
        mirrored = on;
        changed();
    }

    public final boolean isAutoMirrored() { return mirrored; }
    protected void onBoundsChange(Rect bounds) { placed = false; }

    private boolean turned() { return mirrored && getLayoutDirection() == 1; }

    public void draw(Canvas canvas) {
        if (bitmap == null) return;
        Rect box = getBounds();
        boolean turned = turned();
        if (turned) {
            canvas.save();
            canvas.translate(box.left + box.right, 0);
            canvas.scale(-1, 1);
        }
        if (tileX == null && tileY == null) {
            if (!placed) {
                if (gravity == Gravity.FILL) place.set(box);
                else Gravity.apply(gravity, width, height, box, place, getLayoutDirection());
                placed = true;
            }
            canvas.petrelDraw(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), place.left, place.top, place.right, place.bottom, paint);
        } else {
            if (paint.getShader() == null) {
                paint.setShader(new BitmapShader(bitmap, tileX == null ? Shader.TileMode.CLAMP : tileX, tileY == null ? Shader.TileMode.CLAMP : tileY));
                placed = false;
            }
            if (!placed) {
                Matrix matrix = new Matrix();
                matrix.setScale((float) width / bitmap.getWidth(), (float) height / bitmap.getHeight());
                matrix.postTranslate(box.left, box.top);
                paint.getShader().setLocalMatrix(matrix);
                placed = true;
            }
            canvas.drawRect(box, paint);
        }
        if (turned) canvas.restore();
    }

    private void filters() {
        ColorFilter over = filter != null ? filter : tinted;
        if (paint.getColorFilter() != over) paint.setColorFilter(over);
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
        invalidateSelf();
    }

    public void setTintList(ColorStateList tint) {
        own();
        this.tint = tint;
        tinted = tint(tint, mode, getState());
        filters();
        invalidateSelf();
    }

    public void setTintMode(PorterDuff.Mode mode) {
        own();
        this.mode = mode;
        tinted = tint(tint, mode, getState());
        filters();
        invalidateSelf();
    }

    public void setXfermode(Xfermode mode) { paint.setXfermode(mode); changed(); }

    protected boolean onStateChange(int[] state) {
        if (tint == null || !tint.isStateful()) return false;
        tinted = tint(tint, mode, state);
        filters();
        return true;
    }

    public boolean isStateful() { return tint != null && tint.isStateful(); }
    public int getIntrinsicWidth() { return width; }
    public int getIntrinsicHeight() { return height; }

    public int getOpacity() {
        return gravity != Gravity.FILL || bitmap == null || bitmap.hasAlpha() || paint.getAlpha() < 255 ? PixelFormat.TRANSLUCENT : PixelFormat.OPAQUE;
    }

    public void getOutline(Outline outline) {
        outline.setRect(getBounds());
        outline.setAlpha(bitmap != null && !bitmap.hasAlpha() ? getAlpha() / 255f : 0);
    }

    private static Shader.TileMode tile(int mode) {
        return mode == 0 ? Shader.TileMode.CLAMP : mode == 1 ? Shader.TileMode.REPEAT : mode == 2 ? Shader.TileMode.MIRROR : null;
    }

    public void inflate(Resources res, XmlPullParser parser, AttributeSet set, Resources.Theme theme) throws XmlPullParserException, IOException {
        super.inflate(res, parser, set, theme);
        density = res.getDisplayMetrics().densityDpi;
        TypedArray a = obtainAttributes(res, theme, set, LOOK);
        try {
            if (a.hasValue(0)) {
                Drawable source = a.getDrawable(0);
                if (!(source instanceof BitmapDrawable)) throw new XmlPullParserException(parser.getPositionDescription() + ": <bitmap> requires a valid 'src' attribute");
                bitmap = ((BitmapDrawable) source).bitmap;
            }
            paint.setAntiAlias(a.getBoolean(1, paint.isAntiAlias()));
            paint.setFilterBitmap(a.getBoolean(2, paint.isFilterBitmap()));
            paint.setDither(a.getBoolean(3, paint.isDither()));
            gravity = a.getInt(4, gravity);
            if (a.hasValue(5)) tileX = tileY = tile(a.getInt(5, -1));
            if (a.hasValue(6)) tileX = tile(a.getInt(6, -1));
            if (a.hasValue(7)) tileY = tile(a.getInt(7, -1));
            mipMap = a.getBoolean(8, mipMap);
            mirrored = a.getBoolean(9, mirrored);
            if (a.hasValue(10)) tint = a.getColorStateList(10);
            mode = parseTintMode(a.getInt(11, -1), mode);
            paint.setAlpha(Math.round(a.getFloat(12, 1) * 255));
        } finally {
            a.recycle();
        }
        size();
        tinted = tint(tint, mode, getState());
        filters();
    }
}
