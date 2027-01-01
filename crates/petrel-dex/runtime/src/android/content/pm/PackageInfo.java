// SPDX-License-Identifier: GPL-3.0-or-later
package android.content.pm;

import android.os.Parcel;
import android.os.Parcelable;

public class PackageInfo implements Parcelable {
    public static final int REQUESTED_PERMISSION_REQUIRED = 1, REQUESTED_PERMISSION_GRANTED = 2, REQUESTED_PERMISSION_NEVER_FOR_LOCATION = 0x10000,
        INSTALL_LOCATION_AUTO = 0, INSTALL_LOCATION_INTERNAL_ONLY = 1, INSTALL_LOCATION_PREFER_EXTERNAL = 2;
    public static final Parcelable.Creator<PackageInfo> CREATOR = new Parcelable.Creator<PackageInfo>() {
        public PackageInfo createFromParcel(Parcel in) { return (PackageInfo) in.readValue(null); }
        public PackageInfo[] newArray(int size) { return new PackageInfo[size]; }
    };

    public String packageName, versionName, sharedUserId;
    public String[] splitNames = {}, requestedPermissions;
    public int versionCode, baseRevisionCode, sharedUserLabel, installLocation;
    public int[] splitRevisionCodes = {}, gids, requestedPermissionsFlags;
    public ApplicationInfo applicationInfo;
    public long firstInstallTime, lastUpdateTime;
    public ActivityInfo[] activities, receivers;
    public ServiceInfo[] services;
    public ProviderInfo[] providers;
    public InstrumentationInfo[] instrumentation;
    public PermissionInfo[] permissions;
    public Signature[] signatures;
    public SigningInfo signingInfo;
    public ConfigurationInfo[] configPreferences;
    public FeatureInfo[] reqFeatures;
    public FeatureGroupInfo[] featureGroups;
    public boolean isApex;

    public long getLongVersionCode() { return versionCode; }
    public void setLongVersionCode(long code) { versionCode = (int) code; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeValue(this); }
    public String toString() { return "PackageInfo{" + packageName + "}"; }
}
