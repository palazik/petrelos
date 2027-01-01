// SPDX-License-Identifier: GPL-3.0-or-later
package android.appwidget;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

public class AppWidgetProvider extends BroadcastReceiver {
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        Bundle extras = intent.getExtras();
        if (action == null) return;
        int[] ids = extras == null ? null : extras.getIntArray(AppWidgetManager.EXTRA_APPWIDGET_IDS);
        boolean some = ids != null && ids.length > 0, one = extras != null && extras.containsKey(AppWidgetManager.EXTRA_APPWIDGET_ID);
        int id = one ? extras.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID) : 0;
        switch (action) {
            case AppWidgetManager.ACTION_APPWIDGET_ENABLE_AND_UPDATE:
                onEnabled(context);
                if (some) onUpdate(context, AppWidgetManager.getInstance(context), ids);
                break;
            case AppWidgetManager.ACTION_APPWIDGET_UPDATE: if (some) onUpdate(context, AppWidgetManager.getInstance(context), ids); break;
            case AppWidgetManager.ACTION_APPWIDGET_DELETED: if (one) onDeleted(context, new int[] {id}); break;
            case AppWidgetManager.ACTION_APPWIDGET_OPTIONS_CHANGED:
                if (one && extras.containsKey(AppWidgetManager.EXTRA_APPWIDGET_OPTIONS)) onAppWidgetOptionsChanged(context, AppWidgetManager.getInstance(context), id, extras.getBundle(AppWidgetManager.EXTRA_APPWIDGET_OPTIONS));
                break;
            case AppWidgetManager.ACTION_APPWIDGET_ENABLED: onEnabled(context); break;
            case AppWidgetManager.ACTION_APPWIDGET_DISABLED: onDisabled(context); break;
            case AppWidgetManager.ACTION_APPWIDGET_RESTORED: {
                int[] old = extras == null ? null : extras.getIntArray(AppWidgetManager.EXTRA_APPWIDGET_OLD_IDS);
                if (old == null || old.length == 0) break;
                onRestored(context, old, ids);
                onUpdate(context, AppWidgetManager.getInstance(context), ids);
            }
        }
    }

    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {}
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager manager, int id, Bundle options) {}
    public void onDeleted(Context context, int[] ids) {}
    public void onEnabled(Context context) {}
    public void onDisabled(Context context) {}
    public void onRestored(Context context, int[] old, int[] now) {}
}
