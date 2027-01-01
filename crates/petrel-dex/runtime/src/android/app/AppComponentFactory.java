// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

import android.content.BroadcastReceiver;
import android.content.ContentProvider;
import android.content.Intent;
import android.content.pm.ApplicationInfo;

public class AppComponentFactory {
    public ClassLoader instantiateClassLoader(ClassLoader loader, ApplicationInfo info) { return loader; }

    public Application instantiateApplication(ClassLoader loader, String name) throws InstantiationException, IllegalAccessException, ClassNotFoundException {
        return (Application) loader.loadClass(name).newInstance();
    }

    public Activity instantiateActivity(ClassLoader loader, String name, Intent intent) throws InstantiationException, IllegalAccessException, ClassNotFoundException {
        return (Activity) loader.loadClass(name).newInstance();
    }

    public BroadcastReceiver instantiateReceiver(ClassLoader loader, String name, Intent intent) throws InstantiationException, IllegalAccessException, ClassNotFoundException {
        return (BroadcastReceiver) loader.loadClass(name).newInstance();
    }

    public Service instantiateService(ClassLoader loader, String name, Intent intent) throws InstantiationException, IllegalAccessException, ClassNotFoundException {
        return (Service) loader.loadClass(name).newInstance();
    }

    public ContentProvider instantiateProvider(ClassLoader loader, String name) throws InstantiationException, IllegalAccessException, ClassNotFoundException {
        return (ContentProvider) loader.loadClass(name).newInstance();
    }
}
