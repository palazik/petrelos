// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

import android.content.ComponentCallbacks;
import android.content.ComponentCallbacks2;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.res.Configuration;
import android.os.Bundle;
import java.util.ArrayList;
import java.util.function.Consumer;

public class Application extends ContextWrapper implements ComponentCallbacks2 {
    public interface ActivityLifecycleCallbacks {
        default void onActivityPreCreated(Activity activity, Bundle state) {}
        void onActivityCreated(Activity activity, Bundle state);
        default void onActivityPostCreated(Activity activity, Bundle state) {}
        default void onActivityPreStarted(Activity activity) {}
        void onActivityStarted(Activity activity);
        default void onActivityPostStarted(Activity activity) {}
        default void onActivityPreResumed(Activity activity) {}
        void onActivityResumed(Activity activity);
        default void onActivityPostResumed(Activity activity) {}
        default void onActivityPrePaused(Activity activity) {}
        void onActivityPaused(Activity activity);
        default void onActivityPostPaused(Activity activity) {}
        default void onActivityPreStopped(Activity activity) {}
        void onActivityStopped(Activity activity);
        default void onActivityPostStopped(Activity activity) {}
        default void onActivityPreSaveInstanceState(Activity activity, Bundle state) {}
        void onActivitySaveInstanceState(Activity activity, Bundle state);
        default void onActivityPostSaveInstanceState(Activity activity, Bundle state) {}
        default void onActivityPreDestroyed(Activity activity) {}
        void onActivityDestroyed(Activity activity);
        default void onActivityPostDestroyed(Activity activity) {}
    }

    public interface OnProvideAssistDataListener {
        void onProvideAssistData(Activity activity, Bundle data);
    }

    private final ArrayList<ComponentCallbacks> components = new ArrayList<>();
    private final ArrayList<ActivityLifecycleCallbacks> activities = new ArrayList<>();

    public Application() {
        super(null);
    }

    public void petrelAttach(Context base) { attachBaseContext(base); }
    public static String getProcessName() { return petrel.Manifest.get().application.processName; }

    public void onCreate() {}
    public void onTerminate() {}

    private void components(Consumer<ComponentCallbacks> call) {
        ArrayList<ComponentCallbacks> all;
        synchronized (components) {
            all = new ArrayList<>(components);
        }
        for (ComponentCallbacks one : all) call.accept(one);
    }

    public void onConfigurationChanged(Configuration now) { components(one -> one.onConfigurationChanged(now)); }
    public void onLowMemory() { components(ComponentCallbacks::onLowMemory); }
    public void onTrimMemory(int level) { components(one -> { if (one instanceof ComponentCallbacks2) ((ComponentCallbacks2) one).onTrimMemory(level); }); }

    public void registerComponentCallbacks(ComponentCallbacks callback) {
        synchronized (components) {
            components.add(callback);
        }
    }

    public void unregisterComponentCallbacks(ComponentCallbacks callback) {
        synchronized (components) {
            components.remove(callback);
        }
    }

    public void registerActivityLifecycleCallbacks(ActivityLifecycleCallbacks callback) {
        synchronized (activities) {
            activities.add(callback);
        }
    }

    public void unregisterActivityLifecycleCallbacks(ActivityLifecycleCallbacks callback) {
        synchronized (activities) {
            activities.remove(callback);
        }
    }

    void tell(Consumer<ActivityLifecycleCallbacks> call) {
        Object[] all;
        synchronized (activities) {
            if (activities.isEmpty()) return;
            all = activities.toArray();
        }
        for (Object one : all) call.accept((ActivityLifecycleCallbacks) one);
    }

    public void registerOnProvideAssistDataListener(OnProvideAssistDataListener listener) {}
    public void unregisterOnProvideAssistDataListener(OnProvideAssistDataListener listener) {}
}
