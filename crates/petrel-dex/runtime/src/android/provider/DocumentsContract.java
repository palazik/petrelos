// SPDX-License-Identifier: GPL-3.0-or-later
package android.provider;

import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Point;
import android.net.Uri;
import android.os.CancellationSignal;
import java.io.FileNotFoundException;
import java.util.List;

/** Names and addresses of documents. Nobody gives documents to apps yet, except for files that somebody has picked. */
public final class DocumentsContract {
    public static final String PROVIDER_INTERFACE = "android.content.action.DOCUMENTS_PROVIDER",
        EXTRA_PACKAGE_NAME = "android.intent.extra.PACKAGE_NAME",
        EXTRA_SHOW_ADVANCED = "android.provider.extra.SHOW_ADVANCED", EXTRA_TARGET_URI = "android.content.extra.TARGET_URI",
        QUERY_ARG_DISPLAY_NAME = "android:query-arg-display-name", QUERY_ARG_MIME_TYPES = "android:query-arg-mime-types",
        QUERY_ARG_FILE_SIZE_OVER = "android:query-arg-file-size-over",
        QUERY_ARG_LAST_MODIFIED_AFTER = "android:query-arg-last-modified-after",
        QUERY_ARG_EXCLUDE_MEDIA = "android:query-arg-exclude-media",
        EXTRA_INITIAL_URI = "android.provider.extra.INITIAL_URI", EXTRA_EXCLUDE_SELF = "android.provider.extra.EXCLUDE_SELF",
        EXTRA_EXCLUDED_USERS = "android.provider.extra.EXCLUDED_USERS",
        EXTRA_ORIENTATION = "android.provider.extra.ORIENTATION", EXTRA_PROMPT = "android.provider.extra.PROMPT",
        ACTION_DOCUMENT_SETTINGS = "android.provider.action.DOCUMENT_SETTINGS",
        ACTION_DOCUMENT_ROOT_SETTINGS = "android.provider.action.DOCUMENT_ROOT_SETTINGS", EXTRA_LOADING = "loading",
        EXTRA_INFO = "info", EXTRA_ERROR = "error", EXTRA_RESULT = "result", EXTRA_PARENT_URI = "parentUri",
        EXTRA_URI = "uri", EXTRA_URI_PERMISSIONS = "uriPermissions", EXTRA_OPTIONS = "options";

    public static final class Document {
        private Document() {}
        public static final String COLUMN_DOCUMENT_ID = "document_id", COLUMN_MIME_TYPE = "mime_type",
            COLUMN_DISPLAY_NAME = "_display_name", COLUMN_SUMMARY = "summary", COLUMN_LAST_MODIFIED = "last_modified",
            COLUMN_ICON = "icon", COLUMN_FLAGS = "flags", COLUMN_SIZE = "_size",
            MIME_TYPE_DIR = "vnd.android.document/directory";
        public static final int FLAG_SUPPORTS_THUMBNAIL = 1, FLAG_SUPPORTS_WRITE = 2, FLAG_SUPPORTS_DELETE = 4,
            FLAG_DIR_SUPPORTS_CREATE = 8, FLAG_DIR_PREFERS_GRID = 16, FLAG_DIR_PREFERS_LAST_MODIFIED = 32,
            FLAG_SUPPORTS_RENAME = 64, FLAG_SUPPORTS_COPY = 128, FLAG_SUPPORTS_MOVE = 256, FLAG_VIRTUAL_DOCUMENT = 512,
            FLAG_SUPPORTS_REMOVE = 1024, FLAG_SUPPORTS_SETTINGS = 2048, FLAG_WEB_LINKABLE = 4096, FLAG_PARTIAL = 8192,
            FLAG_SUPPORTS_METADATA = 16384, FLAG_DIR_BLOCKS_OPEN_DOCUMENT_TREE = 32768, FLAG_SUPPORTS_TRASH = 65536,
            FLAG_SUPPORTS_RESTORE = 131072;
    }

