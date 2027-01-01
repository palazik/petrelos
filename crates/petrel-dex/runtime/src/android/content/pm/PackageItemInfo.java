// SPDX-License-Identifier: GPL-3.0-or-later
package android.content.pm;

import android.content.res.XmlResourceParser;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Parcel;

public class PackageItemInfo {
    public String name, packageName;
    public int labelRes, icon, banner, logo;
    public CharSequence nonLocalizedLabel;
    public Bundle metaData;

    public static class DisplayNameComparator implements java.util.Comparator<PackageItemInfo> {
        private final PackageManager manager;

        public DisplayNameComparator(PackageManager manager) {
            this.manager = manager;
        }

        public final int compare(PackageItemInfo a, PackageItemInfo b) { return a.loadLabel(manager).toString().compareToIgnoreCase(b.loadLabel(manager).toString()); }
    }

    public PackageItemInfo() {}

    public PackageItemInfo(PackageItemInfo other) {
        name = other.name;
        packageName = other.packageName;
        labelRes = other.labelRes;
        icon = other.icon;
        banner = other.banner;
        logo = other.logo;
        nonLocalizedLabel = other.nonLocalizedLabel;
        metaData = other.metaData;
    }

    protected PackageItemInfo(Parcel in) {
        this((PackageItemInfo) in.readValue(null));
    }

    protected ApplicationInfo getApplicationInfo() { return null; }

    public CharSequence loadLabel(PackageManager manager) {
        if (nonLocalizedLabel != null) return nonLocalizedLabel;
        CharSequence label = labelRes == 0 ? null : manager.getText(packageName, labelRes, getApplicationInfo());
        return label != null ? label : name != null ? name : packageName;
    }

    public Drawable loadUnbadgedIcon(PackageManager manager) { return loadIcon(manager); }

    public Drawable loadIcon(PackageManager manager) {
        Drawable found = icon == 0 ? null : manager.getDrawable(packageName, icon, getApplicationInfo());
        return found != null ? found : loadDefaultIcon(manager);
    }

    protected Drawable loadDefaultIcon(PackageManager manager) { return manager.getDefaultActivityIcon(); }
    public Drawable loadBanner(PackageManager manager) { return banner == 0 ? loadDefaultBanner(manager) : manager.getDrawable(packageName, banner, getApplicationInfo()); }
    protected Drawable loadDefaultBanner(PackageManager manager) { return null; }
    public Drawable loadLogo(PackageManager manager) { return logo == 0 ? loadDefaultLogo(manager) : manager.getDrawable(packageName, logo, getApplicationInfo()); }
    protected Drawable loadDefaultLogo(PackageManager manager) { return null; }

    public XmlResourceParser loadXmlMetaData(PackageManager manager, String name) {
        int id = metaData == null ? 0 : metaData.getInt(name);
        return id == 0 ? null : manager.getXml(packageName, id, getApplicationInfo());
    }

    public void writeToParcel(Parcel out, int flags) { out.writeValue(this); }
}
