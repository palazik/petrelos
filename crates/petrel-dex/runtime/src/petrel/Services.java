// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import android.content.Context;
import android.view.LayoutInflater;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.HashMap;

/** What `getSystemService` gives. */
public final class Services {
    private Services() {}

    /** Names and classes. A class that is not there is a service that is not there. */
    private static final String[] ALL = {
        Context.WINDOW_SERVICE, "android.view.WindowManager", Context.LAYOUT_INFLATER_SERVICE, "android.view.LayoutInflater",
        Context.ACTIVITY_SERVICE, "android.app.ActivityManager", Context.POWER_SERVICE, "android.os.PowerManager",
        Context.ALARM_SERVICE, "android.app.AlarmManager", Context.NOTIFICATION_SERVICE, "android.app.NotificationManager",
        Context.KEYGUARD_SERVICE, "android.app.KeyguardManager", Context.LOCATION_SERVICE, "android.location.LocationManager",
        Context.SEARCH_SERVICE, "android.app.SearchManager", Context.SENSOR_SERVICE, "android.hardware.SensorManager",
        Context.STORAGE_SERVICE, "android.os.storage.StorageManager", Context.VIBRATOR_SERVICE, "android.os.Vibrator",
        "vibrator_manager", "android.os.VibratorManager", Context.CONNECTIVITY_SERVICE, "android.net.ConnectivityManager",
        Context.WIFI_SERVICE, "android.net.wifi.WifiManager", Context.AUDIO_SERVICE, "android.media.AudioManager",
        Context.MEDIA_ROUTER_SERVICE, "android.media.MediaRouter", Context.MEDIA_SESSION_SERVICE, "android.media.session.MediaSessionManager",
        Context.TELEPHONY_SERVICE, "android.telephony.TelephonyManager", Context.CLIPBOARD_SERVICE, "android.content.ClipboardManager",
        Context.INPUT_METHOD_SERVICE, "android.view.inputmethod.InputMethodManager", Context.INPUT_SERVICE, "android.hardware.input.InputManager",
        Context.TEXT_SERVICES_MANAGER_SERVICE, "android.view.textservice.TextServicesManager",
        "textclassification", "android.view.textclassifier.TextClassificationManager",
        Context.APPWIDGET_SERVICE, "android.appwidget.AppWidgetManager", Context.UI_MODE_SERVICE, "android.app.UiModeManager",
        Context.DOWNLOAD_SERVICE, "android.app.DownloadManager", Context.DISPLAY_SERVICE, "android.hardware.display.DisplayManager",
        Context.USER_SERVICE, "android.os.UserManager", Context.ACCESSIBILITY_SERVICE, "android.view.accessibility.AccessibilityManager",
        Context.CAPTIONING_SERVICE, "android.view.accessibility.CaptioningManager", Context.ACCOUNT_SERVICE, "android.accounts.AccountManager",
        Context.CAMERA_SERVICE, "android.hardware.camera2.CameraManager", Context.PRINT_SERVICE, "android.print.PrintManager",
        Context.BATTERY_SERVICE, "android.os.BatteryManager", Context.JOB_SCHEDULER_SERVICE, "android.app.job.JobScheduler",
        Context.APP_OPS_SERVICE, "android.app.AppOpsManager", Context.RESTRICTIONS_SERVICE, "android.content.RestrictionsManager",
        Context.WALLPAPER_SERVICE, "android.app.WallpaperManager", Context.USAGE_STATS_SERVICE, "android.app.usage.UsageStatsManager",
        "shortcut", "android.content.pm.ShortcutManager", "autofill", "android.view.autofill.AutofillManager",
        "biometric", "android.hardware.biometrics.BiometricManager",
        Context.NFC_SERVICE, "android.nfc.NfcManager", Context.CONSUMER_IR_SERVICE, "android.hardware.ConsumerIrManager",
        "telephony_subscription_service", "android.telephony.SubscriptionManager", "locale", "android.app.LocaleManager", "role", "android.app.role.RoleManager"};
    private static final HashMap<String, Object> SHARED = new HashMap<>();

    public static String name(Class<?> type) {
        for (Class<?> one = type; one != null && one != Object.class; one = one.getSuperclass()) {
            for (int i = 1; i < ALL.length; i += 2) if (ALL[i].equals(one.getName())) return ALL[i - 1];
        }
        return null;
    }

    public static Object get(Context context, String name) {
        if (name == null) return null;
        if (name.equals(Context.WINDOW_SERVICE)) return Screen.manager(context);
        if (name.equals(Context.LAYOUT_INFLATER_SERVICE)) return new Inflater(context);
        synchronized (SHARED) {
            if (SHARED.containsKey(name)) return SHARED.get(name);
            Object out = null;
            for (int i = 0; i < ALL.length && out == null; i += 2) if (ALL[i].equals(name)) out = make(ALL[i + 1]);
            if (out == null) Host.problem("There is no service \"" + name + "\" here");
            SHARED.put(name, out);
            return out;
        }
    }

    private static Object make(String type) {
        try {
            Class<?> found = Class.forName(type);
            for (Method one : found.getDeclaredMethods()) {
                if (!one.getName().equals("petrelGet")) continue;
                one.setAccessible(true);
                return one.getParameterTypes().length == 0 ? one.invoke(null) : one.invoke(null, AppContext.app());
            }
            for (java.lang.reflect.Constructor<?> one : found.getDeclaredConstructors()) {
                Class<?>[] wanted = one.getParameterTypes();
                one.setAccessible(true);
                if (wanted.length == 0) return one.newInstance();
                if (wanted.length == 1 && wanted[0] == Context.class) return one.newInstance(AppContext.app());
            }
        } catch (InvocationTargetException e) {
            throw new RuntimeException(e.getCause());
        } catch (ReflectiveOperationException e) {
            // Then it is not there.
        }
        return null;
    }
}
