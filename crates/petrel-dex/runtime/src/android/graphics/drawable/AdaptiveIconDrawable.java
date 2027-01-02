// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.drawable;

import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Outline;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Region;
import android.util.AttributeSet;
import java.io.IOException;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/** The picture of an app: a front and a back that are larger than what is seen of them, cut to our round shape. */
public class AdaptiveIconDrawable extends Drawable implements Drawable.Callback {
    public static final float MASK_SIZE = 100;
    private static final int[] ITEM = {android.R.attr.drawable};
    /** How far the layers go over each side, and how round the corners are: as parts of what is seen. */
    private static final float EXTRA = 0.25f, ROUND = 0.26f;

    private final Path mask = new Path();
    private final Rect large = new Rect();
    private Drawable back, front, single;
    private ConstantState[] seen = new ConstantState[3];
    private ColorFilter filter;
    private int alpha = 255;

    AdaptiveIconDrawable() {}

    public AdaptiveIconDrawable(Drawable back, Drawable front) {
        this(back, front, null);
    }

    public AdaptiveIconDrawable(Drawable back, Drawable front, Drawable single) {
        this.back = back;
        this.front = front;
        this.single = single;
        if (back != null) back.setCallback(this);
        if (front != null) front.setCallback(this);
    }

    Drawable copy(Resources res) {
        if (back != null && back.getConstantState() == null || front != null && front.getConstantState() == null) return null;
        AdaptiveIconDrawable out = new AdaptiveIconDrawable(another(back, res), another(front, res), another(single, res));
        out.filter = filter;
        out.alpha = alpha;
        return out;
    }

    public ConstantState getConstantState() {
        Drawable[] all = {back, front, single};
        for (int i = 0; i < 3; i++) {
            ConstantState now = all[i] == null ? null : all[i].getConstantState();
            if (now != seen[i]) own();
            seen[i] = now;
        }
        return kept();
    }

    public void inflate(Resources res, XmlPullParser parser, AttributeSet set, Resources.Theme theme) throws XmlPullParserException, IOException {
        super.inflate(res, parser, set, theme);
        for (int depth = parser.getDepth() + 1; inner(parser, depth); ) {
            String name = parser.getName();
            boolean isBack = name.equals("background"), isFront = name.equals("foreground");
            if (!isBack && !isFront && !name.equals("monochrome")) continue;
            TypedArray a = obtainAttributes(res, theme, set, ITEM);
            Drawable one = a.hasValue(0) ? a.getDrawable(0) : null;
            a.recycle();
            if (one == null) one = child(res, parser, set, theme, name);
            if (isBack) back = one;
            else if (isFront) front = one;
            else single = one;
            if (isBack || isFront) one.setCallback(this);
        }
    }

    public static float getExtraInsetFraction() { return EXTRA; }
    public static float getExtraInsetPercentage() { return EXTRA; }

    public Path getIconMask() { return mask; }
    public Drawable getForeground() { return front; }
    public Drawable getBackground() { return back; }
    public Drawable getMonochrome() { return single; }

    protected void onBoundsChange(Rect b) {
        int x = (int) (b.width() * EXTRA), y = (int) (b.height() * EXTRA);
        large.set(b.left - x, b.top - y, b.right + x, b.bottom + y);
        if (back != null) back.setBounds(large);
        if (front != null) front.setBounds(large);
        mask.rewind();
        mask.addRoundRect(new RectF(b), b.width() * ROUND, b.height() * ROUND, Path.Direction.CW);
    }

    /** Without the shape, for somebody who cuts it out. */
    public void petrelDraw(Canvas canvas) {
        if (back != null) back.draw(canvas);
        if (front != null) front.draw(canvas);
    }

    public void draw(Canvas canvas) {
        canvas.save();
        canvas.clipPath(mask);
        petrelDraw(canvas);
        canvas.restore();
    }

    public void getOutline(Outline outline) { outline.setRoundRect(getBounds(), getBounds().width() * ROUND); }

    public Region getSafeZone() {
        Rect b = getBounds();
        Path circle = new Path();
        circle.addCircle(b.exactCenterX(), b.exactCenterY(), b.width() * 0.458f, Path.Direction.CW);
        Region out = new Region();
        out.setPath(circle, new Region(b));
        return out;
    }

    public int getSourceDrawableResId() { return 0; }
    public void invalidateDrawable(Drawable who) { invalidateSelf(); }
    public void scheduleDrawable(Drawable who, Runnable what, long when) { scheduleSelf(what, when); }
    public void unscheduleDrawable(Drawable who, Runnable what) { unscheduleSelf(what); }

    public boolean setVisible(boolean visible, boolean restart) {
        boolean changed = super.setVisible(visible, restart);
        if (back != null) back.setVisible(visible, restart);
        if (front != null) front.setVisible(visible, restart);
        return changed;
    }

    public void setAlpha(int alpha) {
        own();
        this.alpha = alpha;
        if (back != null) back.setAlpha(alpha);
        if (front != null) front.setAlpha(alpha);
    }

    public int getAlpha() { return alpha; }

    public void setColorFilter(ColorFilter filter) {
        own();
        this.filter = filter;
        if (back != null) back.setColorFilter(filter);
        if (front != null) front.setColorFilter(filter);
    }

    public ColorFilter getColorFilter() { return filter; }

    public void setTintList(ColorStateList tint) {
        if (back != null) back.setTintList(tint);
        if (front != null) front.setTintList(tint);
    }

    public void setTintMode(PorterDuff.Mode mode) {
        if (back != null) back.setTintMode(mode);
        if (front != null) front.setTintMode(mode);
    }

    public void setOpacity(int opacity) {}
    public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    public void setAutoMirrored(boolean on) { if (front != null) front.setAutoMirrored(on); }
    public boolean isAutoMirrored() { return front != null && front.isAutoMirrored(); }
    public boolean isStateful() { return back != null && back.isStateful() || front != null && front.isStateful(); }

    protected boolean onStateChange(int[] state) {
        boolean changed = back != null && back.isStateful() && back.setState(state);
        return front != null && front.isStateful() && front.setState(state) || changed;
    }

    protected boolean onLevelChange(int level) { return back != null && back.setLevel(level) | (front != null && front.setLevel(level)); }

    private static int whole(Drawable a, Drawable b, boolean across) {
        int x = a == null ? -1 : across ? a.getIntrinsicWidth() : a.getIntrinsicHeight(), y = b == null ? -1 : across ? b.getIntrinsicWidth() : b.getIntrinsicHeight();
        int most = Math.max(x, y);
        return most < 0 ? -1 : (int) (most / (1 + 2 * EXTRA));
    }

    public int getIntrinsicWidth() { return whole(back, front, true); }
    public int getIntrinsicHeight() { return whole(back, front, false); }
}
