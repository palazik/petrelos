// SPDX-License-Identifier: GPL-3.0-or-later
package android.content.pm;

import android.os.Parcel;
import android.os.Parcelable;
import android.os.PatternMatcher;

public final class ProviderInfo extends ComponentInfo implements Parcelable {
    public static final int FLAG_SINGLE_USER = 0x40000000;
    public static final Parcelable.Creator<ProviderInfo> CREATOR = new Parcelable.Creator<ProviderInfo>() {
        public ProviderInfo createFromParcel(Parcel in) { return (ProviderInfo) in.readValue(null); }
        public ProviderInfo[] newArray(int size) { return new ProviderInfo[size]; }
    };

    public String authority, readPermission, writePermission;
    public boolean grantUriPermissions, forceUriPermissions, multiprocess, isSyncable;
    public PatternMatcher[] uriPermissionPatterns;
    public PathPermission[] pathPermissions;
    public int initOrder, flags;

    public ProviderInfo() {}

    public ProviderInfo(ProviderInfo other) {
        super(other);
        authority = other.authority;
        readPermission = other.readPermission;
        writePermission = other.writePermission;
        grantUriPermissions = other.grantUriPermissions;
        forceUriPermissions = other.forceUriPermissions;
        multiprocess = other.multiprocess;
        isSyncable = other.isSyncable;
        uriPermissionPatterns = other.uriPermissionPatterns;
        pathPermissions = other.pathPermissions;
        initOrder = other.initOrder;
        flags = other.flags;
    }

    public int describeContents() { return 0; }
    public String toString() { return "ContentProviderInfo{name=" + authority + " className=" + name + "}"; }
}
