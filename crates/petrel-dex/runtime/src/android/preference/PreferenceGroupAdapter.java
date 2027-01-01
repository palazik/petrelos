// SPDX-License-Identifier: GPL-3.0-or-later
package android.preference;

import android.os.Handler;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import java.util.ArrayList;
import java.util.List;

/** All rows of a screen in one list. */
class PreferenceGroupAdapter extends BaseAdapter implements Preference.Watcher {
    private final PreferenceGroup group;
    private final Handler handler = new Handler();
    private final Runnable sync = this::sync;
    private final List<String> kinds = new ArrayList<>();
    private List<Preference> rows = new ArrayList<>();
    private boolean counted;

    PreferenceGroupAdapter(PreferenceGroup group) {
        this.group = group;
        group.watcher = this;
        sync();
    }

    private void sync() {
        List<Preference> out = new ArrayList<>();
        add(out, group);
        rows = out;
        notifyDataSetChanged();
    }

    private static String kind(Preference one) { return one.getClass().getName() + "/" + one.getLayoutResource() + "/" + one.getWidgetLayoutResource(); }

    private void add(List<Preference> out, PreferenceGroup from) {
        from.sort();
        for (int i = 0; i < from.getPreferenceCount(); i++) {
            Preference one = from.getPreference(i);
            out.add(one);
            one.watcher = this;
            if (!counted && one.isRecycleEnabled() && !kinds.contains(kind(one))) kinds.add(kind(one));
            if (one instanceof PreferenceGroup && ((PreferenceGroup) one).isOnSameScreenAsChildren()) add(out, (PreferenceGroup) one);
        }
    }

    public int getCount() { return rows.size(); }
    public Preference getItem(int position) { return position < 0 || position >= rows.size() ? null : rows.get(position); }
    public long getItemId(int position) { return position < 0 || position >= rows.size() ? Long.MIN_VALUE : position; }
    public View getView(int position, View old, ViewGroup parent) { return getItem(position).getView(getItemViewType(position) == IGNORE_ITEM_VIEW_TYPE ? null : old, parent); }
    public boolean isEnabled(int position) { return position < 0 || position >= rows.size() || getItem(position).isSelectable() && getItem(position).isEnabled(); }
    public boolean areAllItemsEnabled() { return false; }
    public boolean hasStableIds() { return true; }

    public int getItemViewType(int position) {
        counted = true;
        Preference one = getItem(position);
        int out = one.isRecycleEnabled() ? kinds.indexOf(kind(one)) : -1;
        return out < 0 ? IGNORE_ITEM_VIEW_TYPE : out;
    }

    public int getViewTypeCount() {
        counted = true;
        return Math.max(1, kinds.size());
    }

    public void changed(Preference one) { notifyDataSetChanged(); }

    public void moved(Preference one) {
        handler.removeCallbacks(sync);
        handler.post(sync);
    }
}
