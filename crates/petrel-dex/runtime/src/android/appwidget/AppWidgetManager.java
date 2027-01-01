// SPDX-License-Identifier: GPL-3.0-or-later
package android.appwidget;

import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.os.Bundle;
import android.widget.RemoteViews;
import java.util.ArrayList;
import java.util.List;

/** PetrelOS has no widgets on its home screen, so no widget of an app is ever in use. */
public class AppWidgetManager {
    public static final String ACTION_APPWIDGET_PICK = "android.appwidget.action.APPWIDGET_PICK",
        ACTION_KEYGUARD_APPWIDGET_PICK = "android.appwidget.action.KEYGUARD_APPWIDGET_PICK",
        ACTION_APPWIDGET_BIND = "android.appwidget.action.APPWIDGET_BIND",
        ACTION_APPWIDGET_CONFIGURE = "android.appwidget.action.APPWIDGET_CONFIGURE", EXTRA_APPWIDGET_ID = "appWidgetId",
        OPTION_APPWIDGET_RESTORE_COMPLETED = "appWidgetRestoreCompleted",
        OPTION_APPWIDGET_MIN_WIDTH = "appWidgetMinWidth", OPTION_APPWIDGET_MIN_HEIGHT = "appWidgetMinHeight",
        OPTION_APPWIDGET_MAX_WIDTH = "appWidgetMaxWidth", OPTION_APPWIDGET_MAX_HEIGHT = "appWidgetMaxHeight",
        OPTION_APPWIDGET_SIZES = "appWidgetSizes", OPTION_APPWIDGET_HOST_CATEGORY = "appWidgetCategory",
        EXTRA_APPWIDGET_OPTIONS = "appWidgetOptions", EXTRA_APPWIDGET_IDS = "appWidgetIds",
        EXTRA_APPWIDGET_PROVIDER = "appWidgetProvider", EXTRA_APPWIDGET_PROVIDER_PROFILE = "appWidgetProviderProfile",
        EXTRA_CUSTOM_INFO = "customInfo", EXTRA_HOST_ID = "hostId", EXTRA_CUSTOM_EXTRAS = "customExtras",
        EXTRA_CATEGORY_FILTER = "categoryFilter", EXTRA_CUSTOM_SORT = "customSort",
        ACTION_APPWIDGET_UPDATE = "android.appwidget.action.APPWIDGET_UPDATE",
        ACTION_APPWIDGET_ENABLE_AND_UPDATE = "android.appwidget.action.APPWIDGET_ENABLE_AND_UPDATE",
        ACTION_APPWIDGET_OPTIONS_CHANGED = "android.appwidget.action.APPWIDGET_UPDATE_OPTIONS",
        ACTION_APPWIDGET_DELETED = "android.appwidget.action.APPWIDGET_DELETED",
        ACTION_APPWIDGET_DISABLED = "android.appwidget.action.APPWIDGET_DISABLED",
        ACTION_APPWIDGET_ENABLED = "android.appwidget.action.APPWIDGET_ENABLED",
        ACTION_APPWIDGET_RESTORED = "android.appwidget.action.APPWIDGET_RESTORED",
        ACTION_APPWIDGET_HOST_RESTORED = "android.appwidget.action.APPWIDGET_HOST_RESTORED",
        EXTRA_APPWIDGET_OLD_IDS = "appWidgetOldIds", EXTRA_APPWIDGET_PREVIEW = "appWidgetPreview",
        META_DATA_APPWIDGET_PROVIDER = "android.appwidget.provider";
    public static final int INVALID_APPWIDGET_ID = 0;

    private static final AppWidgetManager ONE = new AppWidgetManager();

    AppWidgetManager() {}

    public static AppWidgetManager petrelGet() { return ONE; }
    public static AppWidgetManager getInstance(Context context) { return ONE; }
    public void updateAppWidget(int[] ids, RemoteViews views) {}
    public void updateAppWidget(int id, RemoteViews views) {}
    public void updateAppWidget(ComponentName provider, RemoteViews views) {}
    public void partiallyUpdateAppWidget(int[] ids, RemoteViews views) {}
    public void partiallyUpdateAppWidget(int id, RemoteViews views) {}
    public void updateAppWidgetOptions(int id, Bundle options) {}
    public Bundle getAppWidgetOptions(int id) { return Bundle.EMPTY; }
    public void updateAppWidgetProviderInfo(ComponentName provider, String key) {}
    public void notifyAppWidgetViewDataChanged(int[] ids, int view) {}
    public void notifyAppWidgetViewDataChanged(int id, int view) {}
    public List<AppWidgetProviderInfo> getInstalledProviders() { return new ArrayList<>(); }
    public List<AppWidgetProviderInfo> getInstalledProvidersForProfile(android.os.UserHandle profile) { return new ArrayList<>(); }
    public List<AppWidgetProviderInfo> getInstalledProvidersForPackage(String name, android.os.UserHandle profile) { return new ArrayList<>(); }
    public AppWidgetProviderInfo getAppWidgetInfo(int id) { return null; }
    public boolean bindAppWidgetIdIfAllowed(int id, ComponentName provider) { return false; }
    public boolean bindAppWidgetIdIfAllowed(int id, ComponentName provider, Bundle options) { return false; }
    public boolean bindAppWidgetIdIfAllowed(int id, android.os.UserHandle profile, ComponentName provider, Bundle options) { return false; }
    public int[] getAppWidgetIds(ComponentName provider) { return new int[0]; }
    public boolean isRequestPinAppWidgetSupported() { return false; }
    public boolean requestPinAppWidget(ComponentName provider, PendingIntent done) { return false; }
    public boolean requestPinAppWidget(ComponentName provider, Bundle extras, PendingIntent done) { return false; }
}
