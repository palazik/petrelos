// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.pm.ProviderInfo;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.DocumentsContract;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.Arrays;
import java.util.LinkedHashMap;

/**
 * Files of the phone that the user has chosen for this app. Each has a number, and the phone knows which
 * file that is. Open ones are kept whole, under paths like `doc:3`, and go back when they are closed.
 */
public final class Documents extends ContentProvider {
    public static final String AUTHORITY = "org.petrelos.documents", PLACE = "doc:";
    private static final int MOST = 8;
    private static final LinkedHashMap<String, Document> OPEN = new LinkedHashMap<>();
    private static Documents one;

    private static final class Document {
        byte[] bytes;
        int length;
        boolean changed;
    }

    static synchronized Documents get() {
        if (one == null) {
            ProviderInfo info = new ProviderInfo();
            info.authority = AUTHORITY;
            info.name = Documents.class.getName();
            info.packageName = "org.petrelos.files";
            info.exported = info.grantUriPermissions = true;
            one = new Documents();
            one.attachInfo(AppContext.app(), info);
        }
        return one;
    }

    static Uri uri(String number) { return DocumentsContract.buildDocumentUri(AUTHORITY, number); }

    // ---- Open files

    private static long number(String path) throws FileNotFoundException {
        try {
            return Long.parseLong(path.substring(PLACE.length()));
        } catch (NumberFormatException e) {
            throw new FileNotFoundException(path);
        }
    }

    private static Document at(String path) {
        synchronized (OPEN) {
            return OPEN.get(path);
        }
    }

    private static void put(String path, byte[] bytes, boolean changed) {
        Document made = new Document();
        made.bytes = bytes;
        made.length = bytes.length;
        made.changed = changed;
        synchronized (OPEN) {
            OPEN.remove(path);
            OPEN.put(path, made);
            java.util.Iterator<Document> all = OPEN.values().iterator();
            while (OPEN.size() > MOST && all.hasNext()) if (!all.next().changed) all.remove();
        }
    }

    static long length(String path) {
        Document file = at(path);
        return file == null ? -1 : file.length;
    }

    /** Fetches it, unless the app has written something that is not saved yet. */
    static void open(String path) throws FileNotFoundException {
        Document file = at(path);
        if (file != null && file.changed) return;
        try {
            put(path, Host.documentRead(number(path)), false);
        } catch (FileNotFoundException e) {
            throw e;
        } catch (IOException e) {
            throw new FileNotFoundException(e.getMessage());
        }
    }

    static void create(String path, boolean keep) throws FileNotFoundException {
        if (keep) open(path);
        else put(path, new byte[0], number(path) >= 0);
    }

    static int read(String path, long at, byte[] out, int start, int count) {
        Document file = at(path);
        int n = file == null ? 0 : (int) Math.min(count, file.length - at);
        if (n <= 0) return -1;
        System.arraycopy(file.bytes, (int) at, out, start, n);
        return n;
    }

    static void write(String path, long at, byte[] bytes, int start, int count) throws IOException {
        Document file = at(path);
        if (file == null) throw new IOException("Stream Closed");
        long end = at + count;
        if (end > Files.ROOM) throw new IOException("File too large");
        if (end > file.bytes.length) file.bytes = Arrays.copyOf(file.bytes, (int) Math.min(Files.ROOM, Math.max(end, file.bytes.length * 2L)));
        System.arraycopy(bytes, start, file.bytes, (int) at, count);
        file.length = Math.max(file.length, (int) end);
        file.changed = true;
    }

    static void cut(String path, long length) {
        Document file = at(path);
        if (file == null || length >= file.length) return;
        Arrays.fill(file.bytes, (int) length, file.length, (byte) 0);
        file.length = (int) length;
        file.changed = true;
    }

    /** Somebody is done with it. */
    static void close(String path) throws IOException {
        Document file = at(path);
        if (file == null || !file.changed) return;
        file.changed = false;
        Host.documentWrite(number(path), Arrays.copyOf(file.bytes, file.length));
    }

    /** Saves what an app has written and not closed, before nobody sees it any more. */
    static void closeAll() {
        String[] all;
        synchronized (OPEN) {
            all = OPEN.keySet().toArray(new String[0]);
        }
        for (String path : all) {
            try {
                close(path);
            } catch (IOException e) {
                Host.problem("A document was not saved: " + e.getMessage());
            }
        }
    }

    // ---- What apps ask about them

    private static String path(Uri uri) { return PLACE + DocumentsContract.getDocumentId(uri); }

    private static String name(Uri uri) {
        String path = path(uri);
        try {
            String known = Host.documentName(number(path));
            if (known != null) return known;
            open(path);
            return Host.documentName(number(path));
        } catch (IOException e) {
            return null;
        }
    }

    public boolean onCreate() { return true; }

    public Cursor query(Uri uri, String[] columns, String where, String[] args, String order) {
        String name = name(uri);
        if (name == null) return null;
        if (columns == null) columns = new String[] {"document_id", "_display_name", "mime_type", "_size", "flags"};
        Object[] row = new Object[columns.length];
        for (int i = 0; i < row.length; i++) {
            switch (columns[i]) {
                case "document_id": row[i] = DocumentsContract.getDocumentId(uri); break;
                case "_display_name": row[i] = name; break;
                case "mime_type": row[i] = getType(uri); break;
                case "_size": row[i] = size(uri); break;
                case "flags": row[i] = DocumentsContract.Document.FLAG_SUPPORTS_WRITE; break;
                default: break;
            }
        }
        MatrixCursor out = new MatrixCursor(columns);
        out.addRow(row);
        return out;
    }

    private static Long size(Uri uri) {
        try {
            open(path(uri));
            return length(path(uri));
        } catch (IOException e) {
            return null;
        }
    }

    public String getType(Uri uri) {
        String name = name(uri);
        if (name == null) return null;
        String type = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substring(name.lastIndexOf('.') + 1));
        return type == null ? "application/octet-stream" : type;
    }

    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        return ParcelFileDescriptor.open(new File(path(uri)), ParcelFileDescriptor.parseMode(mode));
    }

    public Uri insert(Uri uri, ContentValues values) { throw new UnsupportedOperationException("insert"); }
    public int delete(Uri uri, String where, String[] args) { throw new UnsupportedOperationException("delete"); }
    public int update(Uri uri, ContentValues values, String where, String[] args) { throw new UnsupportedOperationException("update"); }
}
