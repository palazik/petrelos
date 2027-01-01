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

/** What an app, an activity or a service knows about the world. `petrel.AppContext` is the real one. */
public abstract class Context {
    public static final int MODE_PRIVATE = 0, MODE_WORLD_READABLE = 1, MODE_WORLD_WRITEABLE = 2, MODE_APPEND = 32768,
        MODE_MULTI_PROCESS = 4, MODE_ENABLE_WRITE_AHEAD_LOGGING = 8, MODE_NO_LOCALIZED_COLLATORS = 16,
        BIND_AUTO_CREATE = 1, BIND_DEBUG_UNBIND = 2, BIND_NOT_FOREGROUND = 4, BIND_ABOVE_CLIENT = 8,
        BIND_ALLOW_OOM_MANAGEMENT = 16, BIND_WAIVE_PRIORITY = 32, BIND_IMPORTANT = 64, BIND_ADJUST_WITH_ACTIVITY = 128,
        BIND_NOT_PERCEPTIBLE = 256, BIND_ALLOW_ACTIVITY_STARTS = 512, BIND_INCLUDE_CAPABILITIES = 4096,
        BIND_SHARED_ISOLATED_PROCESS = 8192, BIND_PACKAGE_ISOLATED_PROCESS = 16384, BIND_NOT_APP_COMPONENT_USAGE = 32768,
        BIND_ALMOST_PERCEPTIBLE = 65536, BIND_BYPASS_POWER_NETWORK_RESTRICTIONS = 131072,
        BIND_ALLOW_FOREGROUND_SERVICE_STARTS_FROM_BACKGROUND = 262144, BIND_SCHEDULE_LIKE_TOP_APP = 524288,
        BIND_ALLOW_BACKGROUND_ACTIVITY_STARTS = 1048576, BIND_RESTRICT_ASSOCIATIONS = 2097152,
        BIND_ALLOW_INSTANT = 4194304, BIND_IMPORTANT_BACKGROUND = 8388608, BIND_ALLOW_WHITELIST_MANAGEMENT = 16777216,
        BIND_FOREGROUND_SERVICE_WHILE_AWAKE = 33554432, BIND_FOREGROUND_SERVICE = 67108864,
        BIND_TREAT_LIKE_ACTIVITY = 134217728, BIND_VISIBLE = 268435456,
        BIND_TREAT_LIKE_VISIBLE_FOREGROUND_SERVICE = 268435456, BIND_SHOWING_UI = 536870912,
        BIND_NOT_VISIBLE = 1073741824, BIND_EXTERNAL_SERVICE = -2147483648, RECEIVER_VISIBLE_TO_INSTANT_APPS = 1,
        RECEIVER_EXPORTED = 2, RECEIVER_EXPORTED_UNAUDITED = 2, RECEIVER_NOT_EXPORTED = 4, CONTEXT_INCLUDE_CODE = 1,
        CONTEXT_IGNORE_SECURITY = 2, CONTEXT_RESTRICTED = 4, CONTEXT_DEVICE_PROTECTED_STORAGE = 8,
        CONTEXT_CREDENTIAL_PROTECTED_STORAGE = 16, CONTEXT_REGISTER_PACKAGE = 1073741824;
    public static final long BIND_EXTERNAL_SERVICE_LONG = 4611686018427387904L,
        BIND_BYPASS_USER_NETWORK_RESTRICTIONS = 4294967296L, BIND_MATCH_QUARANTINED_COMPONENTS = 8589934592L,
        BIND_ALLOW_FREEZE = 17179869184L, BIND_SIMULATE_ALLOW_FREEZE = 34359738368L, BIND_REDUCTION_FLAGS = 1073742128L,
        BIND_UPDATEABLE_FLAGS = 500L;
    public static final String POWER_SERVICE = "power", POWER_STATS_SERVICE = "powerstats",
        RECOVERY_SERVICE = "recovery", SYSTEM_UPDATE_SERVICE = "system_update", WINDOW_SERVICE = "window",
        LAYOUT_INFLATER_SERVICE = "layout_inflater", ACCOUNT_SERVICE = "account", ACTIVITY_SERVICE = "activity",
        ACTIVITY_TASK_SERVICE = "activity_task", URI_GRANTS_SERVICE = "uri_grants", ALARM_SERVICE = "alarm",
        NOTIFICATION_SERVICE = "notification", ACCESSIBILITY_SERVICE = "accessibility",
        CAPTIONING_SERVICE = "captioning", KEYGUARD_SERVICE = "keyguard", LOCATION_SERVICE = "location",
        SEARCH_SERVICE = "search", SENSOR_SERVICE = "sensor", SENSOR_PRIVACY_SERVICE = "sensor_privacy",
        KEYSTORE_SERVICE = "keystore", STORAGE_SERVICE = "storage", STORAGE_STATS_SERVICE = "storagestats",
        WALLPAPER_SERVICE = "wallpaper", VIBRATOR_MANAGER_SERVICE = "vibrator_manager", VIBRATOR_SERVICE = "vibrator",
        STATUS_BAR_SERVICE = "statusbar", CONNECTIVITY_SERVICE = "connectivity", PAC_PROXY_SERVICE = "pac_proxy",
        VCN_MANAGEMENT_SERVICE = "vcn_management", NETD_SERVICE = "netd", NETWORK_STACK_SERVICE = "network_stack",
        TETHERING_SERVICE = "tethering", THREAD_NETWORK_SERVICE = "thread_network", IPSEC_SERVICE = "ipsec",
        VPN_MANAGEMENT_SERVICE = "vpn_management", CONNECTIVITY_DIAGNOSTICS_SERVICE = "connectivity_diagnostics",
        TEST_NETWORK_SERVICE = "test_network", UPDATE_LOCK_SERVICE = "updatelock",
        NETWORKMANAGEMENT_SERVICE = "network_management", SLICE_SERVICE = "slice", NETWORK_STATS_SERVICE = "netstats",
        NETWORK_POLICY_SERVICE = "netpolicy", NETWORK_WATCHLIST_SERVICE = "network_watchlist", WIFI_SERVICE = "wifi",
        WIFI_NL80211_SERVICE = "wifinl80211", WIFI_P2P_SERVICE = "wifip2p", WIFI_AWARE_SERVICE = "wifiaware",
        WIFI_SCANNING_SERVICE = "wifiscanner", WIFI_RTT_SERVICE = "rttmanager", WIFI_RTT_RANGING_SERVICE = "wifirtt",
        WIFI_USD_SERVICE = "wifi_usd", LOWPAN_SERVICE = "lowpan", ETHERNET_SERVICE = "ethernet",
        NSD_SERVICE = "servicediscovery", AUDIO_SERVICE = "audio", AUDIO_DEVICE_VOLUME_SERVICE = "audio_device_volume",
        MEDIA_TRANSCODING_SERVICE = "media_transcoding", AUTH_SERVICE = "auth",
        AUTHENTICATION_POLICY_SERVICE = "authentication_policy", FINGERPRINT_SERVICE = "fingerprint",
        FACE_SERVICE = "face", IRIS_SERVICE = "iris", BIOMETRIC_SERVICE = "biometric",
        MEDIA_COMMUNICATION_SERVICE = "media_communication", MEDIA_ROUTER_SERVICE = "media_router",
        MEDIA_SESSION_SERVICE = "media_session", TELEPHONY_SERVICE = "phone",
        TELEPHONY_SUBSCRIPTION_SERVICE = "telephony_subscription_service",
        TELEPHONY_PHONE_NUMBER_SERVICE = "telephony_phone_number", TELECOM_SERVICE = "telecom",
        CARRIER_CONFIG_SERVICE = "carrier_config", EUICC_SERVICE = "euicc", EUICC_CARD_SERVICE = "euicc_card",
        MMS_SERVICE = "mms", CLIPBOARD_SERVICE = "clipboard", TEXT_CLASSIFICATION_SERVICE = "textclassification",
        SELECTION_TOOLBAR_SERVICE = "selection_toolbar", FONT_SERVICE = "font", ATTENTION_SERVICE = "attention",
        ROTATION_RESOLVER_SERVICE = "resolver", INPUT_METHOD_SERVICE = "input_method",
        TEXT_SERVICES_MANAGER_SERVICE = "textservices", APPWIDGET_SERVICE = "appwidget",
        VOICE_INTERACTION_MANAGER_SERVICE = "voiceinteraction", AUTOFILL_MANAGER_SERVICE = "autofill",
        TEXT_TO_SPEECH_MANAGER_SERVICE = "texttospeech", CONTENT_CAPTURE_MANAGER_SERVICE = "content_capture",
        TRANSLATION_MANAGER_SERVICE = "translation", UI_TRANSLATION_SERVICE = "ui_translation",
        CONTENT_SUGGESTIONS_SERVICE = "content_suggestions", APP_PREDICTION_SERVICE = "app_prediction",
        FEATURE_FLAGS_SERVICE = "feature_flags", SEARCH_UI_SERVICE = "search_ui", SMARTSPACE_SERVICE = "smartspace",
        CONTEXTUAL_SEARCH_SERVICE = "contextual_search", CLOUDSEARCH_SERVICE = "cloudsearch",
        SOUND_TRIGGER_SERVICE = "soundtrigger", SOUND_TRIGGER_MIDDLEWARE_SERVICE = "soundtrigger_middleware",
        WALLPAPER_EFFECTS_GENERATION_SERVICE = "wallpaper_effects_generation",
        MUSIC_RECOGNITION_SERVICE = "music_recognition", PERMISSION_SERVICE = "permission",
        LEGACY_PERMISSION_SERVICE = "legacy_permission", PERMISSION_CONTROLLER_SERVICE = "permission_controller",
        PERMISSION_CHECKER_SERVICE = "permission_checker", PERMISSION_ENFORCER_SERVICE = "permission_enforcer",
        APP_HIBERNATION_SERVICE = "app_hibernation", BACKUP_SERVICE = "backup", ROLLBACK_SERVICE = "rollback",
        REBOOT_READINESS_SERVICE = "reboot_readiness", DROPBOX_SERVICE = "dropbox",
        BACKGROUND_INSTALL_CONTROL_SERVICE = "background_install_control", BINARY_TRANSPARENCY_SERVICE = "transparency",
        INTRUSION_DETECTION_SERVICE = "intrusion_detection", POWER_EXEMPTION_SERVICE = "power_exemption",
        DEVICE_POLICY_SERVICE = "device_policy", UI_MODE_SERVICE = "uimode", DOWNLOAD_SERVICE = "download",
        BATTERY_SERVICE = "batterymanager", NFC_SERVICE = "nfc", BLUETOOTH_SERVICE = "bluetooth", SIP_SERVICE = "sip",
        USB_SERVICE = "usb", ADB_SERVICE = "adb", SERIAL_SERVICE = "serial", HDMI_CONTROL_SERVICE = "hdmi_control",
        INPUT_SERVICE = "input", DISPLAY_SERVICE = "display", COLOR_DISPLAY_SERVICE = "color_display",
        USER_SERVICE = "user", LAUNCHER_APPS_SERVICE = "launcherapps", RESTRICTIONS_SERVICE = "restrictions",
        APP_OPS_SERVICE = "appops", ROLE_SERVICE = "role", CAMERA_SERVICE = "camera", PRINT_SERVICE = "print",
        COMPANION_DEVICE_SERVICE = "companiondevice", VIRTUAL_DEVICE_SERVICE = "virtualdevice",
        CONSUMER_IR_SERVICE = "consumer_ir", TRUST_SERVICE = "trust", TV_INTERACTIVE_APP_SERVICE = "tv_interactive_app",
        TV_INPUT_SERVICE = "tv_input", TV_AD_SERVICE = "tv_ad", TV_TUNER_RESOURCE_MGR_SERVICE = "tv_tuner_resource_mgr",
        NETWORK_SCORE_SERVICE = "network_score", USAGE_STATS_SERVICE = "usagestats",
        JOB_SCHEDULER_SERVICE = "jobscheduler", PERSISTENT_DATA_BLOCK_SERVICE = "persistent_data_block",
        OEM_LOCK_SERVICE = "oem_lock", MEDIA_PROJECTION_SERVICE = "media_projection", MIDI_SERVICE = "midi",
        RADIO_SERVICE = "broadcastradio", HARDWARE_PROPERTIES_SERVICE = "hardware_properties",
        THERMAL_SERVICE = "thermalservice", PERFORMANCE_HINT_SERVICE = "performance_hint",
        USER_RECOVERY_SERVICE = "user_recovery", SHORTCUT_SERVICE = "shortcut", CONTEXTHUB_SERVICE = "contexthub",
        SYSTEM_HEALTH_SERVICE = "systemhealth", GATEKEEPER_SERVICE = "android.service.gatekeeper.IGateKeeperService",
        DEVICE_IDENTIFIERS_SERVICE = "device_identifiers", INCIDENT_SERVICE = "incident",
        INCIDENT_COMPANION_SERVICE = "incidentcompanion", STATS_MANAGER_SERVICE = "statsmanager",
        STATS_COMPANION_SERVICE = "statscompanion", STATS_BOOTSTRAP_ATOM_SERVICE = "statsbootstrap",
        PLATFORM_COMPAT_SERVICE = "platform_compat", PLATFORM_COMPAT_NATIVE_SERVICE = "platform_compat_native",
        BUGREPORT_SERVICE = "bugreport", OVERLAY_SERVICE = "overlay", THEME_SERVICE = "theme",
        RESOURCES_SERVICE = "resources", IDMAP_SERVICE = "idmap", VR_SERVICE = "vrmanager",
        CROSS_PROFILE_APPS_SERVICE = "crossprofileapps", SECURE_ELEMENT_SERVICE = "secure_element",
        TIME_DETECTOR_SERVICE = "time_detector", TIME_ZONE_DETECTOR_SERVICE = "time_zone_detector",
        TIME_MANAGER_SERVICE = "time_manager", APP_BINDING_SERVICE = "app_binding",
        TELEPHONY_IMS_SERVICE = "telephony_ims", SYSTEM_CONFIG_SERVICE = "system_config",
        TELEPHONY_RCS_MESSAGE_SERVICE = "ircsmessage", DYNAMIC_SYSTEM_SERVICE = "dynamic_system",
        BLOB_STORE_SERVICE = "blob_store", TELEPHONY_REGISTRY_SERVICE = "telephony_registry",
        BATTERY_STATS_SERVICE = "batterystats", APP_SEARCH_SERVICE = "app_search", APP_FUNCTION_SERVICE = "app_function",
        APP_INTEGRITY_SERVICE = "app_integrity", DATA_LOADER_MANAGER_SERVICE = "dataloader_manager",
        INCREMENTAL_SERVICE = "incremental", ATTESTATION_VERIFICATION_SERVICE = "attestation_verification",
        TALISMAN_SERVICE = "talisman", ADVANCED_PROTECTION_SERVICE = "advanced_protection",
        FILE_INTEGRITY_SERVICE = "file_integrity", REMOTE_PROVISIONING_SERVICE = "remote_provisioning",
        LIGHTS_SERVICE = "lights", UWB_SERVICE = "uwb", RANGING_SERVICE = "ranging", DREAM_SERVICE = "dream",
        SMS_SERVICE = "sms", PEOPLE_SERVICE = "people", DEVICE_STATE_SERVICE = "device_state",
        MEDIA_METRICS_SERVICE = "media_metrics", SPEECH_RECOGNITION_SERVICE = "speech_recognition",
        GAME_SERVICE = "game", DOMAIN_VERIFICATION_SERVICE = "domain_verification",
        DISPLAY_HASH_SERVICE = "display_hash", LOCALE_SERVICE = "locale", SAFETY_CENTER_SERVICE = "safety_center",
        NEARBY_SERVICE = "nearby", REMOTE_AUTH_SERVICE = "remote_auth", AMBIENT_CONTEXT_SERVICE = "ambient_context",
        WEARABLE_SENSING_SERVICE = "wearable_sensing", TASK_CONTINUITY_SERVICE = "task_continuity",
        UNIVERSAL_CLIPBOARD_SERVICE = "universal_clipboard", ON_DEVICE_INTELLIGENCE_SERVICE = "on_device_intelligence",
        HEALTHCONNECT_SERVICE = "healthconnect", CREDENTIAL_SERVICE = "credential", DEVICE_LOCK_SERVICE = "device_lock",
        VIRTUALIZATION_SERVICE = "virtualization", GRAMMATICAL_INFLECTION_SERVICE = "grammatical_inflection",
        SATELLITE_SERVICE = "satellite", SHARED_CONNECTIVITY_SERVICE = "shared_connectivity",
        SECURITY_STATE_SERVICE = "security_state", ECM_ENHANCED_CONFIRMATION_SERVICE = "ecm_enhanced_confirmation",
        SENSITIVE_CONTENT_PROTECTION_SERVICE = "sensitive_content_protection_service",
        CONTACT_KEYS_SERVICE = "contact_keys", PROFILING_SERVICE = "profiling", WEBVIEW_UPDATE_SERVICE = "webviewupdate",
        BLOCKED_NUMBERS_SERVICE = "blocked_numbers", PROTOLOG_CONFIGURATION_SERVICE = "protolog_configuration",
        SUPERVISION_SERVICE = "supervision", MEDIA_QUALITY_SERVICE = "media_quality",
        DYNAMIC_INSTRUMENTATION_SERVICE = "dynamic_instrumentation", CHOOSER_SERVICE = "chooser",
        ANOMALY_DETECTOR_SERVICE = "anomaly_detector";

