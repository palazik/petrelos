// SPDX-License-Identifier: GPL-3.0-or-later
package android.content;

import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.res.AssetManager;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.database.DatabaseErrorHandler;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.UserHandle;
import android.util.AttributeSet;
import android.view.Display;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.Executor;

/** Hands everything on to another context. Those who extend it change what they want. */
public class ContextWrapper extends Context {
    private Context base;

    public ContextWrapper(Context base) {
        this.base = base;
    }

    protected void attachBaseContext(Context base) {
        if (this.base != null) throw new IllegalStateException("Base context already set");
        this.base = base;
    }

    void petrelRebase(Context base) { this.base = base; }
    public Context getBaseContext() { return base; }
    public AssetManager getAssets() { return base.getAssets(); }
    public Resources getResources() { return base.getResources(); }
    public PackageManager getPackageManager() { return base.getPackageManager(); }
    public ContentResolver getContentResolver() { return base.getContentResolver(); }
    public Looper getMainLooper() { return base.getMainLooper(); }
    public Executor getMainExecutor() { return base.getMainExecutor(); }
    public Context getApplicationContext() { return base.getApplicationContext(); }
    public void registerComponentCallbacks(ComponentCallbacks callback) { base.registerComponentCallbacks(callback); }
    public void unregisterComponentCallbacks(ComponentCallbacks callback) { base.unregisterComponentCallbacks(callback); }
    public void setTheme(int id) { base.setTheme(id); }
    public Resources.Theme getTheme() { return base.getTheme(); }
    public ClassLoader getClassLoader() { return base.getClassLoader(); }
    public String getPackageName() { return base.getPackageName(); }
    public String getOpPackageName() { return base.getOpPackageName(); }
    public String getAttributionTag() { return base.getAttributionTag(); }
    public ApplicationInfo getApplicationInfo() { return base.getApplicationInfo(); }
    public String getPackageResourcePath() { return base.getPackageResourcePath(); }
    public String getPackageCodePath() { return base.getPackageCodePath(); }
    public SharedPreferences getSharedPreferences(String name, int mode) { return base.getSharedPreferences(name, mode); }
    public boolean moveSharedPreferencesFrom(Context source, String name) { return base.moveSharedPreferencesFrom(source, name); }
    public boolean deleteSharedPreferences(String name) { return base.deleteSharedPreferences(name); }
    public FileInputStream openFileInput(String name) throws FileNotFoundException { return base.openFileInput(name); }
    public FileOutputStream openFileOutput(String name, int mode) throws FileNotFoundException { return base.openFileOutput(name, mode); }
    public boolean deleteFile(String name) { return base.deleteFile(name); }
    public File getFileStreamPath(String name) { return base.getFileStreamPath(name); }
    public File getDataDir() { return base.getDataDir(); }
    public File getFilesDir() { return base.getFilesDir(); }
    public File getNoBackupFilesDir() { return base.getNoBackupFilesDir(); }
    public File getExternalFilesDir(String kind) { return base.getExternalFilesDir(kind); }
    public File[] getExternalFilesDirs(String kind) { return base.getExternalFilesDirs(kind); }
    public File getObbDir() { return base.getObbDir(); }
    public File[] getObbDirs() { return base.getObbDirs(); }
    public File getCacheDir() { return base.getCacheDir(); }
    public File getCodeCacheDir() { return base.getCodeCacheDir(); }
    public File getExternalCacheDir() { return base.getExternalCacheDir(); }
    public File[] getExternalCacheDirs() { return base.getExternalCacheDirs(); }
    public File[] getExternalMediaDirs() { return base.getExternalMediaDirs(); }
    public String[] fileList() { return base.fileList(); }
    public File getDir(String name, int mode) { return base.getDir(name, mode); }
    public SQLiteDatabase openOrCreateDatabase(String name, int mode, SQLiteDatabase.CursorFactory factory) { return base.openOrCreateDatabase(name, mode, factory); }
    public SQLiteDatabase openOrCreateDatabase(String name, int mode, SQLiteDatabase.CursorFactory factory, DatabaseErrorHandler handler) { return base.openOrCreateDatabase(name, mode, factory, handler); }
    public boolean moveDatabaseFrom(Context source, String name) { return base.moveDatabaseFrom(source, name); }
    public boolean deleteDatabase(String name) { return base.deleteDatabase(name); }
    public File getDatabasePath(String name) { return base.getDatabasePath(name); }
    public String[] databaseList() { return base.databaseList(); }
    public Drawable getWallpaper() { return base.getWallpaper(); }
    public Drawable peekWallpaper() { return base.peekWallpaper(); }
    public int getWallpaperDesiredMinimumWidth() { return base.getWallpaperDesiredMinimumWidth(); }
    public int getWallpaperDesiredMinimumHeight() { return base.getWallpaperDesiredMinimumHeight(); }
    public void setWallpaper(Bitmap bitmap) throws IOException { base.setWallpaper(bitmap); }
    public void setWallpaper(InputStream data) throws IOException { base.setWallpaper(data); }
    public void clearWallpaper() throws IOException { base.clearWallpaper(); }
    public void startActivity(Intent intent) { base.startActivity(intent); }
    public void startActivity(Intent intent, Bundle options) { base.startActivity(intent, options); }
    public void startActivities(Intent[] intents) { base.startActivities(intents); }
    public void startActivities(Intent[] intents, Bundle options) { base.startActivities(intents, options); }
    public void startIntentSender(IntentSender sender, Intent fill, int mask, int values, int extra) throws IntentSender.SendIntentException { base.startIntentSender(sender, fill, mask, values, extra); }
    public void startIntentSender(IntentSender sender, Intent fill, int mask, int values, int extra, Bundle options) throws IntentSender.SendIntentException { base.startIntentSender(sender, fill, mask, values, extra, options); }
    public void sendBroadcast(Intent intent) { base.sendBroadcast(intent); }
    public void sendBroadcast(Intent intent, String permission) { base.sendBroadcast(intent, permission); }
    public void sendBroadcast(Intent intent, String permission, Bundle options) { base.sendBroadcast(intent, permission, options); }
    public void sendOrderedBroadcast(Intent intent, String permission) { base.sendOrderedBroadcast(intent, permission); }
    public void sendOrderedBroadcast(Intent intent, String permission, BroadcastReceiver last, Handler handler, int code, String data, Bundle extras) { base.sendOrderedBroadcast(intent, permission, last, handler, code, data, extras); }
    public void sendBroadcastAsUser(Intent intent, UserHandle user) { base.sendBroadcastAsUser(intent, user); }
    public void sendBroadcastAsUser(Intent intent, UserHandle user, String permission) { base.sendBroadcastAsUser(intent, user, permission); }
    public void sendOrderedBroadcastAsUser(Intent intent, UserHandle user, String permission, BroadcastReceiver last, Handler handler, int code, String data, Bundle extras) { base.sendOrderedBroadcastAsUser(intent, user, permission, last, handler, code, data, extras); }
    public void sendStickyBroadcast(Intent intent) { base.sendStickyBroadcast(intent); }
    public void sendStickyOrderedBroadcast(Intent intent, BroadcastReceiver last, Handler handler, int code, String data, Bundle extras) { base.sendStickyOrderedBroadcast(intent, last, handler, code, data, extras); }
    public void removeStickyBroadcast(Intent intent) { base.removeStickyBroadcast(intent); }
    public Intent registerReceiver(BroadcastReceiver receiver, IntentFilter filter) { return base.registerReceiver(receiver, filter); }
    public Intent registerReceiver(BroadcastReceiver receiver, IntentFilter filter, int flags) { return base.registerReceiver(receiver, filter, flags); }
    public Intent registerReceiver(BroadcastReceiver receiver, IntentFilter filter, String permission, Handler handler) { return base.registerReceiver(receiver, filter, permission, handler); }
    public Intent registerReceiver(BroadcastReceiver receiver, IntentFilter filter, String permission, Handler handler, int flags) { return base.registerReceiver(receiver, filter, permission, handler, flags); }
    public void unregisterReceiver(BroadcastReceiver receiver) { base.unregisterReceiver(receiver); }
    public ComponentName startService(Intent intent) { return base.startService(intent); }
    public ComponentName startForegroundService(Intent intent) { return base.startForegroundService(intent); }
    public boolean stopService(Intent intent) { return base.stopService(intent); }
    public boolean bindService(Intent intent, ServiceConnection connection, int flags) { return base.bindService(intent, connection, flags); }
    public boolean bindService(Intent intent, int flags, Executor executor, ServiceConnection connection) { return base.bindService(intent, flags, executor, connection); }
    public void unbindService(ServiceConnection connection) { base.unbindService(connection); }
    public void updateServiceGroup(ServiceConnection connection, int group, int importance) { base.updateServiceGroup(connection, group, importance); }
    public boolean startInstrumentation(ComponentName name, String file, Bundle arguments) { return base.startInstrumentation(name, file, arguments); }
    public Object getSystemService(String name) { return base.getSystemService(name); }
    public String getSystemServiceName(Class<?> type) { return base.getSystemServiceName(type); }
    public int checkPermission(String permission, int pid, int uid) { return base.checkPermission(permission, pid, uid); }
    public int checkCallingPermission(String permission) { return base.checkCallingPermission(permission); }
    public int checkCallingOrSelfPermission(String permission) { return base.checkCallingOrSelfPermission(permission); }
    public int checkSelfPermission(String permission) { return base.checkSelfPermission(permission); }
    public void enforcePermission(String permission, int pid, int uid, String message) { base.enforcePermission(permission, pid, uid, message); }
    public void enforceCallingPermission(String permission, String message) { base.enforceCallingPermission(permission, message); }
    public void enforceCallingOrSelfPermission(String permission, String message) { base.enforceCallingOrSelfPermission(permission, message); }
    public void grantUriPermission(String pack, Uri uri, int flags) { base.grantUriPermission(pack, uri, flags); }
    public void revokeUriPermission(Uri uri, int flags) { base.revokeUriPermission(uri, flags); }
    public void revokeUriPermission(String pack, Uri uri, int flags) { base.revokeUriPermission(pack, uri, flags); }
    public int checkUriPermission(Uri uri, int pid, int uid, int flags) { return base.checkUriPermission(uri, pid, uid, flags); }
    public int checkUriPermission(Uri uri, String read, String write, int pid, int uid, int flags) { return base.checkUriPermission(uri, read, write, pid, uid, flags); }
    public int checkCallingUriPermission(Uri uri, int flags) { return base.checkCallingUriPermission(uri, flags); }
    public int checkCallingOrSelfUriPermission(Uri uri, int flags) { return base.checkCallingOrSelfUriPermission(uri, flags); }
    public void enforceUriPermission(Uri uri, int pid, int uid, int flags, String message) { base.enforceUriPermission(uri, pid, uid, flags, message); }
    public void enforceUriPermission(Uri uri, String read, String write, int pid, int uid, int flags, String message) { base.enforceUriPermission(uri, read, write, pid, uid, flags, message); }
    public void enforceCallingUriPermission(Uri uri, int flags, String message) { base.enforceCallingUriPermission(uri, flags, message); }
    public void enforceCallingOrSelfUriPermission(Uri uri, int flags, String message) { base.enforceCallingOrSelfUriPermission(uri, flags, message); }
    public Context createPackageContext(String pack, int flags) throws PackageManager.NameNotFoundException { return base.createPackageContext(pack, flags); }
    public Context createContextForSplit(String split) throws PackageManager.NameNotFoundException { return base.createContextForSplit(split); }
    public Context createConfigurationContext(Configuration configuration) { return base.createConfigurationContext(configuration); }
    public Context createDisplayContext(Display display) { return base.createDisplayContext(display); }
    public Context createWindowContext(int type, Bundle options) { return base.createWindowContext(type, options); }
    public Context createWindowContext(Display display, int type, Bundle options) { return base.createWindowContext(display, type, options); }
    public Context createAttributionContext(String tag) { return base.createAttributionContext(tag); }
    public Context createDeviceProtectedStorageContext() { return base.createDeviceProtectedStorageContext(); }
    public Display getDisplay() { return base.getDisplay(); }
    public int getDeviceId() { return base.getDeviceId(); }
    public boolean isRestricted() { return base.isRestricted(); }
    public boolean isDeviceProtectedStorage() { return base.isDeviceProtectedStorage(); }
    public boolean isUiContext() { return base.isUiContext(); }
}
