// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.drawable;

import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Insets;
import android.graphics.Outline;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.Rect;
import android.graphics.Xfermode;
import android.util.AttributeSet;
import java.io.IOException;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

public abstract class DrawableWrapper extends Drawable implements Drawable.Callback {
    private static final int[] LOOK = {android.R.attr.drawable};

    private Drawable inner;
    private ConstantState seen;

    public DrawableWrapper(Drawable inner) {
        if (inner != null) setDrawable(inner);
    }

    public void setDrawable(Drawable next) {
        own();
        if (inner != null) inner.setCallback(null);
        inner = next;
        if (next != null) {
            next.setCallback(this);
            next.setVisible(isVisible(), true);
            next.setState(getState());
            next.setLevel(getLevel());
            next.setLayoutDirection(getLayoutDirection());
            onBoundsChange(getBounds());
        }
        invalidateSelf();
    }

    public Drawable getDrawable() { return inner; }

    /** One of the same kind around `inner`, or null if the kind cannot be copied. */
    DrawableWrapper around(Drawable inner) { return null; }

    final Drawable copy(Resources res) {
        ConstantState state = inner == null ? null : inner.getConstantState();
        return inner != null && state == null ? null : around(another(inner, res));
    }

    public ConstantState getConstantState() {
        ConstantState now = inner == null ? null : inner.getConstantState();
        if (now != seen) own();
        seen = now;
        return kept();
    }

    public void inflate(Resources res, XmlPullParser parser, AttributeSet set, Resources.Theme theme) throws XmlPullParserException, IOException {
        super.inflate(res, parser, set, theme);
        TypedArray a = obtainAttributes(res, theme, set, LOOK);
        if (a.hasValue(0)) setDrawable(a.getDrawable(0));
        a.recycle();
        Drawable last = null;
        for (int depth = parser.getDepth() + 1; inner(parser, depth); ) last = createFromXmlInner(res, parser, set, theme);
        if (last != null) setDrawable(last);
        if (inner == null) throw new XmlPullParserException(parser.getPositionDescription() + ": <" + parser.getName() + "> tag requires a 'drawable' attribute or child tag defining a drawable");
    }

    public void setXfermode(Xfermode mode) { if (inner != null) inner.setXfermode(mode); }
    public void invalidateDrawable(Drawable who) { invalidateSelf(); }
    public void scheduleDrawable(Drawable who, Runnable what, long when) { scheduleSelf(what, when); }
    public void unscheduleDrawable(Drawable who, Runnable what) { unscheduleSelf(what); }
    public void draw(Canvas canvas) { if (inner != null) inner.draw(canvas); }
    public int getChangingConfigurations() { return super.getChangingConfigurations() | (inner == null ? 0 : inner.getChangingConfigurations()); }
    public boolean getPadding(Rect out) { return inner == null ? super.getPadding(out) : inner.getPadding(out); }
    public Insets getOpticalInsets() { return inner == null ? Insets.NONE : inner.getOpticalInsets(); }
    public void setHotspot(float x, float y) { if (inner != null) inner.setHotspot(x, y); }
    public void setHotspotBounds(int l, int t, int r, int b) { if (inner != null) inner.setHotspotBounds(l, t, r, b); }

    public void getHotspotBounds(Rect out) {
        if (inner != null) inner.getHotspotBounds(out);
        else out.set(getBounds());
    }

    public boolean setVisible(boolean visible, boolean restart) { return super.setVisible(visible, restart) | (inner != null && inner.setVisible(visible, restart)); }
    public void setAlpha(int alpha) { if (inner != null) inner.setAlpha(alpha); }
    public int getAlpha() { return inner == null ? 255 : inner.getAlpha(); }
    public void setColorFilter(ColorFilter filter) { if (inner != null) inner.setColorFilter(filter); }
    public ColorFilter getColorFilter() { return inner == null ? null : inner.getColorFilter(); }
    public void setTintList(ColorStateList tint) { if (inner != null) inner.setTintList(tint); }
    public void setTintMode(PorterDuff.Mode mode) { if (inner != null) inner.setTintMode(mode); }
    public boolean onLayoutDirectionChanged(int direction) { return inner != null && inner.setLayoutDirection(direction); }
    public int getOpacity() { return inner == null ? PixelFormat.TRANSPARENT : inner.getOpacity(); }
    public boolean isStateful() { return inner != null && inner.isStateful(); }
    public boolean hasFocusStateSpecified() { return inner != null && inner.hasFocusStateSpecified(); }

    protected boolean onStateChange(int[] state) {
        if (inner == null || !inner.isStateful() || !inner.setState(state)) return false;
        onBoundsChange(getBounds());
        return true;
    }

    public void jumpToCurrentState() { if (inner != null) inner.jumpToCurrentState(); }
    protected boolean onLevelChange(int level) { return inner != null && inner.setLevel(level); }
    protected void onBoundsChange(Rect bounds) { if (inner != null) inner.setBounds(bounds); }
    public int getIntrinsicWidth() { return inner == null ? -1 : inner.getIntrinsicWidth(); }
    public int getIntrinsicHeight() { return inner == null ? -1 : inner.getIntrinsicHeight(); }

    public void getOutline(Outline outline) {
        if (inner != null) inner.getOutline(outline);
        else super.getOutline(outline);
    }

    public Drawable mutate() {
        if (inner != null) inner.mutate();
        return super.mutate();
    }
}
