// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.database.Cursor;

/** A search that a cursor answers. */
class CursorFilter extends Filter {
    interface CursorFilterClient {
        CharSequence convertToString(Cursor cursor);
        Cursor runQueryOnBackgroundThread(CharSequence constraint);
        Cursor getCursor();
        void changeCursor(Cursor cursor);
    }

    private final CursorFilterClient client;

    CursorFilter(CursorFilterClient client) { this.client = client; }

    @Override public CharSequence convertResultToString(Object resultValue) { return client.convertToString((Cursor) resultValue); }

    @Override protected FilterResults performFiltering(CharSequence constraint) {
        Cursor cursor = client.runQueryOnBackgroundThread(constraint);
        FilterResults out = new FilterResults();
        out.values = cursor;
        out.count = cursor == null ? 0 : cursor.getCount();
        return out;
    }

    @Override protected void publishResults(CharSequence constraint, FilterResults results) {
        if (results.values != null && results.values != client.getCursor()) client.changeCursor((Cursor) results.values);
    }
}
