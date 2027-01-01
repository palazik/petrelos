// SPDX-License-Identifier: GPL-3.0-or-later
package android.os.storage;

import android.content.Context;
import android.content.Intent;
import android.os.Environment;
import java.io.File;

public final class StorageVolume {
    public static final String EXTRA_STORAGE_VOLUME = "android.os.storage.extra.STORAGE_VOLUME";
    StorageVolume() {}
    public String getDescription(Context context) { return "Internal storage"; }
    public boolean isPrimary() { return true; }
    public boolean isRemovable() { return false; }
    public boolean isEmulated() { return true; }
    public String getUuid() { return null; }
    public String getMediaStoreVolumeName() { return "external_primary"; }
    public String getState() { return Environment.getExternalStorageState(); }
    public File getDirectory() { return Environment.getExternalStorageDirectory(); }
    public Intent createAccessIntent(String directory) { return null; }
    public Intent createOpenDocumentTreeIntent() { return new Intent("android.intent.action.OPEN_DOCUMENT_TREE"); }
}
