// SPDX-License-Identifier: GPL-3.0-or-later
package android.provider;

import android.content.ContentResolver;
import android.content.Context;
import android.net.Uri;
import android.util.AndroidException;

/** What apps may know about the settings of the phone. They cannot change them. */
public final class Settings {
    public static final String AUTHORITY = "settings";
    public static final String ACTION_SETTINGS = "android.settings.SETTINGS",
        ACTION_APN_SETTINGS = "android.settings.APN_SETTINGS",
        ACTION_LOCATION_SOURCE_SETTINGS = "android.settings.LOCATION_SOURCE_SETTINGS",
        ACTION_LOCATION_CONTROLLER_EXTRA_PACKAGE_SETTINGS = "android.settings.LOCATION_CONTROLLER_EXTRA_PACKAGE_SETTINGS",
        ACTION_LOCATION_SCANNING_SETTINGS = "android.settings.LOCATION_SCANNING_SETTINGS",
        ACTION_MANAGE_CLONED_APPS_SETTINGS = "android.settings.MANAGE_CLONED_APPS_SETTINGS",
        ACTION_USER_SETTINGS = "android.settings.USER_SETTINGS",
        ACTION_WIRELESS_SETTINGS = "android.settings.WIRELESS_SETTINGS",
        ACTION_AIRPLANE_MODE_SETTINGS = "android.settings.AIRPLANE_MODE_SETTINGS",
        ACTION_ACCESSIBILITY_SETTINGS = "android.settings.ACCESSIBILITY_SETTINGS",
        ACTION_ACCESSIBILITY_DETAILS_SETTINGS = "android.settings.ACCESSIBILITY_DETAILS_SETTINGS",
        ACTION_ACCESSIBILITY_SHORTCUT_SETTINGS = "android.settings.ACCESSIBILITY_SHORTCUT_SETTINGS",
        ACTION_ACCESSIBILITY_COLOR_MOTION_SETTINGS = "android.settings.ACCESSIBILITY_COLOR_MOTION_SETTINGS",
        ACTION_ACCESSIBILITY_COLOR_CONTRAST_SETTINGS = "android.settings.ACCESSIBILITY_COLOR_CONTRAST_SETTINGS",
        ACTION_USAGE_ACCESS_SETTINGS = "android.settings.USAGE_ACCESS_SETTINGS",
        ACTION_SECURITY_SETTINGS = "android.settings.SECURITY_SETTINGS",
        ACTION_MANAGE_UNKNOWN_APP_SOURCES = "android.settings.MANAGE_UNKNOWN_APP_SOURCES",
        ACTION_REQUEST_SCHEDULE_EXACT_ALARM = "android.settings.REQUEST_SCHEDULE_EXACT_ALARM",
        ACTION_REQUEST_MANAGE_MEDIA = "android.settings.REQUEST_MANAGE_MEDIA",
        ACTION_REQUEST_MEDIA_ROUTING_CONTROL = "android.settings.REQUEST_MEDIA_ROUTING_CONTROL",
        ACTION_MANAGE_APP_LONG_RUNNING_JOBS = "android.settings.MANAGE_APP_LONG_RUNNING_JOBS",
        ACTION_MANAGE_CROSS_PROFILE_ACCESS = "android.settings.MANAGE_CROSS_PROFILE_ACCESS",
        ACTION_APP_OPEN_BY_DEFAULT_SETTINGS = "android.settings.APP_OPEN_BY_DEFAULT_SETTINGS",
        ACTION_PRIVACY_SETTINGS = "android.settings.PRIVACY_SETTINGS",
        ACTION_PRIVACY_CONTROLS = "android.settings.PRIVACY_CONTROLS", ACTION_VPN_SETTINGS = "android.settings.VPN_SETTINGS",
        ACTION_WIFI_SETTINGS = "android.settings.WIFI_SETTINGS",
        ACTION_WIFI_IP_SETTINGS = "android.settings.WIFI_IP_SETTINGS",
        ACTION_DATA_USAGE_SETTINGS = "android.settings.DATA_USAGE_SETTINGS",
        ACTION_BLUETOOTH_SETTINGS = "android.settings.BLUETOOTH_SETTINGS",
        ACTION_APP_SEARCH_SETTINGS = "android.settings.APP_SEARCH_SETTINGS",
        ACTION_CAST_SETTINGS = "android.settings.CAST_SETTINGS", ACTION_DATE_SETTINGS = "android.settings.DATE_SETTINGS",
        ACTION_SOUND_SETTINGS = "android.settings.SOUND_SETTINGS",
        ACTION_DISPLAY_SETTINGS = "android.settings.DISPLAY_SETTINGS",
        ACTION_NIGHT_DISPLAY_SETTINGS = "android.settings.NIGHT_DISPLAY_SETTINGS",
        ACTION_LOCALE_SETTINGS = "android.settings.LOCALE_SETTINGS",
        ACTION_APP_LOCALE_SETTINGS = "android.settings.APP_LOCALE_SETTINGS",
        ACTION_BLUETOOTH_PAIRING_SETTINGS = "android.settings.BLUETOOTH_PAIRING_SETTINGS",
        ACTION_INPUT_METHOD_SETTINGS = "android.settings.INPUT_METHOD_SETTINGS",
        ACTION_INPUT_METHOD_SUBTYPE_SETTINGS = "android.settings.INPUT_METHOD_SUBTYPE_SETTINGS",
        ACTION_USER_DICTIONARY_SETTINGS = "android.settings.USER_DICTIONARY_SETTINGS",
        ACTION_HARD_KEYBOARD_SETTINGS = "android.settings.HARD_KEYBOARD_SETTINGS",
        ACTION_USER_DICTIONARY_INSERT = "com.android.settings.USER_DICTIONARY_INSERT",
        ACTION_APPLICATION_SETTINGS = "android.settings.APPLICATION_SETTINGS",
        ACTION_APPLICATION_DEVELOPMENT_SETTINGS = "android.settings.APPLICATION_DEVELOPMENT_SETTINGS",
        ACTION_QUICK_LAUNCH_SETTINGS = "android.settings.QUICK_LAUNCH_SETTINGS",
        ACTION_MANAGE_ADAPTIVE_NOTIFICATIONS = "android.settings.MANAGE_ADAPTIVE_NOTIFICATIONS",
        ACTION_MANAGE_APPLICATIONS_SETTINGS = "android.settings.MANAGE_APPLICATIONS_SETTINGS",
        ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS = "android.settings.MANAGE_ALL_APPLICATIONS_SETTINGS",
        ACTION_MANAGE_ALL_SIM_PROFILES_SETTINGS = "android.settings.MANAGE_ALL_SIM_PROFILES_SETTINGS",
        ACTION_MANAGE_OVERLAY_PERMISSION = "android.settings.action.MANAGE_OVERLAY_PERMISSION",
        ACTION_MANAGE_APP_OVERLAY_PERMISSION = "android.settings.MANAGE_APP_OVERLAY_PERMISSION",
        ACTION_MANAGE_WRITE_SETTINGS = "android.settings.action.MANAGE_WRITE_SETTINGS",
        ACTION_APP_USAGE_SETTINGS = "android.settings.action.APP_USAGE_SETTINGS",
        ACTION_APPLICATION_DETAILS_SETTINGS = "android.settings.APPLICATION_DETAILS_SETTINGS",
        ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS = "android.settings.IGNORE_BATTERY_OPTIMIZATION_SETTINGS",
        ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS = "android.settings.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS",
        ACTION_IGNORE_BACKGROUND_DATA_RESTRICTIONS_SETTINGS = "android.settings.IGNORE_BACKGROUND_DATA_RESTRICTIONS_SETTINGS",
        ACTION_APP_OPS_SETTINGS = "android.settings.APP_OPS_SETTINGS",
        ACTION_MANAGED_PROFILE_SETTINGS = "android.settings.MANAGED_PROFILE_SETTINGS",
        ACTION_SYNC_SETTINGS = "android.settings.SYNC_SETTINGS",
        ACTION_ADD_ACCOUNT = "android.settings.ADD_ACCOUNT_SETTINGS",
        ACTION_DATA_SAVER_SETTINGS = "android.settings.DATA_SAVER_SETTINGS",
        ACTION_DATA_ROAMING_SETTINGS = "android.settings.DATA_ROAMING_SETTINGS",
        ACTION_INTERNAL_STORAGE_SETTINGS = "android.settings.INTERNAL_STORAGE_SETTINGS",
        ACTION_MEMORY_CARD_SETTINGS = "android.settings.MEMORY_CARD_SETTINGS",
        ACTION_SEARCH_SETTINGS = "android.search.action.SEARCH_SETTINGS",
        ACTION_DEVICE_INFO_SETTINGS = "android.settings.DEVICE_INFO_SETTINGS",
        ACTION_NFC_SETTINGS = "android.settings.NFC_SETTINGS",
        ACTION_NFCSHARING_SETTINGS = "android.settings.NFCSHARING_SETTINGS",
        ACTION_NFC_PAYMENT_SETTINGS = "android.settings.NFC_PAYMENT_SETTINGS",
        ACTION_DREAM_SETTINGS = "android.settings.DREAM_SETTINGS",
        ACTION_NOTIFICATION_ASSISTANT_SETTINGS = "android.settings.NOTIFICATION_ASSISTANT_SETTINGS",
        ACTION_NOTIFICATION_LISTENER_SETTINGS = "android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS",
        ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS = "android.settings.NOTIFICATION_LISTENER_DETAIL_SETTINGS",
        ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS = "android.settings.NOTIFICATION_POLICY_ACCESS_SETTINGS",
        ACTION_NOTIFICATION_POLICY_ACCESS_DETAIL_SETTINGS = "android.settings.NOTIFICATION_POLICY_ACCESS_DETAIL_SETTINGS",
        ACTION_CAPTIONING_SETTINGS = "android.settings.CAPTIONING_SETTINGS",
        ACTION_PRINT_SETTINGS = "android.settings.ACTION_PRINT_SETTINGS",
        ACTION_ZEN_MODE_SETTINGS = "android.settings.ZEN_MODE_SETTINGS",
        ACTION_ZEN_MODE_PRIORITY_SETTINGS = "android.settings.ZEN_MODE_PRIORITY_SETTINGS",
        ACTION_ZEN_MODE_AUTOMATION_SETTINGS = "android.settings.ZEN_MODE_AUTOMATION_SETTINGS",
        ACTION_ZEN_MODE_SCHEDULE_RULE_SETTINGS = "android.settings.ZEN_MODE_SCHEDULE_RULE_SETTINGS",
        ACTION_ZEN_MODE_EVENT_RULE_SETTINGS = "android.settings.ZEN_MODE_EVENT_RULE_SETTINGS",
        ACTION_ZEN_MODE_EXTERNAL_RULE_SETTINGS = "android.settings.ZEN_MODE_EXTERNAL_RULE_SETTINGS",
        ACTION_BATTERY_SAVER_SETTINGS = "android.settings.BATTERY_SAVER_SETTINGS",
        ACTION_HOME_SETTINGS = "android.settings.HOME_SETTINGS",
        ACTION_MANAGE_DEFAULT_APPS_SETTINGS = "android.settings.MANAGE_DEFAULT_APPS_SETTINGS",
        ACTION_MANAGE_MORE_DEFAULT_APPS_SETTINGS = "android.settings.MANAGE_MORE_DEFAULT_APPS_SETTINGS",
        ACTION_MANAGE_OTHER_NFC_SERVICES_SETTINGS = "android.settings.MANAGE_OTHER_NFC_SERVICES_SETTINGS",
        ACTION_MANAGE_USER_ASPECT_RATIO_SETTINGS = "android.settings.MANAGE_USER_ASPECT_RATIO_SETTINGS",
        ACTION_NOTIFICATION_SETTINGS = "android.settings.NOTIFICATION_SETTINGS",
        ACTION_NOTIFICATION_HISTORY = "android.settings.NOTIFICATION_HISTORY",
        ACTION_NOTIFICATION_BUNDLES = "android.settings.NOTIFICATION_BUNDLES",
        ACTION_NOTIFICATION_SUMMARIZATION = "android.settings.NOTIFICATION_SUMMARIZATION",
        ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS = "android.settings.APP_NOTIFICATION_PROMOTION_SETTINGS",
        ACTION_APP_NOTIFICATION_SETTINGS = "android.settings.APP_NOTIFICATION_SETTINGS",
        ACTION_CHANNEL_NOTIFICATION_SETTINGS = "android.settings.CHANNEL_NOTIFICATION_SETTINGS",
        ACTION_APP_NOTIFICATION_BUBBLE_SETTINGS = "android.settings.APP_NOTIFICATION_BUBBLE_SETTINGS",
        EXTRA_APP_PACKAGE = "android.provider.extra.APP_PACKAGE", EXTRA_CHANNEL_ID = "android.provider.extra.CHANNEL_ID",
        EXTRA_CHANNEL_FILTER_LIST = "android.provider.extra.CHANNEL_FILTER_LIST",
        ACTION_APP_NOTIFICATION_REDACTION = "android.settings.ACTION_APP_NOTIFICATION_REDACTION", EXTRA_APP_UID = "app_uid",
        ACTION_MANAGE_SUPERVISOR_RESTRICTED_SETTING = "android.settings.MANAGE_SUPERVISOR_RESTRICTED_SETTING",
        ACTION_REQUEST_SET_AUTOFILL_SERVICE = "android.settings.REQUEST_SET_AUTOFILL_SERVICE",
        ACTION_QUICK_ACCESS_WALLET_SETTINGS = "android.settings.QUICK_ACCESS_WALLET_SETTINGS",
        ACTION_REQUEST_ENABLE_CONTENT_CAPTURE = "android.settings.REQUEST_ENABLE_CONTENT_CAPTURE",
        ACTION_MANAGE_DOMAIN_URLS = "android.settings.MANAGE_DOMAIN_URLS",
        ACTION_WIFI_TETHER_SETTING = "com.android.settings.WIFI_TETHER_SETTINGS",
        ACTION_APP_PERMISSIONS_SETTINGS = "android.settings.APP_PERMISSIONS_SETTINGS",
        EXTRA_ACCESS_CALLBACK = "access_callback", EXTRA_AUTHORITIES = "authorities", EXTRA_ACCOUNT_TYPES = "account_types",
        EXTRA_INPUT_METHOD_ID = "input_method_id", EXTRA_INPUT_DEVICE_IDENTIFIER = "input_device_identifier",
        ACTION_WIFI_ADD_NETWORKS = "android.settings.WIFI_ADD_NETWORKS",
        ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION = "android.settings.MANAGE_ALL_FILES_ACCESS_PERMISSION",
        ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION = "android.settings.MANAGE_APP_ALL_FILES_ACCESS_PERMISSION",
        ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT = "android.settings.MANAGE_APP_USE_FULL_SCREEN_INTENT",
        ACTION_SETTINGS_EMBED_DEEP_LINK_ACTIVITY = "android.settings.SETTINGS_EMBED_DEEP_LINK_ACTIVITY";

