// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.ComponentInfo;
import android.content.pm.PackageItemInfo;
import android.content.pm.PackageManager;
import android.content.pm.ProviderInfo;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.os.Bundle;
import android.os.PatternMatcher;
import android.util.TypedValue;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import org.xmlpull.v1.XmlPullParser;

/** What the package says about itself. */
public final class Manifest {
    private static Manifest one;

    public final String pack = Host.info(Host.PACKAGE);
    public int versionCode;
    public String versionName;
    public final ApplicationInfo application = new ApplicationInfo();
    public final ArrayList<String> permissions = new ArrayList<>();
    public final ArrayList<ActivityInfo> activities = new ArrayList<>(), receivers = new ArrayList<>();
    public final ArrayList<ServiceInfo> services = new ArrayList<>();
    public final ArrayList<ProviderInfo> providers = new ArrayList<>();
    private final HashMap<ComponentInfo, ArrayList<IntentFilter>> filters = new HashMap<>();
    private final Resources resources = Resources.getSystem();

    public static synchronized Manifest get() {
        if (one == null) one = new Manifest();
        return one;
    }

    private static final int[] ITEM = {android.R.attr.name, android.R.attr.label, android.R.attr.icon, android.R.attr.logo, android.R.attr.banner, android.R.attr.theme,
            android.R.attr.enabled, android.R.attr.exported, android.R.attr.permission, android.R.attr.process, android.R.attr.description},
        ROOT = {android.R.attr.versionCode, android.R.attr.versionName},
        SDK = {android.R.attr.minSdkVersion, android.R.attr.targetSdkVersion},
        APPLICATION = {android.R.attr.debuggable, android.R.attr.allowBackup, android.R.attr.largeHeap, android.R.attr.supportsRtl, android.R.attr.appComponentFactory,
            android.R.attr.taskAffinity, android.R.attr.hardwareAccelerated, android.R.attr.uiOptions},
        ACTIVITY = {android.R.attr.launchMode, android.R.attr.screenOrientation, android.R.attr.configChanges, android.R.attr.windowSoftInputMode,
            android.R.attr.parentActivityName, android.R.attr.targetActivity, android.R.attr.taskAffinity, android.R.attr.noHistory,
            android.R.attr.finishOnTaskLaunch, android.R.attr.clearTaskOnLaunch, android.R.attr.documentLaunchMode, android.R.attr.uiOptions,
            android.R.attr.excludeFromRecents, android.R.attr.hardwareAccelerated},
        PROVIDER = {android.R.attr.authorities, android.R.attr.grantUriPermissions, android.R.attr.readPermission, android.R.attr.writePermission, android.R.attr.initOrder,
            android.R.attr.multiprocess, android.R.attr.syncable},
        SERVICE = {android.R.attr.foregroundServiceType},
        META = {android.R.attr.name, android.R.attr.value, android.R.attr.resource},
        FILTER = {android.R.attr.priority, android.R.attr.label, android.R.attr.icon},
        DATA = {android.R.attr.scheme, android.R.attr.host, android.R.attr.port, android.R.attr.path, android.R.attr.pathPrefix, android.R.attr.pathPattern,
            android.R.attr.mimeType, android.R.attr.ssp, android.R.attr.sspPrefix, android.R.attr.sspPattern};

    private Manifest() {
        application.packageName = application.processName = application.taskAffinity = pack;
        application.sourceDir = application.publicSourceDir = "/data/app/" + pack + "/base.apk";
        application.dataDir = application.deviceProtectedDataDir = Files.HOME;
        application.nativeLibraryDir = "/data/app/" + pack + "/lib";
        application.uid = android.os.Process.myUid();
        application.targetSdkVersion = application.minSdkVersion = 1;
        application.flags = ApplicationInfo.FLAG_INSTALLED | ApplicationInfo.FLAG_HAS_CODE | ApplicationInfo.FLAG_ALLOW_CLEAR_USER_DATA;
        read(BlockParser.open("AndroidManifest.xml"));
        if (application.nonLocalizedLabel == null && application.labelRes == 0) application.nonLocalizedLabel = Host.info(Host.LABEL);
        for (ComponentInfo one : components()) {
            if (one.processName == null) one.processName = application.processName;
        }
        Collections.sort(providers, (a, b) -> Integer.compare(b.initOrder, a.initOrder));
    }

    private ArrayList<ComponentInfo> components() {
        ArrayList<ComponentInfo> out = new ArrayList<>(activities);
        out.addAll(receivers);
        out.addAll(services);
        out.addAll(providers);
        return out;
    }

