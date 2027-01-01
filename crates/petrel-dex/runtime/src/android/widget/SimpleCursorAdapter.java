// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.view.View;

public class SimpleCursorAdapter extends ResourceCursorAdapter {
    public interface ViewBinder {
        boolean setViewValue(View view, Cursor cursor, int columnIndex);
    }

    public interface CursorToStringConverter {
        CharSequence convertToString(Cursor cursor);
    }

    protected int[] mFrom, mTo;
    private String[] names;
    private int text = -1;
    private CursorToStringConverter converter;
    private ViewBinder binder;

    @Deprecated
    public SimpleCursorAdapter(Context context, int layout, Cursor c, String[] from, int[] to) {
        super(context, layout, c);
        start(c, from, to);
    }

    public SimpleCursorAdapter(Context context, int layout, Cursor c, String[] from, int[] to, int flags) {
        super(context, layout, c, flags);
        start(c, from, to);
    }

    private void start(Cursor c, String[] from, int[] to) {
        mTo = to;
        names = from;
        find(c);
    }

    private void find(Cursor c) {
        if (c == null) {
            mFrom = null;
            return;
        }
        if (mFrom == null || mFrom.length != names.length) mFrom = new int[names.length];
        for (int i = 0; i < names.length; i++) mFrom[i] = c.getColumnIndexOrThrow(names[i]);
    }

    @Override public void bindView(View view, Context context, Cursor cursor) {
        for (int i = 0; i < mTo.length; i++) {
            View part = view.findViewById(mTo[i]);
            if (part == null || binder != null && binder.setViewValue(part, cursor, mFrom[i])) continue;
            String value = cursor.getString(mFrom[i]);
            if (value == null) value = "";
            if (part instanceof TextView) setViewText((TextView) part, value);
            else if (part instanceof ImageView) setViewImage((ImageView) part, value);
            else throw new IllegalStateException(part.getClass().getName() + " is not a view that can be bounds by this SimpleCursorAdapter");
        }
    }

    public ViewBinder getViewBinder() { return binder; }
    public void setViewBinder(ViewBinder viewBinder) { binder = viewBinder; }

    public void setViewImage(ImageView v, String value) {
        try {
            v.setImageResource(Integer.parseInt(value));
        } catch (NumberFormatException e) {
            v.setImageURI(Uri.parse(value));
        }
    }

    public void setViewText(TextView v, String text) { v.setText(text); }
    public int getStringConversionColumn() { return text; }
    public void setStringConversionColumn(int stringConversionColumn) { text = stringConversionColumn; }
    public CursorToStringConverter getCursorToStringConverter() { return converter; }
    public void setCursorToStringConverter(CursorToStringConverter cursorToStringConverter) { converter = cursorToStringConverter; }

    @Override public CharSequence convertToString(Cursor cursor) {
        if (converter != null) return converter.convertToString(cursor);
        return text > -1 ? cursor.getString(text) : super.convertToString(cursor);
    }

    @Override public Cursor swapCursor(Cursor c) {
        // The columns may be elsewhere in the new one.
        find(c);
        return super.swapCursor(c);
    }

    public void changeCursorAndColumns(Cursor c, String[] from, int[] to) {
        names = from;
        mTo = to;
        // The columns are wanted again even if it is the same cursor.
        find(c);
        changeCursor(c);
    }
}