    public static class SettingNotFoundException extends AndroidException { public SettingNotFoundException(String text) { super(text); } }

    public static class NameValueTable implements BaseColumns {
        public static final String NAME = "name", VALUE = "value";
        public static Uri getUriFor(Uri uri, String name) { return Uri.withAppendedPath(uri, name); }
    }

    private static String petrelGet(String name) {
        switch (name) {
            case "time_12_24": return "24";
            case "animator_duration_scale": case "transition_animation_scale": case "window_animation_scale": case "font_scale": return "1.0";
            case "screen_brightness": return "128";
            case "screen_off_timeout": return "60000";
            case "android_id": return petrelId();
            case "haptic_feedback_enabled": case "device_provisioned": case "user_setup_complete": case "auto_time": case "auto_time_zone": case "show_password": return "1";
            case "accelerometer_rotation": case "screen_brightness_mode": case "airplane_mode_on": case "adb_enabled": case "development_settings_enabled": case "always_finish_activities":
            case "location_mode": case "install_non_market_apps": case "accessibility_enabled": case "touch_exploration_enabled": case "sound_effects_enabled": case "data_roaming": case "bluetooth_on": return "0";
            case "location_providers_allowed": return "";
        }
        return null;
    }

    /** Each app gets a number of its own, which says nothing about the phone. */
    private static synchronized String petrelId() {
        petrel.Settings all = petrel.Settings.of("petrel.id");
        String id = all.getString("id", null);
        if (id == null) {
            byte[] chance = new byte[8];
            petrel.Secret.random(chance);
            StringBuilder out = new StringBuilder();
            for (byte one : chance) out.append(Character.forDigit(one >> 4 & 15, 16)).append(Character.forDigit(one & 15, 16));
            id = out.toString();
            all.edit().putString("id", id).apply();
        }
        return id;
    }

