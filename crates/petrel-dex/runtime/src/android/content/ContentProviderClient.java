// SPDX-License-Identifier: GPL-3.0-or-later
package android.content;

import android.content.res.AssetFileDescriptor;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import android.os.RemoteException;
import java.io.FileNotFoundException;
import java.util.ArrayList;

public class ContentProviderClient implements ContentInterface, AutoCloseable {
    private final ContentProvider provider;
    private boolean closed;

    ContentProviderClient(ContentProvider provider) {
        this.provider = provider;
    }

    public Cursor query(Uri uri, String[] columns, String where, String[] args, String order) throws RemoteException { return provider.query(uri, columns, where, args, order); }
    public Cursor query(Uri uri, String[] columns, String where, String[] args, String order, CancellationSignal signal) throws RemoteException { return provider.query(uri, columns, where, args, order, signal); }
    public Cursor query(Uri uri, String[] columns, Bundle args, CancellationSignal signal) throws RemoteException { return provider.query(uri, columns, args, signal); }
    public String getType(Uri uri) throws RemoteException { return provider.getType(uri); }
    public String[] getStreamTypes(Uri uri, String filter) throws RemoteException { return provider.getStreamTypes(uri, filter); }
    public final Uri canonicalize(Uri uri) throws RemoteException { return provider.canonicalize(uri); }
    public final Uri uncanonicalize(Uri uri) throws RemoteException { return provider.uncanonicalize(uri); }
    public boolean refresh(Uri uri, Bundle extras, CancellationSignal signal) throws RemoteException { return provider.refresh(uri, extras, signal); }
    public Uri insert(Uri uri, ContentValues values) throws RemoteException { return provider.insert(uri, values); }
    public Uri insert(Uri uri, ContentValues values, Bundle extras) throws RemoteException { return provider.insert(uri, values, extras); }
    public int bulkInsert(Uri uri, ContentValues[] values) throws RemoteException { return provider.bulkInsert(uri, values); }
    public int delete(Uri uri, String where, String[] args) throws RemoteException { return provider.delete(uri, where, args); }
    public int delete(Uri uri, Bundle extras) throws RemoteException { return provider.delete(uri, extras); }
    public int update(Uri uri, ContentValues values, String where, String[] args) throws RemoteException { return provider.update(uri, values, where, args); }
    public int update(Uri uri, ContentValues values, Bundle extras) throws RemoteException { return provider.update(uri, values, extras); }
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws RemoteException, FileNotFoundException { return provider.openFile(uri, mode); }
    public ParcelFileDescriptor openFile(Uri uri, String mode, CancellationSignal signal) throws RemoteException, FileNotFoundException { return provider.openFile(uri, mode, signal); }
    public AssetFileDescriptor openAssetFile(Uri uri, String mode) throws RemoteException, FileNotFoundException { return provider.openAssetFile(uri, mode); }
    public AssetFileDescriptor openAssetFile(Uri uri, String mode, CancellationSignal signal) throws RemoteException, FileNotFoundException { return provider.openAssetFile(uri, mode, signal); }
    public final AssetFileDescriptor openTypedAssetFileDescriptor(Uri uri, String type, Bundle options) throws RemoteException, FileNotFoundException { return provider.openTypedAssetFile(uri, type, options); }
    public final AssetFileDescriptor openTypedAssetFileDescriptor(Uri uri, String type, Bundle options, CancellationSignal signal) throws RemoteException, FileNotFoundException { return provider.openTypedAssetFile(uri, type, options, signal); }
    public final AssetFileDescriptor openTypedAssetFile(Uri uri, String type, Bundle options, CancellationSignal signal) throws RemoteException, FileNotFoundException { return provider.openTypedAssetFile(uri, type, options, signal); }
    public ContentProviderResult[] applyBatch(ArrayList<ContentProviderOperation> operations) throws RemoteException, OperationApplicationException { return provider.applyBatch(operations); }
    public ContentProviderResult[] applyBatch(String authority, ArrayList<ContentProviderOperation> operations) throws RemoteException, OperationApplicationException { return provider.applyBatch(authority, operations); }
    public Bundle call(String method, String argument, Bundle extras) throws RemoteException { return provider.call(method, argument, extras); }
    public Bundle call(String authority, String method, String argument, Bundle extras) throws RemoteException { return provider.call(authority, method, argument, extras); }
    public void close() { closed = true; }
    public ContentProvider getLocalContentProvider() { return provider; }

    public boolean release() {
        boolean was = closed;
        closed = true;
        return !was;
    }
}