    public abstract AssetManager getAssets();
    public abstract Resources getResources();
    public abstract PackageManager getPackageManager();
    public abstract ContentResolver getContentResolver();
    public abstract Looper getMainLooper();
    public Executor getMainExecutor() { return new Handler(getMainLooper())::post; }
    public abstract Context getApplicationContext();
    public void registerComponentCallbacks(ComponentCallbacks callback) { getApplicationContext().registerComponentCallbacks(callback); }
    public void unregisterComponentCallbacks(ComponentCallbacks callback) { getApplicationContext().unregisterComponentCallbacks(callback); }
    public final CharSequence getText(int id) { return getResources().getText(id); }
    public final String getString(int id) { return getResources().getString(id); }
    public final String getString(int id, Object... args) { return getResources().getString(id, args); }
    public final int getColor(int id) { return getResources().getColor(id, getTheme()); }
    public final Drawable getDrawable(int id) { return getResources().getDrawable(id, getTheme()); }
    public final ColorStateList getColorStateList(int id) { return getResources().getColorStateList(id, getTheme()); }
    public abstract void setTheme(int id);
    public abstract Resources.Theme getTheme();
    public final TypedArray obtainStyledAttributes(int[] wanted) { return getTheme().obtainStyledAttributes(wanted); }
    public final TypedArray obtainStyledAttributes(int style, int[] wanted) { return getTheme().obtainStyledAttributes(style, wanted); }
    public final TypedArray obtainStyledAttributes(AttributeSet set, int[] wanted) { return getTheme().obtainStyledAttributes(set, wanted, 0, 0); }
    public final TypedArray obtainStyledAttributes(AttributeSet set, int[] wanted, int attribute, int style) { return getTheme().obtainStyledAttributes(set, wanted, attribute, style); }
    public abstract ClassLoader getClassLoader();
    public abstract String getPackageName();
    public String getOpPackageName() { return getPackageName(); }
    public String getAttributionTag() { return null; }
    public abstract ApplicationInfo getApplicationInfo();
    public abstract String getPackageResourcePath();
    public abstract String getPackageCodePath();

