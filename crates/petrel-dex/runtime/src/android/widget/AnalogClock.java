// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.graphics.BlendMode;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.util.AttributeSet;
import android.view.View;
import java.util.Calendar;
import java.util.TimeZone;
import petrel.Looks;
import petrel.Tint;

@Deprecated
public class AnalogClock extends View {
    private static final int[] LOOK = {android.R.attr.dial, android.R.attr.hand_hour, android.R.attr.hand_minute, android.R.attr.hand_second,
        android.R.attr.timeZone};
    private static final int DIAL = 0, HOUR = 1, MINUTE = 2, SECOND = 3;

    private final Drawable[] parts = new Drawable[4];
    private final Tint[] tints = {new Tint(), new Tint(), new Tint(), new Tint()};
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int ink, accent;
    private String zone;
    private Calendar time;
    private boolean runs;
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!runs) return;
            onTimeChanged();
            long part = parts[SECOND] != null ? 1000 : 5000;
            postDelayed(this, part - System.currentTimeMillis() % part + 1);
        }
    };

    public AnalogClock(Context context) { this(context, null); }
    public AnalogClock(Context context, AttributeSet attrs) { this(context, attrs, 0); }
    public AnalogClock(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0); }

    public AnalogClock(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK, defStyleAttr, defStyleRes);
        for (int i = 0; i < 4; i++) parts[i] = a.getDrawable(i);
        zone = a.getString(4);
        a.recycle();
        ink = Looks.color(context, android.R.attr.textColorPrimary, 0xff1d2024);
        accent = Looks.accent(context);
        paint.setStrokeCap(Paint.Cap.ROUND);
        calendar();
    }

    private void calendar() { time = zone != null ? Calendar.getInstance(TimeZone.getTimeZone(zone)) : Calendar.getInstance(); }

    private void part(int which, Icon icon) {
        parts[which] = tints[which].on(icon.loadDrawable(getContext()), this);
        if (which == DIAL) requestLayout();
        invalidate();
    }

    private void tint(int which, ColorStateList list) {
        tints[which].list = list;
        parts[which] = tints[which].on(parts[which], this);
        invalidate();
    }

    public void setDial(Icon icon) { part(DIAL, icon); }
    public void setDialTintList(ColorStateList tint) { tint(DIAL, tint); }
    public ColorStateList getDialTintList() { return tints[DIAL].list; }
    public void setHourHand(Icon icon) { part(HOUR, icon); }
    public void setHourHandTintList(ColorStateList tint) { tint(HOUR, tint); }
    public ColorStateList getHourHandTintList() { return tints[HOUR].list; }
    public void setMinuteHand(Icon icon) { part(MINUTE, icon); }
    public void setMinuteHandTintList(ColorStateList tint) { tint(MINUTE, tint); }
    public ColorStateList getMinuteHandTintList() { return tints[MINUTE].list; }
    public void setSecondHand(Icon icon) { part(SECOND, icon); }
    public void setSecondHandTintList(ColorStateList tint) { tint(SECOND, tint); }
    public ColorStateList getSecondHandTintList() { return tints[SECOND].list; }
    public void setDialTintBlendMode(BlendMode blendMode) { tints[DIAL].mode = Tint.old(blendMode); tint(DIAL, tints[DIAL].list); }
    public BlendMode getDialTintBlendMode() { return tints[DIAL].blend(); }
    public void setHourHandTintBlendMode(BlendMode blendMode) { tints[HOUR].mode = Tint.old(blendMode); tint(HOUR, tints[HOUR].list); }
    public BlendMode getHourHandTintBlendMode() { return tints[HOUR].blend(); }
    public void setMinuteHandTintBlendMode(BlendMode blendMode) { tints[MINUTE].mode = Tint.old(blendMode); tint(MINUTE, tints[MINUTE].list); }
    public BlendMode getMinuteHandTintBlendMode() { return tints[MINUTE].blend(); }
    public void setSecondHandTintBlendMode(BlendMode blendMode) { tints[SECOND].mode = Tint.old(blendMode); tint(SECOND, tints[SECOND].list); }
    public BlendMode getSecondHandTintBlendMode() { return tints[SECOND].blend(); }
    public String getTimeZone() { return zone; }

    public void setTimeZone(String timeZone) {
        zone = timeZone;
        calendar();
        onTimeChanged();
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        run(visibility == VISIBLE && isShown());
    }

    @Override protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        run(getWindowVisibility() == VISIBLE && isShown());
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        run(false);
    }

    private void run(boolean on) {
        if (on == runs) return;
        runs = on;
        removeCallbacks(tick);
        if (on) tick.run();
    }

    protected void onTimeChanged() {
        time.setTimeInMillis(System.currentTimeMillis());
        setContentDescription(android.text.format.DateFormat.getTimeFormat(getContext()).format(time.getTime()));
        invalidate();
    }

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int wide = parts[DIAL] != null ? parts[DIAL].getIntrinsicWidth() : Looks.dp(160), high = parts[DIAL] != null ? parts[DIAL].getIntrinsicHeight() : wide;
        setMeasuredDimension(resolveSizeAndState(Math.max(wide, getSuggestedMinimumWidth()), widthMeasureSpec, 0),
            resolveSizeAndState(Math.max(high, getSuggestedMinimumHeight()), heightMeasureSpec, 0));
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float seconds = time.get(Calendar.SECOND), minutes = time.get(Calendar.MINUTE) + seconds / 60, hours = time.get(Calendar.HOUR) + minutes / 60;
        float x = getWidth() / 2f, y = getHeight() / 2f, scale = 1, r = Math.min(x, y) - Looks.dp(4);
        Drawable dial = parts[DIAL];
        if (dial != null) scale = Math.min(1, Math.min(getWidth() / (float) Math.max(1, dial.getIntrinsicWidth()), getHeight() / (float) Math.max(1, dial.getIntrinsicHeight())));
        int saved = canvas.save();
        canvas.translate(x, y);
        canvas.scale(scale, scale);
        if (dial != null) {
            picture(canvas, dial);
        } else {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Looks.dp(2));
            paint.setColor(Looks.faint(ink, 0.4f));
            canvas.drawCircle(0, 0, r, paint);
            paint.setStyle(Paint.Style.FILL);
        }
        hand(canvas, parts[HOUR], hours * 30, r * 0.5f, 4, ink);
        hand(canvas, parts[MINUTE], minutes * 6, r * 0.75f, 3, ink);
        if (parts[SECOND] != null) hand(canvas, parts[SECOND], seconds * 6, r * 0.8f, 1, accent);
        canvas.restoreToCount(saved);
    }

    private void hand(Canvas canvas, Drawable d, float turn, float length, float thick, int color) {
        int saved = canvas.save();
        canvas.rotate(turn);
        if (d != null) {
            picture(canvas, d);
        } else {
            paint.setColor(color);
            paint.setStrokeWidth(Looks.dp(thick));
            canvas.drawLine(0, 0, 0, -length, paint);
        }
        canvas.restoreToCount(saved);
    }

    private static void picture(Canvas canvas, Drawable d) {
        int wide = d.getIntrinsicWidth() / 2, high = d.getIntrinsicHeight() / 2;
        d.setBounds(-wide, -high, wide, high);
        d.draw(canvas);
    }
}
