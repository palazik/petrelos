// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

public class AppOpsManager {
    public static final int MODE_ALLOWED = 0, MODE_IGNORED = 1, MODE_ERRORED = 2, MODE_DEFAULT = 3, MODE_FOREGROUND = 4, WATCH_FOREGROUND_CHANGES = 1;
    public static final String OPSTR_COARSE_LOCATION = "android:coarse_location",
        OPSTR_FINE_LOCATION = "android:fine_location", OPSTR_MONITOR_LOCATION = "android:monitor_location",
        OPSTR_MONITOR_HIGH_POWER_LOCATION = "android:monitor_location_high_power",
        OPSTR_GET_USAGE_STATS = "android:get_usage_stats", OPSTR_ACTIVATE_VPN = "android:activate_vpn",
        OPSTR_READ_CONTACTS = "android:read_contacts", OPSTR_WRITE_CONTACTS = "android:write_contacts",
        OPSTR_READ_CALL_LOG = "android:read_call_log", OPSTR_WRITE_CALL_LOG = "android:write_call_log",
        OPSTR_READ_CALENDAR = "android:read_calendar", OPSTR_WRITE_CALENDAR = "android:write_calendar",
        OPSTR_CALL_PHONE = "android:call_phone", OPSTR_READ_SMS = "android:read_sms",
        OPSTR_RECEIVE_SMS = "android:receive_sms", OPSTR_RECEIVE_MMS = "android:receive_mms",
        OPSTR_RECEIVE_WAP_PUSH = "android:receive_wap_push", OPSTR_SEND_SMS = "android:send_sms",
        OPSTR_CAMERA = "android:camera", OPSTR_RECORD_AUDIO = "android:record_audio",
        OPSTR_READ_PHONE_STATE = "android:read_phone_state", OPSTR_ADD_VOICEMAIL = "android:add_voicemail",
        OPSTR_USE_SIP = "android:use_sip", OPSTR_PROCESS_OUTGOING_CALLS = "android:process_outgoing_calls",
        OPSTR_USE_FINGERPRINT = "android:use_fingerprint", OPSTR_BODY_SENSORS = "android:body_sensors",
        OPSTR_READ_CELL_BROADCASTS = "android:read_cell_broadcasts", OPSTR_MOCK_LOCATION = "android:mock_location",
        OPSTR_READ_EXTERNAL_STORAGE = "android:read_external_storage",
        OPSTR_WRITE_EXTERNAL_STORAGE = "android:write_external_storage",
        OPSTR_SYSTEM_ALERT_WINDOW = "android:system_alert_window", OPSTR_WRITE_SETTINGS = "android:write_settings",
        OPSTR_GET_ACCOUNTS = "android:get_accounts", OPSTR_READ_PHONE_NUMBERS = "android:read_phone_numbers",
        OPSTR_PICTURE_IN_PICTURE = "android:picture_in_picture",
        OPSTR_INSTANT_APP_START_FOREGROUND = "android:instant_app_start_foreground",
        OPSTR_ANSWER_PHONE_CALLS = "android:answer_phone_calls", OPSTR_ACCEPT_HANDOVER = "android:accept_handover",
        OPSTR_GPS = "android:gps", OPSTR_VIBRATE = "android:vibrate", OPSTR_WIFI_SCAN = "android:wifi_scan",
        OPSTR_POST_NOTIFICATION = "android:post_notification", OPSTR_NEIGHBORING_CELLS = "android:neighboring_cells",
        OPSTR_WRITE_SMS = "android:write_sms", OPSTR_RECEIVE_EMERGENCY_BROADCAST = "android:receive_emergency_broadcast",
        OPSTR_READ_ICC_SMS = "android:read_icc_sms", OPSTR_WRITE_ICC_SMS = "android:write_icc_sms",
        OPSTR_ACCESS_NOTIFICATIONS = "android:access_notifications", OPSTR_PLAY_AUDIO = "android:play_audio",
        OPSTR_READ_CLIPBOARD = "android:read_clipboard", OPSTR_WRITE_CLIPBOARD = "android:write_clipboard",
        OPSTR_TAKE_MEDIA_BUTTONS = "android:take_media_buttons", OPSTR_TAKE_AUDIO_FOCUS = "android:take_audio_focus",
        OPSTR_AUDIO_MASTER_VOLUME = "android:audio_master_volume",
        OPSTR_AUDIO_VOICE_VOLUME = "android:audio_voice_volume", OPSTR_AUDIO_RING_VOLUME = "android:audio_ring_volume",
        OPSTR_AUDIO_MEDIA_VOLUME = "android:audio_media_volume", OPSTR_AUDIO_ALARM_VOLUME = "android:audio_alarm_volume",
        OPSTR_AUDIO_NOTIFICATION_VOLUME = "android:audio_notification_volume",
        OPSTR_AUDIO_BLUETOOTH_VOLUME = "android:audio_bluetooth_volume", OPSTR_WAKE_LOCK = "android:wake_lock",
        OPSTR_MUTE_MICROPHONE = "android:mute_microphone", OPSTR_TOAST_WINDOW = "android:toast_window",
        OPSTR_PROJECT_MEDIA = "android:project_media", OPSTR_WRITE_WALLPAPER = "android:write_wallpaper",
        OPSTR_ASSIST_STRUCTURE = "android:assist_structure", OPSTR_ASSIST_SCREENSHOT = "android:assist_screenshot",
        OPSTR_TURN_SCREEN_ON = "android:turn_screen_on", OPSTR_RUN_IN_BACKGROUND = "android:run_in_background",
        OPSTR_AUDIO_ACCESSIBILITY_VOLUME = "android:audio_accessibility_volume",
        OPSTR_REQUEST_INSTALL_PACKAGES = "android:request_install_packages",
        OPSTR_RUN_ANY_IN_BACKGROUND = "android:run_any_in_background",
        OPSTR_CHANGE_WIFI_STATE = "android:change_wifi_state",
        OPSTR_REQUEST_DELETE_PACKAGES = "android:request_delete_packages",
        OPSTR_BIND_ACCESSIBILITY_SERVICE = "android:bind_accessibility_service",
        OPSTR_MANAGE_IPSEC_TUNNELS = "android:manage_ipsec_tunnels", OPSTR_START_FOREGROUND = "android:start_foreground",
        OPSTR_BLUETOOTH_SCAN = "android:bluetooth_scan", OPSTR_BLUETOOTH_CONNECT = "android:bluetooth_connect",
        OPSTR_BLUETOOTH_ADVERTISE = "android:bluetooth_advertise", OPSTR_USE_BIOMETRIC = "android:use_biometric",
        OPSTR_ACTIVITY_RECOGNITION = "android:activity_recognition",
        OPSTR_SMS_FINANCIAL_TRANSACTIONS = "android:sms_financial_transactions",
        OPSTR_READ_MEDIA_AUDIO = "android:read_media_audio", OPSTR_WRITE_MEDIA_AUDIO = "android:write_media_audio",
        OPSTR_READ_MEDIA_VIDEO = "android:read_media_video", OPSTR_WRITE_MEDIA_VIDEO = "android:write_media_video",
        OPSTR_READ_MEDIA_IMAGES = "android:read_media_images", OPSTR_WRITE_MEDIA_IMAGES = "android:write_media_images",
        OPSTR_LEGACY_STORAGE = "android:legacy_storage", OPSTR_ACCESS_MEDIA_LOCATION = "android:access_media_location",
        OPSTR_ACCESS_ACCESSIBILITY = "android:access_accessibility",
        OPSTR_READ_DEVICE_IDENTIFIERS = "android:read_device_identifiers",
        OPSTR_QUERY_ALL_PACKAGES = "android:query_all_packages",
        OPSTR_MANAGE_EXTERNAL_STORAGE = "android:manage_external_storage",
        OPSTR_AUTO_REVOKE_PERMISSIONS_IF_UNUSED = "android:auto_revoke_permissions_if_unused",
        OPSTR_AUTO_REVOKE_MANAGED_BY_INSTALLER = "android:auto_revoke_managed_by_installer",
        OPSTR_INTERACT_ACROSS_PROFILES = "android:interact_across_profiles",
        OPSTR_ACTIVATE_PLATFORM_VPN = "android:activate_platform_vpn",
        OPSTR_LOADER_USAGE_STATS = "android:loader_usage_stats",
        OPSTR_MANAGE_ONGOING_CALLS = "android:manage_ongoing_calls",
        OPSTR_MEDIA_ROUTING_CONTROL = "android:media_routing_control",
        OPSTR_ARCHIVE_ICON_OVERLAY = "android:archive_icon_overlay",
        OPSTR_UNARCHIVAL_CONFIRMATION = "android:unarchival_support",
        OPSTR_NO_ISOLATED_STORAGE = "android:no_isolated_storage",
        OPSTR_PHONE_CALL_MICROPHONE = "android:phone_call_microphone",
        OPSTR_PHONE_CALL_CAMERA = "android:phone_call_camera",
        OPSTR_RECORD_AUDIO_HOTWORD = "android:record_audio_hotword",
        OPSTR_MANAGE_CREDENTIALS = "android:manage_credentials",
        OPSTR_USE_ICC_AUTH_WITH_DEVICE_IDENTIFIER = "android:use_icc_auth_with_device_identifier",
        OPSTR_RECORD_AUDIO_OUTPUT = "android:record_audio_output",
        OPSTR_SCHEDULE_EXACT_ALARM = "android:schedule_exact_alarm",
        OPSTR_FINE_LOCATION_SOURCE = "android:fine_location_source",
        OPSTR_COARSE_LOCATION_SOURCE = "android:coarse_location_source",
        OPSTR_CAMERA_SANDBOXED = "android:camera_sandboxed",
        OPSTR_RECORD_AUDIO_SANDBOXED = "android:record_audio_sandboxed", OPSTR_MANAGE_MEDIA = "android:manage_media",
        OPSTR_UWB_RANGING = "android:uwb_ranging", OPSTR_NEARBY_WIFI_DEVICES = "android:nearby_wifi_devices",
        OPSTR_ACTIVITY_RECOGNITION_SOURCE = "android:activity_recognition_source",
        OPSTR_RECORD_INCOMING_PHONE_AUDIO = "android:record_incoming_phone_audio",
        OPSTR_ESTABLISH_VPN_SERVICE = "android:establish_vpn_service",
        OPSTR_ESTABLISH_VPN_MANAGER = "android:establish_vpn_manager",
        OPSTR_ACCESS_RESTRICTED_SETTINGS = "android:access_restricted_settings",
        OPSTR_RECEIVE_AMBIENT_TRIGGER_AUDIO = "android:receive_ambient_trigger_audio",
        OPSTR_READ_MEDIA_VISUAL_USER_SELECTED = "android:read_media_visual_user_selected",
        OPSTR_READ_WRITE_HEALTH_DATA = "android:read_write_health_data",
        OPSTR_RECEIVE_EXPLICIT_USER_INTERACTION_AUDIO = "android:receive_explicit_user_interaction_audio",
        OPSTR_RUN_USER_INITIATED_JOBS = "android:run_user_initiated_jobs",
        OPSTR_SYSTEM_EXEMPT_FROM_SUSPENSION = "android:system_exempt_from_suspension",
        OPSTR_SYSTEM_EXEMPT_FROM_DISMISSIBLE_NOTIFICATIONS = "android:system_exempt_from_dismissible_notifications",
        OPSTR_FOREGROUND_SERVICE_SPECIAL_USE = "android:foreground_service_special_use",
        OPSTR_SYSTEM_EXEMPT_FROM_POWER_RESTRICTIONS = "android:system_exempt_from_power_restrictions",
        OPSTR_SYSTEM_EXEMPT_FROM_HIBERNATION = "android:system_exempt_from_hibernation",
        OPSTR_SYSTEM_EXEMPT_FROM_ACTIVITY_BG_START_RESTRICTION = "android:system_exempt_from_activity_bg_start_restriction",
        OPSTR_CAPTURE_CONSENTLESS_BUGREPORT_ON_USERDEBUG_BUILD = "android:capture_consentless_bugreport_on_userdebug_build",
        OPSTR_DEPRECATED_2 = "android:deprecated_2", OPSTR_USE_FULL_SCREEN_INTENT = "android:use_full_screen_intent",
        OPSTR_RECEIVE_SANDBOX_TRIGGER_AUDIO = "android:receive_sandbox_trigger_audio",
        OPSTR_DEPRECATED_3 = "android:deprecated_3",
        OPSTR_CREATE_ACCESSIBILITY_OVERLAY = "android:create_accessibility_overlay",
        OPSTR_ENABLE_MOBILE_DATA_BY_USER = "android:enable_mobile_data_by_user",
        OPSTR_RESERVED_FOR_TESTING = "android:reserved_for_testing",
        OPSTR_RAPID_CLEAR_NOTIFICATIONS_BY_LISTENER = "android:rapid_clear_notifications_by_listener",
        OPSTR_READ_SYSTEM_GRAMMATICAL_GENDER = "android:read_system_grammatical_gender",
        OPSTR_DEPRECATED_4 = "android:deprecated_4", OPSTR_EMERGENCY_LOCATION = "android:emergency_location",
        OPSTR_RECEIVE_SENSITIVE_NOTIFICATIONS = "android:receive_sensitive_notifications",
        OPSTR_READ_HEART_RATE = "android:read_heart_rate",
        OPSTR_READ_OXYGEN_SATURATION = "android:read_oxygen_saturation",
        OPSTR_READ_SKIN_TEMPERATURE = "android:read_skin_temperature", OPSTR_RANGING = "android:ranging",
        OPSTR_WRITE_SYSTEM_PREFERENCES = "android:write_system_preferences",
        OPSTR_CONTROL_AUDIO = "android:control_audio", OPSTR_CONTROL_AUDIO_PARTIAL = "android:control_audio_partial",
        OPSTR_EYE_TRACKING_COARSE = "android:eye_tracking_coarse", OPSTR_EYE_TRACKING_FINE = "android:eye_tracking_fine",
        OPSTR_FACE_TRACKING = "android:face_tracking", OPSTR_HAND_TRACKING = "android:hand_tracking",
        OPSTR_HEAD_TRACKING = "android:head_tracking",
        OPSTR_SCENE_UNDERSTANDING_COARSE = "android:scene_understanding_coarse",
        OPSTR_SCENE_UNDERSTANDING_FINE = "android:scene_understanding_fine",
        OPSTR_POST_PROMOTED_NOTIFICATIONS = "android:post_promoted_notifications",
        OPSTR_SYSTEM_APPLICATION_OVERLAY = "android:system_application_overlay",
        OPSTR_READ_CELL_IDENTITY = "android:read_cell_identity", OPSTR_READ_CELL_INFO = "android:read_cell_info",
        OPSTR_COMPUTER_CONTROL = "android:computer_control", OPSTR_READ_OTP_SMS = "android:read_otp_sms",
        OPSTR_ACCESS_LOCAL_NETWORK = "android:access_local_network";

