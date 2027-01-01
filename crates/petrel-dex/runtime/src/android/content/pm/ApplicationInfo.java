// SPDX-License-Identifier: GPL-3.0-or-later
package android.content.pm;

import android.graphics.drawable.Drawable;
import android.os.Parcel;
import android.os.Parcelable;

public class ApplicationInfo extends PackageItemInfo implements Parcelable {
    public static final int FLAG_SYSTEM = 1, FLAG_DEBUGGABLE = 2, FLAG_HAS_CODE = 4, FLAG_PERSISTENT = 8,
        FLAG_FACTORY_TEST = 16, FLAG_ALLOW_TASK_REPARENTING = 32, FLAG_ALLOW_CLEAR_USER_DATA = 64,
        FLAG_UPDATED_SYSTEM_APP = 128, FLAG_TEST_ONLY = 256, FLAG_SUPPORTS_SMALL_SCREENS = 512,
        FLAG_SUPPORTS_NORMAL_SCREENS = 1024, FLAG_SUPPORTS_LARGE_SCREENS = 2048, FLAG_RESIZEABLE_FOR_SCREENS = 4096,
        FLAG_SUPPORTS_SCREEN_DENSITIES = 8192, FLAG_VM_SAFE_MODE = 16384, FLAG_ALLOW_BACKUP = 32768,
        FLAG_KILL_AFTER_RESTORE = 65536, FLAG_RESTORE_ANY_VERSION = 131072, FLAG_EXTERNAL_STORAGE = 262144,
        FLAG_SUPPORTS_XLARGE_SCREENS = 524288, FLAG_LARGE_HEAP = 1048576, FLAG_STOPPED = 2097152,
        FLAG_SUPPORTS_RTL = 4194304, FLAG_INSTALLED = 8388608, FLAG_IS_DATA_ONLY = 16777216, FLAG_IS_GAME = 33554432,
        FLAG_FULL_BACKUP_ONLY = 67108864, FLAG_USES_CLEARTEXT_TRAFFIC = 134217728, FLAG_EXTRACT_NATIVE_LIBS = 268435456,
        FLAG_HARDWARE_ACCELERATED = 536870912, FLAG_SUSPENDED = 1073741824, FLAG_MULTIARCH = -2147483648,
        CATEGORY_UNDEFINED = -1, CATEGORY_GAME = 0, CATEGORY_AUDIO = 1, CATEGORY_VIDEO = 2, CATEGORY_IMAGE = 3,
        CATEGORY_SOCIAL = 4, CATEGORY_NEWS = 5, CATEGORY_MAPS = 6, CATEGORY_PRODUCTIVITY = 7, CATEGORY_ACCESSIBILITY = 8,
        GWP_ASAN_DEFAULT = -1, GWP_ASAN_NEVER = 0, GWP_ASAN_ALWAYS = 1, MEMTAG_DEFAULT = -1, MEMTAG_OFF = 0,
        MEMTAG_ASYNC = 1, MEMTAG_SYNC = 2, RAW_EXTERNAL_STORAGE_ACCESS_DEFAULT = 0,
        RAW_EXTERNAL_STORAGE_ACCESS_REQUESTED = 1, RAW_EXTERNAL_STORAGE_ACCESS_NOT_REQUESTED = 2;
    public static final Parcelable.Creator<ApplicationInfo> CREATOR = new Parcelable.Creator<ApplicationInfo>() {
        public ApplicationInfo createFromParcel(Parcel in) { return (ApplicationInfo) in.readValue(null); }
        public ApplicationInfo[] newArray(int size) { return new ApplicationInfo[size]; }
    };

    public static class DisplayNameComparator implements java.util.Comparator<ApplicationInfo> {
        private final PackageManager manager;

        public DisplayNameComparator(PackageManager manager) {
            this.manager = manager;
        }

        public final int compare(ApplicationInfo a, ApplicationInfo b) { return a.loadLabel(manager).toString().compareToIgnoreCase(b.loadLabel(manager).toString()); }
    }

    public String taskAffinity, permission, processName, className, manageSpaceActivityName, backupAgentName, sourceDir, publicSourceDir, dataDir,
        deviceProtectedDataDir, nativeLibraryDir, appComponentFactory;
    public String[] splitNames, splitSourceDirs, splitPublicSourceDirs, sharedLibraryFiles;
    public int descriptionRes, theme, flags, requiresSmallestWidthDp, compatibleWidthLimitDp, largestWidthLimitDp, uid, targetSdkVersion, minSdkVersion,
        compileSdkVersion, uiOptions, category = CATEGORY_UNDEFINED;
    public boolean enabled = true;
    public java.util.UUID storageUuid;

    public ApplicationInfo() {}

    public ApplicationInfo(ApplicationInfo other) {
        super(other);
        taskAffinity = other.taskAffinity;
        permission = other.permission;
        processName = other.processName;
        className = other.className;
        manageSpaceActivityName = other.manageSpaceActivityName;
        backupAgentName = other.backupAgentName;
        sourceDir = other.sourceDir;
        publicSourceDir = other.publicSourceDir;
        dataDir = other.dataDir;
        deviceProtectedDataDir = other.deviceProtectedDataDir;
        nativeLibraryDir = other.nativeLibraryDir;
        appComponentFactory = other.appComponentFactory;
        splitNames = other.splitNames;
        splitSourceDirs = other.splitSourceDirs;
        splitPublicSourceDirs = other.splitPublicSourceDirs;
        sharedLibraryFiles = other.sharedLibraryFiles;
        descriptionRes = other.descriptionRes;
        theme = other.theme;
        flags = other.flags;
        uid = other.uid;
        targetSdkVersion = other.targetSdkVersion;
        minSdkVersion = other.minSdkVersion;
        compileSdkVersion = other.compileSdkVersion;
        uiOptions = other.uiOptions;
        category = other.category;
        enabled = other.enabled;
    }

    protected ApplicationInfo getApplicationInfo() { return this; }
    public CharSequence loadDescription(PackageManager manager) { return descriptionRes == 0 ? null : manager.getText(packageName, descriptionRes, this); }
    public static CharSequence getCategoryTitle(android.content.Context context, int category) { return null; }
    public boolean isVirtualPreload() { return false; }
    public boolean isProfileableByShell() { return false; }
    public void dump(android.util.Printer printer, String prefix) { printer.println(prefix + this); }
    public int describeContents() { return 0; }
    public String toString() { return "ApplicationInfo{" + packageName + "}"; }
}
