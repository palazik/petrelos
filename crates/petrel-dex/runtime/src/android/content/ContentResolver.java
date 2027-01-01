// SPDX-License-Identifier: GPL-3.0-or-later
package android.content;

import android.accounts.Account;
import android.content.res.AssetFileDescriptor;
import android.content.res.Resources;
import android.database.ContentObserver;
import android.database.Cursor;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import android.os.RemoteException;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/** The way to the content of this app. Other apps are not there, so their addresses lead nowhere. */
public abstract class ContentResolver implements ContentInterface {
    public static final boolean DEPRECATE_DATA_COLUMNS = true;
    public static final String DEPRECATE_DATA_PREFIX = "/mnt/content/", SYNC_EXTRAS_ACCOUNT = "account",
        SYNC_EXTRAS_EXPEDITED = "expedited", SYNC_EXTRAS_REQUIRE_CHARGING = "require_charging",
        SYNC_EXTRAS_SCHEDULE_AS_EXPEDITED_JOB = "schedule_as_expedited_job", SYNC_EXTRAS_FORCE = "force",
        SYNC_EXTRAS_IGNORE_SETTINGS = "ignore_settings", SYNC_EXTRAS_IGNORE_BACKOFF = "ignore_backoff",
        SYNC_EXTRAS_DO_NOT_RETRY = "do_not_retry", SYNC_EXTRAS_MANUAL = "force", SYNC_EXTRAS_UPLOAD = "upload",
        SYNC_EXTRAS_OVERRIDE_TOO_MANY_DELETIONS = "deletions_override",
        SYNC_EXTRAS_DISCARD_LOCAL_DELETIONS = "discard_deletions", SYNC_EXTRAS_EXPECTED_UPLOAD = "expected_upload",
        SYNC_EXTRAS_EXPECTED_DOWNLOAD = "expected_download", SYNC_EXTRAS_PRIORITY = "sync_priority",
        SYNC_EXTRAS_DISALLOW_METERED = "allow_metered", SYNC_EXTRAS_INITIALIZE = "initialize",
        SCHEME_CONTENT = "content", SCHEME_ANDROID_RESOURCE = "android.resource", SCHEME_FILE = "file",
        EXTRA_SIZE = "android.content.extra.SIZE", EXTRA_REFRESH_SUPPORTED = "android.content.extra.REFRESH_SUPPORTED",
        QUERY_ARG_SQL_SELECTION = "android:query-arg-sql-selection",
        QUERY_ARG_SQL_SELECTION_ARGS = "android:query-arg-sql-selection-args",
        QUERY_ARG_SQL_SORT_ORDER = "android:query-arg-sql-sort-order",
        QUERY_ARG_SQL_GROUP_BY = "android:query-arg-sql-group-by", QUERY_ARG_SQL_HAVING = "android:query-arg-sql-having",
        QUERY_ARG_SQL_LIMIT = "android:query-arg-sql-limit", QUERY_ARG_SORT_COLUMNS = "android:query-arg-sort-columns",
        QUERY_ARG_SORT_DIRECTION = "android:query-arg-sort-direction",
        QUERY_ARG_SORT_COLLATION = "android:query-arg-sort-collation",
        QUERY_ARG_SORT_LOCALE = "android:query-arg-sort-locale",
        QUERY_ARG_GROUP_COLUMNS = "android:query-arg-group-columns",
        EXTRA_HONORED_ARGS = "android.content.extra.HONORED_ARGS", QUERY_ARG_OFFSET = "android:query-arg-offset",
        QUERY_ARG_LIMIT = "android:query-arg-limit", EXTRA_TOTAL_COUNT = "android.content.extra.TOTAL_COUNT",
        CURSOR_ITEM_BASE_TYPE = "vnd.android.cursor.item", CURSOR_DIR_BASE_TYPE = "vnd.android.cursor.dir",
        ANY_CURSOR_ITEM_TYPE = "vnd.android.cursor.item/*", MIME_TYPE_DEFAULT = "application/octet-stream";
    public static final int QUERY_SORT_DIRECTION_ASCENDING = 0, QUERY_SORT_DIRECTION_DESCENDING = 1,
        SYNC_ERROR_SYNC_ALREADY_IN_PROGRESS = 1, SYNC_ERROR_AUTHENTICATION = 2, SYNC_ERROR_IO = 3, SYNC_ERROR_PARSE = 4,
        SYNC_ERROR_CONFLICT = 5, SYNC_ERROR_TOO_MANY_DELETIONS = 6, SYNC_ERROR_TOO_MANY_RETRIES = 7,
        SYNC_ERROR_INTERNAL = 8, SYNC_OBSERVER_TYPE_SETTINGS = 1, SYNC_OBSERVER_TYPE_PENDING = 2,
        SYNC_OBSERVER_TYPE_ACTIVE = 4, SYNC_OBSERVER_TYPE_STATUS = 8, SYNC_OBSERVER_TYPE_ALL = 2147483647,
        NOTIFY_SYNC_TO_NETWORK = 1, NOTIFY_SKIP_NOTIFY_FOR_DESCENDANTS = 2, NOTIFY_INSERT = 4, NOTIFY_UPDATE = 8,
        NOTIFY_DELETE = 16, NOTIFY_NO_DELAY = 32768;

