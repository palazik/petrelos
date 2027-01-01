// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.content.res.Resources;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class ArrayAdapter<T> extends BaseAdapter implements Filterable, ThemedSpinnerAdapter {
    private final Object lock = new Object();
    private final Context context;
    private final LayoutInflater inflater;
    private final ThemedSpinnerAdapter.Helper helper;
    private final int layout, field;
    private int dropDown;
    private List<T> items;
    /** All items, from the first search on. `items` then only has what was found. */
    private ArrayList<T> all;
    private boolean fromResources, notify = true;
    private ArrayFilter filter;

    public ArrayAdapter(Context context, int resource) { this(context, resource, 0, new ArrayList<T>()); }
    public ArrayAdapter(Context context, int resource, int textViewResourceId) {
        this(context, resource, textViewResourceId, new ArrayList<T>());
    }
    public ArrayAdapter(Context context, int resource, T[] objects) { this(context, resource, 0, Arrays.asList(objects)); }
    public ArrayAdapter(Context context, int resource, int textViewResourceId, T[] objects) {
        this(context, resource, textViewResourceId, Arrays.asList(objects));
    }
    public ArrayAdapter(Context context, int resource, List<T> objects) { this(context, resource, 0, objects); }

    public ArrayAdapter(Context context, int resource, int textViewResourceId, List<T> objects) {
        this.context = context;
        inflater = LayoutInflater.from(context);
        helper = new ThemedSpinnerAdapter.Helper(context);
        layout = dropDown = resource;
        field = textViewResourceId;
        items = objects;
    }

    public static ArrayAdapter<CharSequence> createFromResource(Context context, int textArrayResId, int textViewResId) {
        ArrayAdapter<CharSequence> made = new ArrayAdapter<>(context, textViewResId, 0,
            Arrays.asList(context.getResources().getTextArray(textArrayResId)));
        made.fromResources = true;
        return made;
    }

    private List<T> source() { return all != null ? all : items; }

    private void changed(boolean change) {
        if (change) fromResources = false;
        if (notify) notifyDataSetChanged();
    }

    public void add(T object) {
        synchronized (lock) { source().add(object); }
        changed(true);
    }

    public void addAll(Collection<? extends T> collection) {
        synchronized (lock) { source().addAll(collection); }
        changed(true);
    }

    public void addAll(T... more) {
        synchronized (lock) { Collections.addAll(source(), more); }
        changed(true);
    }

    public void insert(T object, int index) {
        synchronized (lock) { source().add(index, object); }
        changed(true);
    }

    public void remove(T object) {
        synchronized (lock) { source().remove(object); }
        changed(true);
    }

    public void clear() {
        synchronized (lock) { source().clear(); }
        changed(true);
    }

    public void sort(Comparator<? super T> comparator) {
        synchronized (lock) { Collections.sort(source(), comparator); }
        changed(false);
    }

    @Override public void notifyDataSetChanged() {
        super.notifyDataSetChanged();
        notify = true;
    }

    public void setNotifyOnChange(boolean notifyOnChange) { notify = notifyOnChange; }
    public Context getContext() { return context; }
    public int getCount() { return items.size(); }
    public T getItem(int position) { return items.get(position); }
    public int getPosition(T item) { return items.indexOf(item); }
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
        TextView text;
        try {
            text = field == 0 ? (TextView) view : (TextView) view.findViewById(field);
        } catch (ClassCastException e) {
            throw new IllegalStateException("ArrayAdapter requires the resource ID to be a TextView", e);
        }
        if (text == null) throw new RuntimeException("Failed to find view with ID " + field + " in item layout");
        T item = getItem(position);
        if (item instanceof CharSequence) text.setText((CharSequence) item);
        else text.setText(item.toString());
        return view;
    }

    public Filter getFilter() {
        if (filter == null) filter = new ArrayFilter();
        return filter;
    }

    @Override public CharSequence[] getAutofillOptions() {
        CharSequence[] set = super.getAutofillOptions();
        if (set != null || !fromResources || items.isEmpty()) return set;
        return items.toArray(new CharSequence[items.size()]);
    }

    /** Finds what begins with a text, or has a word that does. */
    private class ArrayFilter extends Filter {
        @Override protected FilterResults performFiltering(CharSequence prefix) {
            ArrayList<T> from;
            synchronized (lock) {
                if (all == null) all = new ArrayList<>(items);
                from = new ArrayList<>(all);
            }
            FilterResults out = new FilterResults();
            out.values = from;
            out.count = from.size();
            if (prefix == null || prefix.length() == 0) return out;
            String wanted = prefix.toString().toLowerCase();
            ArrayList<T> found = new ArrayList<>();
            for (T item : from) {
                String text = item.toString().toLowerCase();
                if (text.startsWith(wanted) || text.contains(" " + wanted)) found.add(item);
            }
            out.values = found;
            out.count = found.size();
            return out;
        }

        @Override @SuppressWarnings("unchecked")
        protected void publishResults(CharSequence constraint, FilterResults results) {
            items = results.values == null ? new ArrayList<T>() : (List<T>) results.values;
            if (results.count > 0) notifyDataSetChanged();
            else notifyDataSetInvalidated();
        }
    }
}
