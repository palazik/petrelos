// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

import android.os.Bundle;
import android.os.Handler;
import android.view.View;
import android.widget.ListAdapter;
import android.widget.ListView;

public class ListActivity extends Activity {
    protected ListAdapter mAdapter;
    protected ListView mList;
    private final Handler handler = new Handler();
    private boolean started;

    protected void onListItemClick(ListView list, View view, int position, long id) {}

    protected void onRestoreInstanceState(Bundle state) {
        ensure();
        super.onRestoreInstanceState(state);
    }

    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    public void onContentChanged() {
        super.onContentChanged();
        View empty = findViewById(android.R.id.empty), list = findViewById(android.R.id.list);
        if (!(list instanceof ListView)) throw new RuntimeException("Your content must have a ListView whose id attribute is 'android.R.id.list'");
        mList = (ListView) list;
        if (empty != null) mList.setEmptyView(empty);
        mList.setOnItemClickListener((parent, view, position, id) -> onListItemClick((ListView) parent, view, position, id));
        if (started) setListAdapter(mAdapter);
        handler.post(() -> mList.focusableViewAvailable(mList));
        started = true;
    }

    public void setListAdapter(ListAdapter adapter) {
        synchronized (this) {
            ensure();
            mAdapter = adapter;
            mList.setAdapter(adapter);
        }
    }

    public void setSelection(int position) { mList.setSelection(position); }
    public int getSelectedItemPosition() { return mList.getSelectedItemPosition(); }
    public long getSelectedItemId() { return mList.getSelectedItemId(); }

    public ListView getListView() {
        ensure();
        return mList;
    }

    public ListAdapter getListAdapter() { return mAdapter; }

    private void ensure() {
        if (mList != null) return;
        ListView list = new ListView(this);
        list.setId(android.R.id.list);
        setContentView(list);
    }
}
