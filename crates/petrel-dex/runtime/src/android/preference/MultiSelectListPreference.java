// SPDX-License-Identifier: GPL-3.0-or-later
package android.preference;

import android.app.AlertDialog;
import android.content.Context;
import android.content.res.TypedArray;
import android.os.Parcelable;
import android.util.AttributeSet;
import java.util.HashSet;
import java.util.Set;

@Deprecated
public class MultiSelectListPreference extends DialogPreference {
    private static final int[] LOOK = {android.R.attr.entries, android.R.attr.entryValues};
    private CharSequence[] entries, entryValues;
    private final Set<String> values = new HashSet<>(), next = new HashSet<>();
    private boolean changed;

    public MultiSelectListPreference(Context context, AttributeSet attrs, int style, int otherStyle) {
        super(context, attrs, style, otherStyle);
        TypedArray look = context.obtainStyledAttributes(attrs, LOOK, style, otherStyle);
        entries = look.getTextArray(0);
        entryValues = look.getTextArray(1);
        look.recycle();
    }

    public MultiSelectListPreference(Context context, AttributeSet attrs, int style) { this(context, attrs, style, 0); }
    public MultiSelectListPreference(Context context, AttributeSet attrs) { this(context, attrs, android.R.attr.dialogPreferenceStyle); }
    public MultiSelectListPreference(Context context) { this(context, null); }

    public void setEntries(CharSequence[] entries) { this.entries = entries; }
    public void setEntries(int entries) { setEntries(getContext().getResources().getTextArray(entries)); }
    public CharSequence[] getEntries() { return entries; }
    public void setEntryValues(CharSequence[] values) { entryValues = values; }
    public void setEntryValues(int values) { setEntryValues(getContext().getResources().getTextArray(values)); }
    public CharSequence[] getEntryValues() { return entryValues; }

    public void setValues(Set<String> values) {
        Set<String> copy = new HashSet<>(values);
        this.values.clear();
        this.values.addAll(copy);
        persistStringSet(copy);
    }

    public Set<String> getValues() { return values; }

    public int findIndexOfValue(String value) {
        if (value != null && entryValues != null) for (int i = entryValues.length - 1; i >= 0; i--) if (entryValues[i].toString().equals(value)) return i;
        return -1;
    }

    protected void onPrepareDialogBuilder(AlertDialog.Builder builder) {
        super.onPrepareDialogBuilder(builder);
        if (entries == null || entryValues == null) throw new IllegalStateException("MultiSelectListPreference requires an entries array and an entryValues array.");
        boolean[] checked = new boolean[entryValues.length];
        for (int i = 0; i < checked.length; i++) checked[i] = values.contains(entryValues[i].toString());
        builder.setMultiChoiceItems(entries, checked, (dialog, which, on) -> changed |= on ? next.add(entryValues[which].toString()) : next.remove(entryValues[which].toString()));
        next.clear();
        next.addAll(values);
    }

    protected void onDialogClosed(boolean positive) {
        super.onDialogClosed(positive);
        if (positive && changed) {
            Set<String> chosen = new HashSet<>(next);
            if (callChangeListener(chosen)) setValues(chosen);
        }
        changed = false;
    }

    protected Object onGetDefaultValue(TypedArray look, int index) {
        Set<String> out = new HashSet<>();
        for (CharSequence one : look.getTextArray(index)) out.add(one.toString());
        return out;
    }

    protected void onSetInitialValue(boolean restore, Object value) { setValues(restore ? getPersistedStringSet(values) : (Set<String>) value); }

    protected Parcelable onSaveInstanceState() {
        Parcelable state = super.onSaveInstanceState();
        return isPersistent() ? state : new Kept(state, new HashSet<>(values));
    }

    protected void onRestoreInstanceState(Parcelable state) {
        if (!(state instanceof Kept)) {
            super.onRestoreInstanceState(state);
            return;
        }
        super.onRestoreInstanceState(((Kept) state).getSuperState());
        setValues((Set<String>) ((Kept) state).value);
    }
}
