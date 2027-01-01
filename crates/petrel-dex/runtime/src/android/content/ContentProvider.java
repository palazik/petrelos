// SPDX-License-Identifier: GPL-3.0-or-later
package android.content;

import android.content.pm.PathPermission;
import android.content.pm.ProviderInfo;
import android.content.res.AssetFileDescriptor;
import android.content.res.Configuration;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import java.io.File;
import java.io.FileDescriptor;
import java.io.FileNotFoundException;
import java.io.PrintWriter;
import java.util.ArrayList;

public abstract class ContentProvider implements ContentInterface, ComponentCallbacks2 {
    public interface PipeDataWriter<T> {
        void writeDataToPipe(ParcelFileDescriptor out, Uri uri, String type, Bundle options, T value);
    }

    public final class CallingIdentity {
        private CallingIdentity() {}
    }

    private Context context;
    private String authorities, read, write;
    private PathPermission[] paths;

    public ContentProvider() {}

    public abstract boolean onCreate();
    public abstract Cursor query(Uri uri, String[] columns, String where, String[] args, String order);
    public abstract String getType(Uri uri);
    public abstract Uri insert(Uri uri, ContentValues values);
    public abstract int delete(Uri uri, String where, String[] args);
    public abstract int update(Uri uri, ContentValues values, String where, String[] args);

    public void attachInfo(Context context, ProviderInfo info) {
        if (this.context != null) return;
        this.context = context;
        if (info != null) {
            setReadPermission(info.readPermission);
            setWritePermission(info.writePermission);
            setPathPermissions(info.pathPermissions);
            setAuthorities(info.authority);
        }
        onCreate();
    }

    public final Context getContext() { return context; }

    public final Context requireContext() {
        if (context == null) throw new IllegalStateException("Cannot find context from the provider.");
        return context;
    }

    public final String getCallingPackage() { return context == null ? null : context.getPackageName(); }
    public final String getCallingPackageUnchecked() { return getCallingPackage(); }
    public final String getCallingAttributionTag() { return null; }
    public void onCallingPackageChanged() {}
    public final CallingIdentity clearCallingIdentity() { return new CallingIdentity(); }
    public final void restoreCallingIdentity(CallingIdentity identity) {}
    protected final void setAuthorities(String names) { authorities = names; }
    protected final boolean matchesOurAuthorities(String name) { return authorities != null && java.util.Arrays.asList(authorities.split(";")).contains(name); }
    protected final void setReadPermission(String name) { read = name; }
    public final String getReadPermission() { return read; }
    protected final void setWritePermission(String name) { write = name; }
    public final String getWritePermission() { return write; }
    protected final void setPathPermissions(PathPermission[] paths) { this.paths = paths; }
    public final PathPermission[] getPathPermissions() { return paths; }
    public void onConfigurationChanged(Configuration configuration) {}
    public void onLowMemory() {}
    public void onTrimMemory(int level) {}

    public Cursor query(Uri uri, String[] columns, String where, String[] args, String order, CancellationSignal signal) { return query(uri, columns, where, args, order); }

