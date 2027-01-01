// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

import android.content.Context;
import android.content.DialogInterface;
import android.os.Bundle;
import android.util.TypedValue;
import android.widget.DatePicker;
import java.util.Calendar;

public class DatePickerDialog extends AlertDialog implements DialogInterface.OnClickListener, DatePicker.OnDateChangedListener {
    private final DatePicker picker;
    private OnDateSetListener listener;

    public interface OnDateSetListener {
        void onDateSet(DatePicker view, int year, int month, int day);
    }

    public DatePickerDialog(Context context) {
        this(context, 0);
    }

    public DatePickerDialog(Context context, int theme) {
        this(context, theme, null, Calendar.getInstance());
    }

    private DatePickerDialog(Context context, int theme, OnDateSetListener listener, Calendar now) {
        this(context, theme, listener, now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH));
    }

    public DatePickerDialog(Context context, OnDateSetListener listener, int year, int month, int day) {
        this(context, 0, listener, year, month, day);
    }

    public DatePickerDialog(Context context, int theme, OnDateSetListener listener, int year, int month, int day) {
        super(context, theme(context, theme));
        this.listener = listener;
        picker = new DatePicker(getContext());
        picker.init(year, month, day, this);
        setView(picker);
        setButton(BUTTON_POSITIVE, "OK", this);
        setButton(BUTTON_NEGATIVE, "Cancel", this);
    }

    static int theme(Context context, int theme) {
        if (theme != 0) return theme;
        TypedValue value = new TypedValue();
        return context.getTheme().resolveAttribute(android.R.attr.datePickerDialogTheme, value, true) ? value.resourceId : 0;
    }

    public void onDateChanged(DatePicker view, int year, int month, int day) { picker.init(year, month, day, this); }
    public void setOnDateSetListener(OnDateSetListener listener) { this.listener = listener; }

    public void onClick(DialogInterface dialog, int which) {
        if (which == BUTTON_NEGATIVE) {
            cancel();
        } else if (which == BUTTON_POSITIVE && listener != null) {
            picker.clearFocus();
            listener.onDateSet(picker, picker.getYear(), picker.getMonth(), picker.getDayOfMonth());
        }
    }

    public DatePicker getDatePicker() { return picker; }
    public void updateDate(int year, int month, int day) { picker.updateDate(year, month, day); }

    public Bundle onSaveInstanceState() {
        Bundle out = super.onSaveInstanceState();
        out.putInt("year", picker.getYear());
        out.putInt("month", picker.getMonth());
        out.putInt("day", picker.getDayOfMonth());
        return out;
    }

    public void onRestoreInstanceState(Bundle saved) {
        super.onRestoreInstanceState(saved);
        picker.init(saved.getInt("year"), saved.getInt("month"), saved.getInt("day"), this);
    }
}
