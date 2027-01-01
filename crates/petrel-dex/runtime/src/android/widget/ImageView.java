// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.R.attr;
import android.content.ContentResolver;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.graphics.Bitmap;
import android.graphics.BlendMode;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RectF;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.util.AttributeSet;
import android.view.View;
import java.io.IOException;
import java.io.InputStream;

public class ImageView extends View {
    public enum ScaleType {
        MATRIX(0), FIT_XY(1), FIT_START(2), FIT_CENTER(3), FIT_END(4), CENTER(5), CENTER_CROP(6), CENTER_INSIDE(7);
        final int nativeInt;
        ScaleType(int number) { nativeInt = number; }
    }

    private static final ScaleType[] TYPES = ScaleType.values();
    private static final int[] LOOK = {attr.src, attr.scaleType, attr.adjustViewBounds, attr.maxWidth, attr.maxHeight, attr.tint, attr.tintMode, attr.cropToPadding, attr.baselineAlignBottom, attr.baseline};

    private Drawable drawable;
    private int resource, level, alpha = 255, maxWidth = Integer.MAX_VALUE, maxHeight = Integer.MAX_VALUE, wide = -1, high = -1, baseline = -1;
    private Uri uri;
    private ScaleType type = ScaleType.FIT_CENTER;
    private final Matrix own = new Matrix(), fitted = new Matrix();
    /** How the picture is laid into the view, or null if as it is. */
    private Matrix how;
    private boolean adjust, crop, atBottom, placed, colored, faded, tinted;
    private ColorFilter filter;
    private ColorStateList tint;
    private PorterDuff.Mode mode;
    private int[] extra;

    public ImageView(Context context) { super(context); }
    public ImageView(Context context, AttributeSet attrs) { this(context, attrs, 0, 0); }
    public ImageView(Context context, AttributeSet attrs, int style) { this(context, attrs, style, 0); }