    public abstract SharedPreferences getSharedPreferences(String name, int mode);
    public abstract boolean moveSharedPreferencesFrom(Context source, String name);
    public abstract boolean deleteSharedPreferences(String name);
    public abstract FileInputStream openFileInput(String name) throws FileNotFoundException;
    public abstract FileOutputStream openFileOutput(String name, int mode) throws FileNotFoundException;
    public abstract boolean deleteFile(String name);
    public abstract File getFileStreamPath(String name);
    public abstract File getDataDir();
    public abstract File getFilesDir();
    public abstract File getNoBackupFilesDir();
    public abstract File getExternalFilesDir(String kind);
    public abstract File[] getExternalFilesDirs(String kind);
    public abstract File getObbDir();
    public abstract File[] getObbDirs();
    public abstract File getCacheDir();
    public abstract File getCodeCacheDir();
    public abstract File getExternalCacheDir();
    public abstract File[] getExternalCacheDirs();
    public abstract File[] getExternalMediaDirs();
    public abstract String[] fileList();
    public abstract File getDir(String name, int mode);
    public abstract SQLiteDatabase openOrCreateDatabase(String name, int mode, SQLiteDatabase.CursorFactory factory);
    public abstract SQLiteDatabase openOrCreateDatabase(String name, int mode, SQLiteDatabase.CursorFactory factory, DatabaseErrorHandler handler);
    public abstract boolean moveDatabaseFrom(Context source, String name);
    public abstract boolean deleteDatabase(String name);
    public abstract File getDatabasePath(String name);
    public abstract String[] databaseList();

