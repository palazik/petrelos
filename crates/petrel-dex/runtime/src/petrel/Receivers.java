// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ActivityInfo;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;

/** Broadcasts go to the receivers of the app itself. */
public final class Receivers {
    private static final class Entry {
        BroadcastReceiver receiver;
        Context context;
        IntentFilter filter;
        Handler handler;
        /** One from the manifest is made anew each time. */
        ActivityInfo info;

        int priority() { return filter == null ? 0 : filter.getPriority(); }
    }

    private static final ArrayList<Entry> ENTRIES = new ArrayList<>();
    private static final HashMap<String, Intent> STICKY = new HashMap<>();
    private static Handler main;

    private Receivers() {}

    private static Handler main() {
        if (main == null) main = new Handler(Looper.getMainLooper());
        return main;
    }

    public static synchronized Intent register(Context context, BroadcastReceiver receiver, IntentFilter filter, Handler handler) {
        Intent last = null;
        for (Iterator<String> i = filter.actionsIterator(); i != null && i.hasNext(); ) {
            String action = i.next();
            Intent held = STICKY.get(action);
            if (held == null && action.equals(Intent.ACTION_BATTERY_CHANGED)) held = battery();
            if (held == null && action.equals(android.net.ConnectivityManager.CONNECTIVITY_ACTION)) held = android.net.ConnectivityManager.petrelState();
            if (held != null) last = held;
            if (action.equals(Intent.ACTION_TIME_TICK)) tick(false);
        }
        if (receiver == null) return last == null ? null : new Intent(last);
        Entry entry = new Entry();
        entry.receiver = receiver;
        entry.context = context;
        entry.filter = filter;
        entry.handler = handler == null ? main() : handler;
        ENTRIES.add(entry);
        if (last != null) {
            Intent held = new Intent(last);
            entry.handler.post(() -> {
                if (registered(entry)) receiver.petrelReceive(context, held, new BroadcastReceiver.PendingResult(0, null, null, false, true, null));
            });
        }
        return last == null ? null : new Intent(last);
    }

    private static synchronized boolean registered(Entry entry) { return entry.info != null || ENTRIES.contains(entry); }

    public static synchronized boolean unregister(BroadcastReceiver receiver) { return ENTRIES.removeIf(one -> one.receiver == receiver); }

    /** When a context goes away, what it registered goes with it. */
    public static synchronized void leave(Context context) { ENTRIES.removeIf(one -> one.context == context); }

    /** Nothing here knows how full the battery is, and this says so. */
    private static Intent battery() {
        return new Intent(Intent.ACTION_BATTERY_CHANGED).putExtra("present", false).putExtra("status", 1).putExtra("health", 1).putExtra("plugged", 0)
            .putExtra("scale", 100).putExtra("level", -1).putExtra("technology", "");
    }

    private static boolean ticking;

    /** Tells each new minute, as long as somebody listens. */
    private static void tick(boolean now) {
        if (ticking && !now) return;
        ticking = true;
        main().postDelayed(() -> {
            boolean heard;
            synchronized (Receivers.class) {
                heard = false;
                for (Entry one : ENTRIES) heard |= one.filter.hasAction(Intent.ACTION_TIME_TICK);
                ticking = heard;
            }
            if (!heard) return;
            send(new Intent(Intent.ACTION_TIME_TICK), false, null, null, 0, null, null);
            tick(true);
        }, 60000 - Host.epoch() % 60000);
    }

    public static void stick(Intent intent) {
        synchronized (Receivers.class) {
            STICKY.put(intent.getAction(), new Intent(intent));
        }
    }

    public static synchronized void unstick(Intent intent) { STICKY.remove(intent.getAction()); }

    private static synchronized ArrayList<Entry> targets(Intent intent) {
        ArrayList<Entry> out = new ArrayList<>();
        String pack = intent.getPackage(), type = intent.resolveTypeIfNeeded(Resolver.get());
        if (intent.getComponent() == null && (pack == null || pack.equals(Manifest.get().pack))) {
            for (Entry one : ENTRIES) {
                if (one.filter.match(intent.getAction(), type, intent.getScheme(), intent.getData(), intent.getCategories(), "petrel") >= 0) out.add(one);
            }
        }
        for (ResolveInfo found : Manifest.get().query(Manifest.get().receivers, intent, type, false)) {
            Entry entry = new Entry();
            entry.info = found.activityInfo;
            entry.filter = found.filter;
            entry.handler = main();
            out.add(entry);
        }
        Collections.sort(out, (a, b) -> Integer.compare(b.priority(), a.priority()));
        return out;
    }

    private static void deliver(Entry entry, Intent intent, BroadcastReceiver.PendingResult result) {
        if (!registered(entry)) {
            result.finish();
            return;
        }
        BroadcastReceiver receiver = entry.receiver;
        Context context = entry.context;
        if (entry.info != null) {
            context = AppContext.app();
            try {
                receiver = AppContext.factory().instantiateReceiver(context.getClassLoader(), entry.info.name, intent);
            } catch (ReflectiveOperationException | ClassCastException e) {
                throw new RuntimeException("Unable to instantiate receiver " + entry.info.name + ": " + e, e);
            }
        }
        receiver.petrelReceive(context, intent, result);
    }

    /** Sends to all at once, or to one after the other, and then to `last`. */
    public static void send(Intent intent, boolean ordered, BroadcastReceiver last, Handler handler, int code, String data, Bundle extras) {
        Intent sent = new Intent(intent);
        ArrayList<Entry> targets = targets(sent);
        if (!ordered) {
            for (Entry one : targets) {
                one.handler.post(() -> deliver(one, new Intent(sent), new BroadcastReceiver.PendingResult(0, null, null, false, false, null)));
            }
            return;
        }
        if (last != null) {
            Entry end = new Entry();
            end.receiver = last;
            end.context = AppContext.app();
            end.handler = handler == null ? main() : handler;
            end.info = null;
            targets.add(end);
        }
        next(targets, 0, sent, last, new BroadcastReceiver.PendingResult(code, data, extras, true, false, null));
    }

    private static void next(ArrayList<Entry> targets, int at, Intent intent, BroadcastReceiver last, BroadcastReceiver.PendingResult before) {
        // Who breaks it off keeps it from the others, but not from the one who wants to know the result.
        if (before.getAbortBroadcast() && last != null && at < targets.size()) at = targets.size() - 1;
        if (at >= targets.size() || before.getAbortBroadcast() && last == null) return;
        Entry entry = targets.get(at);
        int after = at + 1;
        entry.handler.post(() -> {
            BroadcastReceiver.PendingResult[] own = new BroadcastReceiver.PendingResult[1];
            own[0] = new BroadcastReceiver.PendingResult(before.getResultCode(), before.getResultData(), before.getResultExtras(false), true, false,
                () -> next(targets, after, intent, last, own[0]));
            if (entry.filter == null && entry.info == null) entry.receiver.petrelReceive(entry.context, new Intent(intent), own[0]);
            else deliver(entry, new Intent(intent), own[0]);
        });
    }
}
