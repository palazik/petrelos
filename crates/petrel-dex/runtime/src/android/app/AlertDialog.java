// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

import android.content.Context;
import android.content.DialogInterface;
import android.database.Cursor;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Message;
import android.util.TypedValue;
import android.view.ContextThemeWrapper;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ListAdapter;
import android.widget.ListView;
import android.widget.SimpleCursorAdapter;
import petrel.Panel;

public class AlertDialog extends Dialog implements DialogInterface {
    public static final int THEME_TRADITIONAL = 1, THEME_HOLO_DARK = 2, THEME_HOLO_LIGHT = 3, THEME_DEVICE_DEFAULT_DARK = 4, THEME_DEVICE_DEFAULT_LIGHT = 5;

    private final Panel panel = new Panel(getContext(), this, getWindow());

    protected AlertDialog(Context context) {
        this(context, 0);
    }

    protected AlertDialog(Context context, boolean cancelable, OnCancelListener listener) {
        this(context, 0);
        setCancelable(cancelable);
        setOnCancelListener(listener);
    }

    protected AlertDialog(Context context, int theme) {
        super(context, theme(context, theme));
    }

    private static int theme(Context context, int theme) {
        switch (theme) {
            case THEME_TRADITIONAL: return android.R.style.Theme_Dialog;
            case THEME_HOLO_DARK: return android.R.style.Theme_Holo_Dialog;
            case THEME_HOLO_LIGHT: return android.R.style.Theme_Holo_Light_Dialog;
            case THEME_DEVICE_DEFAULT_DARK: return android.R.style.Theme_DeviceDefault_Dialog_Alert;
            case THEME_DEVICE_DEFAULT_LIGHT: return android.R.style.Theme_DeviceDefault_Light_Dialog_Alert;
        }
        if (theme != 0) return theme;
        TypedValue value = new TypedValue();
        context.getTheme().resolveAttribute(android.R.attr.alertDialogTheme, value, true);
        return value.resourceId;
    }

    public Button getButton(int which) { return panel.button(which); }
    public ListView getListView() { return panel.list; }

    public void setTitle(CharSequence title) {
        super.setTitle(title);
        panel.title(title);
    }

    public void setCustomTitle(View view) { panel.titleView = view; }
    public void setMessage(CharSequence message) { panel.message(message); }

    public void setView(View view) {
        panel.view = view;
        panel.layout = 0;
        panel.spaced = false;
    }

    public void setView(View view, int left, int top, int right, int bottom) {
        setView(view);
        panel.spaced = true;
        panel.left = left;
        panel.top = top;
        panel.right = right;
        panel.bottom = bottom;
    }

    public void setButton(int which, CharSequence label, Message message) { panel.button(which, label, null, message, null); }
    public void setButton(int which, CharSequence label, OnClickListener listener) { panel.button(which, label, listener, null, null); }
    public void setButton(int which, CharSequence label, Drawable icon, OnClickListener listener) { panel.button(which, label, listener, null, icon); }
    public void setButton(CharSequence label, Message message) { setButton(BUTTON_POSITIVE, label, message); }
    public void setButton2(CharSequence label, Message message) { setButton(BUTTON_NEGATIVE, label, message); }
    public void setButton3(CharSequence label, Message message) { setButton(BUTTON_NEUTRAL, label, message); }
    public void setButton(CharSequence label, OnClickListener listener) { setButton(BUTTON_POSITIVE, label, listener); }
    public void setButton2(CharSequence label, OnClickListener listener) { setButton(BUTTON_NEGATIVE, label, listener); }
    public void setButton3(CharSequence label, OnClickListener listener) { setButton(BUTTON_NEUTRAL, label, listener); }
    public void setIcon(int id) { setIcon(id == 0 ? null : getContext().getDrawable(id)); }
    public void setIcon(Drawable icon) { panel.icon(icon); }

    public void setIconAttribute(int attribute) {
        TypedValue value = new TypedValue();
        getContext().getTheme().resolveAttribute(attribute, value, true);
        setIcon(value.resourceId);
    }

