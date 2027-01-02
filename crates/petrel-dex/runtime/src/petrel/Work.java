// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import android.app.Service;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;

/** The services of the app. They run as long as the app does. */
public final class Work {
    private Work() {}

    private static final class Running {
        ServiceInfo info;
        Service service;
        AppContext base;
        IBinder binder;
        boolean started, bound, asked, rebind;
        int last;
        final ArrayList<ServiceConnection> people = new ArrayList<>();
        Intent intent;
    }

    private static final class Link {
        ServiceConnection connection;
        Context from;
        Running to;
    }

    private static final HashMap<String, Running> RUNNING = new HashMap<>();
    private static final ArrayList<Link> LINKS = new ArrayList<>();
    private static Handler handler;

    /** Everything happens in the main thread, one thing after the other. */
    private static synchronized void later(Runnable what) {
        if (handler == null) handler = new Handler(Looper.getMainLooper());
        handler.post(what);
    }

    private static ServiceInfo find(Intent intent) {
        ResolveInfo found = Packages.get().resolveService(intent, 0);
        return found == null ? null : found.serviceInfo;
    }

    private static Running get(ServiceInfo info, Intent intent) {
        Running one = RUNNING.get(info.name);
        if (one != null) return one;
        one = new Running();
        one.info = info;
        one.base = new AppContext();
        one.base.setTheme(Manifest.get().application.theme);
        try {
            one.service = AppContext.factory().instantiateService(ClassLoader.getSystemClassLoader(), info.name, intent);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException("Unable to instantiate service " + info.name + ": " + e, e);
        }
        RUNNING.put(info.name, one);
        one.service.petrelAttach(one.base, info.name);
        one.service.onCreate();
        return one;
    }

    private static ComponentName name(ServiceInfo info) { return new ComponentName(info.packageName, info.name); }

    public static ComponentName start(Intent intent) {
        ServiceInfo info = find(intent);
        if (info == null) return null;
        Intent sent = new Intent(intent).setComponent(name(info));
        later(() -> {
            Running one = get(info, sent);
            one.started = true;
            one.service.onStartCommand(sent, 0, ++one.last);
        });
        return name(info);
    }

    public static boolean stop(Intent intent) {
        ServiceInfo info = find(intent);
        Running one = info == null ? null : RUNNING.get(info.name);
        if (one == null || !one.started) return false;
        later(() -> {
            one.started = false;
            end(one);
        });
        return true;
    }

    public static boolean stopSelf(Service service, int id) {
        for (Running one : RUNNING.values()) {
            if (one.service != service) continue;
            if (id >= 0 && id != one.last) return false;
            later(() -> {
                one.started = false;
                end(one);
            });
            return true;
        }
        return false;
    }

    private static void end(Running one) {
        if (one.started || !one.people.isEmpty() || RUNNING.get(one.info.name) != one) return;
        RUNNING.remove(one.info.name);
        one.service.stopForeground(true);
        one.service.onDestroy();
        one.base.leave();
    }

    public static boolean bind(Context from, Intent intent, ServiceConnection connection, int flags) {
        if (connection == null) throw new IllegalArgumentException("connection is null");
        ServiceInfo info = find(intent);
        if (info == null) return false;
        if ((flags & Context.BIND_AUTO_CREATE) == 0 && !RUNNING.containsKey(info.name)) return true;
        Intent sent = new Intent(intent).setComponent(name(info));
        Link link = new Link();
        link.connection = connection;
        link.from = from;
        synchronized (LINKS) {
            LINKS.add(link);
        }
        later(() -> {
            synchronized (LINKS) {
                if (!LINKS.contains(link)) return;
            }
            Running one = get(info, sent);
            link.to = one;
            one.people.add(connection);
            if (!one.asked) {
                one.asked = true;
                one.intent = sent;
                one.binder = one.service.onBind(sent);
            } else if (one.rebind) {
                one.service.onRebind(sent);
            }
            one.rebind = false;
            if (one.binder != null) connection.onServiceConnected(name(info), one.binder);
            else connection.onNullBinding(name(info));
        });
        return true;
    }

    public static void unbind(ServiceConnection connection) {
        boolean any = false;
        synchronized (LINKS) {
            for (Iterator<Link> i = LINKS.iterator(); i.hasNext(); ) {
                Link link = i.next();
                if (link.connection != connection) continue;
                any = true;
                i.remove();
                later(() -> release(link));
            }
        }
        if (!any) throw new IllegalArgumentException("Service not registered: " + connection);
    }

    private static void release(Link link) {
        Running one = link.to;
        if (one == null) return;
        one.people.remove(link.connection);
        if (one.people.isEmpty()) one.rebind = one.service.onUnbind(one.intent);
        end(one);
    }

    /** What a context has bound goes away with it. */
    static void leave(Context context) {
        synchronized (LINKS) {
            for (Iterator<Link> i = LINKS.iterator(); i.hasNext(); ) {
                Link link = i.next();
                if (link.from != context) continue;
                i.remove();
                later(() -> release(link));
            }
        }
    }

    public static IBinder peek(Intent intent) {
        ServiceInfo info = find(intent);
        Running one = info == null ? null : RUNNING.get(info.name);
        return one == null ? null : one.binder;
    }

    /** The services that run now. */
    public static ArrayList<ComponentName> running() {
        ArrayList<ComponentName> out = new ArrayList<>();
        for (Running one : RUNNING.values()) out.add(name(one.info));
        return out;
    }
}
