// SPDX-License-Identifier: GPL-3.0-or-later
package android.content.pm;

public class PermissionGroupInfo extends PackageItemInfo {
    public static final int FLAG_PERSONAL_INFO = 1;

    public int descriptionRes, flags, priority;
    public CharSequence nonLocalizedDescription;

    public CharSequence loadDescription(PackageManager manager) { return nonLocalizedDescription; }
}