    public abstract Drawable getWallpaper();
    public abstract Drawable peekWallpaper();
    public abstract int getWallpaperDesiredMinimumWidth();
    public abstract int getWallpaperDesiredMinimumHeight();
    public abstract void setWallpaper(Bitmap bitmap) throws IOException;
    public abstract void setWallpaper(InputStream data) throws IOException;
    public abstract void clearWallpaper() throws IOException;

    public abstract void startActivity(Intent intent);
    public abstract void startActivity(Intent intent, Bundle options);
    public abstract void startActivities(Intent[] intents);
    public abstract void startActivities(Intent[] intents, Bundle options);
    public abstract void startIntentSender(IntentSender sender, Intent fill, int mask, int values, int extra) throws IntentSender.SendIntentException;
    public abstract void startIntentSender(IntentSender sender, Intent fill, int mask, int values, int extra, Bundle options) throws IntentSender.SendIntentException;

    public abstract void sendBroadcast(Intent intent);
    public abstract void sendBroadcast(Intent intent, String permission);
    public void sendBroadcast(Intent intent, String permission, Bundle options) { sendBroadcast(intent, permission); }
    public abstract void sendOrderedBroadcast(Intent intent, String permission);
    public abstract void sendOrderedBroadcast(Intent intent, String permission, BroadcastReceiver last, Handler handler, int code, String data, Bundle extras);
    public abstract void sendBroadcastAsUser(Intent intent, UserHandle user);
    public abstract void sendBroadcastAsUser(Intent intent, UserHandle user, String permission);
    public abstract void sendOrderedBroadcastAsUser(Intent intent, UserHandle user, String permission, BroadcastReceiver last, Handler handler, int code, String data, Bundle extras);
    public abstract void sendStickyBroadcast(Intent intent);
    public abstract void sendStickyOrderedBroadcast(Intent intent, BroadcastReceiver last, Handler handler, int code, String data, Bundle extras);
    public abstract void removeStickyBroadcast(Intent intent);
    public abstract Intent registerReceiver(BroadcastReceiver receiver, IntentFilter filter);
    public abstract Intent registerReceiver(BroadcastReceiver receiver, IntentFilter filter, int flags);
    public abstract Intent registerReceiver(BroadcastReceiver receiver, IntentFilter filter, String permission, Handler handler);
    public abstract Intent registerReceiver(BroadcastReceiver receiver, IntentFilter filter, String permission, Handler handler, int flags);
    public abstract void unregisterReceiver(BroadcastReceiver receiver);