    /** The full name of a class. Those in the package may leave it out. */
    private String type(String name) {
        if (name == null || name.isEmpty()) return null;
        return name.startsWith(".") ? pack + name : name.indexOf('.') < 0 ? pack + "." + name : name;
    }

    private TypedArray look(BlockParser in, int[] wanted) { return resources.obtainAttributes(in, wanted); }

    /** Labels may be texts or numbers. */
    private void item(BlockParser in, PackageItemInfo out) {
        TypedArray look = look(in, ITEM);
        out.name = type(look.getString(0));
        out.labelRes = look.getResourceId(1, 0);
        out.nonLocalizedLabel = out.labelRes == 0 ? look.getText(1) : null;
        out.icon = look.getResourceId(2, 0);
        out.logo = look.getResourceId(3, 0);
        out.banner = look.getResourceId(4, 0);
        out.packageName = pack;
        int theme = look.getResourceId(5, 0);
        if (out instanceof ComponentInfo) {
            ComponentInfo component = (ComponentInfo) out;
            component.applicationInfo = application;
            component.enabled = look.getBoolean(6, true);
            component.exported = look.getBoolean(7, false);
            component.processName = look.getString(9);
            component.descriptionRes = look.getResourceId(10, 0);
        }
        if (out instanceof ActivityInfo) {
            ((ActivityInfo) out).theme = theme;
            ((ActivityInfo) out).permission = look.getString(8);
        } else if (out instanceof ServiceInfo) {
            ((ServiceInfo) out).permission = look.getString(8);
        } else if (out instanceof ProviderInfo) {
            ((ProviderInfo) out).readPermission = ((ProviderInfo) out).writePermission = look.getString(8);
        } else {
            application.theme = theme;
            application.className = out.name;
            application.permission = look.getString(8);
            application.enabled = look.getBoolean(6, true);
            application.descriptionRes = look.getResourceId(10, 0);
        }
        look.recycle();
    }

    private void read(BlockParser in) {
        ComponentInfo component = null;
        int depth = 0;
        for (int type = in.next(); type != XmlPullParser.END_DOCUMENT; type = in.next()) {
            if (type != XmlPullParser.START_TAG) continue;
            if (in.getDepth() <= depth) component = null;
            String tag = in.getName();
            ComponentInfo made = null;
            switch (tag) {
                case "manifest": root(in); break;
                case "uses-sdk": sdk(in); break;
                case "uses-permission": case "uses-permission-sdk-23": permission(in); break;
                case "application": application(in); break;
                case "activity": activities.add((ActivityInfo) (made = activity(in, new ActivityInfo()))); break;
                case "activity-alias": made = alias(in); break;
                case "receiver":
                    receivers.add((ActivityInfo) (made = new ActivityInfo()));
                    item(in, made);
                    break;
                case "service":
                    services.add((ServiceInfo) (made = new ServiceInfo()));
                    item(in, made);
                    TypedArray look = look(in, SERVICE);
                    ((ServiceInfo) made).petrelType = look.getInt(0, 0);
                    look.recycle();
                    break;
                case "provider": providers.add((ProviderInfo) (made = provider(in))); break;
                case "meta-data": meta(in, component != null ? component : application); break;
                case "intent-filter": if (component != null) filters.get(component).add(filter(in)); break;
            }
            if (made == null) continue;
            component = made;
            depth = in.getDepth();
            filters.put(made, new ArrayList<>());
        }
    }

    private void root(BlockParser in) {
        TypedArray look = look(in, ROOT);
        versionCode = look.getInt(0, 0);
        versionName = look.getString(1);
        look.recycle();
    }

    private void sdk(BlockParser in) {
        TypedArray look = look(in, SDK);
        application.minSdkVersion = look.getInt(0, 1);
        application.targetSdkVersion = look.getInt(1, application.minSdkVersion);
        look.recycle();
    }

    private void permission(BlockParser in) {
        TypedArray look = look(in, META);
        String name = look.getString(0);
        if (name != null && !permissions.contains(name)) permissions.add(name);
        look.recycle();
    }

    private void application(BlockParser in) {
        item(in, application);
        TypedArray look = look(in, APPLICATION);
        if (look.getBoolean(0, false)) application.flags |= ApplicationInfo.FLAG_DEBUGGABLE;
        if (look.getBoolean(1, true)) application.flags |= ApplicationInfo.FLAG_ALLOW_BACKUP;
        if (look.getBoolean(2, false)) application.flags |= ApplicationInfo.FLAG_LARGE_HEAP;
        if (look.getBoolean(3, false)) application.flags |= ApplicationInfo.FLAG_SUPPORTS_RTL;
        application.appComponentFactory = look.getString(4);
        if (look.getString(5) != null) application.taskAffinity = look.getString(5);
        application.uiOptions = look.getInt(7, 0);
        look.recycle();
    }

