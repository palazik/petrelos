// SPDX-License-Identifier: GPL-3.0-or-later
package android.content;

import android.net.Uri;

public class ContentUris {
    public static long parseId(Uri uri) {
        String last = uri.getLastPathSegment();
        return last == null ? -1 : Long.parseLong(last);
    }

    public static Uri.Builder appendId(Uri.Builder builder, long id) { return builder.appendEncodedPath(String.valueOf(id)); }
    public static Uri withAppendedId(Uri uri, long id) { return appendId(uri.buildUpon(), id).build(); }

    public static Uri removeId(Uri uri) {
        String last = uri.getLastPathSegment();
        if (last == null) throw new IllegalArgumentException("No path segments to remove");
        Long.parseLong(last);
        Uri.Builder out = uri.buildUpon().path(null);
        for (int i = 0; i < uri.getPathSegments().size() - 1; i++) out.appendPath(uri.getPathSegments().get(i));
        return out.build();
    }
}
