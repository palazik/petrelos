// SPDX-License-Identifier: GPL-3.0-or-later
package android.preference;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.res.TypedArray;
import android.os.Parcelable;
import android.text.TextUtils;
import android.util.AttributeSet;

@Deprecated
public class ListPreference extends DialogPreference {
    private static final int[] LOOK = {android.R.attr.entries, android.R.attr.entryValues, android.R.attr.summary};
    private CharSequence[] entries, values;
    private String value, summary;
    private int clicked;
    private boolean set;

    public ListPreference(Context context, AttributeSet attrs, int style, int otherStyle) {
        super(context, attrs, style, otherStyle);
        TypedArray look = context.obtainStyledAttributes(attrs, LOOK, style, otherStyle);
        entries = look.getTextArray(0);
        values = look.getTextArray(1);
        summary = look.getString(2);
        look.recycle();
    }

    public ListPreference(Context context, AttributeSet attrs, int style) { this(context, attrs, style, 0); }
    public ListPreference(Context context, AttributeSet attrs) { this(context, attrs, android.R.attr.dialogPreferenceStyle); }
    public ListPreference(Context context) { this(context, null); }

    public void setEntries(CharSequence[] entries) { this.entries = entries; }
    public void setEntries(int entries) { setEntries(getContext().getResources().getTextArray(entries)); }
    public CharSequence[] getEntries() { return entries; }
    public void setEntryValues(CharSequence[] values) { this.values = values; }
    public void setEntryValues(int values) { setEntryValues(getContext().getResources().getTextArray(values)); }
    public CharSequence[] getEntryValues() { return values; }

    public void setValue(String value) {
        boolean changed = !TextUtils.equals(this.value, value);
        if (!changed && set) return;
        this.value = value;
        set = true;
        persistString(value);
        if (changed) notifyChanged();
    }

    /** "%s" in it stands for what is chosen. */
    public CharSequence getSummary() {
        if (summary == null) return super.getSummary();
        CharSequence entry = getEntry();
        return String.format(summary, entry == null ? "" : entry);
    }

    public void setSummary(CharSequence summary) {
        super.setSummary(summary);
        this.summary = summary == null ? null : summary.toString();
    }

    public void setValueIndex(int index) { if (values != null) setValue(values[index].toString()); }
    public String getValue() { return value; }

    public CharSequence getEntry() {
        int index = findIndexOfValue(value);
        return index >= 0 && entries != null ? entries[index] : null;
    }

    public int findIndexOfValue(String value) {
        if (value != null && values != null) for (int i = values.length - 1; i >= 0; i--) if (values[i].toString().equals(value)) return i;
        return -1;
    }

    protected void onPrepareDialogBuilder(AlertDialog.Builder builder) {
        super.onPrepareDialogBuilder(builder);
        if (entries == null || values == null) throw new IllegalStateException("ListPreference requires an entries array and an entryValues array.");
        clicked = findIndexOfValue(value);
        builder.setSingleChoiceItems(entries, clicked, (dialog, which) -> {
            clicked = which;
            // One touch is enough, there is no button for it.
            onClick(dialog, DialogInterface.BUTTON_POSITIVE);
            dialog.dismiss();
        });
        builder.setPositiveButton(null, null);
    }

    protected void onDialogClosed(boolean positive) {
        super.onDialogClosed(positive);
        if (!positive || clicked < 0 || values == null) return;
        String value = values[clicked].toString();
        if (callChangeListener(value)) setValue(value);
    }

    protected Object onGetDefaultValue(TypedArray look, int index) { return look.getString(index); }
    protected void onSetInitialValue(boolean restore, Object value) { setValue(restore ? getPersistedString(this.value) : (String) value); }

    protected Parcelable onSaveInstanceState() {
        Parcelable state = super.onSaveInstanceState();
        return isPersistent() ? state : new Kept(state, getValue());
    }

    protected void onRestoreInstanceState(Parcelable state) {
        if (!(state instanceof Kept)) {
            super.onRestoreInstanceState(state);
            return;
        }
        super.onRestoreInstanceState(((Kept) state).getSuperState());
        setValue((String) ((Kept) state).value);
    }
}
