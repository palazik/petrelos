// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

public class CalendarView extends FrameLayout {
    public interface OnDateChangeListener {
        void onSelectedDayChange(CalendarView view, int year, int month, int dayOfMonth);
    }

    private static final int[] LOOK = {android.R.attr.firstDayOfWeek, android.R.attr.minDate, android.R.attr.maxDate, android.R.attr.showWeekNumber,
        android.R.attr.shownWeekCount, android.R.attr.selectedWeekBackgroundColor, android.R.attr.focusedMonthDateColor,
        android.R.attr.unfocusedMonthDateColor, android.R.attr.weekNumberColor, android.R.attr.weekSeparatorLineColor,
        android.R.attr.selectedDateVerticalBar, android.R.attr.weekDayTextAppearance, android.R.attr.dateTextAppearance};

    final Month month;
    private OnDateChangeListener listener;
    /** Values of the old look, with one list of weeks. They are only kept. */
    private int weeks, weekBack, other, weekInk, line, weekLetters, dayLetters;
    private Drawable bar;

    public CalendarView(Context context) { this(context, null); }
    public CalendarView(Context context, AttributeSet attrs) { this(context, attrs, android.R.attr.calendarViewStyle); }
    public CalendarView(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0); }

    public CalendarView(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        month = new Month(context);
        addView(month, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK, defStyleAttr, defStyleRes);
        if (a.hasValue(0)) setFirstDayOfWeek(a.getInt(0, Calendar.SUNDAY));
        int low = day(a.getString(1), month.low()), high = day(a.getString(2), month.high());
        month.limits(low, high);
        month.weeks = a.getBoolean(3, false);
        weeks = a.getInt(4, 6);
        weekBack = a.getColor(5, 0);
        month.ink = a.getColor(6, month.ink);
        other = a.getColor(7, 0);
        weekInk = a.getColor(8, 0);
        line = a.getColor(9, 0);
        bar = a.getDrawable(10);
        weekLetters = a.getResourceId(11, 0);
        dayLetters = a.getResourceId(12, 0);
        a.recycle();
        month.listener = day -> {
            int at = Month.monthOf(day);
            if (listener != null) listener.onSelectedDayChange(this, Math.floorDiv(at, 12), Math.floorMod(at, 12), day - Month.start(at) + 1);
        };
    }

    /** A date as XML writes it, such as 12/31/2030. */
    static int day(String text, int otherwise) {
        if (text == null || text.isEmpty()) return otherwise;
        try {
            return Month.day(new SimpleDateFormat("MM/dd/yyyy", Locale.US).parse(text).getTime());
        } catch (ParseException e) {
            return otherwise;
        }
    }

    public void setShownWeekCount(int count) { weeks = count; }
    public int getShownWeekCount() { return weeks; }
    public void setSelectedWeekBackgroundColor(int color) { weekBack = color; }
    public int getSelectedWeekBackgroundColor() { return weekBack; }
    public void setFocusedMonthDateColor(int color) { month.ink = color; month.invalidate(); }
    public int getFocusedMonthDateColor() { return month.ink; }
    public void setUnfocusedMonthDateColor(int color) { other = color; }
    public int getUnfocusedMonthDateColor() { return other; }
    public void setWeekNumberColor(int color) { weekInk = color; }
    public int getWeekNumberColor() { return weekInk; }
    public void setWeekSeparatorLineColor(int color) { line = color; }
    public int getWeekSeparatorLineColor() { return line; }
    public void setSelectedDateVerticalBar(int resourceId) { setSelectedDateVerticalBar(getContext().getDrawable(resourceId)); }
    public void setSelectedDateVerticalBar(Drawable drawable) { bar = drawable; }
    public Drawable getSelectedDateVerticalBar() { return bar; }
    public void setWeekDayTextAppearance(int resourceId) { weekLetters = resourceId; }
    public int getWeekDayTextAppearance() { return weekLetters; }
    public void setDateTextAppearance(int resourceId) { dayLetters = resourceId; }
    public int getDateTextAppearance() { return dayLetters; }
    public long getMinDate() { return Month.time(month.low()); }
    public void setMinDate(long minDate) { month.limits(Month.day(minDate), month.high()); }
    public long getMaxDate() { return Month.time(month.high()); }
    public void setMaxDate(long maxDate) { month.limits(Math.min(month.low(), Month.day(maxDate)), Month.day(maxDate)); }
    public void setShowWeekNumber(boolean showWeekNumber) { month.weeks = showWeekNumber; month.invalidate(); }
    public boolean getShowWeekNumber() { return month.weeks; }
    public int getFirstDayOfWeek() { return month.first() + 1; }
    public void setFirstDayOfWeek(int firstDayOfWeek) { month.first(firstDayOfWeek - 1); }
    public void setOnDateChangeListener(OnDateChangeListener listener) { this.listener = listener; }
    public long getDate() { return Month.time(month.chosen()); }
    public void setDate(long date) { setDate(date, false, false); }

    public void setDate(long date, boolean animate, boolean center) {
        int day = Month.day(date);
        if (day < month.low() || day > month.high()) throw new IllegalArgumentException("date must be between the values of getMinDate() and getMaxDate()");
        month.choose(day, animate);
    }

    public boolean getBoundsForDate(long date, Rect outBounds) {
        if (!month.bounds(Month.day(date), outBounds)) return false;
        outBounds.offset(month.getLeft(), month.getTop());
        return true;
    }

    @Override public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        if (month == null) return;
        month.setEnabled(enabled);
        month.invalidate();
    }

    @Override public CharSequence getAccessibilityClassName() { return "android.widget.CalendarView"; }
}
