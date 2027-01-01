// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.view.View;

public abstract class SimpleCursorTreeAdapter extends ResourceCursorTreeAdapter {
    public interface ViewBinder {
        boolean setViewValue(View view, Cursor cursor, int columnIndex);
    }

    private final String[] groupNames, childNames;
    private final int[] groupTo, childTo;
    private int[] groupFrom, childFrom;
    private ViewBinder binder;

    public SimpleCursorTreeAdapter(Context context, Cursor cursor, int collapsedGroupLayout, int expandedGroupLayout, String[] groupFrom,
            int[] groupTo, int childLayout, int lastChildLayout, String[] childFrom, int[] childTo) {
        super(context, cursor, collapsedGroupLayout, expandedGroupLayout, childLayout, lastChildLayout);
        groupNames = groupFrom;
        this.groupTo = groupTo;
        childNames = childFrom;
        this.childTo = childTo;
    }

    public SimpleCursorTreeAdapter(Context context, Cursor cursor, int collapsedGroupLayout, int expandedGroupLayout, String[] groupFrom,
            int[] groupTo, int childLayout, String[] childFrom, int[] childTo) {
        this(context, cursor, collapsedGroupLayout, expandedGroupLayout, groupFrom, groupTo, childLayout, childLayout, childFrom, childTo);
    }

    public SimpleCursorTreeAdapter(Context context, Cursor cursor, int groupLayout, String[] groupFrom, int[] groupTo, int childLayout,
            String[] childFrom, int[] childTo) {
        this(context, cursor, groupLayout, groupLayout, groupFrom, groupTo, childLayout, childLayout, childFrom, childTo);
    }

    public ViewBinder getViewBinder() { return binder; }
    public void setViewBinder(ViewBinder viewBinder) { binder = viewBinder; }

    private static int[] columns(Cursor cursor, String[] names) {
        int[] out = new int[names.length];
        for (int i = 0; i < names.length; i++) out[i] = cursor.getColumnIndexOrThrow(names[i]);
        return out;
    }

    private void bind(View view, Cursor cursor, int[] from, int[] to) {
        for (int i = 0; i < to.length; i++) {
            View part = view.findViewById(to[i]);
            if (part == null || binder != null && binder.setViewValue(part, cursor, from[i])) continue;
            String text = cursor.getString(from[i]);
            if (text == null) text = "";
            if (part instanceof TextView) setViewText((TextView) part, text);
            else if (part instanceof ImageView) setViewImage((ImageView) part, text);
            else throw new IllegalStateException("SimpleCursorTreeAdapter can bind values only to TextView and ImageView!");
        }
    }

    @Override protected void bindChildView(View view, Context context, Cursor cursor, boolean isLastChild) {
        if (childFrom == null) childFrom = columns(cursor, childNames);
        bind(view, cursor, childFrom, childTo);
    }

    @Override protected void bindGroupView(View view, Context context, Cursor cursor, boolean isExpanded) {
        if (groupFrom == null) groupFrom = columns(cursor, groupNames);
        bind(view, cursor, groupFrom, groupTo);
    }

    protected void setViewImage(ImageView v, String value) {
        try {
            v.setImageResource(Integer.parseInt(value));
        } catch (NumberFormatException e) {
            v.setImageURI(Uri.parse(value));
        }
    }

    public void setViewText(TextView v, String text) { v.setText(text); }
}
