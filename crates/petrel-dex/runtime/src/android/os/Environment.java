// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

import java.io.File;

/** The shared storage that an app sees is its own. */
public class Environment {
    public static final String MEDIA_MOUNTED = "mounted", MEDIA_UNMOUNTED = "unmounted", MEDIA_UNKNOWN = "unknown";
    public static final String DIRECTORY_MUSIC = "Music", DIRECTORY_PICTURES = "Pictures", DIRECTORY_MOVIES = "Movies",
        DIRECTORY_DOWNLOADS = "Download", DIRECTORY_DCIM = "DCIM", DIRECTORY_DOCUMENTS = "Documents",
        DIRECTORY_ALARMS = "Alarms", DIRECTORY_NOTIFICATIONS = "Notifications", DIRECTORY_RINGTONES = "Ringtones",
        DIRECTORY_PODCASTS = "Podcasts";

    public static File getExternalStorageDirectory() { return new File(petrel.Files.SHARED); }
    public static File getExternalStoragePublicDirectory(String kind) { return new File(petrel.Files.SHARED, kind); }
    public static String getExternalStorageState() { return MEDIA_MOUNTED; }
    public static String getExternalStorageState(File file) { return MEDIA_MOUNTED; }
    public static String getStorageState(File file) { return MEDIA_MOUNTED; }
    public static boolean isExternalStorageRemovable() { return false; }
    public static boolean isExternalStorageEmulated() { return true; }
    public static boolean isExternalStorageManager() { return true; }
    public static File getDataDirectory() { return new File("/data"); }
    public static File getRootDirectory() { return new File("/system"); }
    public static File getDownloadCacheDirectory() { return new File("/cache"); }
}