    public static final class MimeTypeInfo {
        private final Icon icon;
        private final CharSequence label, description;

        private MimeTypeInfo(Icon icon, CharSequence label, CharSequence description) {
            this.icon = icon;
            this.label = label;
            this.description = description;
        }

        public Icon getIcon() { return icon; }
        public CharSequence getLabel() { return label; }
        public CharSequence getContentDescription() { return description; }
    }

    private static final class Watch {
        Uri uri;
        boolean below;
        ContentObserver observer;
    }

    private final Context context;
    private static final ArrayList<Watch> WATCHES = new ArrayList<>();

    public ContentResolver(Context context) {
        this.context = context;
    }

    public static ContentResolver wrap(ContentProvider provider) {
        return new ContentResolver(provider.getContext()) {
            protected ContentProvider petrelProvider(String authority) { return provider; }
        };
    }

    /** The provider with this name, or null. */
    protected ContentProvider petrelProvider(String authority) { return null; }

    private ContentProvider provider(Uri uri) {
        if (uri == null) throw new NullPointerException("uri");
        return SCHEME_CONTENT.equals(uri.getScheme()) ? petrelProvider(uri.getAuthority()) : null;
    }

    /** Android itself has these, and here they are empty. */
    private static boolean empty(Uri uri) {
        String name = uri.getAuthority();
        return name != null && (name.equals("media") || name.equals("settings") || name.startsWith("com.android."));
    }

    private ContentProvider known(Uri uri) {
        ContentProvider out = provider(uri);
        if (out == null && !empty(uri)) throw new IllegalArgumentException("Unknown URL " + uri);
        return out;
    }

    public final String getType(Uri uri) {
        if (SCHEME_FILE.equals(uri.getScheme())) return null;
        ContentProvider provider = provider(uri);
        return provider == null ? null : provider.getType(uri);
    }

    public String[] getStreamTypes(Uri uri, String filter) {
        ContentProvider provider = provider(uri);
        return provider == null ? null : provider.getStreamTypes(uri, filter);
    }

    public final MimeTypeInfo getTypeInfo(String type) { return new MimeTypeInfo(null, type, type); }

    public final Cursor query(Uri uri, String[] columns, String where, String[] args, String order) { return query(uri, columns, where, args, order, null); }

    public final Cursor query(Uri uri, String[] columns, String where, String[] args, String order, CancellationSignal signal) {
        ContentProvider provider = provider(uri);
        if (signal != null) signal.throwIfCanceled();
        return provider == null ? null : provider.query(uri, columns, where, args, order, signal);
    }

    public final Cursor query(Uri uri, String[] columns, Bundle args, CancellationSignal signal) {
        ContentProvider provider = provider(uri);
        return provider == null ? null : provider.query(uri, columns, args, signal);
    }

    public static Bundle createSqlQueryBundle(String where, String[] args) { return createSqlQueryBundle(where, args, null); }

    public static Bundle createSqlQueryBundle(String where, String[] args, String order) {
        if (where == null && args == null && order == null) return null;
        Bundle out = new Bundle();
        if (where != null) out.putString(QUERY_ARG_SQL_SELECTION, where);
        if (args != null) out.putStringArray(QUERY_ARG_SQL_SELECTION_ARGS, args);
        if (order != null) out.putString(QUERY_ARG_SQL_SORT_ORDER, order);
        return out;
    }

