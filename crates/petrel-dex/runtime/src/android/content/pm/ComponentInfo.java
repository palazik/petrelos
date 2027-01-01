// SPDX-License-Identifier: GPL-3.0-or-later
package android.content.pm;

import android.graphics.drawable.Drawable;
import android.os.Parcel;

public class ComponentInfo extends PackageItemInfo {
    public ApplicationInfo applicationInfo;
    public String processName, splitName;
    public String[] attributionTags;
    public int descriptionRes;
    public boolean enabled = true, exported, directBootAware;

    public ComponentInfo() {}

    public ComponentInfo(ComponentInfo other) {
        super(other);
        applicationInfo = other.applicationInfo;
        processName = other.processName;
        splitName = other.splitName;
        attributionTags = other.attributionTags;
        descriptionRes = other.descriptionRes;
        enabled = other.enabled;
        exported = other.exported;
        directBootAware = other.directBootAware;
    }

    protected ComponentInfo(Parcel in) {
        this((ComponentInfo) in.readValue(null));
    }

    protected ApplicationInfo getApplicationInfo() { return applicationInfo; }

    public CharSequence loadLabel(PackageManager manager) {
        if (nonLocalizedLabel != null) return nonLocalizedLabel;
        CharSequence label = labelRes == 0 ? null : manager.getText(packageName, labelRes, applicationInfo);
        return label != null ? label : applicationInfo != null ? applicationInfo.loadLabel(manager) : name;
    }

    public boolean isEnabled() { return enabled && (applicationInfo == null || applicationInfo.enabled); }
    public final int getIconResource() { return icon != 0 || applicationInfo == null ? icon : applicationInfo.icon; }
    public final int getLogoResource() { return logo != 0 || applicationInfo == null ? logo : applicationInfo.logo; }
    public final int getBannerResource() { return banner != 0 || applicationInfo == null ? banner : applicationInfo.banner; }
    protected Drawable loadDefaultIcon(PackageManager manager) { return applicationInfo == null ? super.loadDefaultIcon(manager) : applicationInfo.loadIcon(manager); }
    protected Drawable loadDefaultBanner(PackageManager manager) { return applicationInfo == null ? null : applicationInfo.loadBanner(manager); }
    protected Drawable loadDefaultLogo(PackageManager manager) { return applicationInfo == null ? null : applicationInfo.loadLogo(manager); }
}
