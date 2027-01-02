// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import android.app.Activity;
import android.app.Application;
import android.content.ActivityNotFoundException;
import android.content.ComponentCallbacks2;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ComponentInfo;
import android.content.pm.ProviderInfo;
import android.content.pm.ResolveInfo;
import android.content.res.TypedArray;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import java.util.ArrayList;

/** All activities of the app, one above the other, and how each of them lives. */
public final class Activities {
    private Activities() {}

    private static final int NEW = 0, CREATED = 1, STOPPED = 2, STARTED = 3, RESUMED = 4, GONE = 5;

    private static final class Result {
        String who;
        int request, code;
        Intent data;
    }

    private static final class Entry {
        final ActivityInfo info;
        final ComponentName name;
        Intent intent;
        Activity activity;
        AppContext base;
        Bundle saved;
        int state = NEW, request = -1;
        Entry to;
        String who;
        /** The way it wants the screen, and the way it was when this was made. */
        int way;
        boolean finishing, again, seesThrough, wide;
        final ArrayList<Result> results = new ArrayList<>();
        final ArrayList<Intent> intents = new ArrayList<>();
        Object kept;
        /** Only for one that lives inside of another. */
        Activity parent;
        String id;

        Entry(ActivityInfo info, Intent intent) {
            this.info = info;
            this.intent = intent;
            name = new ComponentName(info.packageName, info.name);
            way = info.screenOrientation;
        }
    }

    /** From the bottom to the top. */
    private static final ArrayList<Entry> STACK = new ArrayList<>();
    private static final int[] SEES = {android.R.attr.windowIsTranslucent, android.R.attr.windowIsFloating};
    private static Application application;
    private static Handler handler;
    private static boolean shown = true, settling, ending;
    private static Entry resumed;
    private static long calm;

    // ---- From outside

    public static void start() {
        handler = new Handler(Looper.getMainLooper());
        AppContext base = new AppContext();
        Manifest own = Manifest.get();
        base.setTheme(own.application.theme);
        String name = own.application.className;
        try {
            application = AppContext.factory().instantiateApplication(base.getClassLoader(), name == null ? "android.app.Application" : name);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException("Unable to instantiate application " + name + ": " + e, e);
        }
        AppContext.app(application);
        application.petrelAttach(base);
        for (ProviderInfo one : own.providers) if (own.enabled(one)) Resolver.start(one);
        application.onCreate();
        ActivityInfo first = Manifest.find(own.activities, Host.info(Host.ACTIVITY));
        if (first == null) first = own.first();
        if (first == null && !Host.info(Host.ACTIVITY).isEmpty()) {
            first = new ActivityInfo();
            first.applicationInfo = own.application;
            first.packageName = own.application.packageName;
            first.name = Host.info(Host.ACTIVITY);
            first.enabled = true;
        }
        if (first == null) throw new IllegalStateException("The app has no activity to start with");
        Intent intent = Intent.makeMainActivity(new ComponentName(own.pack, first.name)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (!opens(Host.info(Host.INFO_OPENS))) STACK.add(new Entry(first, intent));
        settle();
    }

    public static Application application() { return application; }
    private static Entry of(Activity activity) {
        while (activity != null && activity.getParent() != null) activity = activity.getParent();
        for (Entry one : STACK) if (one.activity == activity) return one;
        return null;
    }

    /** The one on top that stays there, or null. */
    private static Entry topEntry() {
        for (int i = STACK.size() - 1; i >= 0; i--) if (!STACK.get(i).finishing) return STACK.get(i);
        return null;
    }

    public static Activity top() {
        Entry top = topEntry();
        return top == null ? null : top.activity;
    }

    public static boolean isRoot(Activity activity) {
        for (Entry one : STACK) if (!one.finishing) return one.activity == activity;
        return false;
    }

    public static boolean isResumed(Activity activity) { return resumed != null && resumed.activity == activity; }

    public static boolean back() {
        Activity top = top();
        if (top == null) return false;
        top.onBackPressed();
        return true;
    }

    public static void pause() {
        shown = false;
        Documents.closeAll();
        if (resumed != null) resumed.activity.petrelLeaves();
        settle();
        if (application != null) application.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN);
    }

    public static void resume() {
        shown = true;
        settle();
    }

    public static boolean toBack() {
        pause();
        Host.finish();
        return true;
    }

    // ---- Starting

