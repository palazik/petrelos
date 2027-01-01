// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

import android.content.Context;
import android.content.DialogInterface;
import android.os.Bundle;
import android.util.TypedValue;
import android.widget.TimePicker;

public class TimePickerDialog extends AlertDialog implements DialogInterface.OnClickListener, TimePicker.OnTimeChangedListener {
    private final TimePicker picker;
    private final OnTimeSetListener listener;

    public interface OnTimeSetListener {
        void onTimeSet(TimePicker view, int hour, int minute);
    }

    public TimePickerDialog(Context context, OnTimeSetListener listener, int hour, int minute, boolean is24) {
        this(context, 0, listener, hour, minute, is24);
    }

    public TimePickerDialog(Context context, int theme, OnTimeSetListener listener, int hour, int minute, boolean is24) {
        super(context, theme(context, theme));
        this.listener = listener;
        picker = new TimePicker(getContext());
        picker.setIs24HourView(is24);
        picker.setCurrentHour(hour);
        picker.setCurrentMinute(minute);
        picker.setOnTimeChangedListener(this);
        setView(picker);
        setButton(BUTTON_POSITIVE, "OK", this);
        setButton(BUTTON_NEGATIVE, "Cancel", this);
    }

    private static int theme(Context context, int theme) {
        if (theme != 0) return theme;
        TypedValue value = new TypedValue();
        return context.getTheme().resolveAttribute(android.R.attr.timePickerDialogTheme, value, true) ? value.resourceId : 0;
    }

    public void onTimeChanged(TimePicker view, int hour, int minute) {}

    public void onClick(DialogInterface dialog, int which) {
        if (which == BUTTON_NEGATIVE) {
            cancel();
        } else if (which == BUTTON_POSITIVE && listener != null) {
            picker.clearFocus();
            listener.onTimeSet(picker, picker.getCurrentHour(), picker.getCurrentMinute());
        }
    }

    public void updateTime(int hour, int minute) {
        picker.setCurrentHour(hour);
        picker.setCurrentMinute(minute);
    }

    public Bundle onSaveInstanceState() {
        Bundle out = super.onSaveInstanceState();
        out.putInt("hour", picker.getCurrentHour());
        out.putInt("minute", picker.getCurrentMinute());
        out.putBoolean("is24hour", picker.is24HourView());
        return out;
    }

    public void onRestoreInstanceState(Bundle saved) {
        super.onRestoreInstanceState(saved);
        picker.setIs24HourView(saved.getBoolean("is24hour"));
        updateTime(saved.getInt("hour"), saved.getInt("minute"));
    }
}
