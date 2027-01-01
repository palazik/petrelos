// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.text.format.DateUtils;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.AnimationUtils;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.Locale;
import petrel.Looks;

/** One month that can be pushed to the next. Days are counted from the first of January 1970. */
final class Month extends View {
    interface Listener {
        void chosen(int day);
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path arrow = new Path();
    private final int slop;
    private final String[] numbers = new String[32], letters = new String[7], titles = new String[3];
    private int titled = Integer.MIN_VALUE;
    int ink, soft, accent;
    boolean weeks;
    private int first = Calendar.getInstance().getFirstDayOfWeek() - 1;
    private int low = days(1900, 0, 1), high = days(2100, 11, 31), chosen, today;
    /** The month that is shown: twelve times the year and the month. */
    private int month;
    private float shift, from, downX, downY, lastX;
    private long since;
    private boolean drags, moves;
    private VelocityTracker speed;
    Listener listener;

    Month(Context context) {
        super(context);
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
        ink = Looks.color(context, android.R.attr.textColorPrimary, 0xff1d2024);
        soft = Looks.color(context, android.R.attr.textColorSecondary, 0xff5c6370);
        accent = Looks.accent(context);
        paint.setTextAlign(Paint.Align.CENTER);
        for (int i = 1; i < 32; i++) numbers[i] = String.format(Locale.getDefault(), "%d", i);
        for (int i = 0; i < 7; i++) letters[i] = DateUtils.getDayOfWeekString(i + 1, DateUtils.LENGTH_SHORTEST);
        today = day(System.currentTimeMillis());
        choose(today, false);
        setFocusable(true);
    }

    // ---- Days, months and years

    static int days(int year, int month, int day) {
        year += Math.floorDiv(month, 12);
        month = Math.floorMod(month, 12);
        int y = month < 2 ? year - 1 : year, era = Math.floorDiv(y, 400), ofEra = y - era * 400;
        int ofYear = (153 * (month < 2 ? month + 10 : month - 2) + 2) / 5 + day - 1;
        return era * 146097 + ofEra * 365 + ofEra / 4 - ofEra / 100 + ofYear - 719468;
    }

    static int day(long time) {
        Calendar at = Calendar.getInstance();
        at.setTimeInMillis(time);
        return days(at.get(Calendar.YEAR), at.get(Calendar.MONTH), at.get(Calendar.DAY_OF_MONTH));
    }

    static long time(int day) {
        int month = monthOf(day);
        return new GregorianCalendar(Math.floorDiv(month, 12), Math.floorMod(month, 12), day - start(month) + 1).getTimeInMillis();
    }

    static int start(int month) { return days(Math.floorDiv(month, 12), Math.floorMod(month, 12), 1); }

    static int monthOf(int day) {
        int month = (int) Math.floor((day + 719468) / 30.436875) - 1;
        while (start(month + 1) <= day) month++;
        while (start(month) > day) month--;
        return month;
    }

    private static int weekday(int day) { return Math.floorMod(day + 4, 7); }

    // ---- What is shown

    int chosen() { return chosen; }
    int shown() { return month; }
    int low() { return low; }
    int high() { return high; }
    int first() { return first; }

    void first(int day) {
        first = day;
        invalidate();
    }

    void limits(int low, int high) {
        this.low = low;
        this.high = Math.max(low, high);
        if (chosen < low) choose(low, false);
        if (chosen > this.high) choose(this.high, false);
        invalidate();
    }

    void choose(int day, boolean slowly) {
        chosen = Math.max(low, Math.min(high, day));
        show(monthOf(chosen), slowly);
    }

    void show(int next, boolean slowly) {
        next = Math.max(monthOf(low), Math.min(monthOf(high), next));
        if (slowly && getWidth() > 0 && next != month) {
            slide(shift + (next > month ? getWidth() : -getWidth()));
        } else if (!slowly) {
            shift = 0;
            moves = false;
        }
        month = next;
        invalidate();
    }

    private void slide(float start) {
        from = shift = start;
        since = AnimationUtils.currentAnimationTimeMillis();
        moves = true;
        postInvalidateOnAnimation();
    }

    // ---- Size and drawing

    private int line() { return (getHeight() - Looks.dp(44)) / 7; }

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int wide = resolveSize(Looks.dp(300), widthMeasureSpec);
        setMeasuredDimension(wide, resolveSize(Looks.dp(44) + 7 * Math.min(Looks.dp(40), Math.max(Looks.dp(28), wide / 7)), heightMeasureSpec));
    }

    @Override protected void onDraw(Canvas canvas) {
        if (moves) {
            float t = Math.min(1, Math.max(0, (AnimationUtils.currentAnimationTimeMillis() - since) / 250f)), rest = 1 - t;
            shift = from * rest * rest * rest;
            if (t < 1) postInvalidateOnAnimation();
            else moves = false;
        }
        int wide = getWidth();
        if (titled != month) {
            for (int i = 0; i < 3; i++) {
                int one = month + i - 1;
                titles[i] = DateUtils.getMonthString(Math.floorMod(one, 12), DateUtils.LENGTH_LONG) + " " + Math.floorDiv(one, 12);
            }
            titled = month;
        }
        int saved = canvas.save();
        canvas.clipRect(0, 0, wide, getHeight());
        page(canvas, month, titles[1], shift);
        if (shift > 0 && shift < wide) page(canvas, month - 1, titles[0], shift - wide);
        if (shift < 0 && shift > -wide) page(canvas, month + 1, titles[2], shift + wide);
        canvas.restoreToCount(saved);
        arrow(canvas, Looks.dp(24), -1, month > monthOf(low));
        arrow(canvas, wide - Looks.dp(24), 1, month < monthOf(high));
    }

