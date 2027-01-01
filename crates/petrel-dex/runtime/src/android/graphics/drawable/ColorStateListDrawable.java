// SPDX-License-Identifier: GPL-3.0-or-later
package android.graphics.drawable;

import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.PorterDuff;
import android.graphics.Rect;

public class ColorStateListDrawable extends Drawable implements Drawable.Callback {
    private ColorStateList colors;
    private final ColorDrawable shown = new ColorDrawable();
    private int alpha = -1;

    public ColorStateListDrawable() {
        this(ColorStateList.valueOf(0));
    }

    public ColorStateListDrawable(ColorStateList colors) {
        shown.setCallback(this);
        setColorStateList(colors);
    }

    Drawable copy(Resources res) {
        ColorStateListDrawable out = new ColorStateListDrawable(colors);
        out.alpha = alpha;
        out.update();
        return out;
    }

    private void update() {
        shown.setColor(colors.getColorForState(getState(), colors.getDefaultColor()));
        if (alpha >= 0) shown.setColor(shown.getColor() & 0xffffff | alpha << 24);
    }

    public ConstantState getConstantState() { return kept(); }
    public ColorStateList getColorStateList() { return colors; }

    public void setColorStateList(ColorStateList colors) {
        own();
        this.colors = colors;
        update();
        invalidateSelf();
    }

    public void draw(Canvas canvas) { shown.draw(canvas); }
    public int getAlpha() { return shown.getAlpha(); }
    public boolean isStateful() { return colors.isStateful(); }
    public Drawable getCurrent() { return shown; }

    public void setAlpha(int alpha) {
        own();
        this.alpha = alpha;
        update();
    }

    public void clearAlpha() { setAlpha(-1); }
    public void setTintList(ColorStateList tint) { shown.setTintList(tint); }
    public void setTintMode(PorterDuff.Mode mode) { shown.setTintMode(mode); }
    public ColorFilter getColorFilter() { return shown.getColorFilter(); }
    public void setColorFilter(ColorFilter filter) { shown.setColorFilter(filter); }
    public int getOpacity() { return shown.getOpacity(); }
    protected void onBoundsChange(Rect bounds) { shown.setBounds(bounds); }

    protected boolean onStateChange(int[] state) {
        int before = shown.getColor();
        boolean changed = shown.setState(state);
        update();
        return changed || before != shown.getColor();
    }

    public void invalidateDrawable(Drawable who) { invalidateSelf(); }
    public void scheduleDrawable(Drawable who, Runnable what, long when) { scheduleSelf(what, when); }
    public void unscheduleDrawable(Drawable who, Runnable what) { unscheduleSelf(what); }
}
