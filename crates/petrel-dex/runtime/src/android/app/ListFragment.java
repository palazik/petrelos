// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ListAdapter;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;

public class ListFragment extends Fragment {
    private ListAdapter adapter;
    private ListView list;
    private View empty, progress, holder;
    private TextView emptyText;
    private CharSequence emptyWords;
    private boolean shown = true;

    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle saved) {
        FrameLayout out = new FrameLayout(getActivity()), inside = new FrameLayout(getActivity());
        progress = new ProgressBar(getActivity());
        progress.setVisibility(View.GONE);
        out.addView(progress, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        emptyText = new TextView(getActivity());
        emptyText.setGravity(Gravity.CENTER);
        inside.addView(emptyText, new FrameLayout.LayoutParams(-1, -1));
        ListView own = new ListView(getActivity());
        own.setId(android.R.id.list);
        inside.addView(own, new FrameLayout.LayoutParams(-1, -1));
        holder = inside;
        out.addView(inside, new FrameLayout.LayoutParams(-1, -1));
        return out;
    }

    public void onViewCreated(View view, Bundle saved) {
        super.onViewCreated(view, saved);
        ensure();
    }

    public void onDestroyView() {
        list = null;
        shown = false;
        empty = progress = holder = null;
        emptyText = null;
        super.onDestroyView();
    }

    public void onListItemClick(ListView list, View view, int position, long id) {}

    public void setListAdapter(ListAdapter adapter) {
        boolean had = this.adapter != null;
        this.adapter = adapter;
        if (list == null) return;
        list.setAdapter(adapter);
        if (!shown && !had) setListShown(true, getView().getWindowToken() != null);
    }

    public void setSelection(int position) {
        ensure();
        list.setSelection(position);
    }

    public int getSelectedItemPosition() {
        ensure();
        return list.getSelectedItemPosition();
    }

    public long getSelectedItemId() {
        ensure();
        return list.getSelectedItemId();
    }

    public ListView getListView() {
        ensure();
        return list;
    }

    public void setEmptyText(CharSequence text) {
        ensure();
        if (emptyText == null) throw new IllegalStateException("Can't be used with a custom content view");
        emptyText.setText(text);
        if (emptyWords == null) list.setEmptyView(emptyText);
        emptyWords = text;
    }

    public void setListShown(boolean on) { setListShown(on, true); }
    public void setListShownNoAnimation(boolean on) { setListShown(on, false); }

    private void setListShown(boolean on, boolean animate) {
        ensure();
        if (progress == null) throw new IllegalStateException("Can't be used with a custom content view");
        if (shown == on) return;
        shown = on;
        progress.setVisibility(on ? View.GONE : View.VISIBLE);
        holder.setVisibility(on ? View.VISIBLE : View.GONE);
    }

    public ListAdapter getListAdapter() { return adapter; }

    private void ensure() {
        if (list != null) return;
        View root = getView();
        if (root == null) throw new IllegalStateException("Content view not yet created");
        View found = root instanceof ListView ? root : root.findViewById(android.R.id.list);
        if (!(found instanceof ListView)) throw new RuntimeException("Your content must have a ListView whose id attribute is 'android.R.id.list'");
        list = (ListView) found;
        if (emptyText == null) {
            empty = root.findViewById(android.R.id.empty);
            if (empty != null) list.setEmptyView(empty);
        } else if (emptyWords != null) {
            emptyText.setText(emptyWords);
            list.setEmptyView(emptyText);
        }
        shown = true;
        list.setOnItemClickListener((parent, view, position, id) -> onListItemClick((ListView) parent, view, position, id));
        if (adapter != null) {
            ListAdapter own = adapter;
            adapter = null;
            setListAdapter(own);
        } else if (progress != null) {
            setListShown(false, false);
        }
    }
}
