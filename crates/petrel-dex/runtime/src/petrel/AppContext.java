// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import android.app.AppComponentFactory;
import android.app.Application;
import android.content.BroadcastReceiver;
import android.content.ComponentCallbacks;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.IntentSender;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.res.AssetManager;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.database.DatabaseErrorHandler;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.UserHandle;
import android.view.Display;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;

/** The context under all others. Each activity and service has one. */
public final class AppContext extends Context {
    private static Context app;
    private static AppComponentFactory factory;
    private static Resources shared;

    private final Resources resources;
    private final HashMap<String, Object> services = new HashMap<>();
    private final ArrayList<BroadcastReceiver> receivers = new ArrayList<>();
    private Resources.Theme theme;
    private int themeId;

    AppContext() {
        this(resources());
    }

    private AppContext(Resources resources) {
        this.resources = resources;
    }

    private static synchronized Resources resources() {
        if (shared == null) {
            Resources system = Resources.getSystem();
            shared = new Resources(system.getAssets(), system.getDisplayMetrics(), system.getConfiguration());
        }
        return shared;
    }

    static synchronized void turned() {
        Resources.getSystem().petrelTurned();
        if (shared != null) shared.petrelTurned();
    }

    /** The application, or while that is being made, what it stands on. */
    public static synchronized Context app() {
        if (app == null) app = new AppContext();
        return app;
    }

    static synchronized void app(Application made) { app = made; }

    /** What makes the parts of the app. It may bring its own way of doing it. */
    static synchronized AppComponentFactory factory() {
        String name = Manifest.get().application.appComponentFactory;
        if (factory == null && name != null) {
            try {
                factory = (AppComponentFactory) Class.forName(name.startsWith(".") ? Manifest.get().pack + name : name).newInstance();
            } catch (ReflectiveOperationException | ClassCastException e) {
                // The usual way, then.
            }
        }
        if (factory == null) factory = new AppComponentFactory();
        return factory;
    }

    /** What something looks like that says nothing about it. */
    public static int usualTheme() {
        int target = Manifest.get().application.targetSdkVersion;
        return target < 11 ? android.R.style.Theme : target < 14 ? android.R.style.Theme_Holo : target < 24 ? android.R.style.Theme_DeviceDefault
            : android.R.style.Theme_DeviceDefault_Light_DarkActionBar;
    }

    public AssetManager getAssets() { return resources.getAssets(); }
    public Resources getResources() { return resources; }
    public PackageManager getPackageManager() { return Packages.get(); }
    public ContentResolver getContentResolver() { return Resolver.get(); }
    public Looper getMainLooper() { return Looper.getMainLooper(); }
    public Context getApplicationContext() { return app(); }

    private static Application application() {
        if (app instanceof Application) return (Application) app;
        throw new IllegalStateException("There is no application yet");
    }

    public void registerComponentCallbacks(ComponentCallbacks callback) { application().registerComponentCallbacks(callback); }
    public void unregisterComponentCallbacks(ComponentCallbacks callback) { application().unregisterComponentCallbacks(callback); }

    public void setTheme(int id) {
        if (themeId == id) return;
        themeId = id;
        theme = null;
    }

    public Resources.Theme getTheme() {
        if (theme == null) {
            theme = resources.newTheme();
            theme.applyStyle(themeId != 0 ? themeId : usualTheme(), true);
        }
        return theme;
    }

    public ClassLoader getClassLoader() { return ClassLoader.getSystemClassLoader(); }
    public String getPackageName() { return Manifest.get().pack; }
    public ApplicationInfo getApplicationInfo() { return Manifest.get().application; }
    public String getPackageResourcePath() { return Manifest.get().application.sourceDir; }
    public String getPackageCodePath() { return Manifest.get().application.sourceDir; }

    // ---- What it keeps

    public SharedPreferences getSharedPreferences(String name, int mode) { return Settings.of(name == null ? "null" : name); }
    public boolean moveSharedPreferencesFrom(Context source, String name) { return true; }
    public boolean deleteSharedPreferences(String name) { return Settings.delete(name); }

    private static File folder(String path) {
        File out = new File(path);
        if (!out.exists()) out.mkdirs();
        return out;
    }

    private static String plain(String name) {
        if (name.indexOf('/') >= 0) throw new IllegalArgumentException("File " + name + " contains a path separator");
        return name;
    }

