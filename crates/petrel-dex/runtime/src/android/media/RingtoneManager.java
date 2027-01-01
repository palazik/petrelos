// SPDX-License-Identifier: GPL-3.0-or-later
package android.media;

import android.app.Activity;
import android.content.Context;
import android.net.Uri;

/** There are no ringtones yet. */
public class RingtoneManager {
    public static final int TYPE_RINGTONE = 1, TYPE_NOTIFICATION = 2, TYPE_ALARM = 4, TYPE_ALL = 7, ID_COLUMN_INDEX = 0,
        TITLE_COLUMN_INDEX = 1, URI_COLUMN_INDEX = 2;
    public static final String ACTION_RINGTONE_PICKER = "android.intent.action.RINGTONE_PICKER",
        EXTRA_RINGTONE_SHOW_DEFAULT = "android.intent.extra.ringtone.SHOW_DEFAULT",
        EXTRA_RINGTONE_SHOW_SILENT = "android.intent.extra.ringtone.SHOW_SILENT",
        EXTRA_RINGTONE_INCLUDE_DRM = "android.intent.extra.ringtone.INCLUDE_DRM",
        EXTRA_RINGTONE_EXISTING_URI = "android.intent.extra.ringtone.EXISTING_URI",
        EXTRA_RINGTONE_DEFAULT_URI = "android.intent.extra.ringtone.DEFAULT_URI",
        EXTRA_RINGTONE_TYPE = "android.intent.extra.ringtone.TYPE",
        EXTRA_RINGTONE_TITLE = "android.intent.extra.ringtone.TITLE",
        EXTRA_RINGTONE_AUDIO_ATTRIBUTES_FLAGS = "android.intent.extra.ringtone.AUDIO_ATTRIBUTES_FLAGS",
        EXTRA_RINGTONE_PICKED_URI = "android.intent.extra.ringtone.PICKED_URI";
    public RingtoneManager(Context context) {}
    public RingtoneManager(Activity activity) {}
    public static Ringtone getRingtone(Context context, Uri uri) { return null; }
    public static Uri getDefaultUri(int type) { return Uri.parse("content://settings/system/" + (type == TYPE_ALARM ? "alarm_alert" : type == TYPE_NOTIFICATION ? "notification_sound" : "ringtone")); }
    public static Uri getActualDefaultRingtoneUri(Context context, int type) { return null; }
    public static void setActualDefaultRingtoneUri(Context context, int type, Uri uri) {}
    public static Uri getValidRingtoneUri(Context context) { return null; }
    public static boolean isDefault(Uri uri) { return uri != null && "settings".equals(uri.getAuthority()); }
    public static int getDefaultType(Uri uri) { return -1; }
    public void setType(int type) {}
    public Ringtone getRingtone(int at) { return null; }
    public Uri getRingtoneUri(int at) { return null; }
    public int getRingtonePosition(Uri uri) { return -1; }
}