    /** The activity for an intent. If there is none, this throws what Android throws. */
    private static ActivityInfo find(Intent intent) {
        ResolveInfo found = Packages.get().resolveActivity(intent, intent.getComponent() == null ? android.content.pm.PackageManager.MATCH_DEFAULT_ONLY : 0);
        if (found != null) return found.activityInfo;
        if (intent.getComponent() != null) {
            throw new ActivityNotFoundException("Unable to find explicit activity class " + intent.getComponent().toShortString()
                + "; have you declared this activity in your AndroidManifest.xml?");
        }
        throw new ActivityNotFoundException("No Activity found to handle " + intent);
    }

    /** What the phone around the app does: pages of the web, and texts for others. True if that is so. */
    private static boolean around(Activity from, String who, Intent intent, int request) {
        boolean web = Packages.isWeb(intent) && (intent.getComponent() == null || intent.getComponent().equals(Packages.WEB));
        String text = Intent.ACTION_SEND.equals(intent.getAction()) ? intent.getStringExtra(Intent.EXTRA_TEXT) : null;
        if (Packages.isPick(intent) && (Packages.FILES.equals(intent.getComponent()) || intent.getComponent() == null && !own(intent))) {
            pick(from, who, intent, request);
            return true;
        }
        if (!web && text == null || intent.getComponent() == null && own(intent)) return false;
        if (web) {
            Host.browse(intent.getDataString());
        } else {
            Host.copy(text);
            Host.toast("Copied, so that you can paste it where you want");
        }
        if (request >= 0) handler.post(() -> {
            Entry asks = of(from);
            if (asks != null) answer(asks, who, request, Activity.RESULT_CANCELED, null);
            later();
        });
        return true;
    }

    /** Who waits for a file that the user chooses. */
    private static Runnable refused;
    private static java.util.function.Consumer<Intent> taken;

    private static void pick(Activity from, String who, Intent intent, int request) {
        if (refused != null) refused.run();
        taken = data -> {
            refused = null;
            taken = null;
            Entry asks = of(from);
            if (asks != null && request >= 0) answer(asks, who, request, data == null ? Activity.RESULT_CANCELED : Activity.RESULT_OK, data);
            later();
        };
        refused = () -> taken.accept(null);
        String name = null;
        if (Intent.ACTION_CREATE_DOCUMENT.equals(intent.getAction())) {
            name = intent.getStringExtra(Intent.EXTRA_TITLE);
            if (name == null) name = "";
        }
        String[] types = intent.getStringArrayExtra(Intent.EXTRA_MIME_TYPES);
        Host.pick(types != null && types.length > 0 ? String.join(" ", types) : Packages.pickType(intent), name);
    }

    /** The user opens a file with this app, or sends it one. False if nothing here wants it. */
    static boolean opens(String words) {
        int end = words.indexOf(' ');
        if (end < 0) return false;
        boolean sent = words.charAt(0) == 's';
        Uri uri = Documents.uri(words.substring(1, end));
        String type = words.substring(end + 1);
        Intent intent = new Intent(sent ? Intent.ACTION_SEND : Intent.ACTION_VIEW);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        if (sent) intent.setType(type).putExtra(Intent.EXTRA_STREAM, uri).setClipData(android.content.ClipData.newRawUri(null, uri));
        else intent.setDataAndType(uri, type);
        if (!own(intent)) {
            Host.toast("The app has no use for this file");
            return false;
        }
        ActivityInfo info = find(intent);
        push(null, null, intent.setComponent(new ComponentName(info.packageName, info.name)), info, -1);
        later();
        return true;
    }

    /** The user has chosen a file, or none. */
    static void given(String number) {
        if (taken == null) return;
        int all = Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION;
        taken.accept(number.isEmpty() ? null : new Intent().setData(Documents.uri(number)).addFlags(all));
    }

