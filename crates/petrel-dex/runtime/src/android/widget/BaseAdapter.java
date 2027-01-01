// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.database.DataSetObservable;
import android.database.DataSetObserver;
import android.view.View;
import android.view.ViewGroup;

public abstract class BaseAdapter implements ListAdapter, SpinnerAdapter {
    private final DataSetObservable watchers = new DataSetObservable();
    private CharSequence[] options;

    public BaseAdapter() {}

    public boolean hasStableIds() { return false; }
    public void registerDataSetObserver(DataSetObserver observer) { watchers.registerObserver(observer); }
    public void unregisterDataSetObserver(DataSetObserver observer) { watchers.unregisterObserver(observer); }
    public void notifyDataSetChanged() { watchers.notifyChanged(); }
    public void notifyDataSetInvalidated() { watchers.notifyInvalidated(); }
    public boolean areAllItemsEnabled() { return true; }
    public boolean isEnabled(int position) { return true; }
    public View getDropDownView(int position, View convertView, ViewGroup parent) { return getView(position, convertView, parent); }
    public int getItemViewType(int position) { return 0; }
    public int getViewTypeCount() { return 1; }
    public boolean isEmpty() { return getCount() == 0; }
    public CharSequence[] getAutofillOptions() { return options; }
    public void setAutofillOptions(CharSequence... options) { this.options = options; }
}
