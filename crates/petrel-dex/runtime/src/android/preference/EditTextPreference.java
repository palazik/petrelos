// SPDX-License-Identifier: GPL-3.0-or-later
package android.preference;

import android.content.Context;
import android.content.res.TypedArray;
import android.os.Parcelable;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.EditText;

@Deprecated
public class EditTextPreference extends DialogPreference {
    private final EditText edit;
    private String text;
    private boolean set;

    public EditTextPreference(Context context, AttributeSet attrs, int style, int otherStyle) {
        super(context, attrs, style, otherStyle);
        // It takes what the XML says about the text field, such as its inputType.
        edit = new EditText(context, attrs);
        edit.setId(android.R.id.edit);
        edit.setEnabled(true);
    }

    public EditTextPreference(Context context, AttributeSet attrs, int style) { this(context, attrs, style, 0); }
    public EditTextPreference(Context context, AttributeSet attrs) { this(context, attrs, android.R.attr.editTextPreferenceStyle); }
    public EditTextPreference(Context context) { this(context, null); }

    public void setText(String text) {
        boolean changed = !TextUtils.equals(this.text, text);
        if (!changed && set) return;
        this.text = text;
        set = true;
        persistString(text);
        if (!changed) return;
        notifyDependencyChange(shouldDisableDependents());
        notifyChanged();
    }

    public String getText() { return text; }
    public EditText getEditText() { return edit; }
    boolean needInputMethod() { return true; }

    protected View onCreateDialogView() { return getDialogLayoutResource() == 0 ? Rows.dialog(getContext()) : super.onCreateDialogView(); }

    protected void onBindDialogView(View view) {
        super.onBindDialogView(view);
        edit.setText(getText());
        edit.setSelection(edit.length());
        ViewParent old = edit.getParent();
        if (old == view) return;
        if (old != null) ((ViewGroup) old).removeView(edit);
        onAddEditTextToDialogView(view, edit);
    }

    protected void onAddEditTextToDialogView(View view, EditText edit) {
        // Layouts of Android have a place with the name edittext_container, the others are a group themselves.
        int id = view.getResources().getIdentifier("edittext_container", "id", "android");
        View place = id == 0 ? null : view.findViewById(id);
        ((ViewGroup) (place instanceof ViewGroup ? place : view)).addView(edit, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    protected void onDialogClosed(boolean positive) {
        super.onDialogClosed(positive);
        if (!positive) return;
        String value = edit.getText().toString();
        if (callChangeListener(value)) setText(value);
    }

    protected Object onGetDefaultValue(TypedArray look, int index) { return look.getString(index); }
    protected void onSetInitialValue(boolean restore, Object value) { setText(restore ? getPersistedString(text) : (String) value); }
    public boolean shouldDisableDependents() { return TextUtils.isEmpty(text) || super.shouldDisableDependents(); }

    protected Parcelable onSaveInstanceState() {
        Parcelable state = super.onSaveInstanceState();
        return isPersistent() ? state : new Kept(state, getText());
    }

    protected void onRestoreInstanceState(Parcelable state) {
        if (!(state instanceof Kept)) {
            super.onRestoreInstanceState(state);
            return;
        }
        super.onRestoreInstanceState(((Kept) state).getSuperState());
        setText((String) ((Kept) state).value);
    }
}