    public Cursor query(Uri uri, String[] columns, Bundle args, CancellationSignal signal) {
        if (args == null) args = Bundle.EMPTY;
        String order = args.getString(ContentResolver.QUERY_ARG_SQL_SORT_ORDER);
        String[] sorted = args.getStringArray(ContentResolver.QUERY_ARG_SORT_COLUMNS);
        if (order == null && sorted != null) {
            order = android.text.TextUtils.join(", ", sorted);
            if (args.containsKey(ContentResolver.QUERY_ARG_SORT_DIRECTION)) {
                order += args.getInt(ContentResolver.QUERY_ARG_SORT_DIRECTION) == ContentResolver.QUERY_SORT_DIRECTION_DESCENDING ? " DESC" : " ASC";
            }
        }
        return query(uri, columns, args.getString(ContentResolver.QUERY_ARG_SQL_SELECTION), args.getStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS), order, signal);
    }

    public String getTypeAnonymous(Uri uri) { return getType(uri); }
    public Uri canonicalize(Uri uri) { return null; }
    public Uri uncanonicalize(Uri uri) { return uri; }
    public boolean refresh(Uri uri, Bundle extras, CancellationSignal signal) { return false; }
    public Uri insert(Uri uri, ContentValues values, Bundle extras) { return insert(uri, values); }

    public int bulkInsert(Uri uri, ContentValues[] values) {
        for (ContentValues one : values) insert(uri, one);
        return values.length;
    }

    public int delete(Uri uri, Bundle extras) {
        if (extras == null) extras = Bundle.EMPTY;
        return delete(uri, extras.getString(ContentResolver.QUERY_ARG_SQL_SELECTION), extras.getStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS));
    }

    public int update(Uri uri, ContentValues values, Bundle extras) {
        if (extras == null) extras = Bundle.EMPTY;
        return update(uri, values, extras.getString(ContentResolver.QUERY_ARG_SQL_SELECTION), extras.getStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS));
    }

    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException { throw new FileNotFoundException("No files supported by provider at " + uri); }
    public ParcelFileDescriptor openFile(Uri uri, String mode, CancellationSignal signal) throws FileNotFoundException { return openFile(uri, mode); }

    public AssetFileDescriptor openAssetFile(Uri uri, String mode) throws FileNotFoundException {
        ParcelFileDescriptor file = openFile(uri, mode);
        return file == null ? null : new AssetFileDescriptor(file, 0, AssetFileDescriptor.UNKNOWN_LENGTH);
    }

    public AssetFileDescriptor openAssetFile(Uri uri, String mode, CancellationSignal signal) throws FileNotFoundException { return openAssetFile(uri, mode); }

    /** Opens the file that is called `_data` in the row of this address. */
    protected final ParcelFileDescriptor openFileHelper(Uri uri, String mode) throws FileNotFoundException {
        try (Cursor cursor = query(uri, new String[] {"_data"}, null, null, null)) {
            int count = cursor == null ? 0 : cursor.getCount();
            if (count != 1) throw new FileNotFoundException(count == 0 ? "No entry for " + uri : "Multiple items at " + uri);
            cursor.moveToFirst();
            int column = cursor.getColumnIndex("_data");
            String path = column >= 0 ? cursor.getString(column) : null;
            if (path == null) throw new FileNotFoundException("Column _data not found.");
            return ParcelFileDescriptor.open(new File(path), ParcelFileDescriptor.parseMode(mode));
        }
    }

    public String[] getStreamTypes(Uri uri, String filter) { return null; }

    public AssetFileDescriptor openTypedAssetFile(Uri uri, String type, Bundle options) throws FileNotFoundException {
        String own = type.equals("*/*") ? null : getType(uri);
        if (own == null && !type.equals("*/*") || own != null && !ClipDescription.compareMimeTypes(own, type)) {
            throw new FileNotFoundException("Can't open " + uri + " as type " + type);
        }
        return openAssetFile(uri, "r");
    }

    public AssetFileDescriptor openTypedAssetFile(Uri uri, String type, Bundle options, CancellationSignal signal) throws FileNotFoundException {
        return openTypedAssetFile(uri, type, options);
    }

    /** There are no pipes, so the writer fills a file of the cache first. */
    public <T> ParcelFileDescriptor openPipeHelper(Uri uri, String type, Bundle options, T value, PipeDataWriter<T> writer) throws FileNotFoundException {
        File file = new File(requireContext().getCacheDir(), "pipe-" + System.nanoTime());
        ParcelFileDescriptor out = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_WRITE | ParcelFileDescriptor.MODE_CREATE | ParcelFileDescriptor.MODE_TRUNCATE);
        writer.writeDataToPipe(out, uri, type, options, value);
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    protected boolean isTemporary() { return false; }

    public ContentProviderResult[] applyBatch(String authority, ArrayList<ContentProviderOperation> operations) throws OperationApplicationException { return applyBatch(operations); }

    public ContentProviderResult[] applyBatch(ArrayList<ContentProviderOperation> operations) throws OperationApplicationException {
        ContentProviderResult[] out = new ContentProviderResult[operations.size()];
        for (int i = 0; i < out.length; i++) out[i] = operations.get(i).apply(this, out, i);
        return out;
    }

    public Bundle call(String authority, String method, String argument, Bundle extras) { return call(method, argument, extras); }
    public Bundle call(String method, String argument, Bundle extras) { return null; }
    public void shutdown() {}
    public void dump(FileDescriptor file, PrintWriter out, String[] args) { out.println("nothing to dump"); }
}