    public abstract ComponentName startService(Intent intent);
    public abstract ComponentName startForegroundService(Intent intent);
    public abstract boolean stopService(Intent intent);
    public abstract boolean bindService(Intent intent, ServiceConnection connection, int flags);
    public boolean bindService(Intent intent, int flags, Executor executor, ServiceConnection connection) { return bindService(intent, connection, flags); }
    public abstract void unbindService(ServiceConnection connection);
    public void updateServiceGroup(ServiceConnection connection, int group, int importance) {}
    public abstract boolean startInstrumentation(ComponentName name, String file, Bundle arguments);

    public abstract Object getSystemService(String name);
    public abstract String getSystemServiceName(Class<?> type);

    public final <T> T getSystemService(Class<T> type) {
        String name = getSystemServiceName(type);
        return name == null ? null : (T) getSystemService(name);
    }

    public abstract int checkPermission(String permission, int pid, int uid);
    public abstract int checkCallingPermission(String permission);
    public abstract int checkCallingOrSelfPermission(String permission);
    public abstract int checkSelfPermission(String permission);
    public abstract void enforcePermission(String permission, int pid, int uid, String message);
    public abstract void enforceCallingPermission(String permission, String message);
    public abstract void enforceCallingOrSelfPermission(String permission, String message);
    public abstract void grantUriPermission(String pack, Uri uri, int flags);
    public abstract void revokeUriPermission(Uri uri, int flags);
    public void revokeUriPermission(String pack, Uri uri, int flags) { revokeUriPermission(uri, flags); }
    public abstract int checkUriPermission(Uri uri, int pid, int uid, int flags);
    public abstract int checkUriPermission(Uri uri, String read, String write, int pid, int uid, int flags);
    public abstract int checkCallingUriPermission(Uri uri, int flags);
    public abstract int checkCallingOrSelfUriPermission(Uri uri, int flags);
    public abstract void enforceUriPermission(Uri uri, int pid, int uid, int flags, String message);
    public abstract void enforceUriPermission(Uri uri, String read, String write, int pid, int uid, int flags, String message);
    public abstract void enforceCallingUriPermission(Uri uri, int flags, String message);
    public abstract void enforceCallingOrSelfUriPermission(Uri uri, int flags, String message);

    public abstract Context createPackageContext(String pack, int flags) throws PackageManager.NameNotFoundException;
    public abstract Context createContextForSplit(String split) throws PackageManager.NameNotFoundException;
    public abstract Context createConfigurationContext(Configuration configuration);
    public abstract Context createDisplayContext(Display display);
    public Context createWindowContext(int type, Bundle options) { return this; }
    public Context createWindowContext(Display display, int type, Bundle options) { return this; }
    public Context createAttributionContext(String tag) { return this; }
    public abstract Context createDeviceProtectedStorageContext();
    public Display getDisplay() { return ((android.view.WindowManager) getSystemService(WINDOW_SERVICE)).getDefaultDisplay(); }
    public int getDeviceId() { return 0; }
    public boolean isRestricted() { return false; }
    public abstract boolean isDeviceProtectedStorage();
    public boolean isUiContext() { return false; }
}