    public static boolean canDrawOverlays(Context context) { return false; }

    public static final class System extends NameValueTable {
        public static final Uri CONTENT_URI = Uri.parse("content://settings/system");
        public static final String STAY_ON_WHILE_PLUGGED_IN = "stay_on_while_plugged_in",
            END_BUTTON_BEHAVIOR = "end_button_behavior", MODE_RINGER = "mode_ringer",
            BLUETOOTH_DISCOVERABILITY = "bluetooth_discoverability",
            BLUETOOTH_DISCOVERABILITY_TIMEOUT = "bluetooth_discoverability_timeout", FONT_SCALE = "font_scale",
            SCREEN_OFF_TIMEOUT = "screen_off_timeout", SCREEN_BRIGHTNESS = "screen_brightness",
            SCREEN_BRIGHTNESS_MODE = "screen_brightness_mode", SCREEN_AUTO_BRIGHTNESS_ADJ = "screen_auto_brightness_adj",
            SHOW_PROCESSES = "show_processes", MODE_RINGER_STREAMS_AFFECTED = "mode_ringer_streams_affected",
            VIBRATE_ON = "vibrate_on", VIBRATE_INPUT_DEVICES = "vibrate_input_devices",
            HAPTIC_FEEDBACK_INTENSITY = "haptic_feedback_intensity", VOLUME_RING = "volume_ring",
            VOLUME_SYSTEM = "volume_system", VOLUME_VOICE = "volume_voice", VOLUME_MUSIC = "volume_music",
            VOLUME_ALARM = "volume_alarm", VOLUME_NOTIFICATION = "volume_notification",
            VOLUME_BLUETOOTH_SCO = "volume_bluetooth_sco", VOLUME_ACCESSIBILITY = "volume_a11y",
            VOLUME_ASSISTANT = "volume_assistant", VOLUME_MASTER = "volume_master", VIBRATE_IN_SILENT = "vibrate_in_silent",
            RINGTONE = "ringtone", RINGTONE_CACHE = "ringtone_cache", NOTIFICATION_SOUND = "notification_sound",
            NOTIFICATION_SOUND_CACHE = "notification_sound_cache", ALARM_ALERT = "alarm_alert",
            ALARM_ALERT_CACHE = "alarm_alert_cache", TEXT_AUTO_REPLACE = "auto_replace", TEXT_AUTO_CAPS = "auto_caps",
            TEXT_AUTO_PUNCTUATE = "auto_punctuate", TEXT_SHOW_PASSWORD = "show_password",
            SHOW_GTALK_SERVICE_STATUS = "SHOW_GTALK_SERVICE_STATUS", TIME_12_24 = "time_12_24", DATE_FORMAT = "date_format",
            ACCELEROMETER_ROTATION = "accelerometer_rotation", USER_ROTATION = "user_rotation",
            VIBRATE_WHEN_RINGING = "vibrate_when_ringing", DTMF_TONE_WHEN_DIALING = "dtmf_tone",
            DTMF_TONE_TYPE_WHEN_DIALING = "dtmf_tone_type", SOUND_EFFECTS_ENABLED = "sound_effects_enabled",
            HAPTIC_FEEDBACK_ENABLED = "haptic_feedback_enabled", SHOW_WEB_SUGGESTIONS = "show_web_suggestions",
            SHOW_TOUCHES = "show_touches", SHOW_KEY_PRESSES = "show_key_presses", SHOW_ROTARY_INPUT = "show_rotary_input",
            SCREEN_BRIGHTNESS_FOR_ALS = "screen_brightness_for_als",
            SHOW_BATTERY_PERCENT = "status_bar_show_battery_percent",
            SCREEN_FLASH_NOTIFICATION = "screen_flash_notification",
            SCREEN_FLASH_NOTIFICATION_COLOR = "screen_flash_notification_color_global", BLUETOOTH_ON = "bluetooth_on";
        public static final Uri DEFAULT_RINGTONE_URI = getUriFor(RINGTONE), DEFAULT_NOTIFICATION_URI = getUriFor(NOTIFICATION_SOUND), DEFAULT_ALARM_ALERT_URI = getUriFor(ALARM_ALERT);
        public static boolean canWrite(Context context) { return false; }
        public static final int SCREEN_BRIGHTNESS_MODE_MANUAL = 0, SCREEN_BRIGHTNESS_MODE_AUTOMATIC = 1;
        private System() {}
        public static Uri getUriFor(String name) { return Uri.withAppendedPath(CONTENT_URI, name); }
        public static String getString(ContentResolver from, String name) { return petrelGet(name); }
        public static boolean putString(ContentResolver to, String name, String value) { throw new SecurityException("Apps cannot change settings of the phone"); }
        public static int getInt(ContentResolver from, String name, int or) { String out = petrelGet(name); try { return out == null ? or : Integer.parseInt(out); } catch (NumberFormatException e) { return or; } }
        public static int getInt(ContentResolver from, String name) throws SettingNotFoundException { return (int) getLong(from, name); }
        public static boolean putInt(ContentResolver to, String name, int value) { return putString(to, name, Integer.toString(value)); }
        public static long getLong(ContentResolver from, String name, long or) { String out = petrelGet(name); try { return out == null ? or : Long.parseLong(out); } catch (NumberFormatException e) { return or; } }
        public static long getLong(ContentResolver from, String name) throws SettingNotFoundException { try { return Long.parseLong(petrelGet(name)); } catch (NumberFormatException e) { throw new SettingNotFoundException(name); } }
        public static boolean putLong(ContentResolver to, String name, long value) { return putString(to, name, Long.toString(value)); }
        public static float getFloat(ContentResolver from, String name, float or) { String out = petrelGet(name); try { return out == null ? or : Float.parseFloat(out); } catch (NumberFormatException e) { return or; } }
        public static float getFloat(ContentResolver from, String name) throws SettingNotFoundException { String out = petrelGet(name); if (out == null) throw new SettingNotFoundException(name); return Float.parseFloat(out); }
        public static boolean putFloat(ContentResolver to, String name, float value) { return putString(to, name, Float.toString(value)); }
    }

