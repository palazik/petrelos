// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.*;
import android.content.res.Resources;
import android.content.res.XmlResourceParser;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.UserHandle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** The app itself is the only package that an app sees. */
public final class Packages extends PackageManager {
    private static final Packages ONE = new Packages();
    private final Manifest own = Manifest.get();

    public static Packages get() { return ONE; }

    private void check(String name) throws NameNotFoundException { if (!own.pack.equals(name)) throw new NameNotFoundException(name); }

    private static <T extends ComponentInfo> T find(List<T> all, ComponentName name) throws NameNotFoundException {
        T found = name.getPackageName().equals(Manifest.get().pack) ? Manifest.find(all, name.getClassName()) : null;
        if (found == null) throw new NameNotFoundException(name.toString());
        return found;
    }

    public PackageInfo getPackageInfo(String name, int flags) throws NameNotFoundException {
        check(name);
        PackageInfo out = new PackageInfo();
        out.packageName = own.pack;
        out.versionCode = own.versionCode;
        out.versionName = own.versionName;
        out.applicationInfo = own.application;
        out.firstInstallTime = out.lastUpdateTime = android.os.Build.TIME;
        if ((flags & GET_ACTIVITIES) != 0) out.activities = own.activities.toArray(new ActivityInfo[0]);
        if ((flags & GET_RECEIVERS) != 0) out.receivers = own.receivers.toArray(new ActivityInfo[0]);
        if ((flags & GET_SERVICES) != 0) out.services = own.services.toArray(new ServiceInfo[0]);
        if ((flags & GET_PROVIDERS) != 0) out.providers = own.providers.toArray(new ProviderInfo[0]);
        if ((flags & GET_SIGNATURES) != 0) out.signatures = new android.content.pm.Signature[0];
        if ((flags & GET_SIGNING_CERTIFICATES) != 0) out.signingInfo = new SigningInfo();
        if ((flags & GET_PERMISSIONS) != 0 && !own.permissions.isEmpty()) {
            out.requestedPermissions = own.permissions.toArray(new String[0]);
            out.requestedPermissionsFlags = new int[out.requestedPermissions.length];
            for (int i = 0; i < out.requestedPermissions.length; i++) {
                boolean has = Permissions.check(out.requestedPermissions[i]) == PERMISSION_GRANTED;
                out.requestedPermissionsFlags[i] = PackageInfo.REQUESTED_PERMISSION_REQUIRED | (has ? PackageInfo.REQUESTED_PERMISSION_GRANTED : 0);
            }
        }
        return out;
    }

    public ApplicationInfo getApplicationInfo(String name, int flags) throws NameNotFoundException {
        check(name);
        return own.application;
    }

    public ActivityInfo getActivityInfo(ComponentName name, int flags) throws NameNotFoundException { return find(own.activities, name); }
    public ActivityInfo getReceiverInfo(ComponentName name, int flags) throws NameNotFoundException { return find(own.receivers, name); }
    public ServiceInfo getServiceInfo(ComponentName name, int flags) throws NameNotFoundException { return find(own.services, name); }
    public ProviderInfo getProviderInfo(ComponentName name, int flags) throws NameNotFoundException { return find(own.providers, name); }

