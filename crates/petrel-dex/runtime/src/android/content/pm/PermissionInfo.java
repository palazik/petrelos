// SPDX-License-Identifier: GPL-3.0-or-later
package android.content.pm;

import android.os.Parcel;
import android.os.Parcelable;

public class PermissionInfo extends PackageItemInfo implements Parcelable {
    public static final int PROTECTION_NORMAL = 0, PROTECTION_DANGEROUS = 1, PROTECTION_SIGNATURE = 2, PROTECTION_INTERNAL = 4, PROTECTION_FLAG_PRIVILEGED = 16,
        PROTECTION_FLAG_DEVELOPMENT = 32, PROTECTION_FLAG_APPOP = 64, PROTECTION_FLAG_PRE23 = 128, PROTECTION_FLAG_INSTALLER = 256, PROTECTION_FLAG_RUNTIME_ONLY = 8192,
        PROTECTION_FLAG_INSTANT = 4096, PROTECTION_MASK_BASE = 15, PROTECTION_MASK_FLAGS = 0xfff0, FLAG_COSTS_MONEY = 1, FLAG_INSTALLED = 0x40000000,
        FLAG_HARD_RESTRICTED = 4, FLAG_SOFT_RESTRICTED = 8, FLAG_IMMUTABLY_RESTRICTED = 16;
    public static final Parcelable.Creator<PermissionInfo> CREATOR = new Parcelable.Creator<PermissionInfo>() {
        public PermissionInfo createFromParcel(Parcel in) { return (PermissionInfo) in.readValue(null); }
        public PermissionInfo[] newArray(int size) { return new PermissionInfo[size]; }
    };

    public int protectionLevel, flags, descriptionRes;
    public String group;
    public CharSequence nonLocalizedDescription;

    public int getProtection() { return protectionLevel & PROTECTION_MASK_BASE; }
    public int getProtectionFlags() { return protectionLevel & ~PROTECTION_MASK_BASE; }
    public CharSequence loadDescription(PackageManager manager) { return nonLocalizedDescription; }
    public int describeContents() { return 0; }
}
