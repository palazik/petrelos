// SPDX-License-Identifier: GPL-3.0-or-later
package android.os.storage;

import java.io.File;
import java.util.Collections;
import java.util.List;

public class StorageManager {
    private final StorageVolume only = new StorageVolume();
    StorageManager() {}
    public List<StorageVolume> getStorageVolumes() { return Collections.singletonList(only); }
    public List<StorageVolume> getRecentStorageVolumes() { return getStorageVolumes(); }
    public StorageVolume getPrimaryStorageVolume() { return only; }
    public StorageVolume getStorageVolume(File file) { return only; }
    public StorageVolume getStorageVolume(android.net.Uri uri) { return only; }
    public boolean isEncrypted(File file) { return false; }
    public boolean isObbMounted(String path) { return false; }
    public long getAllocatableBytes(java.util.UUID id) { return new android.os.StatFs("/").getAvailableBytes(); }
    public long getCacheQuotaBytes(java.util.UUID id) { return 64L << 20; }
    public long getCacheSizeBytes(java.util.UUID id) { return 0; }
}