    public void setInverseBackgroundForced(boolean on) {}

    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        panel.install();
    }

    public boolean onKeyDown(int code, KeyEvent event) { return super.onKeyDown(code, event); }
    public boolean onKeyUp(int code, KeyEvent event) { return super.onKeyUp(code, event); }

    public static class Builder {
        private final Context context;
        private final int theme;
        private CharSequence title, message;
        private int iconId, layout, checked = -1, left, top, right, bottom;
        private final CharSequence[] labels = new CharSequence[3];
        private final Drawable[] icons = new Drawable[3];
        private final OnClickListener[] clicks = new OnClickListener[3];
        private Drawable icon;
        private View titleView, view;
        private boolean cancelable = true, single, multiple, spaced;
        private CharSequence[] items;
        private boolean[] chosen;
        private ListAdapter adapter;
        private Cursor cursor;
        private String labelColumn, checkedColumn;
        private OnClickListener listener;
        private OnMultiChoiceClickListener multipleListener;
        private OnCancelListener cancel;
        private OnDismissListener dismiss;
        private OnKeyListener keys;
        private AdapterView.OnItemSelectedListener selected;

        public Builder(Context context) {
            this(context, 0);
        }

        public Builder(Context context, int theme) {
            this.theme = AlertDialog.theme(context, theme);
            this.context = new ContextThemeWrapper(context, this.theme);
        }

        public Context getContext() { return context; }
        public Builder setTitle(int id) { return setTitle(context.getText(id)); }
        public Builder setTitle(CharSequence title) { this.title = title; return this; }
        public Builder setCustomTitle(View view) { titleView = view; return this; }
        public Builder setMessage(int id) { return setMessage(context.getText(id)); }
        public Builder setMessage(CharSequence message) { this.message = message; return this; }
        public Builder setIcon(int id) { iconId = id; return this; }
        public Builder setIcon(Drawable icon) { this.icon = icon; return this; }

        public Builder setIconAttribute(int attribute) {
            TypedValue value = new TypedValue();
            context.getTheme().resolveAttribute(attribute, value, true);
            return setIcon(value.resourceId);
        }

        private Builder button(int at, CharSequence label, OnClickListener listener) {
            labels[at] = label;
            clicks[at] = listener;
            return this;
        }

        public Builder setPositiveButton(int id, OnClickListener listener) { return button(0, context.getText(id), listener); }
        public Builder setPositiveButton(CharSequence label, OnClickListener listener) { return button(0, label, listener); }
        public Builder setNegativeButton(int id, OnClickListener listener) { return button(1, context.getText(id), listener); }
        public Builder setNegativeButton(CharSequence label, OnClickListener listener) { return button(1, label, listener); }
        public Builder setNeutralButton(int id, OnClickListener listener) { return button(2, context.getText(id), listener); }
        public Builder setNeutralButton(CharSequence label, OnClickListener listener) { return button(2, label, listener); }
        public Builder setPositiveButtonIcon(Drawable icon) { icons[0] = icon; return this; }
        public Builder setNegativeButtonIcon(Drawable icon) { icons[1] = icon; return this; }
        public Builder setNeutralButtonIcon(Drawable icon) { icons[2] = icon; return this; }
        public Builder setCancelable(boolean on) { cancelable = on; return this; }
        public Builder setOnCancelListener(OnCancelListener listener) { cancel = listener; return this; }
        public Builder setOnDismissListener(OnDismissListener listener) { dismiss = listener; return this; }
        public Builder setOnKeyListener(OnKeyListener listener) { keys = listener; return this; }
        public Builder setItems(int id, OnClickListener listener) { return setItems(context.getResources().getTextArray(id), listener); }

        public Builder setItems(CharSequence[] items, OnClickListener listener) {
            this.items = items;
            this.listener = listener;
            return this;
        }

        public Builder setAdapter(ListAdapter adapter, OnClickListener listener) {
            this.adapter = adapter;
            this.listener = listener;
            return this;
        }

        public Builder setCursor(Cursor cursor, OnClickListener listener, String label) {
            this.cursor = cursor;
            this.listener = listener;
            labelColumn = label;
            return this;
        }

        public Builder setMultiChoiceItems(int id, boolean[] chosen, OnMultiChoiceClickListener listener) { return setMultiChoiceItems(context.getResources().getTextArray(id), chosen, listener); }

        public Builder setMultiChoiceItems(CharSequence[] items, boolean[] chosen, OnMultiChoiceClickListener listener) {
            this.items = items;
            this.chosen = chosen;
            multipleListener = listener;
            multiple = true;
            return this;
        }

        public Builder setMultiChoiceItems(Cursor cursor, String checkedColumn, String label, OnMultiChoiceClickListener listener) {
            this.cursor = cursor;
            this.checkedColumn = checkedColumn;
            labelColumn = label;
            multipleListener = listener;
            multiple = true;
            return this;
        }

        public Builder setSingleChoiceItems(int id, int checked, OnClickListener listener) { return setSingleChoiceItems(context.getResources().getTextArray(id), checked, listener); }

        public Builder setSingleChoiceItems(CharSequence[] items, int checked, OnClickListener listener) {
            this.checked = checked;
            single = true;
            return setItems(items, listener);
        }

        public Builder setSingleChoiceItems(Cursor cursor, int checked, String label, OnClickListener listener) {
            this.checked = checked;
            single = true;
            return setCursor(cursor, listener, label);
        }

        public Builder setSingleChoiceItems(ListAdapter adapter, int checked, OnClickListener listener) {
            this.checked = checked;
            single = true;
            return setAdapter(adapter, listener);
        }

        public Builder setOnItemSelectedListener(AdapterView.OnItemSelectedListener listener) { selected = listener; return this; }
        public Builder setView(int layout) { this.layout = layout; view = null; spaced = false; return this; }
        public Builder setView(View view) { this.view = view; layout = 0; spaced = false; return this; }

        public Builder setView(View view, int left, int top, int right, int bottom) {
            setView(view);
            spaced = true;
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
            return this;
        }

        public Builder setInverseBackgroundForced(boolean on) { return this; }
        public Builder setRecycleOnMeasureEnabled(boolean on) { return this; }

        public AlertDialog create() {
            AlertDialog dialog = new AlertDialog(context, theme);
            Panel panel = dialog.panel;
            if (title != null) dialog.setTitle(title);
            panel.titleView = titleView;
            if (icon != null) dialog.setIcon(icon);
            else if (iconId != 0) dialog.setIcon(iconId);
            if (message != null) dialog.setMessage(message);
            for (int i = 0; i < 3; i++) if (labels[i] != null || icons[i] != null) panel.button(-i - 1, labels[i], clicks[i], null, icons[i]);
            if (items != null || adapter != null || cursor != null) list(dialog, panel);
            if (view != null && spaced) dialog.setView(view, left, top, right, bottom);
            else if (view != null) dialog.setView(view);
            panel.layout = layout;
            dialog.setCancelable(cancelable);
            if (cancelable) dialog.setCanceledOnTouchOutside(true);
            dialog.setOnCancelListener(cancel);
            dialog.setOnDismissListener(dismiss);
            if (keys != null) dialog.setOnKeyListener(keys);
            return dialog;
        }

        private void list(AlertDialog dialog, Panel panel) {
            ListView list = new ListView(context);
            list.setId(android.R.id.list);
            list.setDivider(null);
            int row = multiple ? android.R.layout.simple_list_item_multiple_choice : single ? android.R.layout.simple_list_item_single_choice : android.R.layout.simple_list_item_1;
            ListAdapter shown = adapter;
            if (cursor != null) {
                shown = new SimpleCursorAdapter(context, row, cursor, new String[] {labelColumn}, new int[] {android.R.id.text1}, 0) {
                    public void bindView(View view, Context context, Cursor cursor) {
                        super.bindView(view, context, cursor);
                        if (checkedColumn != null) list.setItemChecked(cursor.getPosition(), cursor.getInt(cursor.getColumnIndexOrThrow(checkedColumn)) == 1);
                    }
                };
            } else if (shown == null) {
                shown = new ArrayAdapter<CharSequence>(context, row, android.R.id.text1, items) {
                    public boolean hasStableIds() { return true; }
                    public long getItemId(int position) { return position; }

                    public View getView(int position, View old, ViewGroup parent) {
                        if (chosen != null && chosen[position]) list.setItemChecked(position, true);
                        return super.getView(position, old, parent);
                    }
                };
            }
            panel.adapter = shown;
            panel.checked = checked;
            panel.list = list;
            if (single) list.setChoiceMode(ListView.CHOICE_MODE_SINGLE);
            else if (multiple) list.setChoiceMode(ListView.CHOICE_MODE_MULTIPLE);
            if (multipleListener != null) {
                list.setOnItemClickListener((parent, view, position, id) -> {
                    if (chosen != null) chosen[position] = list.isItemChecked(position);
                    multipleListener.onClick(dialog, position, list.isItemChecked(position));
                });
            } else if (listener != null) {
                list.setOnItemClickListener((parent, view, position, id) -> {
                    listener.onClick(dialog, position);
                    if (!single) dialog.dismiss();
                });
            }
            if (selected != null) list.setOnItemSelectedListener(selected);
        }

        public AlertDialog show() {
            AlertDialog dialog = create();
            dialog.show();
            return dialog;
        }
    }
}