    public FileInputStream openFileInput(String name) throws FileNotFoundException { return new FileInputStream(getFileStreamPath(plain(name))); }
    public FileOutputStream openFileOutput(String name, int mode) throws FileNotFoundException { return new FileOutputStream(getFileStreamPath(plain(name)), (mode & MODE_APPEND) != 0); }
    public boolean deleteFile(String name) { return getFileStreamPath(plain(name)).delete(); }
    public File getFileStreamPath(String name) { return new File(getFilesDir(), plain(name)); }
    public File getDataDir() { return folder(Files.HOME); }
    public File getFilesDir() { return folder(Files.PRIVATE); }
    public File getNoBackupFilesDir() { return folder(Files.HOME + "/no_backup"); }
    public File getCacheDir() { return folder(Files.CACHE); }
    public File getCodeCacheDir() { return folder(Files.HOME + "/code_cache"); }
    private String outside(String kind) { return Files.SHARED + "/Android/" + kind + "/" + getPackageName(); }
    public File getExternalFilesDir(String kind) { return folder(outside("data") + "/files" + (kind == null ? "" : "/" + kind)); }
    public File[] getExternalFilesDirs(String kind) { return new File[] {getExternalFilesDir(kind)}; }
    public File getObbDir() { return folder(outside("obb")); }
    public File[] getObbDirs() { return new File[] {getObbDir()}; }
    public File getExternalCacheDir() { return folder(outside("data") + "/cache"); }
    public File[] getExternalCacheDirs() { return new File[] {getExternalCacheDir()}; }
    public File[] getExternalMediaDirs() { return new File[] {folder(outside("media"))}; }

    public String[] fileList() {
        String[] out = getFilesDir().list();
        return out == null ? new String[0] : out;
    }

    public File getDir(String name, int mode) { return folder(Files.HOME + "/app_" + plain(name)); }

    public SQLiteDatabase openOrCreateDatabase(String name, int mode, SQLiteDatabase.CursorFactory factory) { return openOrCreateDatabase(name, mode, factory, null); }

    public SQLiteDatabase openOrCreateDatabase(String name, int mode, SQLiteDatabase.CursorFactory factory, DatabaseErrorHandler handler) {
        File file = getDatabasePath(name);
        file.getParentFile().mkdirs();
        return SQLiteDatabase.openOrCreateDatabase(file.getPath(), factory, handler);
    }

    public boolean moveDatabaseFrom(Context source, String name) { return true; }
    public boolean deleteDatabase(String name) { return SQLiteDatabase.deleteDatabase(getDatabasePath(name)); }
    public File getDatabasePath(String name) { return name.startsWith("/") ? new File(name) : new File(Files.HOME + "/databases", plain(name)); }

    public String[] databaseList() {
        String[] out = new File(Files.HOME + "/databases").list();
        return out == null ? new String[0] : out;
    }

    // The picture behind the home screen is not the business of an app.
    public Drawable getWallpaper() { return null; }
    public Drawable peekWallpaper() { return null; }
    public int getWallpaperDesiredMinimumWidth() { return -1; }
    public int getWallpaperDesiredMinimumHeight() { return -1; }
    public void setWallpaper(Bitmap bitmap) throws IOException { throw new IOException("No wallpaper"); }
    public void setWallpaper(InputStream data) throws IOException { throw new IOException("No wallpaper"); }
    public void clearWallpaper() throws IOException {}

    // ---- What it starts

    public void startActivity(Intent intent) { startActivity(intent, null); }
    public void startActivity(Intent intent, Bundle options) { Activities.startActivity(null, intent, -1, options); }
    public void startActivities(Intent[] intents) { startActivities(intents, null); }
    public void startActivities(Intent[] intents, Bundle options) { for (Intent one : intents) startActivity(one, options); }

    public void startIntentSender(IntentSender sender, Intent fill, int mask, int values, int extra) throws IntentSender.SendIntentException {
        startIntentSender(sender, fill, mask, values, extra, null);
    }

    public void startIntentSender(IntentSender sender, Intent fill, int mask, int values, int extra, Bundle options) throws IntentSender.SendIntentException {
        sender.sendIntent(this, 0, fill, null, null);
    }

    private static void send(Intent intent) { Receivers.send(intent, false, null, null, 0, null, null); }
    public void sendBroadcast(Intent intent) { send(intent); }
    public void sendBroadcast(Intent intent, String permission) { send(intent); }
    public void sendOrderedBroadcast(Intent intent, String permission) { Receivers.send(intent, true, null, null, 0, null, null); }
    public void sendOrderedBroadcast(Intent intent, String permission, BroadcastReceiver last, Handler handler, int code, String data, Bundle extras) { Receivers.send(intent, true, last, handler, code, data, extras); }
    public void sendBroadcastAsUser(Intent intent, UserHandle user) { send(intent); }
    public void sendBroadcastAsUser(Intent intent, UserHandle user, String permission) { send(intent); }
    public void sendOrderedBroadcastAsUser(Intent intent, UserHandle user, String permission, BroadcastReceiver last, Handler handler, int code, String data, Bundle extras) { Receivers.send(intent, true, last, handler, code, data, extras); }

    public void sendStickyBroadcast(Intent intent) {
        Receivers.stick(intent);
        send(intent);
    }

    public void sendStickyOrderedBroadcast(Intent intent, BroadcastReceiver last, Handler handler, int code, String data, Bundle extras) {
        Receivers.stick(intent);
        Receivers.send(intent, true, last, handler, code, data, extras);
    }

    public void removeStickyBroadcast(Intent intent) { Receivers.unstick(intent); }
    public Intent registerReceiver(BroadcastReceiver receiver, IntentFilter filter) { return registerReceiver(receiver, filter, null, null); }
    public Intent registerReceiver(BroadcastReceiver receiver, IntentFilter filter, int flags) { return registerReceiver(receiver, filter, null, null); }
    public Intent registerReceiver(BroadcastReceiver receiver, IntentFilter filter, String permission, Handler handler, int flags) { return registerReceiver(receiver, filter, permission, handler); }