    private void arrow(Canvas canvas, float x, int way, boolean on) {
        float size = Looks.dp(5), y = Looks.dp(22);
        arrow.rewind();
        arrow.moveTo(x - way * size / 2, y - size);
        arrow.lineTo(x + way * size / 2, y);
        arrow.lineTo(x - way * size / 2, y + size);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Looks.dp(2));
        paint.setColor(on ? ink : Looks.faint(soft, 0.3f));
        canvas.drawPath(arrow, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void page(Canvas canvas, int month, String title, float x) {
        int line = line(), start = start(month), count = start(month + 1) - start, before = Math.floorMod(weekday(start) - first, 7);
        float side = weeks ? Looks.dp(28) : 0, cell = (getWidth() - side) / 7f, y = Looks.dp(44) + line / 2f;
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextSize(Looks.dp(16));
        paint.setColor(ink);
        canvas.drawText(title, x + getWidth() / 2f, Looks.dp(22) + middle(), paint);
        paint.setTypeface(Typeface.DEFAULT);
        paint.setTextSize(Looks.dp(12));
        paint.setColor(soft);
        for (int i = 0; i < 7; i++) canvas.drawText(letters[(first + i) % 7], x + side + cell * (i + 0.5f), y + middle(), paint);
        if (weeks) {
            for (int i = 0; i * 7 < before + count; i++) canvas.drawText(week(start - before + i * 7), x + side / 2, y + line * (i + 1) + middle(), paint);
        }
        paint.setTextSize(Looks.dp(14));
        float round = Math.min(cell, line) * 0.46f, base = middle();
        for (int i = 0; i < count; i++) {
            int day = start + i, at = before + i;
            float cx = x + side + cell * (at % 7 + 0.5f), cy = y + line * (at / 7 + 1);
            if (day == chosen) {
                paint.setColor(accent);
                canvas.drawCircle(cx, cy, round, paint);
                paint.setColor(petrel.Host.dark() ? 0xff101113 : 0xffffffff);
            } else {
                paint.setColor(day < low || day > high || !isEnabled() ? Looks.faint(soft, 0.4f) : day == today ? accent : ink);
            }
            canvas.drawText(numbers[i + 1], cx, cy + base, paint);
        }
    }

    private String week(int day) {
        // The week belongs to the year that its Thursday is in.
        int thursday = day + Math.floorMod(4 - weekday(day), 7), year = Math.floorDiv(monthOf(thursday), 12);
        return String.valueOf((thursday - days(year, 0, 1)) / 7 + 1);
    }

    private float middle() { return -(paint.ascent() + paint.descent()) / 2; }

    boolean bounds(int day, Rect out) {
        if (monthOf(day) != month) return false;
        int line = line(), start = start(month), at = Math.floorMod(weekday(start) - first, 7) + day - start;
        float side = weeks ? Looks.dp(28) : 0, cell = (getWidth() - side) / 7f;
        int top = Looks.dp(44) + line * (at / 7 + 1);
        out.set((int) (side + cell * (at % 7)), top, (int) (side + cell * (at % 7 + 1)), top + line);
        return true;
    }

    // ---- The finger

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (!isEnabled()) return false;
        if (speed == null) speed = VelocityTracker.obtain();
        float x = event.getX(), y = event.getY();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                speed.clear();
                downX = lastX = x;
                downY = y;
                drags = moves && Math.abs(shift) > slop;
                moves = false;
                break;
            case MotionEvent.ACTION_MOVE:
                if (!drags && Math.abs(x - downX) > slop && Math.abs(x - downX) > Math.abs(y - downY)) {
                    drags = true;
                    lastX = x;
                    if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                }
                if (!drags) break;
                boolean end = shift + x - lastX > 0 ? month <= monthOf(low) : month >= monthOf(high);
                shift = end ? 0 : Math.max(-getWidth(), Math.min(getWidth(), shift + x - lastX));
                lastX = x;
                invalidate();
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (!drags) {
                    if (shift != 0) slide(shift);
                    if (event.getActionMasked() == MotionEvent.ACTION_UP && Math.abs(x - downX) <= slop && Math.abs(y - downY) <= slop) tap(x, y);
                    break;
                }
                drags = false;
                speed.addMovement(event);
                speed.computeCurrentVelocity(1000);
                float way = speed.getXVelocity(), fast = Looks.dp(300);
                int by = shift > 0 && (way > fast || way > -fast && shift > getWidth() / 3f) ? -1
                    : shift < 0 && (way < -fast || way < fast && -shift > getWidth() / 3f) ? 1 : 0;
                month += by;
                slide(shift + by * getWidth());
                return true;
            default:
        }
        speed.addMovement(event);
        return true;
    }

    private void tap(float x, float y) {
        if (y < Looks.dp(44)) {
            if (x < Looks.dp(56)) show(month - 1, true);
            else if (x > getWidth() - Looks.dp(56)) show(month + 1, true);
            return;
        }
        float side = weeks ? Looks.dp(28) : 0, cell = (getWidth() - side) / 7f;
        int row = (int) ((y - Looks.dp(44)) / line()) - 1, start = start(month);
        if (row < 0 || x < side) return;
        int day = start - Math.floorMod(weekday(start) - first, 7) + row * 7 + Math.min(6, (int) ((x - side) / cell));
        if (day < start || day >= start(month + 1) || day < low || day > high) return;
        boolean other = day != chosen;
        chosen = day;
        invalidate();
        playSoundEffect(android.view.SoundEffectConstants.CLICK);
        if (other && listener != null) listener.chosen(day);
    }
}
