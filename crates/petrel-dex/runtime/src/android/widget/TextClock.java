// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.content.res.TypedArray;
import android.text.format.DateFormat;
import android.util.AttributeSet;
import android.view.View;
import java.util.Calendar;
import java.util.TimeZone;

public class TextClock extends TextView {
    public static final CharSequence DEFAULT_FORMAT_12_HOUR = "h:mm a", DEFAULT_FORMAT_24_HOUR = "H:mm";
    private static final int[] LOOK = {android.R.attr.format12Hour, android.R.attr.format24Hour, android.R.attr.timeZone};

    private CharSequence format12, format24, says12, says24, format, says;
    private String zone;
    private Calendar time;
    private boolean runs, stopped;
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            write();
            if (!runs || stopped) return;
            long now = System.currentTimeMillis(), part = DateFormat.hasSeconds(format) ? 1000 : 60000;
            // Not much longer than a few seconds, as somebody may set the clock.
            postDelayed(this, Math.min(5000, part - now % part) + 1);
        }
    };

    public TextClock(Context context) { this(context, null); }
    public TextClock(Context context, AttributeSet attrs) { this(context, attrs, 0); }
    public TextClock(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0); }

    public TextClock(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK, defStyleAttr, defStyleRes);
        format12 = a.getText(0);
        format24 = a.getText(1);
        zone = a.getString(2);
        a.recycle();
        calendar();
        choose();
    }

    private void calendar() { time = zone != null ? Calendar.getInstance(TimeZone.getTimeZone(zone)) : Calendar.getInstance(); }
    private static CharSequence first(CharSequence a, CharSequence b, CharSequence c) { return a != null ? a : b != null ? b : c; }

    private void choose() {
        boolean day = is24HourModeEnabled();
        format = day ? first(format24, format12, DEFAULT_FORMAT_24_HOUR) : first(format12, format24, DEFAULT_FORMAT_12_HOUR);
        says = day ? first(says24, says12, format) : first(says12, says24, format);
        if (runs) {
            removeCallbacks(tick);
            tick.run();
        } else {
            write();
        }
    }

    private void write() {
        time.setTimeInMillis(System.currentTimeMillis());
        CharSequence text = DateFormat.format(format, time);
        if (!android.text.TextUtils.equals(text, getText())) setText(text);
        setContentDescription(DateFormat.format(says, time));
    }

    public CharSequence getFormat12Hour() { return format12; }
    public void setFormat12Hour(CharSequence format) { format12 = format; choose(); }
    public void setContentDescriptionFormat12Hour(CharSequence format) { says12 = format; choose(); }
    public CharSequence getFormat24Hour() { return format24; }
    public void setFormat24Hour(CharSequence format) { format24 = format; choose(); }
    public void setContentDescriptionFormat24Hour(CharSequence format) { says24 = format; choose(); }
    public void setShowCurrentUserTime(boolean showCurrentUserTime) {}
    public void refreshTime() { write(); }
    public boolean is24HourModeEnabled() { return DateFormat.is24HourFormat(getContext()); }
    public String getTimeZone() { return zone; }

    public void setTimeZone(String timeZone) {
        zone = timeZone;
        calendar();
        write();
    }

    public CharSequence getFormat() { return format; }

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
        if (on) choose();
    }

    public void disableClockTick() { stopped = true; }
}
