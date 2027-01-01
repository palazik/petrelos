// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.TypedArray;
import android.os.Parcel;
import android.os.Parcelable;
import android.text.format.DateFormat;
import android.text.format.DateUtils;
import android.util.AttributeSet;
import android.util.SparseArray;
import android.view.Gravity;
import java.util.Calendar;
import petrel.Looks;

public class DatePicker extends FrameLayout {
    public interface OnDateChangedListener {
        void onDateChanged(DatePicker view, int year, int monthOfYear, int dayOfMonth);
    }

    public static final int MODE_SPINNER = 1, MODE_CALENDAR = 2;
    private static final int[] LOOK = {android.R.attr.datePickerMode, android.R.attr.firstDayOfWeek, android.R.attr.minDate, android.R.attr.maxDate,
        android.R.attr.calendarViewShown, android.R.attr.spinnersShown, android.R.attr.startYear, android.R.attr.endYear};

    private final int mode;
    private final CalendarView calendar;
    private TextView yearText, dayText;
    private LinearLayout wheels;
    private NumberPicker year, month, day, years;
    private OnDateChangedListener listener;
    private int chosen, low = Month.days(1900, 0, 1), high = Month.days(2100, 11, 31);
    private boolean writes;

    public DatePicker(Context context) { this(context, null); }
    public DatePicker(Context context, AttributeSet attrs) { this(context, attrs, android.R.attr.datePickerStyle); }
    public DatePicker(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0); }

    public DatePicker(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK, defStyleAttr, defStyleRes);
        mode = a.getInt(0, MODE_CALENDAR) == MODE_SPINNER ? MODE_SPINNER : MODE_CALENDAR;
        calendar = new CalendarView(context);
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        if (mode == MODE_CALENDAR) head(context, box);
        else wheels(context, box);
        box.addView(calendar, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        addView(box, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        if (a.hasValue(1)) setFirstDayOfWeek(a.getInt(1, Calendar.SUNDAY));
        low = a.hasValue(2) ? CalendarView.day(a.getString(2), low) : a.hasValue(6) ? Month.days(a.getInt(6, 1900), 0, 1) : low;
        high = a.hasValue(3) ? CalendarView.day(a.getString(3), high) : a.hasValue(7) ? Month.days(a.getInt(7, 2100), 11, 31) : high;
        if (mode == MODE_SPINNER) {
            calendar.setVisibility(a.getBoolean(4, false) ? VISIBLE : GONE);
            wheels.setVisibility(a.getBoolean(5, true) ? VISIBLE : GONE);
        }
        a.recycle();
        calendar.setOnDateChangeListener((view, y, m, d) -> set(Month.days(y, m, d), true));
        chosen = Month.day(System.currentTimeMillis());
        limit();
    }

    /** The chosen day in large letters. A touch on the year shows a wheel of years. */
    private void head(Context context, LinearLayout box) {
        int accent = Looks.accent(context), plain = Looks.color(context, android.R.attr.textColorSecondary, 0xff808080);
        yearText = new TextView(context);
        yearText.setTextSize(15);
        yearText.setTextColor(plain);
        yearText.setPadding(Looks.dp(20), Looks.dp(12), Looks.dp(20), Looks.dp(2));
        yearText.setOnClickListener(view -> years(true));
        dayText = new TextView(context);
        dayText.setTextSize(26);
        dayText.setTextColor(accent);
        dayText.setPadding(Looks.dp(20), 0, Looks.dp(20), Looks.dp(8));
        dayText.setOnClickListener(view -> years(false));
        box.addView(yearText, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        box.addView(dayText, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        years = new NumberPicker(context);
        years.setVisibility(GONE);
        years.setOnValueChangedListener((view, old, now) -> set(at(now, getMonth(), getDayOfMonth()), true));
        box.addView(years, new LinearLayout.LayoutParams(Looks.dp(120), Looks.dp(260)));
    }

    private void years(boolean on) {
        years.setVisibility(on ? VISIBLE : GONE);
        calendar.setVisibility(on ? GONE : VISIBLE);
    }

    private void wheels(Context context, LinearLayout box) {
        wheels = new LinearLayout(context);
        wheels.setGravity(Gravity.CENTER);
        year = new NumberPicker(context);
        month = new NumberPicker(context);
        day = new NumberPicker(context);
        day.setFormatter(NumberPicker.getTwoDigitFormatter());
        NumberPicker.OnValueChangeListener turned = (view, old, now) -> {
            if (!writes) set(at(year.getValue(), month.getValue(), day.getValue()), true);
        };
        for (char part : DateFormat.getDateFormatOrder(context)) {
            NumberPicker one = part == 'd' ? day : part == 'M' || part == 'L' ? month : year;
            one.setOnValueChangedListener(turned);
            if (one.getParent() == null) wheels.addView(one);
        }
        box.addView(wheels, new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
    }

    /** The day, or the last of its month if that is shorter. */
    private static int at(int year, int month, int day) { return Math.min(Month.days(year, month, day), Month.days(year, month + 1, 1) - 1); }

    private void limit() {
        calendar.month.limits(low, high);
        chosen = Math.max(low, Math.min(high, chosen));
        show();
    }

    private void set(int next, boolean tells) {
        next = Math.max(low, Math.min(high, next));
        boolean other = next != chosen;
        chosen = next;
        show();
        if (other && tells && listener != null) listener.onDateChanged(this, getYear(), getMonth(), getDayOfMonth());
    }

    private void show() {
        if (calendar.month.chosen() != chosen) calendar.month.choose(chosen, false);
        int y = getYear(), m = getMonth(), d = getDayOfMonth();
        writes = true;
        if (mode == MODE_CALENDAR) {
            yearText.setText(String.valueOf(y));
            dayText.setText(DateUtils.formatDateTime(getContext(), Month.time(chosen), DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_WEEKDAY
                | DateUtils.FORMAT_ABBREV_ALL | DateUtils.FORMAT_NO_YEAR));
            range(years, year(low), year(high), y);
        } else {
            range(year, year(low), year(high), y);
            year.setWrapSelectorWheel(false);
            int from = y == year(low) ? Math.floorMod(Month.monthOf(low), 12) : 0, to = y == year(high) ? Math.floorMod(Month.monthOf(high), 12) : 11;
            if (month.getDisplayedValues() == null || month.getMinValue() != from || month.getMaxValue() != to) {
                String[] names = new String[to - from + 1];
                for (int i = from; i <= to; i++) names[i - from] = DateUtils.getMonthString(i, DateUtils.LENGTH_MEDIUM);
                month.setDisplayedValues(null);
                range(month, from, to, m);
                month.setDisplayedValues(names);
            } else {
                range(month, from, to, m);
            }
            int start = Month.days(y, m, 1), end = Month.days(y, m + 1, 1) - 1;
            range(day, Math.max(start, low) - start + 1, Math.min(end, high) - start + 1, d);
        }
        writes = false;
    }

    private static int year(int day) { return Math.floorDiv(Month.monthOf(day), 12); }

    private static void range(NumberPicker wheel, int from, int to, int value) {
        if (wheel.getMinValue() != from) wheel.setMinValue(from);
        if (wheel.getMaxValue() != to) wheel.setMaxValue(to);
        if (wheel.getValue() != value) wheel.setValue(value);
    }

    public int getMode() { return mode; }

    public void init(int year, int monthOfYear, int dayOfMonth, OnDateChangedListener onDateChangedListener) {
        listener = onDateChangedListener;
        set(Month.days(year, monthOfYear, dayOfMonth), false);
    }

    public void setOnDateChangedListener(OnDateChangedListener onDateChangedListener) { listener = onDateChangedListener; }
    public void updateDate(int year, int month, int dayOfMonth) { set(Month.days(year, month, dayOfMonth), true); }
    public int getYear() { return year(chosen); }
    public int getMonth() { return Math.floorMod(Month.monthOf(chosen), 12); }
    public int getDayOfMonth() { return chosen - Month.start(Month.monthOf(chosen)) + 1; }
    public long getMinDate() { return Month.time(low); }

    public void setMinDate(long minDate) {
        low = Month.day(minDate);
        limit();
    }

    public long getMaxDate() { return Month.time(high); }

    public void setMaxDate(long maxDate) {
        high = Month.day(maxDate);
        low = Math.min(low, high);
        limit();
    }

    @Override public void setEnabled(boolean enabled) {
        if (isEnabled() == enabled) return;
        super.setEnabled(enabled);
        if (calendar != null) calendar.setEnabled(enabled);
        for (NumberPicker one : new NumberPicker[] {year, month, day, years}) if (one != null) one.setEnabled(enabled);
        if (yearText != null) yearText.setEnabled(enabled);
        if (dayText != null) dayText.setEnabled(enabled);
    }

    @Override protected void onConfigurationChanged(Configuration newConfig) { super.onConfigurationChanged(newConfig); if (calendar != null) show(); }
    public void setFirstDayOfWeek(int firstDayOfWeek) { calendar.setFirstDayOfWeek(firstDayOfWeek); }
    public int getFirstDayOfWeek() { return calendar.getFirstDayOfWeek(); }
    public boolean getCalendarViewShown() { return mode == MODE_SPINNER && calendar.getVisibility() == VISIBLE; }

    public CalendarView getCalendarView() {
        if (mode == MODE_CALENDAR) throw new UnsupportedOperationException("Not supported by calendar-mode DatePicker");
        return calendar;
    }

    public void setCalendarViewShown(boolean shown) { if (mode == MODE_SPINNER) calendar.setVisibility(shown ? VISIBLE : GONE); }
    public boolean getSpinnersShown() { return wheels != null && wheels.isShown(); }
    public void setSpinnersShown(boolean shown) { if (wheels != null) wheels.setVisibility(shown ? VISIBLE : GONE); }
    @Override protected void dispatchRestoreInstanceState(SparseArray<Parcelable> container) { dispatchThawSelfOnly(container); }

    static class SavedState extends BaseSavedState {
        int first, second, third;

        SavedState(Parcelable superState) { super(superState); }

        private SavedState(Parcel in) {
            super(in);
            first = in.readInt();
            second = in.readInt();
            third = in.readInt();
        }

        @Override public void writeToParcel(Parcel out, int flags) {
            super.writeToParcel(out, flags);
            out.writeInt(first);
            out.writeInt(second);
            out.writeInt(third);
        }

        public static final Parcelable.Creator<SavedState> CREATOR = new Parcelable.Creator<SavedState>() {
            @Override public SavedState createFromParcel(Parcel in) { return new SavedState(in); }
            @Override public SavedState[] newArray(int size) { return new SavedState[size]; }
        };
    }

    @Override protected Parcelable onSaveInstanceState() {
        SavedState out = new SavedState(super.onSaveInstanceState());
        out.first = getYear();
        out.second = getMonth();
        out.third = getDayOfMonth();
        return out;
    }

    @Override protected void onRestoreInstanceState(Parcelable state) {
        SavedState saved = (SavedState) state;
        super.onRestoreInstanceState(saved.getSuperState());
        set(Month.days(saved.first, saved.second, saved.third), false);
    }

    @Override public CharSequence getAccessibilityClassName() { return "android.widget.DatePicker"; }
}