    public static final class Root {
        private Root() {}
        public static final String COLUMN_ROOT_ID = "root_id", COLUMN_FLAGS = "flags", COLUMN_ICON = "icon",
            COLUMN_TITLE = "title", COLUMN_SUMMARY = "summary", COLUMN_DOCUMENT_ID = "document_id",
            COLUMN_AVAILABLE_BYTES = "available_bytes", COLUMN_CAPACITY_BYTES = "capacity_bytes",
            COLUMN_MIME_TYPES = "mime_types", COLUMN_QUERY_ARGS = "query_args", MIME_TYPE_ITEM = "vnd.android.document/root";
        public static final int FLAG_SUPPORTS_CREATE = 1, FLAG_LOCAL_ONLY = 2, FLAG_SUPPORTS_RECENTS = 4,
            FLAG_SUPPORTS_SEARCH = 8, FLAG_SUPPORTS_IS_CHILD = 16, FLAG_SUPPORTS_EJECT = 32, FLAG_EMPTY = 64,
            FLAG_ADVANCED = 65536, FLAG_HAS_SETTINGS = 131072, FLAG_REMOVABLE_SD = 262144, FLAG_REMOVABLE_USB = 524288;
    }

    private DocumentsContract() {}
    private static Uri.Builder of(String authority) { return new Uri.Builder().scheme("content").authority(authority); }
    private static String after(Uri uri, String name) { List<String> all = uri.getPathSegments(); int at = all.indexOf(name); return at >= 0 && at + 1 < all.size() ? all.get(at + 1) : null; }
    public static boolean isDocumentUri(Context context, Uri uri) { return uri != null && "content".equals(uri.getScheme()) && uri.getAuthority() != null && uri.getAuthority().endsWith(".documents") && after(uri, "document") != null; }
    public static boolean isTreeUri(Uri uri) { return !uri.getPathSegments().isEmpty() && uri.getPathSegments().get(0).equals("tree"); }
    public static Uri buildRootUri(String authority, String root) { return of(authority).appendPath("root").appendPath(root).build(); }
    public static Uri buildRootsUri(String authority) { return of(authority).appendPath("root").build(); }
    public static Uri buildDocumentUri(String authority, String id) { return of(authority).appendPath("document").appendPath(id).build(); }
    public static Uri buildTreeDocumentUri(String authority, String id) { return of(authority).appendPath("tree").appendPath(id).build(); }
    public static Uri buildChildDocumentsUri(String authority, String id) { return of(authority).appendPath("document").appendPath(id).appendPath("children").build(); }
    public static Uri buildDocumentUriUsingTree(Uri tree, String id) { return of(tree.getAuthority()).appendPath("tree").appendPath(getTreeDocumentId(tree)).appendPath("document").appendPath(id).build(); }
    public static Uri buildChildDocumentsUriUsingTree(Uri tree, String id) { return of(tree.getAuthority()).appendPath("tree").appendPath(getTreeDocumentId(tree)).appendPath("document").appendPath(id).appendPath("children").build(); }
    public static String getRootId(Uri uri) { return after(uri, "root"); }

    public static String getDocumentId(Uri uri) {
        String id = after(uri, "document");
        if (id == null) throw new IllegalArgumentException("Invalid URI: " + uri);
        return id;
    }

    public static String getTreeDocumentId(Uri uri) {
        String id = after(uri, "tree");
        if (id == null) throw new IllegalArgumentException("Invalid URI: " + uri);
        return id;
    }

    public static Bitmap getDocumentThumbnail(ContentResolver from, Uri uri, Point size, CancellationSignal signal) throws FileNotFoundException { return null; }
    public static Uri createDocument(ContentResolver in, Uri parent, String type, String name) throws FileNotFoundException { throw new FileNotFoundException("Cannot create a document in " + parent); }
    public static Uri renameDocument(ContentResolver in, Uri uri, String name) throws FileNotFoundException { throw new FileNotFoundException("Cannot rename " + uri); }
    public static boolean deleteDocument(ContentResolver in, Uri uri) throws FileNotFoundException { throw new FileNotFoundException("Cannot delete " + uri); }
    public static Uri copyDocument(ContentResolver in, Uri uri, Uri to) throws FileNotFoundException { throw new FileNotFoundException("Cannot copy " + uri); }
    public static Uri moveDocument(ContentResolver in, Uri uri, Uri from, Uri to) throws FileNotFoundException { throw new FileNotFoundException("Cannot move " + uri); }
    public static android.content.IntentSender createWebLinkIntent(ContentResolver in, Uri uri, android.os.Bundle options) { return null; }
    public static boolean removeDocument(ContentResolver in, Uri uri, Uri parent) throws FileNotFoundException { throw new FileNotFoundException("Cannot remove " + uri); }
}