    public final Uri canonicalize(Uri uri) {
        ContentProvider provider = provider(uri);
        return provider == null ? null : provider.canonicalize(uri);
    }

    public final Uri uncanonicalize(Uri uri) {
        ContentProvider provider = provider(uri);
        return provider == null ? null : provider.uncanonicalize(uri);
    }

    public final boolean refresh(Uri uri, Bundle extras, CancellationSignal signal) {
        ContentProvider provider = provider(uri);
        return provider != null && provider.refresh(uri, extras, signal);
    }

    public Uri insert(Uri uri, ContentValues values) {
        ContentProvider provider = known(uri);
        return provider == null ? null : provider.insert(uri, values);
    }

    public Uri insert(Uri uri, ContentValues values, Bundle extras) {
        ContentProvider provider = known(uri);
        return provider == null ? null : provider.insert(uri, values, extras);
    }

    public int bulkInsert(Uri uri, ContentValues[] values) {
        ContentProvider provider = known(uri);
        return provider == null ? 0 : provider.bulkInsert(uri, values);
    }

    public int delete(Uri uri, String where, String[] args) {
        ContentProvider provider = known(uri);
        return provider == null ? 0 : provider.delete(uri, where, args);
    }

    public int delete(Uri uri, Bundle extras) {
        ContentProvider provider = known(uri);
        return provider == null ? 0 : provider.delete(uri, extras);
    }

    public int update(Uri uri, ContentValues values, String where, String[] args) {
        ContentProvider provider = known(uri);
        return provider == null ? 0 : provider.update(uri, values, where, args);
    }

    public int update(Uri uri, ContentValues values, Bundle extras) {
        ContentProvider provider = known(uri);
        return provider == null ? 0 : provider.update(uri, values, extras);
    }

    public final Bundle call(Uri uri, String method, String argument, Bundle extras) { return call(uri.getAuthority(), method, argument, extras); }

    public final Bundle call(String authority, String method, String argument, Bundle extras) {
        ContentProvider provider = petrelProvider(authority);
        if (provider == null) throw new IllegalArgumentException("Unknown authority " + authority);
        return provider.call(authority, method, argument, extras);
    }

    public ContentProviderResult[] applyBatch(String authority, ArrayList<ContentProviderOperation> operations) throws RemoteException, OperationApplicationException {
        ContentProvider provider = petrelProvider(authority);
        if (provider == null) throw new IllegalArgumentException("Unknown authority " + authority);
        return provider.applyBatch(authority, operations);
    }

    private static FileNotFoundException nothing(Uri uri) { return new FileNotFoundException("No content provider: " + uri); }

    /** A resource of the app, by its number or its name. */
    private InputStream resource(Uri uri) throws FileNotFoundException {
        try {
            return context.getResources().openRawResource(petrelResource(uri));
        } catch (Resources.NotFoundException e) {
            throw new FileNotFoundException("Resource does not exist: " + uri);
        }
    }

    private int petrelResource(Uri uri) throws FileNotFoundException {
        List<String> path = uri.getPathSegments();
        int id = 0;
        if (path.size() == 1) {
            try {
                id = Integer.parseInt(path.get(0));
            } catch (NumberFormatException e) {
                throw new FileNotFoundException("Single path segment is not a resource ID: " + uri);
            }
        } else if (path.size() == 2) {
            id = context.getResources().getIdentifier(path.get(1), path.get(0), uri.getAuthority());
        }
        if (id == 0) throw new FileNotFoundException("No resource found for: " + uri);
        return id;
    }

    public final InputStream openInputStream(Uri uri) throws FileNotFoundException {
        if (SCHEME_ANDROID_RESOURCE.equals(uri.getScheme())) return resource(uri);
        if (SCHEME_FILE.equals(uri.getScheme())) return new java.io.FileInputStream(uri.getPath());
        AssetFileDescriptor file = openAssetFileDescriptor(uri, "r", null);
        try {
            return file == null ? null : file.createInputStream();
        } catch (IOException e) {
            throw new FileNotFoundException("Unable to create stream");
        }
    }

    public final OutputStream openOutputStream(Uri uri) throws FileNotFoundException { return openOutputStream(uri, "w"); }

