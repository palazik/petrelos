// SPDX-License-Identifier: GPL-3.0-or-later
package android.appwidget;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;
import java.util.ArrayList;

/** For apps that are home screens. No app here brings widgets for others, so a host can have places for them, but nothing to put there. */
public class AppWidgetHost {
    private static int last;
    private final ArrayList<Integer> places = new ArrayList<>();

    public AppWidgetHost(Context context, int id) {}

    public void startListening() {}
    public void stopListening() {}
    public int allocateAppWidgetId() { places.add(++last); return last; }
    public void startAppWidgetConfigureActivityForResult(Activity activity, int id, int flags, int request, Bundle options) { throw new android.content.ActivityNotFoundException(); }
    public int[] getAppWidgetIds() { return places.stream().mapToInt(one -> one).toArray(); }
    public void deleteAppWidgetId(int id) { places.remove((Integer) id); }
    public void deleteHost() { places.clear(); }
    public static void deleteAllHosts() {}

    public final AppWidgetHostView createView(Context context, int id, AppWidgetProviderInfo info) {
        AppWidgetHostView view = onCreateView(context, id, info);
        view.setAppWidget(id, info);
        view.updateAppWidget(null);
        return view;
    }

    protected AppWidgetHostView onCreateView(Context context, int id, AppWidgetProviderInfo info) { return new AppWidgetHostView(context); }
    protected void onProviderChanged(int id, AppWidgetProviderInfo info) {}
    public void onAppWidgetRemoved(int id) {}
    protected void onProvidersChanged() {}
    protected void clearViews() {}
}
