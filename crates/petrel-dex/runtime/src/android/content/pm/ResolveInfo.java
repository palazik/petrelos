// SPDX-License-Identifier: GPL-3.0-or-later
package android.content.pm;

import android.content.IntentFilter;
import android.graphics.drawable.Drawable;
import android.os.Parcel;
import android.os.Parcelable;

/** What fits an intent. */
public class ResolveInfo implements Parcelable {
    public static final Parcelable.Creator<ResolveInfo> CREATOR = new Parcelable.Creator<ResolveInfo>() {
        public ResolveInfo createFromParcel(Parcel in) { return (ResolveInfo) in.readValue(null); }
        public ResolveInfo[] newArray(int size) { return new ResolveInfo[size]; }
    };

    public static class DisplayNameComparator implements java.util.Comparator<ResolveInfo> {
        private final PackageManager manager;

        public DisplayNameComparator(PackageManager manager) {
            this.manager = manager;
        }

        public final int compare(ResolveInfo a, ResolveInfo b) { return String.valueOf(a.loadLabel(manager)).compareToIgnoreCase(String.valueOf(b.loadLabel(manager))); }
    }

    public ActivityInfo activityInfo;
    public ServiceInfo serviceInfo;
    public ProviderInfo providerInfo;
    public IntentFilter filter;
    public int priority, preferredOrder, match, specificIndex = -1, labelRes, icon;
    public boolean isDefault, isInstantAppAvailable;
    public CharSequence nonLocalizedLabel;
    public String resolvePackageName;

    public ResolveInfo() {}

    public ResolveInfo(ResolveInfo other) {
        activityInfo = other.activityInfo;
        serviceInfo = other.serviceInfo;
        providerInfo = other.providerInfo;
        filter = other.filter;
        priority = other.priority;
        preferredOrder = other.preferredOrder;
        match = other.match;
        specificIndex = other.specificIndex;
        labelRes = other.labelRes;
        icon = other.icon;
        isDefault = other.isDefault;
        nonLocalizedLabel = other.nonLocalizedLabel;
        resolvePackageName = other.resolvePackageName;
    }

    private ComponentInfo component() { return activityInfo != null ? activityInfo : serviceInfo != null ? serviceInfo : providerInfo; }

    public CharSequence loadLabel(PackageManager manager) {
        if (nonLocalizedLabel != null) return nonLocalizedLabel;
        ComponentInfo component = component();
        CharSequence own = labelRes == 0 || component == null ? null : manager.getText(component.packageName, labelRes, component.applicationInfo);
        return own != null ? own : component == null ? null : component.loadLabel(manager);
    }

    public Drawable loadIcon(PackageManager manager) {
        ComponentInfo component = component();
        if (icon != 0 && component != null) return manager.getDrawable(component.packageName, icon, component.applicationInfo);
        return component == null ? manager.getDefaultActivityIcon() : component.loadIcon(manager);
    }

    public final int getIconResource() { return icon != 0 ? icon : component() == null ? 0 : component().getIconResource(); }
    public boolean isCrossProfileIntentForwarderActivity() { return false; }
    public void dump(android.util.Printer printer, String prefix) { printer.println(prefix + this); }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeValue(this); }
    public String toString() { return "ResolveInfo{" + (component() == null ? "" : component().packageName + "/" + component().name) + " m=0x" + Integer.toHexString(match) + "}"; }
}