    public final OutputStream openOutputStream(Uri uri, String mode) throws FileNotFoundException {
        AssetFileDescriptor file = openAssetFileDescriptor(uri, mode, null);
        try {
            return file == null ? null : file.createOutputStream();
        } catch (IOException e) {
            throw new FileNotFoundException("Unable to create stream");
        }
    }

    public final ParcelFileDescriptor openFileDescriptor(Uri uri, String mode) throws FileNotFoundException { return openFileDescriptor(uri, mode, null); }

    public final ParcelFileDescriptor openFileDescriptor(Uri uri, String mode, CancellationSignal signal) throws FileNotFoundException {
        AssetFileDescriptor file = openAssetFileDescriptor(uri, mode, signal);
        if (file == null) return null;
        if (file.getDeclaredLength() < 0 || file.getStartOffset() == 0) return file.getParcelFileDescriptor();
        throw new FileNotFoundException("Not a whole file");
    }

    public final ParcelFileDescriptor openFile(Uri uri, String mode, CancellationSignal signal) throws FileNotFoundException { return openFileDescriptor(uri, mode, signal); }
    public final AssetFileDescriptor openAssetFile(Uri uri, String mode, CancellationSignal signal) throws FileNotFoundException { return openAssetFileDescriptor(uri, mode, signal); }
    public final AssetFileDescriptor openAssetFileDescriptor(Uri uri, String mode) throws FileNotFoundException { return openAssetFileDescriptor(uri, mode, null); }

    public final AssetFileDescriptor openAssetFileDescriptor(Uri uri, String mode, CancellationSignal signal) throws FileNotFoundException {
        if (uri == null) throw new NullPointerException("uri");
        if (SCHEME_ANDROID_RESOURCE.equals(uri.getScheme())) {
            if (!"r".equals(mode)) throw new FileNotFoundException("Can't write resources: " + uri);
            return context.getResources().openRawResourceFd(petrelResource(uri));
        }
        if (SCHEME_FILE.equals(uri.getScheme())) {
            return new AssetFileDescriptor(ParcelFileDescriptor.open(new File(uri.getPath()), ParcelFileDescriptor.parseMode(mode)), 0, AssetFileDescriptor.UNKNOWN_LENGTH);
        }
        if ("r".equals(mode)) return openTypedAssetFileDescriptor(uri, "*/*", null, signal);
        ContentProvider provider = provider(uri);
        if (provider == null) throw nothing(uri);
        return provider.openAssetFile(uri, mode, signal);
    }

    public final AssetFileDescriptor openTypedAssetFileDescriptor(Uri uri, String type, Bundle options) throws FileNotFoundException {
        return openTypedAssetFileDescriptor(uri, type, options, null);
    }

    public final AssetFileDescriptor openTypedAssetFileDescriptor(Uri uri, String type, Bundle options, CancellationSignal signal) throws FileNotFoundException {
        ContentProvider provider = provider(uri);
        if (provider == null) throw nothing(uri);
        return provider.openTypedAssetFile(uri, type, options, signal);
    }

    public final AssetFileDescriptor openTypedAssetFile(Uri uri, String type, Bundle options, CancellationSignal signal) throws FileNotFoundException {
        return openTypedAssetFileDescriptor(uri, type, options, signal);
    }

    private ContentProviderClient client(ContentProvider provider) { return provider == null ? null : new ContentProviderClient(provider); }

    public final ContentProviderClient acquireContentProviderClient(Uri uri) { return client(provider(uri)); }
    public final ContentProviderClient acquireContentProviderClient(String name) { return client(petrelProvider(name)); }
    public final ContentProviderClient acquireUnstableContentProviderClient(Uri uri) { return acquireContentProviderClient(uri); }
    public final ContentProviderClient acquireUnstableContentProviderClient(String name) { return acquireContentProviderClient(name); }

    public final void registerContentObserver(Uri uri, boolean below, ContentObserver observer) {
        if (uri == null || observer == null) throw new NullPointerException("uri or observer is null");
        Watch watch = new Watch();
        watch.uri = uri;
        watch.below = below;
        watch.observer = observer;
        synchronized (WATCHES) {
            WATCHES.add(watch);
        }
    }