    public Intent getLaunchIntentForPackage(String name) {
        ActivityInfo first = own.pack.equals(name) ? own.first() : null;
        return first == null ? null : Intent.makeMainActivity(new ComponentName(own.pack, first.name)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    public Intent getLeanbackLaunchIntentForPackage(String name) { return null; }

    public int[] getPackageGids(String name) throws NameNotFoundException {
        check(name);
        return new int[0];
    }

    public int getPackageUid(String name, int flags) throws NameNotFoundException {
        check(name);
        return own.application.uid;
    }

    public String[] currentToCanonicalPackageNames(String[] names) { return names.clone(); }
    public String[] canonicalToCurrentPackageNames(String[] names) { return names.clone(); }

    public PermissionInfo getPermissionInfo(String name, int flags) throws NameNotFoundException {
        if (name == null || !name.startsWith("android.permission.")) throw new NameNotFoundException(name);
        PermissionInfo out = new PermissionInfo();
        out.name = name;
        out.packageName = "android";
        out.protectionLevel = Permissions.dangerous(name) ? PermissionInfo.PROTECTION_DANGEROUS : PermissionInfo.PROTECTION_NORMAL;
        return out;
    }

    public List<PermissionInfo> queryPermissionsByGroup(String group, int flags) { return new ArrayList<>(); }
    public PermissionGroupInfo getPermissionGroupInfo(String name, int flags) throws NameNotFoundException { throw new NameNotFoundException(name); }
    public List<PermissionGroupInfo> getAllPermissionGroups(int flags) { return new ArrayList<>(); }

    public List<PackageInfo> getInstalledPackages(int flags) {
        ArrayList<PackageInfo> out = new ArrayList<>();
        try {
            out.add(getPackageInfo(own.pack, flags));
        } catch (NameNotFoundException never) {
            // It is the app itself.
        }
        return out;
    }

    public List<PackageInfo> getPackagesHoldingPermissions(String[] permissions, int flags) {
        for (String one : permissions) if (Permissions.check(one) == PERMISSION_GRANTED) return getInstalledPackages(flags);
        return new ArrayList<>();
    }

    public List<ApplicationInfo> getInstalledApplications(int flags) { return new ArrayList<>(Collections.singletonList(own.application)); }
    public int checkPermission(String permission, String pack) { return own.pack.equals(pack) ? Permissions.check(permission) : PERMISSION_DENIED; }
    public boolean addPermission(PermissionInfo info) { throw new SecurityException("Permission trees are not supported"); }
    public boolean addPermissionAsync(PermissionInfo info) { return addPermission(info); }
    public void removePermission(String name) { throw new SecurityException("Permission trees are not supported"); }
    public int checkSignatures(String a, String b) { return own.pack.equals(a) && own.pack.equals(b) ? SIGNATURE_MATCH : SIGNATURE_UNKNOWN_PACKAGE; }
    public int checkSignatures(int a, int b) { return a == b ? SIGNATURE_MATCH : SIGNATURE_UNKNOWN_PACKAGE; }
    public String[] getPackagesForUid(int uid) { return uid == own.application.uid ? new String[] {own.pack} : null; }
    public String getNameForUid(int uid) { return uid == own.application.uid ? own.pack : null; }
    public String[] getSystemSharedLibraryNames() { return new String[0]; }

    private static final String[] FEATURES = {FEATURE_TOUCHSCREEN, FEATURE_FAKETOUCH, FEATURE_SCREEN_PORTRAIT};

    public FeatureInfo[] getSystemAvailableFeatures() {
        FeatureInfo[] out = new FeatureInfo[FEATURES.length];
        for (int i = 0; i < out.length; i++) {
            out[i] = new FeatureInfo();
            out[i].name = FEATURES[i];
        }
        return out;
    }

    public boolean hasSystemFeature(String name) { return java.util.Arrays.asList(FEATURES).contains(name); }

    private static String type(Intent intent) { return intent.resolveTypeIfNeeded(Resolver.get()); }

    /** The phone's own browser and its files, as apps see them. */
    static final String PHONE = "org.petrelos.";
    static final ComponentName WEB = new ComponentName(PHONE + "web", PHONE + "web.Web");
    static final ComponentName FILES = new ComponentName(PHONE + "files", PHONE + "files.Files");

    /** What kind of file is wanted, or null if it is none. */
    static String pickType(Intent intent) {
        String type = intent.getType();
        if (type != null) return type;
        String data = String.valueOf(intent.getData());
        for (String kind : new String[] {"images", "video", "audio"}) {
            if (data.startsWith("content://media/") && data.contains("/" + kind)) return kind.replace("images", "image") + "/*";
        }
        return Intent.ACTION_PICK.equals(intent.getAction()) ? null : "*/*";
    }

    static boolean isPick(Intent intent) {
        String action = String.valueOf(intent.getAction());
        switch (action) {
            case Intent.ACTION_GET_CONTENT: case Intent.ACTION_OPEN_DOCUMENT: case Intent.ACTION_CREATE_DOCUMENT: return true;
            case Intent.ACTION_PICK: {
                String type = pickType(intent);
                return type != null && !type.startsWith("vnd.");
            }
            default: return false;
        }
    }

    static boolean isWeb(Intent intent) {
        String scheme = intent.getScheme();
        return Intent.ACTION_VIEW.equals(intent.getAction()) && ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme));
    }

