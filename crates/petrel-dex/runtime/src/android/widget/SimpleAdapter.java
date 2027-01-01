// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.content.res.Resources;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class SimpleAdapter extends BaseAdapter implements Filterable, ThemedSpinnerAdapter {
    public interface ViewBinder {
        boolean setViewValue(View view, Object data, String textRepresentation);
    }

    private final LayoutInflater inflater;
    private final ThemedSpinnerAdapter.Helper helper;
    private final int[] to;
    private final String[] from;
    private final int layout;
    private int dropDown;
    private List<? extends Map<String, ?>> rows, all;
    private ViewBinder binder;
    private Filter filter;

    public SimpleAdapter(Context context, List<? extends Map<String, ?>> data, int resource, String[] from, int[] to) {
        rows = data;
        layout = dropDown = resource;
        this.from = from;
        this.to = to;
        inflater = LayoutInflater.from(context);
        helper = new ThemedSpinnerAdapter.Helper(context);
    }

    public int getCount() { return rows.size(); }
    public Object getItem(int position) { return rows.get(position); }
    public long getItemId(int position) { return position; }
    public View getView(int position, View convertView, ViewGroup parent) { return make(inflater, position, convertView, parent, layout); }
    public void setDropDownViewResource(int resource) { dropDown = resource; }
    public void setDropDownViewTheme(Resources.Theme theme) { helper.setDropDownViewTheme(theme); }
    public Resources.Theme getDropDownViewTheme() { return helper.getDropDownViewTheme(); }

    @Override public View getDropDownView(int position, View convertView, ViewGroup parent) {
        return make(helper.getDropDownViewInflater(), position, convertView, parent, dropDown);
    }

    private View make(LayoutInflater inflater, int position, View old, ViewGroup parent, int resource) {
        View view = old != null ? old : inflater.inflate(resource, parent, false);
        Map<String, ?> row = rows.get(position);
        if (row == null) return view;
        for (int i = 0; i < to.length; i++) {
            View part = view.findViewById(to[i]);
            if (part != null) put(part, row.get(from[i]));
        }
        return view;
    }

    private void put(View view, Object data) {
        String text = data == null ? "" : data.toString();
        if (binder != null && binder.setViewValue(view, data, text)) return;
        if (view instanceof Checkable) {
            if (data instanceof Boolean) ((Checkable) view).setChecked((Boolean) data);
            else if (view instanceof TextView) setViewText((TextView) view, text);
            else throw new IllegalStateException(view.getClass().getName() + " should be bound to a Boolean, not a "
                + (data == null ? "<unknown type>" : data.getClass()));
        } else if (view instanceof TextView) {
            setViewText((TextView) view, text);
        } else if (view instanceof ImageView) {
            if (data instanceof Integer) setViewImage((ImageView) view, (Integer) data);
            else setViewImage((ImageView) view, text);
        } else {
            throw new IllegalStateException(view.getClass().getName() + " is not a view that can be bounds by this SimpleAdapter");
        }
    }

    public ViewBinder getViewBinder() { return binder; }
    public void setViewBinder(ViewBinder viewBinder) { binder = viewBinder; }
    public void setViewImage(ImageView v, int value) { v.setImageResource(value); }

    public void setViewImage(ImageView v, String value) {
        try {
            v.setImageResource(Integer.parseInt(value));
        } catch (NumberFormatException e) {
            v.setImageURI(Uri.parse(value));
        }
    }

    public void setViewText(TextView v, String text) { v.setText(text); }

    public Filter getFilter() {
        if (filter == null) filter = new SimpleFilter();
        return filter;
    }

    private class SimpleFilter extends Filter {
        @Override protected FilterResults performFiltering(CharSequence prefix) {
            if (all == null) all = new ArrayList<>(rows);
            FilterResults out = new FilterResults();
            out.values = all;
            out.count = all.size();
            if (prefix == null || prefix.length() == 0) return out;
            String wanted = prefix.toString().toLowerCase();
            ArrayList<Map<String, ?>> found = new ArrayList<>();
            for (Map<String, ?> row : all) {
                if (row != null && fits(row, wanted)) found.add(row);
            }
            out.values = found;
            out.count = found.size();
            return out;
        }

        private boolean fits(Map<String, ?> row, String wanted) {
            for (int i = 0; i < to.length; i++) {
                Object value = row.get(from[i]);
                if (value == null) continue;
                for (String word : value.toString().split(" ")) {
                    if (word.toLowerCase().startsWith(wanted)) return true;
                }
            }
            return false;
        }

        @Override @SuppressWarnings("unchecked")
        protected void publishResults(CharSequence constraint, FilterResults results) {
            rows = (List<Map<String, ?>>) results.values;
            if (results.count > 0) notifyDataSetChanged();
            else notifyDataSetInvalidated();
        }
    }
}