    public Intent registerReceiver(BroadcastReceiver receiver, IntentFilter filter, String permission, Handler handler) {
        return Receivers.register(this, receiver, filter, handler);
    }

    public void unregisterReceiver(BroadcastReceiver receiver) {
        if (!Receivers.unregister(receiver)) throw new IllegalArgumentException("Receiver not registered: " + receiver);
    }

    /** The activity or service above is gone. */
    void leave() {
        Receivers.leave(this);
        Work.leave(this);
    }

    public ComponentName startService(Intent intent) { return Work.start(intent); }
    public ComponentName startForegroundService(Intent intent) { return Work.start(intent); }
    public boolean stopService(Intent intent) { return Work.stop(intent); }
    public boolean bindService(Intent intent, ServiceConnection connection, int flags) { return Work.bind(this, intent, connection, flags); }
    public void unbindService(ServiceConnection connection) { Work.unbind(connection); }
    public boolean startInstrumentation(ComponentName name, String file, Bundle arguments) { return false; }

    public Object getSystemService(String name) {
        synchronized (services) {
            Object out = services.get(name);
            if (out == null && (out = Services.get(this, name)) != null) services.put(name, out);
            return out;
        }
    }

    public String getSystemServiceName(Class<?> type) { return Services.name(type); }

    // ---- What it may do

    public int checkPermission(String permission, int pid, int uid) { return Permissions.check(permission); }
    public int checkCallingPermission(String permission) { return PackageManager.PERMISSION_DENIED; }
    public int checkCallingOrSelfPermission(String permission) { return Permissions.check(permission); }
    public int checkSelfPermission(String permission) { return Permissions.check(permission); }

    private static void enforce(int result, String what, String message) {
        if (result != PackageManager.PERMISSION_GRANTED) throw new SecurityException((message == null ? "" : message + ": ") + "No permission for " + what);
    }

    public void enforcePermission(String permission, int pid, int uid, String message) { enforce(checkPermission(permission, pid, uid), permission, message); }
    public void enforceCallingPermission(String permission, String message) { enforce(checkCallingPermission(permission), permission, message); }
    public void enforceCallingOrSelfPermission(String permission, String message) { enforce(checkCallingOrSelfPermission(permission), permission, message); }
    public void grantUriPermission(String pack, Uri uri, int flags) {}
    public void revokeUriPermission(Uri uri, int flags) {}

    public int checkUriPermission(Uri uri, int pid, int uid, int flags) {
        return uri != null && (Documents.AUTHORITY.equals(uri.getAuthority()) || Manifest.get().provider(uri.getAuthority()) != null) ? PackageManager.PERMISSION_GRANTED : PackageManager.PERMISSION_DENIED;
    }

    public int checkUriPermission(Uri uri, String read, String write, int pid, int uid, int flags) { return checkUriPermission(uri, pid, uid, flags); }
    public int checkCallingUriPermission(Uri uri, int flags) { return PackageManager.PERMISSION_DENIED; }
    public int checkCallingOrSelfUriPermission(Uri uri, int flags) { return checkUriPermission(uri, 0, 0, flags); }
    public void enforceUriPermission(Uri uri, int pid, int uid, int flags, String message) { enforce(checkUriPermission(uri, pid, uid, flags), String.valueOf(uri), message); }
    public void enforceUriPermission(Uri uri, String read, String write, int pid, int uid, int flags, String message) { enforceUriPermission(uri, pid, uid, flags, message); }
    public void enforceCallingUriPermission(Uri uri, int flags, String message) { enforce(checkCallingUriPermission(uri, flags), String.valueOf(uri), message); }
    public void enforceCallingOrSelfUriPermission(Uri uri, int flags, String message) { enforce(checkCallingOrSelfUriPermission(uri, flags), String.valueOf(uri), message); }

    // ---- Others like it

    public Context createPackageContext(String pack, int flags) throws PackageManager.NameNotFoundException {
        if (!getPackageName().equals(pack)) throw new PackageManager.NameNotFoundException("Application package " + pack + " not found");
        return new AppContext();
    }

    public Context createContextForSplit(String split) throws PackageManager.NameNotFoundException { throw new PackageManager.NameNotFoundException(split); }

    /** Says another configuration. Which resources fit is settled when the app starts. */
    public Context createConfigurationContext(Configuration configuration) {
        if (configuration == null) throw new IllegalArgumentException("overrideConfiguration must not be null");
        Configuration mixed = new Configuration(resources.getConfiguration());
        mixed.updateFrom(configuration);
        AppContext out = new AppContext(new Resources(resources.getAssets(), resources.getDisplayMetrics(), mixed));
        out.themeId = themeId;
        return out;
    }

    public Context createDisplayContext(Display display) { return new AppContext(resources); }
    public Context createDeviceProtectedStorageContext() { return new AppContext(resources); }
    public boolean isDeviceProtectedStorage() { return false; }
}