    public static final class Secure extends NameValueTable {
        public static final Uri CONTENT_URI = Uri.parse("content://settings/secure");
        public static final String ADB_ENABLED = "adb_enabled", ANDROID_ID = "android_id", DATA_ROAMING = "data_roaming",
            DEFAULT_INPUT_METHOD = "default_input_method",
            INPUT_METHOD_SELECTOR_VISIBILITY = "input_method_selector_visibility", DEVICE_PROVISIONED = "device_provisioned",
            ENABLED_INPUT_METHODS = "enabled_input_methods", ACCESSIBILITY_BOUNCE_KEYS = "accessibility_bounce_keys",
            ACCESSIBILITY_SLOW_KEYS = "accessibility_slow_keys", ACCESSIBILITY_STICKY_KEYS = "accessibility_sticky_keys",
            INSTALL_NON_MARKET_APPS = "install_non_market_apps", LOCATION_PROVIDERS_ALLOWED = "location_providers_allowed",
            LOCATION_MODE = "location_mode", ACCESSIBILITY_ENABLED = "accessibility_enabled",
            ENABLED_ACCESSIBILITY_AUDIO_DESCRIPTION_BY_DEFAULT = "enabled_accessibility_audio_description_by_default",
            ACCESSIBILITY_SHORTCUT_ON_LOCK_SCREEN = "accessibility_shortcut_on_lock_screen",
            ACCESSIBILITY_SHORTCUT_DIALOG_SHOWN = "accessibility_shortcut_dialog_shown",
            ACCESSIBILITY_SHORTCUT_TARGET_SERVICE = "accessibility_shortcut_target_service",
            ACCESSIBILITY_BUTTON_TARGET_COMPONENT = "accessibility_button_target_component",
            ACCESSIBILITY_BUTTON_TARGETS = "accessibility_button_targets",
            ACCESSIBILITY_GESTURE_TARGETS = "accessibility_gesture_targets",
            ACCESSIBILITY_QS_TARGETS = "accessibility_qs_targets",
            ACCESSIBILITY_KEY_GESTURE_TARGETS = "accessibility_key_gesture_targets",
            ACCESSIBILITY_SHORTCUT_TARGET_MAGNIFICATION_CONTROLLER = "com.android.server.accessibility.MagnificationController",
            TOUCH_EXPLORATION_ENABLED = "touch_exploration_enabled",
            ENABLED_ACCESSIBILITY_SERVICES = "enabled_accessibility_services",
            TOUCH_EXPLORATION_GRANTED_ACCESSIBILITY_SERVICES = "touch_exploration_granted_accessibility_services",
            ACCESSIBILITY_SPEAK_PASSWORD = "speak_password",
            ACCESSIBILITY_HIGH_TEXT_CONTRAST_ENABLED = "high_text_contrast_enabled",
            ACCESSIBILITY_HCT_RECT_PROMPT_STATUS = "accessibility_hct_rect_prompt_status",
            ACCESSIBILITY_DISPLAY_MAGNIFICATION_ENABLED = "accessibility_display_magnification_enabled",
            ACCESSIBILITY_DISPLAY_MAGNIFICATION_NAVBAR_ENABLED = "accessibility_display_magnification_navbar_enabled",
            ACCESSIBILITY_DISPLAY_MAGNIFICATION_SCALE = "accessibility_display_magnification_scale",
            ACCESSIBILITY_DISPLAY_MAGNIFICATION_AUTO_UPDATE = "accessibility_display_magnification_auto_update",
            ACCESSIBILITY_ALLOW_DIAGONAL_SCROLLING = "accessibility_allow_diagonal_scrolling",
            ACCESSIBILITY_SOFT_KEYBOARD_MODE = "accessibility_soft_keyboard_mode",
            ACCESSIBILITY_CAPTIONING_ENABLED = "accessibility_captioning_enabled",
            ACCESSIBILITY_CAPTIONING_LOCALE = "accessibility_captioning_locale",
            ACCESSIBILITY_CAPTIONING_PRESET = "accessibility_captioning_preset",
            ACCESSIBILITY_CAPTIONING_BACKGROUND_COLOR = "accessibility_captioning_background_color",
            ACCESSIBILITY_CAPTIONING_FOREGROUND_COLOR = "accessibility_captioning_foreground_color",
            ACCESSIBILITY_CAPTIONING_EDGE_TYPE = "accessibility_captioning_edge_type",
            ACCESSIBILITY_CAPTIONING_EDGE_COLOR = "accessibility_captioning_edge_color",
            ACCESSIBILITY_CAPTIONING_WINDOW_COLOR = "accessibility_captioning_window_color",
            ACCESSIBILITY_CAPTIONING_TYPEFACE = "accessibility_captioning_typeface",
            ACCESSIBILITY_CAPTIONING_FONT_SCALE = "accessibility_captioning_font_scale",
            ACCESSIBILITY_DISPLAY_INVERSION_ENABLED = "accessibility_display_inversion_enabled",
            ACCESSIBILITY_FONT_SCALING_HAS_BEEN_CHANGED = "accessibility_font_scaling_has_been_changed",
            ACCESSIBILITY_DISPLAY_DALTONIZER_ENABLED = "accessibility_display_daltonizer_enabled",
            ACCESSIBILITY_DISPLAY_DALTONIZER = "accessibility_display_daltonizer",
            ACCESSIBILITY_DISPLAY_DALTONIZER_SATURATION_LEVEL = "accessibility_display_daltonizer_saturation_level",
            ACCESSIBILITY_AUTOCLICK_ENABLED = "accessibility_autoclick_enabled",
            ACCESSIBILITY_AUTOCLICK_DELAY = "accessibility_autoclick_delay",
            ACCESSIBILITY_AUTOCLICK_CURSOR_AREA_SIZE = "accessibility_autoclick_cursor_area_size",
            ACCESSIBILITY_AUTOCLICK_IGNORE_MINOR_CURSOR_MOVEMENT = "accessibility_autoclick_ignore_minor_cursor_movement",
            ACCESSIBILITY_AUTOCLICK_PANEL_POSITION = "accessibility_autoclick_panel_position",
            ACCESSIBILITY_AUTOCLICK_REVERT_TO_LEFT_CLICK = "accessibility_autoclick_revert_to_left_click",
            ACCESSIBILITY_LARGE_POINTER_ICON = "accessibility_large_pointer_icon",
            ACCESSIBILITY_NON_INTERACTIVE_UI_TIMEOUT_MS = "accessibility_non_interactive_ui_timeout_ms",
            ACCESSIBILITY_INTERACTIVE_UI_TIMEOUT_MS = "accessibility_interactive_ui_timeout_ms",
            ACCESSIBILITY_TEXT_CURSOR_BLINK_INTERVAL_MS = "accessibility_text_cursor_blink_interval_ms",
            ENABLED_PRINT_SERVICES = "enabled_print_services", TTS_USE_DEFAULTS = "tts_use_defaults",
            TTS_DEFAULT_RATE = "tts_default_rate", TTS_DEFAULT_PITCH = "tts_default_pitch",
            TTS_DEFAULT_SYNTH = "tts_default_synth", TTS_DEFAULT_LANG = "tts_default_lang",
            TTS_DEFAULT_COUNTRY = "tts_default_country", TTS_DEFAULT_VARIANT = "tts_default_variant",
            TTS_DEFAULT_LOCALE = "tts_default_locale", TTS_ENABLED_PLUGINS = "tts_enabled_plugins",
            ALLOWED_GEOLOCATION_ORIGINS = "allowed_geolocation_origins",
            ENABLED_NOTIFICATION_ASSISTANT = "enabled_notification_assistant",
            ENABLED_NOTIFICATION_LISTENERS = "enabled_notification_listeners",
            ENABLED_NOTIFICATION_POLICY_ACCESS_PACKAGES = "enabled_notification_policy_access_packages",
            ENABLED_VR_LISTENERS = "enabled_vr_listeners",
            ACCESSIBILITY_MAGNIFICATION_MODE = "accessibility_magnification_mode",
            ACCESSIBILITY_MAGNIFICATION_ALWAYS_ON_ENABLED = "accessibility_magnification_always_on_enabled",
            ACCESSIBILITY_MAGNIFICATION_CURSOR_FOLLOWING_MODE = "accessibility_magnification_cursor_following_mode",
            ACCESSIBILITY_MAGNIFICATION_FOLLOW_TYPING_ENABLED = "accessibility_magnification_follow_typing_enabled",
            ACCESSIBILITY_MAGNIFICATION_FOLLOW_KEYBOARD_ENABLED = "accessibility_magnification_follow_keyboard_enabled",
            ACCESSIBILITY_MAGNIFICATION_JOYSTICK_ENABLED = "accessibility_magnification_joystick_enabled",
            ACCESSIBILITY_MAGNIFICATION_TWO_FINGER_TRIPLE_TAP_ENABLED = "accessibility_magnification_two_finger_triple_tap_enabled",
            ACCESSIBILITY_MAGNIFICATION_MAGNIFY_NAV_AND_IME = "accessibility_magnification_magnify_nav_and_ime",
            ACCESSIBILITY_PINCH_TO_ZOOM_ANYWHERE_ENABLED = "accessibility_pinch_to_zoom_anywhere_enabled",
            ACCESSIBILITY_SINGLE_FINGER_PANNING_ENABLED = "accessibility_single_finger_panning_enabled",
            ACCESSIBILITY_MAGNIFICATION_CAPABILITY = "accessibility_magnification_capability",
            ACCESSIBILITY_SHOW_WINDOW_MAGNIFICATION_PROMPT = "accessibility_show_window_magnification_prompt",
            ACCESSIBILITY_BUTTON_MODE = "accessibility_button_mode",
            ACCESSIBILITY_FLOATING_MENU_SIZE = "accessibility_floating_menu_size",
            ACCESSIBILITY_FLOATING_MENU_ICON_TYPE = "accessibility_floating_menu_icon_type",
            ACCESSIBILITY_FLOATING_MENU_FADE_ENABLED = "accessibility_floating_menu_fade_enabled",
            ACCESSIBILITY_FLOATING_MENU_OPACITY = "accessibility_floating_menu_opacity",
            ACCESSIBILITY_FLOATING_MENU_MIGRATION_TOOLTIP_PROMPT = "accessibility_floating_menu_migration_tooltip_prompt",
            ACCESSIBILITY_FORCE_INVERT_COLOR_ENABLED = "accessibility_force_invert_color_enabled",
            ACCESSIBILITY_MOUSE_KEYS_ENABLED = "accessibility_mouse_keys_enabled",
            ACCESSIBILITY_MOUSE_KEYS_ACCELERATION = "accessibility_mouse_keys_acceleration",
            ACCESSIBILITY_MOUSE_KEYS_MAX_SPEED = "accessibility_mouse_keys_max_speed",
            ACCESSIBILITY_MOUSE_KEYS_USE_PRIMARY_KEYS = "accessibility_mouse_keys_use_primary_keys",
            ACCESSIBILITY_DISPLAY_MAGNIFICATION_EDGE_HAPTIC_ENABLED = "accessibility_display_magnification_edge_haptic_enabled";
        public static final int LOCATION_MODE_OFF = 0, LOCATION_MODE_SENSORS_ONLY = 1, LOCATION_MODE_BATTERY_SAVING = 2,
            LOCATION_MODE_HIGH_ACCURACY = 3, LOCATION_MODE_ON = 3;
        private Secure() {}
        public static Uri getUriFor(String name) { return Uri.withAppendedPath(CONTENT_URI, name); }
        public static String getString(ContentResolver from, String name) { return petrelGet(name); }
        public static boolean putString(ContentResolver to, String name, String value) { throw new SecurityException("Apps cannot change settings of the phone"); }
        public static int getInt(ContentResolver from, String name, int or) { String out = petrelGet(name); try { return out == null ? or : Integer.parseInt(out); } catch (NumberFormatException e) { return or; } }
        public static int getInt(ContentResolver from, String name) throws SettingNotFoundException { return (int) getLong(from, name); }
        public static boolean putInt(ContentResolver to, String name, int value) { return putString(to, name, Integer.toString(value)); }
        public static long getLong(ContentResolver from, String name, long or) { String out = petrelGet(name); try { return out == null ? or : Long.parseLong(out); } catch (NumberFormatException e) { return or; } }
        public static long getLong(ContentResolver from, String name) throws SettingNotFoundException { try { return Long.parseLong(petrelGet(name)); } catch (NumberFormatException e) { throw new SettingNotFoundException(name); } }
        public static boolean putLong(ContentResolver to, String name, long value) { return putString(to, name, Long.toString(value)); }
        public static float getFloat(ContentResolver from, String name, float or) { String out = petrelGet(name); try { return out == null ? or : Float.parseFloat(out); } catch (NumberFormatException e) { return or; } }
        public static float getFloat(ContentResolver from, String name) throws SettingNotFoundException { String out = petrelGet(name); if (out == null) throw new SettingNotFoundException(name); return Float.parseFloat(out); }
        public static boolean putFloat(ContentResolver to, String name, float value) { return putString(to, name, Float.toString(value)); }
    }