    public interface OnOpChangedListener {
        void onOpChanged(String op, String pack);
    }

    private AppOpsManager() {}

    private static final String OPS = "fine_location,coarse_location,camera,record_audio,read_contacts,write_contacts,read_calendar,write_calendar,read_call_log,write_call_log,call_phone,"
        + "read_phone_state,read_sms,send_sms,receive_sms,body_sensors,read_external_storage,write_external_storage,system_alert_window,write_settings,";

    public static String permissionToOp(String permission) {
        if (permission == null || !permission.startsWith("android.permission.")) return null;
        String name = permission.substring(19).toLowerCase(java.util.Locale.ROOT).replace("access_", "");
        return ("," + OPS).contains("," + name + ",") ? "android:" + name : null;
    }

    private static int mode(String op) {
        if (op == null) throw new IllegalArgumentException("Unknown operation string: null");
        String name = op.startsWith("android:") ? op.substring(8).toUpperCase(java.util.Locale.ROOT) : op;
        if (name.endsWith("_LOCATION")) name = "ACCESS_" + name;
        String permission = "android.permission." + name;
        return !petrel.Permissions.dangerous(permission) || petrel.Permissions.check(permission) == 0 ? MODE_ALLOWED : MODE_IGNORED;
    }

    private static int strict(String op) {
        int out = mode(op);
        if (out == MODE_ERRORED) throw new SecurityException(op);
        return out;
    }