    public final void unregisterContentObserver(ContentObserver observer) {
        if (observer == null) throw new NullPointerException("observer");
        synchronized (WATCHES) {
            WATCHES.removeIf(one -> one.observer == observer);
        }
    }

    public void notifyChange(Uri uri, ContentObserver from) { notifyChange(uri, from, NOTIFY_SYNC_TO_NETWORK); }
    public void notifyChange(Uri uri, ContentObserver from, boolean sync) { notifyChange(uri, from, sync ? NOTIFY_SYNC_TO_NETWORK : 0); }
    public void notifyChange(Collection<Uri> uris, ContentObserver from, int flags) { for (Uri uri : uris) notifyChange(uri, from, flags); }

    public void notifyChange(Uri uri, ContentObserver from, int flags) {
        if (uri == null) throw new NullPointerException("uri");
        ArrayList<ContentObserver> told = new ArrayList<>();
        synchronized (WATCHES) {
            for (Watch one : WATCHES) {
                if (!java.util.Objects.equals(one.uri.getAuthority(), uri.getAuthority())) continue;
                List<String> own = one.uri.getPathSegments(), path = uri.getPathSegments();
                int common = Math.min(own.size(), path.size());
                if (!own.subList(0, common).equals(path.subList(0, common)) || path.size() > own.size() && !one.below) continue;
                if (path.size() < own.size() && (flags & NOTIFY_SKIP_NOTIFY_FOR_DESCENDANTS) != 0) continue;
                if (!told.contains(one.observer)) told.add(one.observer);
            }
        }
        for (ContentObserver one : told) if (one != from || one.deliverSelfNotifications()) one.dispatchChange(one == from, uri, flags);
    }

    private static final ArrayList<UriPermission> KEPT = new ArrayList<>();

    public void takePersistableUriPermission(Uri uri, int flags) {
        // Whoever can open it now can open it later as well, for it belongs to this app.
        if (provider(uri) == null) throw new SecurityException("No persistable permission grants found for " + uri);
        releasePersistableUriPermission(uri, flags);
        KEPT.add(new UriPermission(uri, flags, System.currentTimeMillis()));
    }

    public void releasePersistableUriPermission(Uri uri, int flags) { KEPT.removeIf(one -> one.getUri().equals(uri)); }
    public List<UriPermission> getPersistedUriPermissions() { return new ArrayList<>(KEPT); }
    public List<UriPermission> getOutgoingPersistedUriPermissions() { return new ArrayList<>(); }

    public android.graphics.Bitmap loadThumbnail(Uri uri, android.util.Size size, CancellationSignal signal) throws IOException {
        try (InputStream in = openInputStream(uri)) {
            android.graphics.Bitmap all = android.graphics.BitmapFactory.decodeStream(in);
            if (all == null) throw new IOException("No picture: " + uri);
            float scale = Math.min(1, Math.min((float) size.getWidth() / all.getWidth(), (float) size.getHeight() / all.getHeight()));
            return android.graphics.Bitmap.createScaledBitmap(all, Math.max(1, (int) (all.getWidth() * scale)), Math.max(1, (int) (all.getHeight() * scale)), true);
        }
    }

    // There are no accounts, so nothing is ever in step with a server.
    public void startSync(Uri uri, Bundle extras) {}
    public void cancelSync(Uri uri) {}
    public static void requestSync(Account account, String authority, Bundle extras) {}
    public static void cancelSync(Account account, String authority) {}
    public static boolean getSyncAutomatically(Account account, String authority) { return false; }
    public static void setSyncAutomatically(Account account, String authority, boolean on) {}
    public static void addPeriodicSync(Account account, String authority, Bundle extras, long seconds) {}
    public static void removePeriodicSync(Account account, String authority, Bundle extras) {}
    public static int getIsSyncable(Account account, String authority) { return 0; }
    public static void setIsSyncable(Account account, String authority, int can) {}
    public static boolean getMasterSyncAutomatically() { return false; }
    public static void setMasterSyncAutomatically(boolean on) {}
    public static boolean isSyncActive(Account account, String authority) { return false; }
    public static boolean isSyncPending(Account account, String authority) { return false; }
    public static Object addStatusChangeListener(int mask, SyncStatusObserver observer) { return observer; }
    public static void removeStatusChangeListener(Object handle) {}
    public static void validateSyncExtrasBundle(Bundle extras) {}
}
