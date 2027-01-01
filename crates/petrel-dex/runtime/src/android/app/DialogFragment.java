// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

import android.content.Context;
import android.content.DialogInterface;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;

public class DialogFragment extends Fragment implements DialogInterface.OnCancelListener, DialogInterface.OnDismissListener {
    public static final int STYLE_NORMAL = 0, STYLE_NO_TITLE = 1, STYLE_NO_FRAME = 2, STYLE_NO_INPUT = 3;
    private static final String DIALOG = "android:savedDialogState", STYLE = "android:style", THEME = "android:theme", CANCELABLE = "android:cancelable",
        SHOWS = "android:showsDialog", ENTRY = "android:backStackId";

    private int style, theme, entry = -1;
    private boolean cancelable = true, shows = true, viewGone, dismissed = true, ownShow;
    private Dialog dialog;

    public DialogFragment() {}

    public void setStyle(int style, int theme) {
        this.style = style;
        if (style == STYLE_NO_FRAME || style == STYLE_NO_INPUT) this.theme = android.R.style.Theme_Panel;
        if (theme != 0) this.theme = theme;
    }

    public void show(FragmentManager manager, String tag) {
        dismissed = false;
        ownShow = true;
        manager.beginTransaction().add(this, tag).commit();
    }

    public void showAllowingStateLoss(FragmentManager manager, String tag) {
        dismissed = false;
        ownShow = true;
        manager.beginTransaction().add(this, tag).commitAllowingStateLoss();
    }

    public int show(FragmentTransaction transaction, String tag) {
        dismissed = false;
        ownShow = true;
        transaction.add(this, tag);
        viewGone = false;
        entry = transaction.commit();
        return entry;
    }

    public void dismiss() { end(false); }
    public void dismissAllowingStateLoss() { end(true); }

    private void end(boolean lossy) {
        if (dismissed) return;
        dismissed = true;
        ownShow = false;
        if (dialog != null) dialog.dismiss();
        viewGone = true;
        if (entry >= 0) {
            getFragmentManager().popBackStack(entry, FragmentManager.POP_BACK_STACK_INCLUSIVE);
            entry = -1;
            return;
        }
        FragmentManager manager = getFragmentManager();
        if (manager == null) return;
        FragmentTransaction change = manager.beginTransaction().remove(this);
        if (lossy) change.commitAllowingStateLoss();
        else change.commit();
    }

    public Dialog getDialog() { return dialog; }
    public int getTheme() { return theme; }

    public void setCancelable(boolean on) {
        cancelable = on;
        if (dialog != null) dialog.setCancelable(on);
    }

    public boolean isCancelable() { return cancelable; }
    public void setShowsDialog(boolean on) { shows = on; }
    public boolean getShowsDialog() { return shows; }

    public void onAttach(Context context) {
        super.onAttach(context);
        if (!ownShow) dismissed = false;
    }

    public void onDetach() {
        super.onDetach();
        if (!ownShow && !dismissed) dismissed = true;
    }

    public void onCreate(Bundle saved) {
        super.onCreate(saved);
        shows = container == 0;
        if (saved == null) return;
        style = saved.getInt(STYLE, STYLE_NORMAL);
        theme = saved.getInt(THEME, 0);
        cancelable = saved.getBoolean(CANCELABLE, true);
        shows = saved.getBoolean(SHOWS, shows);
        entry = saved.getInt(ENTRY, -1);
    }

    public LayoutInflater onGetLayoutInflater(Bundle saved) {
        if (!shows) return super.onGetLayoutInflater(saved);
        dialog = onCreateDialog(saved);
        if (style == STYLE_NO_INPUT) dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
        if (style != STYLE_NORMAL) dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        return super.onGetLayoutInflater(saved).cloneInContext(dialog.getContext());
    }

    public Dialog onCreateDialog(Bundle saved) { return new Dialog(getActivity(), getTheme()); }
    public void onCancel(DialogInterface dialog) {}
    public void onDismiss(DialogInterface dialog) { if (!viewGone) end(true); }

    public void onActivityCreated(Bundle saved) {
        super.onActivityCreated(saved);
        if (!shows) return;
        View view = getView();
        if (dialog == null) getLayoutInflater();
        if (view != null) {
            if (view.getParent() != null) throw new IllegalStateException("DialogFragment can not be attached to a container view");
            dialog.setContentView(view);
        }
        dialog.setOwnerActivity(getActivity());
        dialog.setCancelable(cancelable);
        dialog.setOnCancelListener(this);
        dialog.setOnDismissListener(this);
        Bundle state = saved == null ? null : saved.getBundle(DIALOG);
        if (state != null) dialog.onRestoreInstanceState(state);
    }

    public void onStart() {
        super.onStart();
        if (dialog == null) return;
        viewGone = false;
        dialog.show();
    }

    public void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (dialog != null) out.putBundle(DIALOG, dialog.onSaveInstanceState());
        if (style != STYLE_NORMAL) out.putInt(STYLE, style);
        if (theme != 0) out.putInt(THEME, theme);
        if (!cancelable) out.putBoolean(CANCELABLE, false);
        if (!shows) out.putBoolean(SHOWS, false);
        if (entry != -1) out.putInt(ENTRY, entry);
    }

    public void onStop() {
        super.onStop();
        if (dialog != null) dialog.hide();
    }

    public void onDestroyView() {
        super.onDestroyView();
        if (dialog == null) return;
        // The app need not know of it, for the fragment may come back.
        viewGone = true;
        dialog.dismiss();
        dialog = null;
    }
}
