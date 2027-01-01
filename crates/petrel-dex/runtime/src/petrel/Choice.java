// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;

/** A box with a tick, or a ring with a dot. It goes softly from off to on. */
final class Choice extends Drawable {
    private static final int TIME = 160;
    private final boolean round;
    private final int off, on;
    private final float density;
    private final int fixed;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path tick = new Path();
    private ColorStateList tint;
    private ColorFilter filter;
    private int alpha = 255;
    private boolean chosen, enabled = true;
    private float shown;
    private long begun;
    private final Runnable next = this::invalidateSelf;

    /** `fixed` is 1 if it is always on, -1 if it is always off, and 0 if its state says it. */
    Choice(boolean round, int off, int on, float density, int fixed) {
        this.round = round;
        this.off = off;
        this.on = on;
        this.density = density;
        this.fixed = fixed;
        chosen = fixed > 0;
        shown = chosen ? 1 : 0;
    }

    private final ConstantState state = new ConstantState() {
        public Drawable newDrawable() { return new Choice(round, off, on, density, fixed); }
        public int getChangingConfigurations() { return 0; }
    };

    public ConstantState getConstantState() { return state; }
    public boolean isStateful() { return true; }

    protected boolean onStateChange(int[] now) {
        boolean checked = false, able = now.length == 0;
        for (int one : now) {
            if (one == android.R.attr.state_checked) checked = true;
            else if (one == android.R.attr.state_enabled) able = true;
        }
        if (fixed != 0) checked = fixed > 0;
        boolean changed = checked != chosen || able != enabled || tint != null;
        if (checked != chosen) {
            chosen = checked;
            begun = getCallback() != null && isVisible() && !getBounds().isEmpty() ? SystemClock.uptimeMillis() : 0;
            if (begun == 0) shown = checked ? 1 : 0;
        }
        enabled = able;
        if (changed) invalidateSelf();
        return changed;
    }

    public void jumpToCurrentState() {
        begun = 0;
        shown = chosen ? 1 : 0;
        invalidateSelf();
    }

    private static int mix(int from, int to, float part) {
        int out = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            int a = from >>> shift & 255, b = to >>> shift & 255;
            out |= Math.round(a + (b - a) * part) << shift;
        }
        return out;
    }

    private void ink(int color) {
        paint.setColor(color);
        int there = paint.getAlpha() * alpha / 255;
        paint.setAlpha(enabled ? there : there * 2 / 5);
    }

    public void draw(Canvas canvas) {
        if (begun != 0) {
            float part = Math.min(1, (SystemClock.uptimeMillis() - begun) / (float) TIME);
            part = 1 - (1 - part) * (1 - part);
            shown = chosen ? part : 1 - part;
            if (part >= 1) begun = 0;
            else scheduleSelf(next, SystemClock.uptimeMillis() + 16);
        }
        Rect box = getBounds();
        float unit = Math.min(box.width(), box.height()) / 32f, x = box.exactCenterX(), y = box.exactCenterY(), half = 9 * unit;
        int line = tint != null ? tint.getColorForState(getState(), tint.getDefaultColor()) : mix(off, on, shown);
        paint.setColorFilter(filter);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.8f * unit);
        ink(line);
        if (round) {
            canvas.drawCircle(x, y, half, paint);
            if (shown <= 0) return;
            paint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(x, y, 4.8f * unit * shown, paint);
            return;
        }
        float corner = 5 * unit;
        canvas.drawRoundRect(x - half, y - half, x + half, y + half, corner, corner, paint);
        if (shown <= 0) return;
        ink(line & 0xffffff | Math.round((line >>> 24) * shown) << 24);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawRoundRect(x - half, y - half, x + half, y + half, corner, corner, paint);
        // The tick is light on a dark ground and dark on a light one.
        int light = (line >> 16 & 255) * 3 + (line >> 8 & 255) * 6 + (line & 255);
        ink(light > 1500 ? 0xff101113 : 0xffffffff);
        paint.setColorFilter(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2 * unit);
        tick.rewind();
        tick.moveTo(x - 4.2f * unit, y + 0.3f * unit);
        float first = Math.min(1, shown * 2.5f), second = Math.max(0, shown - 0.4f) / 0.6f;
        tick.lineTo(x + (-4.2f + 3 * first) * unit, y + (0.3f + 3 * first) * unit);
        if (second > 0) tick.lineTo(x + (-1.2f + 5.6f * second) * unit, y + (3.3f - 6.4f * second) * unit);
        canvas.drawPath(tick, paint);
    }

    public void setAlpha(int alpha) { this.alpha = alpha; invalidateSelf(); }
    public int getAlpha() { return alpha; }
    public void setColorFilter(ColorFilter filter) { this.filter = filter; invalidateSelf(); }
    public ColorFilter getColorFilter() { return filter; }
    public void setTintList(ColorStateList tint) { this.tint = tint; invalidateSelf(); }
    public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    public int getIntrinsicWidth() { return Math.round(32 * density); }
    public int getIntrinsicHeight() { return Math.round(32 * density); }
}