    public static final class Global extends NameValueTable {
        public static final Uri CONTENT_URI = Uri.parse("content://settings/global");
        public static final String AIRPLANE_MODE_ON = "airplane_mode_on", RADIO_BLUETOOTH = "bluetooth", RADIO_WIFI = "wifi",
            RADIO_WIMAX = "wimax", RADIO_CELL = "cell", RADIO_NFC = "nfc", RADIO_UWB = "uwb", AUTO_TIME = "auto_time",
            AUTO_TIME_ZONE = "auto_time_zone", AUTO_TIME_ZONE_EXPLICIT = "auto_time_zone_explicit",
            STAY_ON_WHILE_PLUGGED_IN = "stay_on_while_plugged_in", ADB_ENABLED = "adb_enabled",
            ADB_WIFI_ENABLED = "adb_wifi_enabled", ADB_DISCONNECT_SESSIONS_ON_REVOKE = "adb_disconnect_sessions_on_revoke",
            BLUETOOTH_ON = "bluetooth_on", DATA_ROAMING = "data_roaming",
            DEVELOPMENT_FORCE_RESIZABLE_ACTIVITIES = "force_resizable_activities",
            DEVELOPMENT_ENABLE_FREEFORM_WINDOWS_SUPPORT = "enable_freeform_support",
            DEVELOPMENT_OVERRIDE_DESKTOP_EXPERIENCE_FEATURES = "override_desktop_experience_features",
            DEVELOPMENT_OVERRIDE_DESKTOP_MODE_FEATURES = "override_desktop_mode_features",
            DEVELOPMENT_FORCE_DESKTOP_MODE_ON_EXTERNAL_DISPLAYS = "force_desktop_mode_on_external_displays",
            DEVELOPMENT_ENABLE_NON_RESIZABLE_MULTI_WINDOW = "enable_non_resizable_multi_window",
            DEVELOPMENT_RENDER_SHADOWS_IN_COMPOSITOR = "render_shadows_in_compositor",
            DEVELOPMENT_SHADE_DISPLAY_AWARENESS = "shade_display_awareness",
            DEVELOPMENT_WM_DISPLAY_SETTINGS_PATH = "wm_display_settings_path",
            DEVELOPMENT_SETTINGS_ENABLED = "development_settings_enabled", DEVICE_PROVISIONED = "device_provisioned",
            DEVICE_PROVISIONING_MOBILE_DATA_ENABLED = "device_provisioning_mobile_data",
            NETWORK_PREFERENCE = "network_preference", USB_MASS_STORAGE_ENABLED = "usb_mass_storage_enabled",
            WIFI_ON = "wifi_on", MODE_RINGER = "mode_ringer", HTTP_PROXY = "http_proxy",
            RADIO_BUG_WAKELOCK_TIMEOUT_COUNT_THRESHOLD = "radio_bug_wakelock_timeout_count_threshold",
            RADIO_BUG_SYSTEM_ERROR_COUNT_THRESHOLD = "radio_bug_system_error_count_threshold",
            WIFI_ON_WHEN_PROXY_DISCONNECTED = "wifi_on_when_proxy_disconnected",
            ADB_ALLOWED_CONNECTION_TIME = "adb_allowed_connection_time", WINDOW_ANIMATION_SCALE = "window_animation_scale",
            TRANSITION_ANIMATION_SCALE = "transition_animation_scale", ANIMATOR_DURATION_SCALE = "animator_duration_scale",
            DEBUG_APP = "debug_app", WAIT_FOR_DEBUGGER = "wait_for_debugger",
            ALWAYS_FINISH_ACTIVITIES = "always_finish_activities", DEVELOPMENT_FORCE_RTL = "debug.force_rtl",
            DEVICE_NAME = "device_name", BOOT_COUNT = "boot_count";
        private Global() {}
        public static Uri getUriFor(String name) { return Uri.withAppendedPath(CONTENT_URI, name); }
        public static String getString(ContentResolver from, String name) { return petrelGet(name); }
        public static boolean putString(ContentResolver to, String name, String value) { throw new SecurityException("Apps cannot change settings of the phone"); }
        public static int getInt(ContentResolver from, String name, int or) { String out = petrelGet(name); try { return out == null ? or : Integer.parseInt(out); } catch (NumberFormatException e) { return or; } }
        public static int getInt(ContentResolver from, String name) throws SettingNotFoundException { return (int) getLong(from, name); }
        public static boolean putInt(ContentResolver to, String name, int value) { return putString(to, name, Integer.toString(value)); }
        public static long getLong(ContentResolver from, String name, long or) { String out = petrelGet(name); try { return out == null ? or : Long.parseLong(out); } catch (NumberFormatException e) { return or; } }
        public static long getLong(ContentResolver from, String name) throws SettingNotFoundException { try { return Long.parseLong(petrelGet(name)); } catch (NumberFormatException e) { throw new SettingNotFoundException(name); } }
        public static boolean putLong(ContentResolver to, String name, long value) { return putString(to, name, Long.toString(value)); }
        public static float getFloat(ContentResolver from, String name, float or) { String out = petrelGet(name); try { return out == null ? or : Float.parseFloat(out); } catch (NumberFormatException e) { return or; } }
        public static float getFloat(ContentResolver from, String name) throws SettingNotFoundException { String out = petrelGet(name); if (out == null) throw new SettingNotFoundException(name); return Float.parseFloat(out); }
        public static boolean putFloat(ContentResolver to, String name, float value) { return putString(to, name, Float.toString(value)); }
    }
}
