// SPDX-License-Identifier: GPL-3.0-or-later
package android.appwidget;

import android.content.ComponentName;
import android.os.Parcel;
import android.os.Parcelable;

public class AppWidgetProviderInfo implements Parcelable {
    public static final int RESIZE_NONE = 0, RESIZE_HORIZONTAL = 1, RESIZE_VERTICAL = 2, RESIZE_BOTH = 3, WIDGET_CATEGORY_HOME_SCREEN = 1, WIDGET_CATEGORY_KEYGUARD = 2, WIDGET_CATEGORY_SEARCHBOX = 4;
    public static final Parcelable.Creator<AppWidgetProviderInfo> CREATOR = new Parcelable.Creator<AppWidgetProviderInfo>() {
        public AppWidgetProviderInfo createFromParcel(Parcel in) { return (AppWidgetProviderInfo) in.readValue(null); }
        public AppWidgetProviderInfo[] newArray(int size) { return new AppWidgetProviderInfo[size]; }
    };
    public ComponentName provider, configure;
    public int minWidth, minHeight, minResizeWidth, minResizeHeight, updatePeriodMillis, initialLayout, initialKeyguardLayout, icon, autoAdvanceViewId, previewImage, resizeMode, widgetCategory;
    @Deprecated public String label;

    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeValue(this); }
}
