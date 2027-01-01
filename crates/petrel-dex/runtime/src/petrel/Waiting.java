// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Animatable;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;

/** Something goes on, and nobody knows how long: a part of a ring that turns, or a part of a bar that goes along. */
final class Waiting extends Drawable implements Animatable, Runnable {
    private final boolean round;
    private final int color, size;
    private final float density;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private ColorStateList tint;
    private int alpha = 255;
    private boolean running;
    private long begun;

    Waiting(boolean round, int color, int size, float density) {
        this.round = round;
        this.color = color;
        this.size = size;
        this.density = density;
        paint.setStrokeCap(Paint.Cap.ROUND);
    }

    private final ConstantState state = new ConstantState() {
        public Drawable newDrawable() { return new Waiting(round, color, size, density); }
        public int getChangingConfigurations() { return 0; }
    };

    public ConstantState getConstantState() { return state; }

    public void draw(Canvas canvas) {
        Rect box = getBounds();
        long time = running ? SystemClock.uptimeMillis() - begun : 0;
        int ink = tint == null ? color : tint.getColorForState(getState(), tint.getDefaultColor());
        paint.setColor(ink);
        int there = paint.getAlpha() * alpha / 255;
        if (round) {
            float half = Math.min(box.width(), box.height()) / 2f, width = Math.max(1.5f * density, half * 0.16f), r = half - width;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(width);
            paint.setAlpha(there);
            float turn = time % 1100 * 360f / 1100, sweep = 90 + 150 * (float) (0.5 - 0.5 * Math.cos(time % 2200 * 2 * Math.PI / 2200));
            float x = box.exactCenterX(), y = box.exactCenterY();
            canvas.drawArc(x - r, y - r, x + r, y + r, turn - 90, sweep, false, paint);
            return;
        }
        float high = Math.min(box.height(), 4 * density), top = box.exactCenterY() - high / 2;
        paint.setStyle(Paint.Style.FILL);
        paint.setAlpha(there / 5);
        canvas.drawRoundRect(box.left, top, box.right, top + high, high / 2, high / 2, paint);
        paint.setAlpha(there);
        float part = time % 1500 / 1500f, soft = part * part * (3 - 2 * part), from = box.left + box.width() * (1.4f * soft - 0.4f);
        canvas.drawRoundRect(Math.max(box.left, from), top, Math.min(box.right, from + box.width() * 0.4f), top + high, high / 2, high / 2, paint);
    }

    public void start() {
        if (running) return;
        running = true;
        begun = SystemClock.uptimeMillis();
        run();
    }

    public void stop() {
        running = false;
        unscheduleSelf(this);
    }

    public boolean isRunning() { return running; }

    public void run() {
        if (!running) return;
        invalidateSelf();
        scheduleSelf(this, SystemClock.uptimeMillis() + 16);
    }

    public boolean setVisible(boolean visible, boolean restart) {
        boolean changed = super.setVisible(visible, restart);
        if (!visible) stop();
        return changed;
    }

    public void setAlpha(int alpha) { this.alpha = alpha; invalidateSelf(); }
    public int getAlpha() { return alpha; }
    public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); invalidateSelf(); }
    public void setTintList(ColorStateList tint) { this.tint = tint; invalidateSelf(); }
    public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    public int getIntrinsicWidth() { return round ? Math.round(size * density) : -1; }
    public int getIntrinsicHeight() { return Math.round((round ? size : 16) * density); }
}