    private static boolean own(Intent intent) {
        ResolveInfo found = Packages.get().resolveActivity(intent, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
        return found != null && !found.activityInfo.packageName.startsWith(Packages.PHONE);
    }

    public static void startActivity(Activity from, Intent intent, int request, Bundle options) { startActivity(from, null, intent, request, options); }

    /** `who` is the fragment that asks, or null. */
    public static void startActivity(Activity from, String who, Intent intent, int request, Bundle options) {
        if (intent == null) throw new NullPointerException("intent");
        Intent sent = new Intent(intent);
        boolean chooser = Intent.ACTION_CHOOSER.equals(sent.getAction());
        ActivityInfo info = null;
        if (chooser) {
            Intent target = sent.getParcelableExtra(Intent.EXTRA_INTENT);
            try {
                if (target != null && around(from, who, target, request)) return;
                info = target == null ? null : find(target);
                sent = target == null ? sent : new Intent(target);
            } catch (ActivityNotFoundException e) {
                // Android opens the chooser all the same, and says this in it.
            }
        } else {
            if (around(from, who, sent, request)) return;
            info = find(sent);
        }
        ActivityInfo found = info;
        Intent known = sent;
        if (found == null) Host.toast("No apps can perform this action");
        if (found != null) known.setComponent(new ComponentName(found.packageName, found.name));
        Runnable go = () -> {
            Entry asks = of(from);
            if (found != null) push(asks, who, known, found, request);
            else if (asks != null && request >= 0) answer(asks, who, request, Activity.RESULT_CANCELED, null);
            later();
        };
        if (Looper.myLooper() == Looper.getMainLooper()) go.run();
        else handler.post(go);
    }

    private static void push(Entry from, String who, Intent intent, ActivityInfo info, int request) {
        int flags = intent.getFlags();
        Entry entry = new Entry(info, intent), top = topEntry();
        if (from != null && request >= 0) {
            entry.to = from;
            entry.request = request;
            entry.who = who;
        } else if (from != null && (flags & Intent.FLAG_ACTIVITY_FORWARD_RESULT) != 0) {
            entry.to = from.to;
            entry.request = from.request;
            entry.who = from.who;
            from.to = null;
        }
        boolean single = info.launchMode == ActivityInfo.LAUNCH_SINGLE_TASK || info.launchMode == ActivityInfo.LAUNCH_SINGLE_INSTANCE;
        boolean topOnly = info.launchMode == ActivityInfo.LAUNCH_SINGLE_TOP || (flags & Intent.FLAG_ACTIVITY_SINGLE_TOP) != 0;
        if ((flags & Intent.FLAG_ACTIVITY_CLEAR_TASK) != 0 && (flags & Intent.FLAG_ACTIVITY_NEW_TASK) != 0) {
            for (Entry one : STACK) end(one, Activity.RESULT_CANCELED, null);
            STACK.add(entry);
            return;
        }
        Entry known = null;
        for (Entry one : STACK) if (!one.finishing && one.info.name.equals(info.name)) known = one;
        if (known != null && (single || (flags & Intent.FLAG_ACTIVITY_CLEAR_TOP) != 0)) {
            for (int i = STACK.size() - 1; STACK.get(i) != known; i--) end(STACK.get(i), Activity.RESULT_CANCELED, null);
            if (single || topOnly) {
                known.intents.add(intent);
                return;
            }
            end(known, Activity.RESULT_CANCELED, null);
        } else if (known != null && known == top && topOnly) {
            known.intents.add(intent);
            return;
        } else if (known != null && (flags & Intent.FLAG_ACTIVITY_REORDER_TO_FRONT) != 0) {
            STACK.remove(known);
            STACK.add(known);
            known.intents.add(intent);
            if (known.activity != null) known.activity.petrelToFront();
            return;
        }
        STACK.add(entry);
    }

    private static void answer(Entry to, String who, int request, int code, Intent data) {
        if (to == null || to.finishing || to.state == GONE) return;
        Result result = new Result();
        result.who = who;
        result.request = request;
        result.code = code;
        result.data = data;
        to.results.add(result);
    }

    /** Gives an activity a result as if another had been there. */
    public static void answer(Activity activity, String who, int request, int code, Intent data) {
        Entry entry = of(activity);
        if (entry == null) return;
        answer(entry, who, request, code, data);
        later();
    }

    // ---- Ending

    private static void end(Entry entry, int code, Intent data) {
        if (entry.finishing) return;
        entry.finishing = true;
        if (entry.activity != null) {
            entry.activity.petrelFinishing();
            code = entry.activity.petrelCode();
            data = entry.activity.petrelData();
        }
        if (entry.to != null) answer(entry.to, entry.who, entry.request, code, data);
        entry.to = null;
    }

    /** An activity inside of another, see LocalActivityManager. It is created, and the rest is up to that one. */
    public static Activity inside(Activity parent, String id, Intent intent, Bundle saved) {
        ActivityInfo info = find(intent);
        Entry entry = new Entry(info, new Intent(intent).setClassName(info.packageName, info.name));
        entry.saved = saved;
        entry.parent = parent;
        entry.id = id;
        create(entry);
        return entry.activity;
    }

    public static void finish(Activity activity) {
        if (activity.getParent() != null) {
            activity.getParent().finishFromChild(activity);
            return;
        }
        Entry entry = of(activity);
        if (entry == null) return;
        end(entry, 0, null);
        later();
    }

    /** Finishes this one and all below it. */
    public static void finishBelow(Activity activity) {
        for (int i = STACK.indexOf(of(activity)); i >= 0; i--) end(STACK.get(i), 0, null);
        later();
    }

    public static void finishAll() {
        for (Entry one : STACK) end(one, 0, null);
        later();
    }

    /** Ends those that this one has started with such a request. */
    public static void finishStarted(Activity from, int request) {
        Entry entry = of(from);
        for (Entry one : STACK) if (entry != null && one.to == entry && one.request == request) end(one, 0, null);
        later();
    }

    public static ComponentName caller(Activity activity) {
        Entry entry = of(activity);
        return entry == null || entry.to == null ? null : entry.to.name;
    }

    /** Goes back to the activity for `intent`, if it is below. */
    public static boolean up(Activity from, Intent intent, int code, Intent data) {
        ComponentName wanted = intent.getComponent() == null ? intent.resolveActivity(Packages.get()) : intent.getComponent();
        int at = STACK.indexOf(of(from)), found = -1;
        for (int i = at - 1; i >= 0 && found < 0; i--) if (!STACK.get(i).finishing && STACK.get(i).name.equals(wanted)) found = i;
        for (int i = at; i > Math.max(found, 0) || i == at && i >= 0; i--) end(STACK.get(i), code, data);
        if (found >= 0) {
            Entry entry = STACK.get(found);
            boolean stays = entry.info.launchMode != ActivityInfo.LAUNCH_MULTIPLE || (intent.getFlags() & (Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP)) != 0;
            if (stays) {
                entry.intents.add(new Intent(intent));
            } else {
                end(entry, 0, null);
                STACK.add(new Entry(entry.info, new Intent(intent)));
            }
        }
        later();
        return found >= 0;
    }

    public static void recreate(Activity activity) {
        Entry entry = of(activity);
        if (entry == null || entry.finishing) return;
        entry.again = true;
        later();
    }

    // ---- Which way the screen is

    /** An activity wants the screen another way. */
    public static void turned(Activity activity, int way) {
        Entry entry = of(activity);
        if (entry == null || entry.parent != null) return;
        entry.way = way;
        if (entry.finishing || entry != topEntry()) return;
        turn(entry);
        if (entry.wide == isWide()) return;
        // Before it has anything to show it just goes on with the new screen.
        if (entry.state == CREATED && !activity.petrelFilled()) entry.wide = isWide();
        else later();
    }

    private static boolean isWide() { return Host.width() > Host.height(); }

    private static void turn(Entry entry) {
        boolean wide;
        switch (entry.way) {
            case ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE: case ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE:
            case ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE: case ActivityInfo.SCREEN_ORIENTATION_USER_LANDSCAPE:
                wide = true;
                break;
            case ActivityInfo.SCREEN_ORIENTATION_BEHIND: case ActivityInfo.SCREEN_ORIENTATION_LOCKED:
                return;
            default:
                // What is seen behind it does not turn for it.
                if (entry.seesThrough) return;
                wide = false;
        }
        if (!Host.turn(wide)) return;
        calm = 0;
        AppContext.turned();
        Screen.turned();
        if (application != null) application.onConfigurationChanged(application.getResources().getConfiguration());
    }

    /** True if one that was made for the other way has to be made again. */
    private static boolean refit(Entry entry) {
        if (entry.activity == null || entry.wide == isWide()) return false;
        entry.wide = isWide();
        if ((entry.info.configChanges & ActivityInfo.CONFIG_ORIENTATION) == 0) return entry.again = true;
        entry.activity.petrelTurned(entry.activity.getResources().getConfiguration());
        return false;
    }

    // ---- The way from what is to what shall be

    private static final Runnable SETTLE = Activities::settle;

    private static void later() {
        handler.removeCallbacks(SETTLE);
        handler.post(SETTLE);
    }

    private static void settle() {
        if (settling) {
            later();
            return;
        }
        settling = true;
        try {
            while (step()) {
                // Each step may lead to others.
            }
        } finally {
            settling = false;
        }
        if (!STACK.isEmpty() || ending) return;
        ending = true;
        Host.finish();
    }

    /** Does the next thing that has to be done. False when everything is as it shall be. */
    private static boolean step() {
        Entry top = shown ? topEntry() : null;
        if (top != null && !top.again) {
            turn(top);
            if (refit(top)) return true;
        }
        if (resumed != null && (resumed != top || resumed.again || !resumed.intents.isEmpty() || !resumed.results.isEmpty())) {
            Entry was = resumed;
            boolean stays = was == top && !was.again;
            resumed = null;
            was.state = STARTED;
            if (!stays && !was.finishing && was != top && shown) was.activity.petrelLeaves();
            was.activity.petrelPause();
            return true;
        }
        if (top != null && top.again && top.activity != null) {
            remake(top);
            return true;
        }
        if (top != null && top != resumed) {
            if (!up(top)) return true;
            news(top);
            if (top.finishing) return true;
            resumed = top;
            top.state = RESUMED;
            top.activity.petrelResume();
            if (!top.finishing) top.activity.petrelShow();
            calm = Host.now() + 250;
            return true;
        }
        // Those that can still be seen only pause. The others stop.
        boolean covered = !shown;
        for (int i = STACK.size() - 1; i >= 0; i--) {
            Entry one = STACK.get(i);
            if (one.finishing) {
                down(one);
                return true;
            }
            if (covered) {
                if (one.state == STARTED) {
                    // While the new one comes, what is behind it stays in sight.
                    long rest = shown ? calm - Host.now() : 0;
                    if (rest > 0) {
                        handler.removeCallbacks(SETTLE);
                        handler.postDelayed(SETTLE, rest);
                        continue;
                    }
                    stop(one, true);
                    if ((one.info.flags & ActivityInfo.FLAG_NO_HISTORY) != 0 || (one.intent.getFlags() & Intent.FLAG_ACTIVITY_NO_HISTORY) != 0) end(one, 0, null);
                    return true;
                }
            } else if (one.state == STOPPED) {
                up(one);
                if (!one.finishing) one.activity.petrelShow();
                return true;
            }
            if (one.state != NEW) covered |= !one.seesThrough;
        }
        return false;
    }

    /** Makes and starts it. False if it has ended meanwhile. */
    private static boolean up(Entry entry) {
        if (entry.state == NEW) {
            create(entry);
            if (entry.finishing) return false;
        }
        if (entry.state == CREATED || entry.state == STOPPED) {
            boolean first = entry.state == CREATED;
            entry.state = STARTED;
            entry.activity.petrelStart(!first);
            if (entry.finishing) return false;
            if (first) entry.activity.petrelStarted(entry.saved);
            entry.saved = null;
        }
        return !entry.finishing;
    }

    private static void create(Entry entry) {
        String name = entry.info.targetActivity != null ? entry.info.targetActivity : entry.info.name;
        Activity activity;
        try {
            activity = AppContext.factory().instantiateActivity(ClassLoader.getSystemClassLoader(), name, entry.intent);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException("Unable to instantiate activity " + entry.name + ": " + e, e);
        }
        entry.activity = activity;
        entry.base = new AppContext();
        Object kept = entry.kept;
        entry.kept = null;
        entry.state = CREATED;
        if (entry.parent != null) activity.petrelInside(entry.parent, entry.id);
        entry.wide = isWide();
        activity.petrelAttach(entry.base, application, entry.intent, entry.info, entry.name, kept);
        activity.petrelWay(entry.way);
        int theme = entry.info.getThemeResource();
        if (theme != 0) activity.setTheme(theme);
        activity.petrelCreate(entry.saved);
        TypedArray look = activity.obtainStyledAttributes(SEES);
        entry.seesThrough = look.getBoolean(0, false) || look.getBoolean(1, false);
        look.recycle();
    }

    /** New intents and results come right before it goes on. */
    private static void news(Entry entry) {
        while (!entry.intents.isEmpty()) {
            Intent one = entry.intents.remove(0);
            entry.activity.petrelIntent(one);
        }
        while (!entry.results.isEmpty() && !entry.finishing) {
            Result one = entry.results.remove(0);
            entry.activity.petrelResult(one.who, one.request, one.code, one.data);
        }
    }

    private static void stop(Entry entry, boolean save) {
        entry.state = STOPPED;
        if (save) {
            entry.saved = new Bundle();
            entry.activity.petrelSave(entry.saved);
        }
        entry.activity.petrelStop();
    }

    private static void down(Entry entry) {
        if (entry.state == RESUMED) {
            resumed = null;
            entry.state = STARTED;
            entry.activity.petrelPause();
        }
        if (entry.state == STARTED) stop(entry, false);
        boolean made = entry.state != NEW;
        entry.state = GONE;
        STACK.remove(entry);
        if (!made) return;
        entry.activity.petrelDestroy();
        entry.base.leave();
    }

    private static void remake(Entry entry) {
        entry.again = false;
        Bundle saved = new Bundle();
        if (entry.state == STARTED) {
            stop(entry, true);
            saved = entry.saved;
        } else if (entry.saved != null) {
            saved = entry.saved;
        }
        entry.activity.petrelChanging();
        entry.kept = entry.activity.petrelKeep();
        entry.activity.petrelDestroy();
        entry.base.leave();
        entry.activity = null;
        entry.saved = saved;
        entry.state = NEW;
    }
}
