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

public interface ContentInterface {
    Cursor query(Uri uri, String[] columns, Bundle args, CancellationSignal signal) throws RemoteException;
    String getType(Uri uri) throws RemoteException;
    String[] getStreamTypes(Uri uri, String filter) throws RemoteException;
    Uri canonicalize(Uri uri) throws RemoteException;
    Uri uncanonicalize(Uri uri) throws RemoteException;
    boolean refresh(Uri uri, Bundle extras, CancellationSignal signal) throws RemoteException;
    Uri insert(Uri uri, ContentValues values, Bundle extras) throws RemoteException;
    int bulkInsert(Uri uri, ContentValues[] values) throws RemoteException;
    int delete(Uri uri, Bundle extras) throws RemoteException;
    int update(Uri uri, ContentValues values, Bundle extras) throws RemoteException;
    ParcelFileDescriptor openFile(Uri uri, String mode, CancellationSignal signal) throws RemoteException, FileNotFoundException;
    AssetFileDescriptor openAssetFile(Uri uri, String mode, CancellationSignal signal) throws RemoteException, FileNotFoundException;
    AssetFileDescriptor openTypedAssetFile(Uri uri, String type, Bundle options, CancellationSignal signal) throws RemoteException, FileNotFoundException;
    ContentProviderResult[] applyBatch(String authority, ArrayList<ContentProviderOperation> operations) throws RemoteException, OperationApplicationException;
    Bundle call(String authority, String method, String argument, Bundle extras) throws RemoteException;
}