    private ActivityInfo activity(BlockParser in, ActivityInfo out) {
        item(in, out);
        TypedArray look = look(in, ACTIVITY);
        out.launchMode = look.getInt(0, ActivityInfo.LAUNCH_MULTIPLE);
        out.screenOrientation = look.getInt(1, ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        out.configChanges = look.getInt(2, 0);
        out.softInputMode = look.getInt(3, 0);
        out.parentActivityName = type(look.getString(4));
        out.targetActivity = type(look.getString(5));
        out.taskAffinity = look.getString(6) == null ? application.taskAffinity : look.getString(6);
        if (look.getBoolean(7, false)) out.flags |= ActivityInfo.FLAG_NO_HISTORY;
        if (look.getBoolean(8, false)) out.flags |= ActivityInfo.FLAG_FINISH_ON_TASK_LAUNCH;
        if (look.getBoolean(9, false)) out.flags |= ActivityInfo.FLAG_CLEAR_TASK_ON_LAUNCH;
        out.documentLaunchMode = look.getInt(10, 0);
        out.uiOptions = look.getInt(11, application.uiOptions);
        if (look.getBoolean(12, false)) out.flags |= ActivityInfo.FLAG_EXCLUDE_FROM_RECENTS;
        if (look.getBoolean(13, true)) out.flags |= ActivityInfo.FLAG_HARDWARE_ACCELERATED;
        look.recycle();
        return out;
    }

    /** Another name for an activity, with a label and filters of its own. */
    private ActivityInfo alias(BlockParser in) {
        ActivityInfo own = activity(in, new ActivityInfo()), target = find(activities, own.targetActivity);
        if (target == null) return null;
        ActivityInfo out = new ActivityInfo(target);
        out.name = own.name;
        out.targetActivity = target.name;
        out.enabled = own.enabled;
        out.exported = own.exported;
        out.permission = own.permission;
        out.metaData = null;
        if (own.labelRes != 0 || own.nonLocalizedLabel != null) {
            out.labelRes = own.labelRes;
            out.nonLocalizedLabel = own.nonLocalizedLabel;
        }
        if (own.icon != 0) out.icon = own.icon;
        activities.add(out);
        return out;
    }

    private ProviderInfo provider(BlockParser in) {
        ProviderInfo out = new ProviderInfo();
        item(in, out);
        TypedArray look = look(in, PROVIDER);
        out.authority = look.getString(0);
        out.grantUriPermissions = look.getBoolean(1, false);
        if (look.getString(2) != null) out.readPermission = look.getString(2);
        if (look.getString(3) != null) out.writePermission = look.getString(3);
        out.initOrder = look.getInt(4, 0);
        out.multiprocess = look.getBoolean(5, false);
        out.isSyncable = look.getBoolean(6, false);
        look.recycle();
        return out;
    }

    private void meta(BlockParser in, PackageItemInfo out) {
        if (out.metaData == null) out.metaData = new Bundle();
        TypedArray look = look(in, META);
        String name = look.getString(0);
        TypedValue value = look.peekValue(1);
        int resource = look.getResourceId(2, 0);
        look.recycle();
        if (name == null) return;
        if (resource != 0) out.metaData.putInt(name, resource);
        else if (value == null) out.metaData.putString(name, null);
        else if (value.type == TypedValue.TYPE_STRING) out.metaData.putString(name, value.string.toString());
        else if (value.type == TypedValue.TYPE_INT_BOOLEAN) out.metaData.putBoolean(name, value.data != 0);
        else if (value.type == TypedValue.TYPE_FLOAT) out.metaData.putFloat(name, value.getFloat());
        else if (value.type == TypedValue.TYPE_REFERENCE || value.type >= TypedValue.TYPE_FIRST_INT) out.metaData.putInt(name, value.data);
    }

    private IntentFilter filter(BlockParser in) {
        IntentFilter out = new IntentFilter();
        TypedArray look = look(in, FILTER);
        out.setPriority(look.getInt(0, 0));
        look.recycle();
        int depth = in.getDepth();
        for (int type = in.next(); type != XmlPullParser.END_DOCUMENT && (type != XmlPullParser.END_TAG || in.getDepth() > depth); type = in.next()) {
            if (type != XmlPullParser.START_TAG) continue;
            look = look(in, in.getName().equals("data") ? DATA : META);
            if (in.getName().equals("action") && look.getString(0) != null) {
                out.addAction(look.getString(0));
            } else if (in.getName().equals("category") && look.getString(0) != null) {
                out.addCategory(look.getString(0));
            } else if (in.getName().equals("data")) {
                if (look.getString(0) != null) out.addDataScheme(look.getString(0));
                if (look.getString(1) != null) out.addDataAuthority(look.getString(1), look.getString(2));
                if (look.getString(3) != null) out.addDataPath(look.getString(3), PatternMatcher.PATTERN_LITERAL);
                if (look.getString(4) != null) out.addDataPath(look.getString(4), PatternMatcher.PATTERN_PREFIX);
                if (look.getString(5) != null) out.addDataPath(look.getString(5), PatternMatcher.PATTERN_SIMPLE_GLOB);
                if (look.getString(7) != null) out.addDataSchemeSpecificPart(look.getString(7), PatternMatcher.PATTERN_LITERAL);
                if (look.getString(8) != null) out.addDataSchemeSpecificPart(look.getString(8), PatternMatcher.PATTERN_PREFIX);
                if (look.getString(9) != null) out.addDataSchemeSpecificPart(look.getString(9), PatternMatcher.PATTERN_SIMPLE_GLOB);
                try {
                    if (look.getString(6) != null) out.addDataType(look.getString(6));
                } catch (IntentFilter.MalformedMimeTypeException e) {
                    // Nothing has such a type.
                }
            }
            look.recycle();
        }
        return out;
    }

    /** The one with this class, or null. */
    public static <T extends ComponentInfo> T find(List<T> all, String name) {
        for (T one : all) if (one.name != null && one.name.equals(name)) return one;
        return null;
    }

    public ProviderInfo provider(String authority) {
        for (ProviderInfo one : providers) {
            if (one.authority != null && java.util.Arrays.asList(one.authority.split(";")).contains(authority)) return one;
        }
        return null;
    }

    /** Whether it is switched on. An app may change that for its parts. */
    public boolean enabled(ComponentInfo one) {
        int state = Settings.of("\0parts").getInt(one.name, PackageManager.COMPONENT_ENABLED_STATE_DEFAULT);
        return state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT ? one.enabled : state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
    }

    /** Which of these fit an intent, the best ones first. */
    public <T extends ComponentInfo> ArrayList<ResolveInfo> query(List<T> all, Intent intent, String type, boolean defaults) {
        ArrayList<ResolveInfo> out = new ArrayList<>();
        ComponentName name = intent.getComponent();
        Intent asked = name == null && intent.getSelector() != null ? intent.getSelector() : intent;
        if (asked.getComponent() != null) name = asked.getComponent();
        if (name == null && asked.getPackage() != null && !asked.getPackage().equals(pack) || name != null && !name.getPackageName().equals(pack)) return out;
        for (T one : all) {
            if (!enabled(one)) continue;
            if (name != null) {
                if (name.getClassName().equals(one.name)) out.add(found(one, null, 0));
                continue;
            }
            ResolveInfo best = null;
            for (IntentFilter filter : filters.get(one)) {
                if (defaults && !filter.hasCategory(Intent.CATEGORY_DEFAULT)) continue;
                // Who asks for nothing in particular finds nothing.
                int match = filter.match(asked.getAction(), asked == intent ? type : asked.getType(), asked.getScheme(), asked.getData(), asked.getCategories(), "petrel");
                if (match >= 0 && (best == null || match > best.match)) best = found(one, filter, match);
            }
            if (best != null) out.add(best);
        }
        Collections.sort(out, (a, b) -> a.priority != b.priority ? Integer.compare(b.priority, a.priority) : Integer.compare(b.match, a.match));
        return out;
    }

    private static ResolveInfo found(ComponentInfo one, IntentFilter filter, int match) {
        ResolveInfo out = new ResolveInfo();
        if (one instanceof ActivityInfo) out.activityInfo = (ActivityInfo) one;
        else if (one instanceof ServiceInfo) out.serviceInfo = (ServiceInfo) one;
        else out.providerInfo = (ProviderInfo) one;
        out.filter = filter;
        out.match = match;
        out.isDefault = filter != null && filter.hasCategory(Intent.CATEGORY_DEFAULT);
        out.priority = filter == null ? 0 : filter.getPriority();
        return out;
    }

    /** The activity that opens when the app is started, or null. */
    public ActivityInfo first() {
        for (String category : new String[] {Intent.CATEGORY_LAUNCHER, Intent.CATEGORY_INFO, null}) {
            for (ActivityInfo one : activities) {
                for (IntentFilter filter : filters.get(one)) {
                    if (enabled(one) && filter.hasAction(Intent.ACTION_MAIN) && (category == null || filter.hasCategory(category))) return one;
                }
            }
        }
        return null;
    }
}
