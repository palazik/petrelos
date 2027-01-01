// SPDX-License-Identifier: GPL-3.0-or-later
package android.preference;

import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.os.Bundle;
import android.os.Parcelable;
import android.util.AttributeSet;
import android.view.View;
import android.widget.AdapterView;
import android.widget.LinearLayout;
import android.widget.ListAdapter;
import android.widget.ListView;
import android.widget.TextView;
import petrel.Looks;

@Deprecated
public final class PreferenceScreen extends PreferenceGroup implements AdapterView.OnItemClickListener, DialogInterface.OnDismissListener {
    private ListAdapter root;
    private Dialog dialog;
    private ListView list;

    public PreferenceScreen(Context context, AttributeSet attrs) { super(context, attrs, android.R.attr.preferenceScreenStyle); }

    public ListAdapter getRootAdapter() {
        if (root == null) root = onCreateRootAdapter();
        return root;
    }

    protected ListAdapter onCreateRootAdapter() { return new PreferenceGroupAdapter(this); }

    public void bind(ListView list) {
        list.setOnItemClickListener(this);
        list.setAdapter(getRootAdapter());
        onAttachedToActivity();
    }

    protected void onClick() {
        if (getIntent() != null || getFragment() != null || getPreferenceCount() == 0) return;
        show(null);
    }

    /** A screen inside of another opens above it. */
    private void show(Bundle state) {
        Context context = getContext();
        if (list != null) list.setAdapter(null);
        dialog = new Dialog(context, petrel.Host.dark() ? android.R.style.Theme_DeviceDefault_NoActionBar : android.R.style.Theme_DeviceDefault_Light_NoActionBar);
        LinearLayout all = new LinearLayout(context);
        all.setOrientation(LinearLayout.VERTICAL);
        all.setFitsSystemWindows(true);
        CharSequence title = getTitle();
        if (title != null && title.length() > 0) {
            TextView head = new TextView(context);
            head.setText(title);
            head.setTextSize(22);
            head.setTextColor(Looks.color(dialog.getContext(), android.R.attr.textColorPrimary, 0xff808080));
            head.setPaddingRelative(Looks.dp(20), Looks.dp(18), Looks.dp(20), Looks.dp(10));
            all.addView(head, -1, -2);
            dialog.setTitle(title);
        }
        list = new ListView(context);
        list.setId(android.R.id.list);
        list.setDivider(null);
        all.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
        bind(list);
        dialog.setContentView(all);
        dialog.setOnDismissListener(this);
        if (state != null) dialog.onRestoreInstanceState(state);
        getPreferenceManager().open(dialog);
        dialog.show();
    }

    public void onDismiss(DialogInterface which) {
        dialog = null;
        getPreferenceManager().closed(which);
    }

    public Dialog getDialog() { return dialog; }

    public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
        if (parent instanceof ListView) position -= ((ListView) parent).getHeaderViewsCount();
        Object item = getRootAdapter().getItem(position);
        if (item instanceof Preference) ((Preference) item).performClick(this);
    }

    protected boolean isOnSameScreenAsChildren() { return false; }

    protected Parcelable onSaveInstanceState() {
        Parcelable state = super.onSaveInstanceState();
        return dialog == null || !dialog.isShowing() ? state : new Kept(state, dialog.onSaveInstanceState());
    }

    protected void onRestoreInstanceState(Parcelable state) {
        if (!(state instanceof Kept)) {
            super.onRestoreInstanceState(state);
            return;
        }
        super.onRestoreInstanceState(((Kept) state).getSuperState());
        show((Bundle) ((Kept) state).value);
    }
}
