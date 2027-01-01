// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;
import java.util.Locale;
import petrel.Looks;

/** A clock that a finger sets: hours on one or two rings, or minutes. */
final class Dial extends View {
    interface Listener {
        void set(int value, boolean done);
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final String[] outer = new String[12], inner = new String[12], minutes = new String[12];
    private final int ink, accent, back;
    private boolean twoRings, forMinutes;
    private int value;
    Listener listener;

    Dial(Context context) {
        super(context);
        ink = Looks.color(context, android.R.attr.textColorPrimary, 0xff1d2024);
        accent = Looks.accent(context);
        back = Looks.faint(Looks.color(context, android.R.attr.textColorSecondary, 0xff808080), 0.14f);
        paint.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < 12; i++) {
            outer[i] = String.format(Locale.getDefault(), "%d", i == 0 ? 12 : i);
            inner[i] = String.format(Locale.getDefault(), "%02d", i == 0 ? 0 : i + 12);
            minutes[i] = String.format(Locale.getDefault(), "%02d", i * 5);
        }
    }

    /** Hours are 0 to 23 with two rings, else 0 to 11. */
    void show(boolean forMinutes, boolean twoRings, int value) {
        this.forMinutes = forMinutes;
        this.twoRings = twoRings;
        this.value = value;
        invalidate();
    }

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int wide = resolveSize(Looks.dp(256), widthMeasureSpec), high = resolveSize(Looks.dp(256), heightMeasureSpec);
        setMeasuredDimension(wide, high);
    }

    private float size() { return Math.min(getWidth(), getHeight()) / 2f - Looks.dp(8); }

    /** The outer ring has 1 to 12, the inner one 13 to 23 and 0. */
    private boolean isInner(int hour) { return twoRings && (hour == 0 || hour > 12); }

    @Override protected void onDraw(Canvas canvas) {
        float x = getWidth() / 2f, y = getHeight() / 2f, r = size(), far = r - Looks.dp(22), close = far - Looks.dp(34);
        paint.setColor(back);
        canvas.drawCircle(x, y, r, paint);
        boolean in = !forMinutes && isInner(value);
        double turn = forMinutes ? value * Math.PI / 30 : value % 12 * Math.PI / 6;
        float length = in ? close : far, hx = x + (float) Math.sin(turn) * length, hy = y - (float) Math.cos(turn) * length;
        paint.setColor(accent);
        paint.setStrokeWidth(Looks.dp(2));
        canvas.drawLine(x, y, hx, hy, paint);
        canvas.drawCircle(x, y, Looks.dp(3), paint);
        canvas.drawCircle(hx, hy, Looks.dp(18), paint);
        ring(canvas, x, y, far, forMinutes ? minutes : outer, 16, forMinutes ? value % 5 == 0 ? value / 5 : -1 : in ? -1 : value % 12);
        if (!forMinutes && twoRings) ring(canvas, x, y, close, inner, 13, in ? value % 12 : -1);
    }

    private void ring(Canvas canvas, float x, float y, float r, String[] words, float size, int on) {
        paint.setTextSize(Looks.dp(size));
        float base = -(paint.ascent() + paint.descent()) / 2;
        for (int i = 0; i < 12; i++) {
            paint.setColor(i == on ? petrel.Host.dark() ? 0xff101113 : 0xffffffff : Looks.faint(ink, isEnabled() ? 1 : 0.4f));
            canvas.drawText(words[i], x + (float) Math.sin(i * Math.PI / 6) * r, y - (float) Math.cos(i * Math.PI / 6) * r + base, paint);
        }
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (!isEnabled()) return false;
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN && getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
        if (action != MotionEvent.ACTION_DOWN && action != MotionEvent.ACTION_MOVE && action != MotionEvent.ACTION_UP) return true;
        float dx = event.getX() - getWidth() / 2f, dy = event.getY() - getHeight() / 2f, away = (float) Math.hypot(dx, dy);
        if (away < Looks.dp(12)) return true;
        double turn = Math.atan2(dx, -dy);
        if (turn < 0) turn += 2 * Math.PI;
        int next;
        if (forMinutes) {
            next = (int) Math.round(turn * 30 / Math.PI) % 60;
            // A tap means one of the written numbers.
            if (action == MotionEvent.ACTION_DOWN) next = Math.round(next / 5f) * 5 % 60;
        } else {
            next = (int) Math.round(turn * 6 / Math.PI) % 12;
            if (twoRings) {
                boolean in = away < size() - Looks.dp(39);
                next = in ? next == 0 ? 0 : next + 12 : next == 0 ? 12 : next;
            }
        }
        boolean other = next != value;
        if (action == MotionEvent.ACTION_UP && forMinutes) {
            next = value;
            other = false;
        }
        value = next;
        if (other) {
            performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
            invalidate();
        }
        if (listener != null && (other || action == MotionEvent.ACTION_UP)) listener.set(next, action == MotionEvent.ACTION_UP);
        return true;
    }
}