    public List<ResolveInfo> queryIntentActivities(Intent intent, int flags) {
        List<ResolveInfo> all = own.query(own.activities, intent, type(intent), (flags & MATCH_DEFAULT_ONLY) != 0);
        if (!all.isEmpty()) return all;
        ComponentName who = isWeb(intent) ? WEB : isPick(intent) ? FILES : null;
        if (who == null || intent.getPackage() != null && !intent.getPackage().equals(who.getPackageName())) return all;
        ResolveInfo phone = new ResolveInfo();
        phone.activityInfo = new ActivityInfo();
        phone.activityInfo.packageName = who.getPackageName();
        phone.activityInfo.name = who.getClassName();
        phone.activityInfo.nonLocalizedLabel = phone.nonLocalizedLabel = who == WEB ? "Web" : "Files";
        phone.activityInfo.exported = phone.activityInfo.enabled = true;
        phone.activityInfo.applicationInfo = new ApplicationInfo();
        phone.activityInfo.applicationInfo.packageName = who.getPackageName();
        phone.isDefault = true;
        return java.util.Collections.singletonList(phone);
    }

    private static ResolveInfo first(List<ResolveInfo> all) { return all.isEmpty() ? null : all.get(0); }

    public ResolveInfo resolveActivity(Intent intent, int flags) { return first(queryIntentActivities(intent, flags)); }

    public List<ResolveInfo> queryIntentActivityOptions(ComponentName caller, Intent[] specifics, Intent intent, int flags) {
        ArrayList<ResolveInfo> out = new ArrayList<>();
        for (int i = 0; specifics != null && i < specifics.length; i++) {
            ResolveInfo one = specifics[i] == null ? null : resolveActivity(specifics[i], flags);
            if (one == null) continue;
            one.specificIndex = i;
            out.add(one);
        }
        for (ResolveInfo one : queryIntentActivities(intent, flags)) {
            boolean known = caller != null && caller.getClassName().equals(one.activityInfo.name);
            for (ResolveInfo old : out) known |= old.activityInfo == one.activityInfo;
            if (!known) out.add(one);
        }
        return out;
    }

    public List<ResolveInfo> queryBroadcastReceivers(Intent intent, int flags) { return own.query(own.receivers, intent, type(intent), false); }
    public ResolveInfo resolveService(Intent intent, int flags) { return first(queryIntentServices(intent, flags)); }
    public List<ResolveInfo> queryIntentServices(Intent intent, int flags) { return own.query(own.services, intent, type(intent), false); }
    public List<ResolveInfo> queryIntentContentProviders(Intent intent, int flags) { return own.query(own.providers, intent, type(intent), false); }
    public ProviderInfo resolveContentProvider(String authority, int flags) { return own.provider(authority); }

    public List<ProviderInfo> queryContentProviders(String process, int uid, int flags) {
        return process == null || process.equals(own.application.processName) ? new ArrayList<>(own.providers) : new ArrayList<>();
    }

    public InstrumentationInfo getInstrumentationInfo(ComponentName name, int flags) throws NameNotFoundException { throw new NameNotFoundException(name.toString()); }
    public List<InstrumentationInfo> queryInstrumentation(String pack, int flags) { return new ArrayList<>(); }

    private static Resources resources() { return AppContext.app().getResources(); }

    public Drawable getDrawable(String pack, int id, ApplicationInfo info) {
        if (!own.pack.equals(pack) && !"android".equals(pack)) return null;
        try {
            return resources().getDrawable(id, null);
        } catch (Resources.NotFoundException e) {
            return null;
        }
    }

    public Drawable getActivityIcon(ComponentName name) throws NameNotFoundException { return getActivityInfo(name, 0).loadIcon(this); }

    private ActivityInfo of(Intent intent) throws NameNotFoundException {
        if (intent.getComponent() != null) return getActivityInfo(intent.getComponent(), 0);
        ResolveInfo found = resolveActivity(intent, MATCH_DEFAULT_ONLY);
        if (found == null) throw new NameNotFoundException(intent.toUri(0));
        return found.activityInfo;
    }