    public int checkOp(String op, int uid, String pack) { return strict(op); }
    public int checkOpNoThrow(String op, int uid, String pack) { return mode(op); }
    public int unsafeCheckOp(String op, int uid, String pack) { return strict(op); }
    public int unsafeCheckOpNoThrow(String op, int uid, String pack) { return mode(op); }
    public int unsafeCheckOpRaw(String op, int uid, String pack) { return mode(op); }
    public int unsafeCheckOpRawNoThrow(String op, int uid, String pack) { return mode(op); }
    public int noteOp(String op, int uid, String pack) { return strict(op); }
    public int noteOp(String op, int uid, String pack, String tag, String message) { return strict(op); }
    public int noteOpNoThrow(String op, int uid, String pack) { return mode(op); }
    public int noteOpNoThrow(String op, int uid, String pack, String tag, String message) { return mode(op); }
    public int noteProxyOp(String op, String pack) { return strict(op); }
    public int noteProxyOpNoThrow(String op, String pack) { return mode(op); }
    public int noteProxyOpNoThrow(String op, String pack, int uid) { return mode(op); }
    public int startOp(String op, int uid, String pack) { return strict(op); }
    public int startOpNoThrow(String op, int uid, String pack) { return mode(op); }
    public void finishOp(String op, int uid, String pack) {}
    public boolean isOpActive(String op, int uid, String pack) { return false; }
    public void checkPackage(int uid, String pack) { if (!petrel.Manifest.get().pack.equals(pack)) throw new SecurityException("Package " + pack + " does not belong to " + uid); }
    public void startWatchingMode(String op, String pack, OnOpChangedListener listener) {}
    public void startWatchingMode(String op, String pack, int flags, OnOpChangedListener listener) {}
    public void stopWatchingMode(OnOpChangedListener listener) {}
}
