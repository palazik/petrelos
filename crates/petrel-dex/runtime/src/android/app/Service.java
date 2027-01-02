// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

import android.content.ComponentCallbacks2;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.IBinder;
import java.io.FileDescriptor;
import java.io.PrintWriter;

public abstract class Service extends ContextWrapper implements ComponentCallbacks2 {
    public static final int START_CONTINUATION_MASK = 15, START_STICKY_COMPATIBILITY = 0, START_STICKY = 1, START_NOT_STICKY = 2, START_REDELIVER_INTENT = 3,
        START_FLAG_REDELIVERY = 1, START_FLAG_RETRY = 2, STOP_FOREGROUND_REMOVE = 1, STOP_FOREGROUND_DETACH = 2, STOP_FOREGROUND_LEGACY = 0;

    private String name;
    private int type;

    public Service() {
        super(null);
    }

    public void petrelAttach(Context base, String name) {
        attachBaseContext(base);
        this.name = name;
    }

    public final Application getApplication() { return petrel.Activities.application(); }
    public void onCreate() {}
    public void onStart(Intent intent, int id) {}

    public int onStartCommand(Intent intent, int flags, int id) {
        onStart(intent, id);
        return START_STICKY;
    }

    public void onDestroy() {}
    public void onConfigurationChanged(Configuration now) {}
    public void onLowMemory() {}
    public void onTrimMemory(int level) {}
    public abstract IBinder onBind(Intent intent);
    public boolean onUnbind(Intent intent) { return false; }
    public void onRebind(Intent intent) {}
    public void onTaskRemoved(Intent root) {}
    public void onTimeout(int id) {}
    public final void stopSelf() { stopSelf(-1); }
    public final void stopSelf(int id) { stopSelfResult(id); }
    public final boolean stopSelfResult(int id) { return petrel.Work.stopSelf(this, id); }
    public final void setForeground(boolean on) {}
    public final void startForeground(int id, Notification notification) { startForeground(id, notification, 0); }

    public final void startForeground(int id, Notification notification, int type) {
        if (id == 0 || notification == null) throw new IllegalArgumentException("A foreground service needs an id and a notification");
        this.type = type;
        if (shown != 0 && shown != id) NotificationManager.petrelGet().cancel(shown);
        shown = id;
        notification.flags |= Notification.FLAG_FOREGROUND_SERVICE;
        NotificationManager.petrelGet().notify(id, notification);
        FRONT.add(this);
        petrel.Host.busy(true);
    }

    /** Those that go on while nobody sees the app. */
    private static final java.util.HashSet<Service> FRONT = new java.util.HashSet<>();
    private int shown;

    public final void stopForeground(boolean remove) { stopForeground(remove ? STOP_FOREGROUND_REMOVE : STOP_FOREGROUND_DETACH); }

    public final void stopForeground(int flags) {
        if (shown != 0 && flags == STOP_FOREGROUND_REMOVE) NotificationManager.petrelGet().cancel(shown);
        shown = 0;
        FRONT.remove(this);
        petrel.Host.busy(!FRONT.isEmpty());
    }
    public final int getForegroundServiceType() { return type; }
    protected void dump(FileDescriptor file, PrintWriter out, String[] args) { out.println("nothing to dump"); }
    public String toString() { return super.toString() + (name == null ? "" : " " + name); }
}