    public Drawable getActivityIcon(Intent intent) throws NameNotFoundException { return of(intent).loadIcon(this); }
    public Drawable getActivityBanner(ComponentName name) throws NameNotFoundException { return getActivityInfo(name, 0).loadBanner(this); }
    public Drawable getActivityBanner(Intent intent) throws NameNotFoundException { return of(intent).loadBanner(this); }
    public Drawable getActivityLogo(ComponentName name) throws NameNotFoundException { return getActivityInfo(name, 0).loadLogo(this); }
    public Drawable getActivityLogo(Intent intent) throws NameNotFoundException { return of(intent).loadLogo(this); }
    public Drawable getDefaultActivityIcon() { return resources().getDrawable(android.R.drawable.sym_def_app_icon, null); }
    public Drawable getApplicationIcon(ApplicationInfo info) { return info.loadIcon(this); }
    public Drawable getApplicationIcon(String name) throws NameNotFoundException { return getApplicationInfo(name, 0).loadIcon(this); }
    public Drawable getApplicationBanner(ApplicationInfo info) { return info.loadBanner(this); }
    public Drawable getApplicationBanner(String name) throws NameNotFoundException { return getApplicationInfo(name, 0).loadBanner(this); }
    public Drawable getApplicationLogo(ApplicationInfo info) { return info.loadLogo(this); }
    public Drawable getApplicationLogo(String name) throws NameNotFoundException { return getApplicationInfo(name, 0).loadLogo(this); }
    public Drawable getUserBadgedIcon(Drawable icon, UserHandle user) { return icon; }
    public Drawable getUserBadgedDrawableForDensity(Drawable drawable, UserHandle user, Rect place, int density) { return drawable; }
    public CharSequence getUserBadgedLabel(CharSequence label, UserHandle user) { return label; }

    public CharSequence getText(String pack, int id, ApplicationInfo info) {
        if (!own.pack.equals(pack)) return null;
        return resources().getText(id, null);
    }

    public XmlResourceParser getXml(String pack, int id, ApplicationInfo info) {
        try {
            return own.pack.equals(pack) ? resources().getXml(id) : null;
        } catch (Resources.NotFoundException e) {
            return null;
        }
    }

    public CharSequence getApplicationLabel(ApplicationInfo info) { return info.loadLabel(this); }

    public Resources getResourcesForActivity(ComponentName name) throws NameNotFoundException {
        find(own.activities, name);
        return resources();
    }

    public Resources getResourcesForApplication(ApplicationInfo info) throws NameNotFoundException { return getResourcesForApplication(info.packageName); }

    public Resources getResourcesForApplication(String name) throws NameNotFoundException {
        if ("android".equals(name)) return Resources.getSystem();
        check(name);
        return resources();
    }

    public void verifyPendingInstall(int id, int code) {}
    public void extendVerificationTimeout(int id, int code, long millis) {}
    public void setInstallerPackageName(String target, String installer) {}
    public String getInstallerPackageName(String name) { return null; }
    public void addPackageToPreferred(String name) {}
    public void removePackageFromPreferred(String name) {}
    public List<PackageInfo> getPreferredPackages(int flags) { return new ArrayList<>(); }
    public void addPreferredActivity(IntentFilter filter, int match, ComponentName[] set, ComponentName activity) {}
    public void clearPackagePreferredActivities(String name) {}
    public int getPreferredActivities(List<IntentFilter> filters, List<ComponentName> activities, String name) { return 0; }

    public void setComponentEnabledSetting(ComponentName name, int state, int flags) {
        android.content.SharedPreferences.Editor edit = Settings.of("\0parts").edit();
        if (state == COMPONENT_ENABLED_STATE_DEFAULT) edit.remove(name.getClassName()).apply();
        else edit.putInt(name.getClassName(), state).apply();
    }

    public int getComponentEnabledSetting(ComponentName name) { return Settings.of("\0parts").getInt(name.getClassName(), COMPONENT_ENABLED_STATE_DEFAULT); }
    public void setApplicationEnabledSetting(String name, int state, int flags) {}
    public int getApplicationEnabledSetting(String name) { return COMPONENT_ENABLED_STATE_DEFAULT; }
}