    public ImageView(Context context, AttributeSet attrs, int style, int otherwise) {
        super(context, attrs, style, otherwise);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK, style, otherwise);
        atBottom = a.getBoolean(8, false);
        baseline = a.getDimensionPixelSize(9, -1);
        adjust = a.getBoolean(2, false);
        maxWidth = a.getDimensionPixelSize(3, Integer.MAX_VALUE);
        maxHeight = a.getDimensionPixelSize(4, Integer.MAX_VALUE);
        int scale = a.getInt(1, -1);
        if (scale >= 0) type = TYPES[scale];
        else if (adjust) type = ScaleType.FIT_CENTER;
        crop = a.getBoolean(7, false);
        if (a.hasValue(5)) {
            tint = a.getColorStateList(5);
            tinted = true;
            // A picture in one color, as it always was for an image with a tint.
            mode = PorterDuff.Mode.SRC_ATOP;
        }
        if (a.hasValue(6)) {
            mode = Drawable.parseTintMode(a.getInt(6, -1), mode);
            tinted = true;
        }
        Drawable one = a.getDrawable(0);
        a.recycle();
        if (one != null) setImageDrawable(one);
    }

    protected boolean verifyDrawable(Drawable one) { return one == drawable || super.verifyDrawable(one); }

    public void jumpDrawablesToCurrentState() {
        super.jumpDrawablesToCurrentState();
        if (drawable != null) drawable.jumpToCurrentState();
    }

    public void invalidateDrawable(Drawable one) {
        if (one != drawable) {
            super.invalidateDrawable(one);
            return;
        }
        if (one != null && (one.getIntrinsicWidth() != wide || one.getIntrinsicHeight() != high)) {
            wide = one.getIntrinsicWidth();
            high = one.getIntrinsicHeight();
            fit();
        }
        invalidate();
    }

    public boolean hasOverlappingRendering() { return getBackground() != null && getBackground().getCurrent() != null; }
    public boolean getAdjustViewBounds() { return adjust; }

    public void setAdjustViewBounds(boolean on) {
        adjust = on;
        if (on) setScaleType(ScaleType.FIT_CENTER);
    }

    public int getMaxWidth() { return maxWidth; }
    public int getMaxHeight() { return maxHeight; }
    public void setMaxWidth(int most) { maxWidth = most; }
    public void setMaxHeight(int most) { maxHeight = most; }
    public Drawable getDrawable() { return drawable; }

    public void setImageResource(int id) {
        if (uri == null && resource == id && id != 0 && drawable != null) return;
        setImageDrawable(id == 0 ? null : getContext().getDrawable(id));
        resource = id;
    }

    public Runnable setImageResourceAsync(int id) { return () -> setImageResource(id); }

    public void setImageURI(Uri uri) {
        if (resource == 0 && uri != null && uri.equals(this.uri)) return;
        setImageDrawable(uri == null ? null : load(uri));
        this.uri = uri;
    }

    private Drawable load(Uri uri) {
        try {
            if (ContentResolver.SCHEME_ANDROID_RESOURCE.equals(uri.getScheme())) {
                java.util.List<String> parts = uri.getPathSegments();
                int id = parts.size() == 1 ? Integer.parseInt(parts.get(0)) : getResources().getIdentifier(parts.get(1), parts.get(0), uri.getAuthority());
                return getContext().getDrawable(id);
            }
            if (uri.getScheme() == null) return Drawable.createFromPath(uri.toString());
            try (InputStream in = getContext().getContentResolver().openInputStream(uri)) {
                return Drawable.createFromStream(in, null);
            }
        } catch (IOException | RuntimeException e) {
            petrel.Host.problem("Unable to open content: " + uri);
            return null;
        }
    }

    public void setImageBitmap(Bitmap bitmap) { setImageDrawable(bitmap == null ? null : new BitmapDrawable(getResources(), bitmap)); }
    public void setImageIcon(Icon icon) { setImageDrawable(icon == null ? null : icon.loadDrawable(getContext())); }

    public void setImageDrawable(Drawable one) {
        resource = 0;
        uri = null;
        if (drawable == one) return;
        int oldWide = wide, oldHigh = high;
        if (drawable != null) {
            if (isAttachedToWindow()) drawable.setVisible(false, false);
            drawable.setCallback(null);
            unscheduleDrawable(drawable);
        }
        drawable = one;
        if (one == null) {
            wide = high = -1;
        } else {
            one.setCallback(this);
            if (one.isStateful()) one.setState(getDrawableState());
            if (isAttachedToWindow()) one.setVisible(getWindowVisibility() == VISIBLE && isShown(), true);
            one.setLevel(level);
            wide = one.getIntrinsicWidth();
            high = one.getIntrinsicHeight();
            color();
            if (colored) drawable.setColorFilter(filter);
            if (faded) drawable.setAlpha(alpha);
            fit();
        }
        if (oldWide != wide || oldHigh != high) requestLayout();
        invalidate();
    }

    private void color() {
        if (drawable == null || !tinted) return;
        drawable = drawable.mutate();
        drawable.setCallback(this);
        if (tint != null) drawable.setTintList(tint);
        if (mode != null) drawable.setTintMode(mode);
        if (drawable.isStateful()) drawable.setState(getDrawableState());
    }

    public void setImageTintList(ColorStateList tint) {
        this.tint = tint;
        tinted = true;
        color();
        if (drawable != null && tint == null) drawable.setTintList(null);
    }

    public ColorStateList getImageTintList() { return tint; }

    public void setImageTintMode(PorterDuff.Mode mode) {
        this.mode = mode;
        tinted = true;
        color();
    }

    public PorterDuff.Mode getImageTintMode() { return mode; }
    public void setImageTintBlendMode(BlendMode mode) { setImageTintMode(mode == null ? null : mode.petrelMode()); }

    public void setImageState(int[] state, boolean merge) {
        extra = state;
        if (drawable != null) refreshDrawableState();
    }

    public int[] onCreateDrawableState(int space) { return extra == null ? super.onCreateDrawableState(space) : mergeDrawableStates(super.onCreateDrawableState(space + extra.length), extra); }

    protected void drawableStateChanged() {
        super.drawableStateChanged();
        if (drawable != null && drawable.isStateful() && drawable.setState(getDrawableState())) invalidateDrawable(drawable);
    }

    public void drawableHotspotChanged(float x, float y) {
        super.drawableHotspotChanged(x, y);
        if (drawable != null) drawable.setHotspot(x, y);
    }

    public void setSelected(boolean on) { super.setSelected(on); }

    public void setImageLevel(int level) {
        this.level = level;
        if (drawable != null && drawable.setLevel(level)) invalidateDrawable(drawable);
    }

    public void setScaleType(ScaleType type) {
        if (type == null) throw new NullPointerException();
        if (this.type == type) return;
        this.type = type;
        fit();
        requestLayout();
        invalidate();
    }

    public ScaleType getScaleType() { return type; }
    public Matrix getImageMatrix() { return how == null ? new Matrix() : how; }

    public void setImageMatrix(Matrix matrix) {
        own.set(matrix);
        fit();
        invalidate();
    }

    public boolean getCropToPadding() { return crop; }
    public void setCropToPadding(boolean on) { crop = on; invalidate(); }
    public int getBaseline() { return atBottom ? getMeasuredHeight() : baseline; }
    public void setBaseline(int line) { baseline = line; requestLayout(); }
    public void setBaselineAlignBottom(boolean on) { atBottom = on; requestLayout(); }
    public boolean getBaselineAlignBottom() { return atBottom; }

    private static int most(int wanted, int most, int spec) {
        int mode = MeasureSpec.getMode(spec), size = MeasureSpec.getSize(spec);
        return mode == MeasureSpec.EXACTLY ? size : mode == MeasureSpec.AT_MOST ? Math.min(Math.min(wanted, size), most) : Math.min(wanted, most);
    }

    protected void onMeasure(int width, int height) {
        int w = 0, h = 0, across = getPaddingLeft() + getPaddingRight(), along = getPaddingTop() + getPaddingBottom();
        boolean freeWidth = false, freeHeight = false;
        if (drawable != null) {
            w = Math.max(1, wide);
            h = Math.max(1, high);
            if (adjust) {
                freeWidth = MeasureSpec.getMode(width) != MeasureSpec.EXACTLY;
                freeHeight = MeasureSpec.getMode(height) != MeasureSpec.EXACTLY;
            }
        }
        if (!freeWidth && !freeHeight) {
            w = Math.max(w + across, getSuggestedMinimumWidth());
            h = Math.max(h + along, getSuggestedMinimumHeight());
            setMeasuredDimension(resolveSizeAndState(w, width, 0), resolveSizeAndState(h, height, 0));
            return;
        }
        // The view takes the shape of the picture, as far as it may.
        float shape = (float) w / h;
        int sizedWidth = most(w + across, maxWidth, width), sizedHeight = most(h + along, maxHeight, height);
        if (Math.abs((float) (sizedWidth - across) / (sizedHeight - along) - shape) > 1e-7f) {
            boolean done = false;
            if (freeWidth) {
                int wanted = (int) (shape * (sizedHeight - along)) + across;
                if (!freeHeight) sizedWidth = most(wanted, maxWidth, width);
                if (wanted <= sizedWidth) {
                    sizedWidth = wanted;
                    done = true;
                }
            }
            if (!done && freeHeight) {
                int wanted = (int) ((sizedWidth - across) / shape) + along;
                if (!freeWidth) sizedHeight = most(wanted, maxHeight, height);
                if (wanted <= sizedHeight) sizedHeight = wanted;
            }
        }
        setMeasuredDimension(sizedWidth, sizedHeight);
    }

    protected boolean setFrame(int l, int t, int r, int b) {
        boolean changed = super.setFrame(l, t, r, b);
        placed = true;
        fit();
        return changed;
    }

    private void fit() {
        if (drawable == null || !placed) return;
        int w = wide, h = high, roomX = getWidth() - getPaddingLeft() - getPaddingRight(), roomY = getHeight() - getPaddingTop() - getPaddingBottom();
        if (w <= 0 || h <= 0 || type == ScaleType.FIT_XY) {
            drawable.setBounds(0, 0, roomX, roomY);
            how = null;
            return;
        }
        drawable.setBounds(0, 0, w, h);
        if (type == ScaleType.MATRIX) {
            how = own.isIdentity() ? null : own;
            return;
        }
        if (w == roomX && h == roomY) {
            how = null;
            return;
        }
        how = fitted;
        float scale, dx = 0, dy = 0;
        switch (type) {
            case CENTER:
                fitted.setTranslate(Math.round((roomX - w) * 0.5f), Math.round((roomY - h) * 0.5f));
                return;
            case CENTER_CROP:
                scale = Math.max((float) roomX / w, (float) roomY / h);
                break;
            case CENTER_INSIDE:
                scale = Math.min(1, Math.min((float) roomX / w, (float) roomY / h));
                break;
            default:
                fitted.setRectToRect(new RectF(0, 0, w, h), new RectF(0, 0, roomX, roomY),
                    type == ScaleType.FIT_START ? Matrix.ScaleToFit.START : type == ScaleType.FIT_END ? Matrix.ScaleToFit.END : Matrix.ScaleToFit.CENTER);
                return;
        }
        fitted.setScale(scale, scale);
        fitted.postTranslate(Math.round((roomX - w * scale) * 0.5f), Math.round((roomY - h * scale) * 0.5f));
    }

    public void animateTransform(Matrix matrix) {
        if (drawable == null) return;
        if (matrix == null) {
            fit();
        } else {
            drawable.setBounds(0, 0, Math.max(0, wide), Math.max(0, high));
            fitted.set(matrix);
            how = fitted;
        }
        invalidate();
    }

    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (drawable == null || wide == 0 || high == 0) return;
        if (how == null && getPaddingTop() == 0 && getPaddingLeft() == 0) {
            drawable.draw(canvas);
            return;
        }
        int count = canvas.save();
        if (crop) canvas.clipRect(getScrollX() + getPaddingLeft(), getScrollY() + getPaddingTop(), getScrollX() + getWidth() - getPaddingRight(), getScrollY() + getHeight() - getPaddingBottom());
        canvas.translate(getPaddingLeft(), getPaddingTop());
        if (how != null) canvas.concat(how);
        drawable.draw(canvas);
        canvas.restoreToCount(count);
    }

    public final void setColorFilter(int color, PorterDuff.Mode mode) { setColorFilter(new PorterDuffColorFilter(color, mode)); }
    public final void setColorFilter(int color) { setColorFilter(color, PorterDuff.Mode.SRC_ATOP); }
    public final void clearColorFilter() { setColorFilter(null); }
    public ColorFilter getColorFilter() { return filter; }

    public void setColorFilter(ColorFilter one) {
        if (filter == one) return;
        filter = one;
        colored = true;
        if (drawable != null) {
            drawable = drawable.mutate();
            drawable.setCallback(this);
            drawable.setColorFilter(one);
        }
        invalidate();
    }

    public int getImageAlpha() { return alpha; }
    public void setAlpha(int alpha) { setImageAlpha(alpha); }

    public void setImageAlpha(int alpha) {
        if (this.alpha == (alpha & 255)) return;
        this.alpha = alpha & 255;
        faded = true;
        if (drawable != null) {
            drawable = drawable.mutate();
            drawable.setCallback(this);
            drawable.setAlpha(this.alpha);
        }
        invalidate();
    }

    public boolean isOpaque() { return super.isOpaque() || drawable != null && how == null && drawable.getOpacity() == android.graphics.PixelFormat.OPAQUE && alpha == 255 && wide == getWidth() && high == getHeight(); }

    public void onVisibilityAggregated(boolean on) {
        super.onVisibilityAggregated(on);
        if (drawable != null) drawable.setVisible(on, false);
    }

    public CharSequence getAccessibilityClassName() { return "android.widget.ImageView"; }
}
