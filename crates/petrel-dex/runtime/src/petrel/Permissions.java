// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import android.content.pm.PackageManager;
import java.util.Arrays;
import java.util.List;

/**
 * What an app may do here. It gets what it asks for in its manifest, as far as that is there at all: an app
 * sees nothing of the phone, so there are no contacts, no camera, no microphone and no places to read.
 */
public final class Permissions {
    private static final List<String> MISSING = Arrays.asList("READ_CALENDAR", "WRITE_CALENDAR", "CAMERA", "READ_CONTACTS", "WRITE_CONTACTS", "GET_ACCOUNTS",
        "ACCESS_FINE_LOCATION", "ACCESS_COARSE_LOCATION", "ACCESS_BACKGROUND_LOCATION", "RECORD_AUDIO", "READ_PHONE_STATE", "READ_PHONE_NUMBERS", "CALL_PHONE",
        "ANSWER_PHONE_CALLS", "READ_CALL_LOG", "WRITE_CALL_LOG", "ADD_VOICEMAIL", "USE_SIP", "PROCESS_OUTGOING_CALLS", "BODY_SENSORS", "ACTIVITY_RECOGNITION",
        "SEND_SMS", "RECEIVE_SMS", "READ_SMS", "RECEIVE_WAP_PUSH", "RECEIVE_MMS", "BLUETOOTH_SCAN", "BLUETOOTH_CONNECT", "BLUETOOTH_ADVERTISE", "NEARBY_WIFI_DEVICES",
        "UWB_RANGING", "SYSTEM_ALERT_WINDOW", "WRITE_SETTINGS", "WRITE_SECURE_SETTINGS");
    private static final List<String> DANGEROUS = Arrays.asList("READ_EXTERNAL_STORAGE", "WRITE_EXTERNAL_STORAGE", "READ_MEDIA_IMAGES", "READ_MEDIA_VIDEO",
        "READ_MEDIA_AUDIO", "POST_NOTIFICATIONS");

    private Permissions() {}

    private static String name(String permission) { return permission.startsWith("android.permission.") ? permission.substring(19) : permission; }

    /** Whether Android would ask the user for it. */
    public static boolean dangerous(String permission) { return DANGEROUS.contains(name(permission)) || MISSING.contains(name(permission)); }

    public static int check(String permission) {
        if (permission == null) throw new IllegalArgumentException("permission is null");
        boolean has = Manifest.get().permissions.contains(permission) && !MISSING.contains(name(permission));
        return has ? PackageManager.PERMISSION_GRANTED : PackageManager.PERMISSION_DENIED;
    }
}
