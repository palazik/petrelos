// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.content.res.TypedArray;
import android.os.Parcel;
import android.os.Parcelable;
import android.text.format.DateFormat;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import java.text.DateFormatSymbols;
import java.util.Calendar;
import java.util.Locale;
import petrel.Looks;

public class TimePicker extends FrameLayout {
    public interface OnTimeChangedListener {
        void onTimeChanged(TimePicker view, int hourOfDay, int minute);
    }

    public static final int MODE_SPINNER = 1, MODE_CLOCK = 2;
    private static final int[] LOOK = {android.R.attr.timePickerMode};

    private final int mode, accent, plain;
    private final String[] halves = new DateFormatSymbols().getAmPmStrings();
    private int hour, minute;
    private boolean is24, setsMinutes, writes;
    private OnTimeChangedListener listener;
    private TextView hourText, minuteText, am, pm;
    private Dial dial;
    private NumberPicker hours, minutes, half;

    public TimePicker(Context context) { this(context, null); }
    public TimePicker(Context context, AttributeSet attrs) { this(context, attrs, android.R.attr.timePickerStyle); }
    public TimePicker(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0); }

    public TimePicker(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        TypedArray a = context.obtainStyledAttributes(attrs, LOOK, defStyleAttr, defStyleRes);
        mode = a.getInt(0, MODE_CLOCK) == MODE_SPINNER ? MODE_SPINNER : MODE_CLOCK;
        a.recycle();
        accent = Looks.accent(context);
        plain = Looks.color(context, android.R.attr.textColorPrimary, 0xff1d2024);
        is24 = DateFormat.is24HourFormat(context);
        Calendar now = Calendar.getInstance();
        hour = now.get(Calendar.HOUR_OF_DAY);
        minute = now.get(Calendar.MINUTE);
        if (mode == MODE_CLOCK) clock(context);
        else wheels(context);
        show();
    }

    private TextView text(Context context, float size) {
        TextView out = new TextView(context);
        out.setTextSize(size);
        out.setGravity(Gravity.CENTER);
        out.setTextColor(plain);
        out.setPadding(Looks.dp(6), Looks.dp(2), Looks.dp(6), Looks.dp(2));
        return out;
    }

    private void clock(Context context) {
        LinearLayout box = new LinearLayout(context), head = new LinearLayout(context), sides = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(Looks.dp(16), Looks.dp(12), Looks.dp(16), Looks.dp(8));
        head.setGravity(Gravity.CENTER);
        sides.setOrientation(LinearLayout.VERTICAL);
        hourText = text(context, 48);
        minuteText = text(context, 48);
        am = text(context, 15);
        pm = text(context, 15);
        am.setText(halves[0]);
        pm.setText(halves[1]);
        hourText.setOnClickListener(view -> part(false));
        minuteText.setOnClickListener(view -> part(true));
        am.setOnClickListener(view -> set(hour % 12, minute, true));
        pm.setOnClickListener(view -> set(hour % 12 + 12, minute, true));
        TextView between = text(context, 48);
        between.setText(":");
        sides.addView(am);
        sides.addView(pm);
        head.addView(hourText);
        head.addView(between);
        head.addView(minuteText);
        head.addView(sides);
        box.addView(head, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        dial = new Dial(context);
        dial.listener = (value, done) -> {
            if (setsMinutes) {
                set(hour, value, true);
            } else {
                set(is24 ? value : value % 12 + (hour >= 12 ? 12 : 0), minute, true);
                if (done) part(true);
            }
        };
        box.addView(dial, new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        addView(box, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
    }

    private void wheels(Context context) {
        LinearLayout box = new LinearLayout(context);
        box.setGravity(Gravity.CENTER);
        hours = new NumberPicker(context);
        minutes = new NumberPicker(context);
        half = new NumberPicker(context);
        minutes.setMaxValue(59);
        minutes.setFormatter(NumberPicker.getTwoDigitFormatter());
        half.setMaxValue(1);
        half.setDisplayedValues(halves);
        NumberPicker.OnValueChangeListener turned = (view, old, now) -> {
            if (writes) return;
            int h = hours.getValue();
            if (!is24) {
                // Past twelve the other half of the day begins.
                boolean over = view == hours && (old == 11 && now == 12 || old == 12 && now == 11);
                h = h % 12 + (half.getValue() == 1 != over ? 12 : 0);
            }
            set(h, minutes.getValue(), true);
        };
        hours.setOnValueChangedListener(turned);
        minutes.setOnValueChangedListener(turned);
        half.setOnValueChangedListener(turned);
        box.addView(hours);
        TextView between = text(context, 20);
        between.setText(":");
        box.addView(between);
        box.addView(minutes);
        box.addView(half);
        addView(box, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
    }

    private void part(boolean minutes) {
        setsMinutes = minutes;
        show();
    }

    private void set(int nextHour, int nextMinute, boolean tells) {
        nextHour = Math.max(0, Math.min(23, nextHour));
        nextMinute = Math.max(0, Math.min(59, nextMinute));
        boolean other = nextHour != hour || nextMinute != minute;
        hour = nextHour;
        minute = nextMinute;
        show();
        if (other && tells && listener != null) listener.onTimeChanged(this, hour, minute);
    }

    private void show() {
        int shown = is24 ? hour : hour % 12 == 0 ? 12 : hour % 12;
        if (mode == MODE_CLOCK) {
            hourText.setText(String.format(Locale.getDefault(), is24 ? "%02d" : "%d", shown));
            minuteText.setText(String.format(Locale.getDefault(), "%02d", minute));
            hourText.setTextColor(setsMinutes ? plain : accent);
            minuteText.setTextColor(setsMinutes ? accent : plain);
            ((View) am.getParent()).setVisibility(is24 ? GONE : VISIBLE);
            am.setTextColor(hour < 12 ? accent : plain);
            pm.setTextColor(hour < 12 ? plain : accent);
            dial.show(setsMinutes, is24, setsMinutes ? minute : is24 ? hour : hour % 12);
            return;
        }
        writes = true;
        if (hours.getMinValue() != (is24 ? 0 : 1)) hours.setMinValue(is24 ? 0 : 1);
        if (hours.getMaxValue() != (is24 ? 23 : 12)) hours.setMaxValue(is24 ? 23 : 12);
        hours.setFormatter(is24 ? NumberPicker.getTwoDigitFormatter() : null);
        if (hours.getValue() != shown) hours.setValue(shown);
        if (minutes.getValue() != minute) minutes.setValue(minute);
        if (half.getValue() != (hour < 12 ? 0 : 1)) half.setValue(hour < 12 ? 0 : 1);
        half.setVisibility(is24 ? GONE : VISIBLE);
        writes = false;
    }

    public int getMode() { return mode; }
    public void setHour(int hour) { set(hour, minute, true); }
    public int getHour() { return hour; }
    public void setMinute(int minute) { set(hour, minute, true); }
    public int getMinute() { return minute; }
    public void setCurrentHour(Integer currentHour) { setHour(currentHour); }
    public Integer getCurrentHour() { return hour; }
    public void setCurrentMinute(Integer currentMinute) { setMinute(currentMinute); }
    public Integer getCurrentMinute() { return minute; }

    public void setIs24HourView(Boolean is24HourView) {
        if (is24HourView == null || is24 == is24HourView) return;
        is24 = is24HourView;
        show();
    }

    public boolean is24HourView() { return is24; }
    public void setOnTimeChangedListener(OnTimeChangedListener onTimeChangedListener) { listener = onTimeChangedListener; }

    @Override public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        for (View one : new View[] {hourText, minuteText, am, pm, dial, hours, minutes, half}) if (one != null) one.setEnabled(enabled);
    }

    @Override public int getBaseline() { return -1; }
    public boolean validateInput() { return true; }
    public View getHourView() { return mode == MODE_CLOCK ? hourText : hours; }
    public View getMinuteView() { return mode == MODE_CLOCK ? minuteText : minutes; }
    public View getAmView() { return mode == MODE_CLOCK ? am : half; }
    public View getPmView() { return mode == MODE_CLOCK ? pm : half; }

    static class SavedState extends BaseSavedState {
        int hour, minute;
        boolean is24, setsMinutes;

        SavedState(Parcelable superState) { super(superState); }

        private SavedState(Parcel in) {
            super(in);
            hour = in.readInt();
            minute = in.readInt();
            is24 = in.readInt() != 0;
            setsMinutes = in.readInt() != 0;
        }

        @Override public void writeToParcel(Parcel out, int flags) {
            super.writeToParcel(out, flags);
            out.writeInt(hour);
            out.writeInt(minute);
            out.writeInt(is24 ? 1 : 0);
            out.writeInt(setsMinutes ? 1 : 0);
        }

        public static final Parcelable.Creator<SavedState> CREATOR = new Parcelable.Creator<SavedState>() {
            @Override public SavedState createFromParcel(Parcel in) { return new SavedState(in); }
            @Override public SavedState[] newArray(int size) { return new SavedState[size]; }
        };
    }

    @Override protected Parcelable onSaveInstanceState() {
        SavedState out = new SavedState(super.onSaveInstanceState());
        out.hour = hour;
        out.minute = minute;
        out.is24 = is24;
        out.setsMinutes = setsMinutes;
        return out;
    }

    @Override protected void onRestoreInstanceState(Parcelable state) {
        SavedState saved = (SavedState) state;
        super.onRestoreInstanceState(saved.getSuperState());
        is24 = saved.is24;
        setsMinutes = saved.setsMinutes;
        set(saved.hour, saved.minute, false);
    }

    @Override public CharSequence getAccessibilityClassName() { return "android.widget.TimePicker"; }
}
