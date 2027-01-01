// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.database.DataSetObserver;
import android.view.View;
import android.view.ViewGroup;
import java.util.ArrayList;

public class HeaderViewListAdapter implements WrapperListAdapter, Filterable {
    private static final ArrayList<ListView.FixedViewInfo> NONE = new ArrayList<>();
    private final ListAdapter inner;
    private final ArrayList<ListView.FixedViewInfo> headers, footers;
    private boolean allSelectable;

    public HeaderViewListAdapter(ArrayList<ListView.FixedViewInfo> headerViewInfos, ArrayList<ListView.FixedViewInfo> footerViewInfos,
            ListAdapter adapter) {
        inner = adapter;
        headers = headerViewInfos == null ? NONE : headerViewInfos;
        footers = footerViewInfos == null ? NONE : footerViewInfos;
        look();
    }

    private void look() {
        allSelectable = true;
        for (ListView.FixedViewInfo info : headers) allSelectable &= info.isSelectable;
        for (ListView.FixedViewInfo info : footers) allSelectable &= info.isSelectable;
    }

    public int getHeadersCount() { return headers.size(); }
    public int getFootersCount() { return footers.size(); }
    public boolean isEmpty() { return inner == null || inner.isEmpty(); }
    public boolean removeHeader(View v) { return remove(headers, v); }
    public boolean removeFooter(View v) { return remove(footers, v); }

    private boolean remove(ArrayList<ListView.FixedViewInfo> from, View v) {
        for (int i = 0; i < from.size(); i++) {
            if (from.get(i).view == v) {
                from.remove(i);
                look();
                return true;
            }
        }
        return false;
    }

    private int middle() { return inner == null ? 0 : inner.getCount(); }

    /** The header or footer at a place, or null for what the inner adapter has. */
    private ListView.FixedViewInfo fixed(int position) {
        int first = headers.size();
        if (position < first) return headers.get(position);
        int count = middle();
        return position < first + count ? null : footers.get(position - first - count);
    }

    public int getCount() { return headers.size() + middle() + footers.size(); }
    public boolean areAllItemsEnabled() { return inner == null || allSelectable && inner.areAllItemsEnabled(); }

    public boolean isEnabled(int position) {
        ListView.FixedViewInfo info = fixed(position);
        return info != null ? info.isSelectable : inner.isEnabled(position - headers.size());
    }

    public Object getItem(int position) {
        ListView.FixedViewInfo info = fixed(position);
        return info != null ? info.data : inner.getItem(position - headers.size());
    }

    public long getItemId(int position) {
        int at = position - headers.size();
        return at >= 0 && at < middle() ? inner.getItemId(at) : -1;
    }

    public boolean hasStableIds() { return inner != null && inner.hasStableIds(); }

    public View getView(int position, View convertView, ViewGroup parent) {
        ListView.FixedViewInfo info = fixed(position);
        return info != null ? info.view : inner.getView(position - headers.size(), convertView, parent);
    }

    public int getItemViewType(int position) {
        int at = position - headers.size();
        return at >= 0 && at < middle() ? inner.getItemViewType(at) : AdapterView.ITEM_VIEW_TYPE_HEADER_OR_FOOTER;
    }

    public int getViewTypeCount() { return inner == null ? 1 : inner.getViewTypeCount(); }

    public void registerDataSetObserver(DataSetObserver observer) {
        if (inner != null) inner.registerDataSetObserver(observer);
    }

    public void unregisterDataSetObserver(DataSetObserver observer) {
        if (inner != null) inner.unregisterDataSetObserver(observer);
    }

    public Filter getFilter() { return inner instanceof Filterable ? ((Filterable) inner).getFilter() : null; }
    public ListAdapter getWrappedAdapter() { return inner; }
}
