// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.app.Service;
import android.content.Intent;
import android.os.Binder;
import android.os.IBinder;

/** PetrelOS shows no lists of widgets on its home screen yet, so nobody asks for the views. */
public abstract class RemoteViewsService extends Service {
    public interface RemoteViewsFactory {
        void onCreate();
        void onDataSetChanged();
        void onDestroy();
        int getCount();
        RemoteViews getViewAt(int position);
        RemoteViews getLoadingView();
        int getViewTypeCount();
        long getItemId(int position);
        boolean hasStableIds();
    }

    @Override public IBinder onBind(Intent intent) { return new Binder(); }
    public abstract RemoteViewsFactory onGetViewFactory(Intent intent);
}
