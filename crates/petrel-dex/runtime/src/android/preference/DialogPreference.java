// SPDX-License-Identifier: GPL-3.0-or-later
package android.preference;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.res.TypedArray;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Parcelable;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;

@Deprecated
public abstract class DialogPreference extends Preference implements DialogInterface.OnClickListener, DialogInterface.OnDismissListener, PreferenceManager.OnActivityDestroyListener {
    private static final int[] LOOK = {android.R.attr.dialogTitle, android.R.attr.dialogMessage, android.R.attr.dialogIcon, android.R.attr.positiveButtonText, android.R.attr.negativeButtonText, android.R.attr.dialogLayout};
    private CharSequence title, message, positive, negative;
    private Drawable icon;
    private int layout, pressed;
    private Dialog dialog;

    public DialogPreference(Context context, AttributeSet attrs, int style, int otherStyle) {
        super(context, attrs, style, otherStyle);
        TypedArray look = context.obtainStyledAttributes(attrs, LOOK, style, otherStyle);
        title = look.getString(0);
        if (title == null) title = getTitle();
        message = look.getString(1);
        icon = look.getDrawable(2);
        positive = look.getString(3);
        negative = look.getString(4);
        // Usually these come from the theme.
        if (positive == null) positive = context.getString(android.R.string.ok);
        if (negative == null) negative = context.getString(android.R.string.cancel);
        layout = look.getResourceId(5, 0);
        look.recycle();
    }

    public DialogPreference(Context context, AttributeSet attrs, int style) { this(context, attrs, style, 0); }
    public DialogPreference(Context context, AttributeSet attrs) { this(context, attrs, android.R.attr.dialogPreferenceStyle); }
    public DialogPreference(Context context) { this(context, null); }

    public void setDialogTitle(CharSequence title) { this.title = title; }
    public void setDialogTitle(int title) { setDialogTitle(getContext().getString(title)); }
    public CharSequence getDialogTitle() { return title; }
    public void setDialogMessage(CharSequence message) { this.message = message; }
    public void setDialogMessage(int message) { setDialogMessage(getContext().getString(message)); }
    public CharSequence getDialogMessage() { return message; }
    public void setDialogIcon(Drawable icon) { this.icon = icon; }
    public void setDialogIcon(int icon) { this.icon = icon == 0 ? null : getContext().getDrawable(icon); }
    public Drawable getDialogIcon() { return icon; }
    public void setPositiveButtonText(CharSequence text) { positive = text; }
    public void setPositiveButtonText(int text) { setPositiveButtonText(getContext().getString(text)); }
    public CharSequence getPositiveButtonText() { return positive; }
    public void setNegativeButtonText(CharSequence text) { negative = text; }
    public void setNegativeButtonText(int text) { setNegativeButtonText(getContext().getString(text)); }
    public CharSequence getNegativeButtonText() { return negative; }
    public void setDialogLayoutResource(int layout) { this.layout = layout; }
    public int getDialogLayoutResource() { return layout; }
    protected void onPrepareDialogBuilder(AlertDialog.Builder builder) {}
    protected void onClick() { if (dialog == null || !dialog.isShowing()) showDialog(null); }

    protected void showDialog(Bundle state) {
        Context context = getContext();
        pressed = DialogInterface.BUTTON_NEGATIVE;
        AlertDialog.Builder builder = new AlertDialog.Builder(context).setTitle(title).setIcon(icon).setPositiveButton(positive, this).setNegativeButton(negative, this);
        View inside = onCreateDialogView();
        if (inside != null) {
            onBindDialogView(inside);
            builder.setView(inside);
        } else {
            builder.setMessage(message);
        }
        onPrepareDialogBuilder(builder);
        if (getPreferenceManager() != null) getPreferenceManager().addDestroy(this);
        dialog = builder.create();
        if (state != null) dialog.onRestoreInstanceState(state);
        if (needInputMethod()) dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        dialog.setOnDismissListener(this);
        dialog.show();
    }

    boolean needInputMethod() { return false; }

    protected View onCreateDialogView() { return layout == 0 ? null : LayoutInflater.from(getContext()).inflate(layout, null); }

    protected void onBindDialogView(View view) {
        View text = view.findViewById(android.R.id.message);
        if (text == null) return;
        CharSequence message = getDialogMessage();
        boolean empty = TextUtils.isEmpty(message);
        if (!empty && text instanceof TextView) ((TextView) text).setText(message);
        text.setVisibility(empty ? View.GONE : View.VISIBLE);
    }

    public void onClick(DialogInterface dialog, int which) { pressed = which; }

    public void onDismiss(DialogInterface which) {
        if (getPreferenceManager() != null) getPreferenceManager().removeDestroy(this);
        dialog = null;
        onDialogClosed(pressed == DialogInterface.BUTTON_POSITIVE);
    }

    protected void onDialogClosed(boolean positive) {}
    public Dialog getDialog() { return dialog; }
    public void onActivityDestroy() { if (dialog != null && dialog.isShowing()) dialog.dismiss(); }

    protected Parcelable onSaveInstanceState() {
        Parcelable state = super.onSaveInstanceState();
        return dialog == null || !dialog.isShowing() ? state : new Open(state, dialog.onSaveInstanceState());
    }

    protected void onRestoreInstanceState(Parcelable state) {
        if (!(state instanceof Open)) {
            super.onRestoreInstanceState(state);
            return;
        }
        super.onRestoreInstanceState(((Open) state).getSuperState());
        showDialog(((Open) state).dialog);
    }

    private static final class Open extends BaseSavedState {
        final Bundle dialog;

        Open(Parcelable state, Bundle dialog) {
            super(state);
            this.dialog = dialog;
        }
    }
}
