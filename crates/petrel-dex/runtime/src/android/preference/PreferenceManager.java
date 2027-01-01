// SPDX-License-Identifier: GPL-3.0-or-later
package android.preference;

import android.app.Activity;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import java.util.ArrayList;
import java.util.List;

@Deprecated
public class PreferenceManager {
    public interface OnPreferenceTreeClickListener { boolean onPreferenceTreeClick(PreferenceScreen screen, Preference preference); }
    public interface OnActivityResultListener { boolean onActivityResult(int request, int result, Intent data); }
    public interface OnActivityStopListener { void onActivityStop(); }
    public interface OnActivityDestroyListener { void onActivityDestroy(); }

    public static final String METADATA_KEY_PREFERENCES = "android.preference";
    public static final String KEY_HAS_SET_DEFAULT_VALUES = "_has_set_default_values";

    private final Activity activity;
    private final Context context;
    private int next;
    private PreferenceDataStore store;
    private SharedPreferences preferences;
    private SharedPreferences.Editor editor;
    private boolean together;
    private String name;
    private int mode;
    private PreferenceScreen screen;
    private final List<OnActivityResultListener> results = new ArrayList<>();
    private final List<OnActivityStopListener> stops = new ArrayList<>();
    private final List<OnActivityDestroyListener> destroys = new ArrayList<>();
    private final List<DialogInterface> dialogs = new ArrayList<>();
    OnPreferenceTreeClickListener treeClick;
    PreferenceFragment fragment;

    public PreferenceManager(Activity activity, int firstRequest) {
        this.activity = activity;
        context = activity;
        next = firstRequest;
        name = getDefaultSharedPreferencesName(activity);
    }

    private PreferenceManager(Context context) {
        activity = null;
        this.context = context;
        name = getDefaultSharedPreferencesName(context);
    }

    Activity activity() { return activity; }
    public void setPreferenceDataStore(PreferenceDataStore store) { this.store = store; }
    public PreferenceDataStore getPreferenceDataStore() { return store; }

    public PreferenceScreen inflateFromResource(Context context, int resource, PreferenceScreen root) {
        together = true;
        PreferenceScreen out = new PreferenceInflater(context, this).inflate(resource, root);
        out.onAttachedToHierarchy(this);
        together = false;
        if (editor != null) editor.apply();
        editor = null;
        return out;
    }

    /** Apps can say in their manifest which preferences belong to an activity. */
    PreferenceScreen inflateFromIntent(Intent intent, PreferenceScreen root) {
        for (ResolveInfo one : context.getPackageManager().queryIntentActivities(intent, android.content.pm.PackageManager.GET_META_DATA)) {
            Bundle data = one.activityInfo.metaData;
            int resource = data == null ? 0 : data.getInt(METADATA_KEY_PREFERENCES);
            if (resource != 0) root = inflateFromResource(context, resource, root);
        }
        return root;
    }

    public PreferenceScreen createPreferenceScreen(Context context) {
        PreferenceScreen out = new PreferenceScreen(context, null);
        out.onAttachedToHierarchy(this);
        return out;
    }

    public String getSharedPreferencesName() { return name; }

    public void setSharedPreferencesName(String name) {
        this.name = name;
        preferences = null;
    }

    public int getSharedPreferencesMode() { return mode; }

    public void setSharedPreferencesMode(int mode) {
        this.mode = mode;
        preferences = null;
    }

    public void setStorageDefault() {}
    public void setStorageDeviceProtected() {}
    public void setStorageCredentialProtected() {}
    public boolean isStorageDefault() { return true; }
    public boolean isStorageDeviceProtected() { return false; }
    public boolean isStorageCredentialProtected() { return false; }

    public SharedPreferences getSharedPreferences() {
        if (store != null) return null;
        if (preferences == null) preferences = context.getSharedPreferences(name, mode);
        return preferences;
    }

    public static SharedPreferences getDefaultSharedPreferences(Context context) { return context.getSharedPreferences(getDefaultSharedPreferencesName(context), Context.MODE_PRIVATE); }
    public static String getDefaultSharedPreferencesName(Context context) { return context.getPackageName() + "_preferences"; }

    PreferenceScreen getPreferenceScreen() { return screen; }

    boolean setPreferences(PreferenceScreen screen) {
        if (screen == this.screen) return false;
        this.screen = screen;
        return true;
    }

    public Preference findPreference(CharSequence key) { return screen == null ? null : screen.findPreference(key); }
    public static void setDefaultValues(Context context, int resource, boolean again) { setDefaultValues(context, getDefaultSharedPreferencesName(context), Context.MODE_PRIVATE, resource, again); }

    public static void setDefaultValues(Context context, String name, int mode, int resource, boolean again) {
        SharedPreferences done = context.getSharedPreferences(KEY_HAS_SET_DEFAULT_VALUES, Context.MODE_PRIVATE);
        if (!again && done.getBoolean(KEY_HAS_SET_DEFAULT_VALUES, false)) return;
        PreferenceManager manager = new PreferenceManager(context);
        manager.setSharedPreferencesName(name);
        manager.setSharedPreferencesMode(mode);
        manager.inflateFromResource(context, resource, null);
        done.edit().putBoolean(KEY_HAS_SET_DEFAULT_VALUES, true).apply();
    }

    SharedPreferences.Editor getEditor() {
        if (store != null) return null;
        if (!together) return getSharedPreferences().edit();
        if (editor == null) editor = getSharedPreferences().edit();
        return editor;
    }

    boolean shouldCommit() { return !together; }
    int request() { synchronized (this) { return next++; } }

    // ---- What happens to the activity

    void addResult(OnActivityResultListener one) { if (!results.contains(one)) results.add(one); }
    public void registerOnActivityStopListener(OnActivityStopListener one) { if (!stops.contains(one)) stops.add(one); }
    public void unregisterOnActivityStopListener(OnActivityStopListener one) { stops.remove(one); }
    void addDestroy(OnActivityDestroyListener one) { if (!destroys.contains(one)) destroys.add(one); }
    void removeDestroy(OnActivityDestroyListener one) { destroys.remove(one); }
    void open(DialogInterface dialog) { dialogs.add(dialog); }
    void closed(DialogInterface dialog) { dialogs.remove(dialog); }
    void result(int request, int result, Intent data) { for (OnActivityResultListener one : new ArrayList<>(results)) if (one.onActivityResult(request, result, data)) return; }
    void stop() { for (OnActivityStopListener one : new ArrayList<>(stops)) one.onActivityStop(); }

    void destroy() {
        List<OnActivityDestroyListener> all = new ArrayList<>(destroys);
        destroys.clear();
        for (OnActivityDestroyListener one : all) one.onActivityDestroy();
        closeAll();
    }

    /** A new intent leads to the first screen, not to one above it. */
    void closeAll() {
        List<DialogInterface> all = new ArrayList<>(dialogs);
        dialogs.clear();
        for (int i = all.size() - 1; i >= 0; i--) all.get(i).dismiss();
    }
}
