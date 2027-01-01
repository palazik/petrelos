// SPDX-License-Identifier: GPL-3.0-or-later
package android.preference;

import android.content.Context;
import android.content.res.TypedArray;
import android.os.Parcelable;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.View;
import android.widget.TextView;

@Deprecated
public abstract class TwoStatePreference extends Preference {
    private CharSequence on, off;
    private boolean checked, set, disableWhenOn;

    public TwoStatePreference(Context context, AttributeSet attrs, int style, int otherStyle) { super(context, attrs, style, otherStyle); }
    public TwoStatePreference(Context context, AttributeSet attrs, int style) { this(context, attrs, style, 0); }
    public TwoStatePreference(Context context, AttributeSet attrs) { this(context, attrs, 0); }
    public TwoStatePreference(Context context) { this(context, null); }

    /** The same three attributes for both kinds. */
    void read(TypedArray look) {
        on = look.getText(0);
        off = look.getText(1);
        disableWhenOn = look.getBoolean(2, false);
    }

    protected void onClick() {
        super.onClick();
        boolean next = !isChecked();
        if (callChangeListener(next)) setChecked(next);
    }

    public void setChecked(boolean checked) {
        boolean changed = checked != this.checked;
        if (!changed && set) return;
        this.checked = checked;
        set = true;
        persistBoolean(checked);
        if (!changed) return;
        notifyDependencyChange(shouldDisableDependents());
        notifyChanged();
    }

    public boolean isChecked() { return checked; }
    public boolean shouldDisableDependents() { return (disableWhenOn ? checked : !checked) || super.shouldDisableDependents(); }

    public void setSummaryOn(CharSequence text) {
        on = text;
        if (isChecked()) notifyChanged();
    }

    public void setSummaryOn(int text) { setSummaryOn(getContext().getString(text)); }
    public CharSequence getSummaryOn() { return on; }

    public void setSummaryOff(CharSequence text) {
        off = text;
        if (!isChecked()) notifyChanged();
    }

    public void setSummaryOff(int text) { setSummaryOff(getContext().getString(text)); }
    public CharSequence getSummaryOff() { return off; }
    public boolean getDisableDependentsState() { return disableWhenOn; }
    public void setDisableDependentsState(boolean on) { disableWhenOn = on; }
    protected Object onGetDefaultValue(TypedArray look, int index) { return look.getBoolean(index, false); }
    protected void onSetInitialValue(boolean restore, Object value) { setChecked(restore ? getPersistedBoolean(checked) : (Boolean) value); }

    void syncSummary(View view) {
        View out = view.findViewById(android.R.id.summary);
        if (!(out instanceof TextView)) return;
        CharSequence text = checked ? on : off;
        if (TextUtils.isEmpty(text)) text = getSummary();
        if (!TextUtils.isEmpty(text)) ((TextView) out).setText(text);
        out.setVisibility(TextUtils.isEmpty(text) ? View.GONE : View.VISIBLE);
    }

    protected Parcelable onSaveInstanceState() {
        Parcelable state = super.onSaveInstanceState();
        return isPersistent() ? state : new Kept(state, checked);
    }

    protected void onRestoreInstanceState(Parcelable state) {
        if (!(state instanceof Kept)) {
            super.onRestoreInstanceState(state);
            return;
        }
        super.onRestoreInstanceState(((Kept) state).getSuperState());
        setChecked((Boolean) ((Kept) state).value);
    }
}
