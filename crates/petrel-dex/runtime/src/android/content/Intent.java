// SPDX-License-Identifier: GPL-3.0-or-later
package android.content;

import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Bundle;
import android.os.IBinder;
import android.os.Parcel;
import android.os.Parcelable;
import android.util.AttributeSet;
import java.io.IOException;
import java.io.Serializable;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/** What somebody wants to be done, and with what. */
public class Intent implements Parcelable, Cloneable {
    public static final String ACTION_MAIN = "android.intent.action.MAIN", ACTION_VIEW = "android.intent.action.VIEW",
        EXTRA_FROM_STORAGE = "android.intent.extra.FROM_STORAGE", ACTION_DEFAULT = "android.intent.action.VIEW",
        ACTION_QUICK_VIEW = "android.intent.action.QUICK_VIEW", ACTION_ATTACH_DATA = "android.intent.action.ATTACH_DATA",
        ACTION_EDIT = "android.intent.action.EDIT", ACTION_INSERT_OR_EDIT = "android.intent.action.INSERT_OR_EDIT",
        ACTION_PICK = "android.intent.action.PICK", ACTION_CREATE_REMINDER = "android.intent.action.CREATE_REMINDER",
        ACTION_CREATE_SHORTCUT = "android.intent.action.CREATE_SHORTCUT",
        EXTRA_SHORTCUT_INTENT = "android.intent.extra.shortcut.INTENT",
        EXTRA_SHORTCUT_NAME = "android.intent.extra.shortcut.NAME",
        EXTRA_SHORTCUT_ICON = "android.intent.extra.shortcut.ICON",
        EXTRA_SHORTCUT_ICON_RESOURCE = "android.intent.extra.shortcut.ICON_RESOURCE",
        ACTION_APPLICATION_PREFERENCES = "android.intent.action.APPLICATION_PREFERENCES",
        ACTION_SHOW_APP_INFO = "android.intent.action.SHOW_APP_INFO",
        ACTION_ACTIVITY_RECOGNIZER = "android.intent.action.ACTIVITY_RECOGNIZER",
        ACTION_CHOOSER = "android.intent.action.CHOOSER", ACTION_GET_CONTENT = "android.intent.action.GET_CONTENT",
        ACTION_DIAL = "android.intent.action.DIAL", ACTION_CALL = "android.intent.action.CALL",
        ACTION_CARRIER_SETUP = "android.intent.action.CARRIER_SETUP", ACTION_SENDTO = "android.intent.action.SENDTO",
        ACTION_SEND = "android.intent.action.SEND", ACTION_SEND_MULTIPLE = "android.intent.action.SEND_MULTIPLE",
        ACTION_ANSWER = "android.intent.action.ANSWER", ACTION_INSERT = "android.intent.action.INSERT",
        ACTION_PASTE = "android.intent.action.PASTE", ACTION_DELETE = "android.intent.action.DELETE",
        ACTION_RUN = "android.intent.action.RUN", ACTION_SYNC = "android.intent.action.SYNC",
        ACTION_PICK_ACTIVITY = "android.intent.action.PICK_ACTIVITY", ACTION_SEARCH = "android.intent.action.SEARCH",
        ACTION_SYSTEM_TUTORIAL = "android.intent.action.SYSTEM_TUTORIAL",
        ACTION_WEB_SEARCH = "android.intent.action.WEB_SEARCH", ACTION_ASSIST = "android.intent.action.ASSIST",
        ACTION_VOICE_ASSIST = "android.intent.action.VOICE_ASSIST",
        EXTRA_ASSIST_PACKAGE = "android.intent.extra.ASSIST_PACKAGE",
        EXTRA_ASSIST_UID = "android.intent.extra.ASSIST_UID",
        EXTRA_ASSIST_CONTEXT = "android.intent.extra.ASSIST_CONTEXT",
        EXTRA_ASSIST_INPUT_HINT_KEYBOARD = "android.intent.extra.ASSIST_INPUT_HINT_KEYBOARD",
        EXTRA_ASSIST_INPUT_DEVICE_ID = "android.intent.extra.ASSIST_INPUT_DEVICE_ID",
        EXTRA_ASSIST_DISPLAY_ID = "android.intent.extra.ASSIST_DISPLAY_ID",
        ACTION_ALL_APPS = "android.intent.action.ALL_APPS",
        ACTION_SHOW_WORK_APPS = "android.intent.action.SHOW_WORK_APPS",
        ACTION_SET_WALLPAPER = "android.intent.action.SET_WALLPAPER",
        ACTION_BUG_REPORT = "android.intent.action.BUG_REPORT",
        ACTION_FACTORY_TEST = "android.intent.action.FACTORY_TEST",
        ACTION_CALL_BUTTON = "android.intent.action.CALL_BUTTON",
        ACTION_VOICE_COMMAND = "android.intent.action.VOICE_COMMAND",
        ACTION_STOP_VOICE_COMMAND = "android.intent.action.STOP_VOICE_COMMAND",
        ACTION_SEARCH_LONG_PRESS = "android.intent.action.SEARCH_LONG_PRESS",
        ACTION_APP_ERROR = "android.intent.action.APP_ERROR",
        ACTION_POWER_USAGE_SUMMARY = "android.intent.action.POWER_USAGE_SUMMARY",
        ACTION_SHOW_KEYBOARD_SHORTCUTS = "com.android.intent.action.SHOW_KEYBOARD_SHORTCUTS",
        ACTION_MANAGE_NETWORK_USAGE = "android.intent.action.MANAGE_NETWORK_USAGE",
        ACTION_INSTALL_PACKAGE = "android.intent.action.INSTALL_PACKAGE",
        ACTION_INSTALL_FAILURE = "android.intent.action.INSTALL_FAILURE",
        ACTION_INSTALL_INSTANT_APP_PACKAGE = "android.intent.action.INSTALL_INSTANT_APP_PACKAGE",
        EXTRA_INSTALLER_PACKAGE_NAME = "android.intent.extra.INSTALLER_PACKAGE_NAME",
        EXTRA_NOT_UNKNOWN_SOURCE = "android.intent.extra.NOT_UNKNOWN_SOURCE",
        EXTRA_ORIGINATING_URI = "android.intent.extra.ORIGINATING_URI", EXTRA_REFERRER = "android.intent.extra.REFERRER",
        EXTRA_REFERRER_NAME = "android.intent.extra.REFERRER_NAME",
        EXTRA_ORIGINATING_UID = "android.intent.extra.ORIGINATING_UID",
        EXTRA_ALLOW_REPLACE = "android.intent.extra.ALLOW_REPLACE",
        EXTRA_RETURN_RESULT = "android.intent.extra.RETURN_RESULT",
        EXTRA_INSTALL_RESULT = "android.intent.extra.INSTALL_RESULT",
        ACTION_UNINSTALL_PACKAGE = "android.intent.action.UNINSTALL_PACKAGE",
        EXTRA_UNINSTALL_ALL_USERS = "android.intent.extra.UNINSTALL_ALL_USERS",
        METADATA_SETUP_VERSION = "android.SETUP_VERSION",
        ACTION_AUTO_REVOKE_PERMISSIONS = "android.intent.action.AUTO_REVOKE_PERMISSIONS",
        ACTION_MANAGE_UNUSED_APPS = "android.intent.action.MANAGE_UNUSED_APPS",
        ACTION_VIEW_PERMISSION_USAGE = "android.intent.action.VIEW_PERMISSION_USAGE",
        ACTION_VIEW_PERMISSION_USAGE_FOR_PERIOD = "android.intent.action.VIEW_PERMISSION_USAGE_FOR_PERIOD",
        ACTION_VIEW_SAFETY_CENTER_QS = "android.intent.action.VIEW_SAFETY_CENTER_QS",
        ACTION_MANAGE_DEFAULT_APP = "android.intent.action.MANAGE_DEFAULT_APP",
        EXTRA_ROLE_NAME = "android.intent.extra.ROLE_NAME", EXTRA_PACKAGE_NAME = "android.intent.extra.PACKAGE_NAME",
        EXTRA_LOCALE_LIST = "android.intent.extra.LOCALE_LIST", EXTRA_SPLIT_NAME = "android.intent.extra.SPLIT_NAME",
        EXTRA_COMPONENT_NAME = "android.intent.extra.COMPONENT_NAME",
        EXTRA_RESULT_NEEDED = "android.intent.extra.RESULT_NEEDED",
        EXTRA_SHORTCUT_ID = "android.intent.extra.shortcut.ID",
        EXTRA_PERMISSION_NAME = "android.intent.extra.PERMISSION_NAME",
        EXTRA_DURATION_MILLIS = "android.intent.extra.DURATION_MILLIS",
        ACTION_VIEW_APP_FEATURES = "android.intent.action.VIEW_APP_FEATURES",
        ACTION_SAFETY_CENTER = "android.intent.action.SAFETY_CENTER",
        ACTION_SCREEN_OFF = "android.intent.action.SCREEN_OFF", ACTION_SCREEN_ON = "android.intent.action.SCREEN_ON",
        ACTION_DREAMING_STOPPED = "android.intent.action.DREAMING_STOPPED",
        ACTION_DREAMING_STARTED = "android.intent.action.DREAMING_STARTED",
        ACTION_USER_PRESENT = "android.intent.action.USER_PRESENT", ACTION_TIME_TICK = "android.intent.action.TIME_TICK",
        ACTION_TIME_CHANGED = "android.intent.action.TIME_SET",
        ACTION_DATE_CHANGED = "android.intent.action.DATE_CHANGED",
        ACTION_TIMEZONE_CHANGED = "android.intent.action.TIMEZONE_CHANGED",
        ACTION_LOCKED_BOOT_COMPLETED = "android.intent.action.LOCKED_BOOT_COMPLETED",
        ACTION_BOOT_COMPLETED = "android.intent.action.BOOT_COMPLETED",
        ACTION_CLOSE_SYSTEM_DIALOGS = "android.intent.action.CLOSE_SYSTEM_DIALOGS",
        ACTION_PACKAGE_INSTALL = "android.intent.action.PACKAGE_INSTALL",
        ACTION_PACKAGE_ADDED = "android.intent.action.PACKAGE_ADDED",
        ACTION_PACKAGE_REPLACED = "android.intent.action.PACKAGE_REPLACED",
        ACTION_MY_PACKAGE_REPLACED = "android.intent.action.MY_PACKAGE_REPLACED",
        ACTION_PACKAGE_REMOVED = "android.intent.action.PACKAGE_REMOVED",
        ACTION_PACKAGE_REMOVED_INTERNAL = "android.intent.action.PACKAGE_REMOVED_INTERNAL",
        ACTION_PACKAGE_FULLY_REMOVED = "android.intent.action.PACKAGE_FULLY_REMOVED",
        ACTION_PACKAGE_CHANGED = "android.intent.action.PACKAGE_CHANGED",
        ACTION_PACKAGE_UNSTOPPED = "android.intent.action.PACKAGE_UNSTOPPED",
        ACTION_PACKAGE_ENABLE_ROLLBACK = "android.intent.action.PACKAGE_ENABLE_ROLLBACK",
        ACTION_PACKAGE_RESTARTED = "android.intent.action.PACKAGE_RESTARTED",
        ACTION_PACKAGE_DATA_CLEARED = "android.intent.action.PACKAGE_DATA_CLEARED",
        ACTION_PACKAGES_SUSPENDED = "android.intent.action.PACKAGES_SUSPENDED",
        ACTION_PACKAGES_UNSUSPENDED = "android.intent.action.PACKAGES_UNSUSPENDED",
        ACTION_PACKAGES_SUSPENSION_CHANGED = "android.intent.action.PACKAGES_SUSPENSION_CHANGED",
        ACTION_MY_PACKAGE_SUSPENDED = "android.intent.action.MY_PACKAGE_SUSPENDED",
        ACTION_PACKAGE_UNSUSPENDED_MANUALLY = "android.intent.action.PACKAGE_UNSUSPENDED_MANUALLY",
        ACTION_MY_PACKAGE_UNSUSPENDED = "android.intent.action.MY_PACKAGE_UNSUSPENDED",
        ACTION_UID_REMOVED = "android.intent.action.UID_REMOVED",
        ACTION_PACKAGE_FIRST_LAUNCH = "android.intent.action.PACKAGE_FIRST_LAUNCH",
        ACTION_PACKAGE_NEEDS_VERIFICATION = "android.intent.action.PACKAGE_NEEDS_VERIFICATION",
        ACTION_PACKAGE_VERIFIED = "android.intent.action.PACKAGE_VERIFIED",
        ACTION_INTENT_FILTER_NEEDS_VERIFICATION = "android.intent.action.INTENT_FILTER_NEEDS_VERIFICATION",
        ACTION_DOMAINS_NEED_VERIFICATION = "android.intent.action.DOMAINS_NEED_VERIFICATION",
        ACTION_EXTERNAL_APPLICATIONS_AVAILABLE = "android.intent.action.EXTERNAL_APPLICATIONS_AVAILABLE",
        ACTION_EXTERNAL_APPLICATIONS_UNAVAILABLE = "android.intent.action.EXTERNAL_APPLICATIONS_UNAVAILABLE",
        ACTION_PREFERRED_ACTIVITY_CHANGED = "android.intent.action.ACTION_PREFERRED_ACTIVITY_CHANGED",
        ACTION_WALLPAPER_CHANGED = "android.intent.action.WALLPAPER_CHANGED",
        ACTION_CONFIGURATION_CHANGED = "android.intent.action.CONFIGURATION_CHANGED",
        ACTION_SPLIT_CONFIGURATION_CHANGED = "android.intent.action.SPLIT_CONFIGURATION_CHANGED",
        ACTION_LOCALE_CHANGED = "android.intent.action.LOCALE_CHANGED",
        ACTION_APPLICATION_LOCALE_CHANGED = "android.intent.action.APPLICATION_LOCALE_CHANGED",
        ACTION_BATTERY_CHANGED = "android.intent.action.BATTERY_CHANGED",
        ACTION_BATTERY_LEVEL_CHANGED = "android.intent.action.BATTERY_LEVEL_CHANGED",
        ACTION_BATTERY_LOW = "android.intent.action.BATTERY_LOW",
        ACTION_BATTERY_OKAY = "android.intent.action.BATTERY_OKAY",
        ACTION_POWER_CONNECTED = "android.intent.action.ACTION_POWER_CONNECTED",
        ACTION_POWER_DISCONNECTED = "android.intent.action.ACTION_POWER_DISCONNECTED",
        ACTION_SHUTDOWN = "android.intent.action.ACTION_SHUTDOWN",
        ACTION_REQUEST_SHUTDOWN = "com.android.internal.intent.action.REQUEST_SHUTDOWN",
        ACTION_DEVICE_STORAGE_LOW = "android.intent.action.DEVICE_STORAGE_LOW",
        ACTION_DEVICE_STORAGE_OK = "android.intent.action.DEVICE_STORAGE_OK",
        ACTION_DEVICE_STORAGE_FULL = "android.intent.action.DEVICE_STORAGE_FULL",
        ACTION_DEVICE_STORAGE_NOT_FULL = "android.intent.action.DEVICE_STORAGE_NOT_FULL",
        ACTION_MANAGE_PACKAGE_STORAGE = "android.intent.action.MANAGE_PACKAGE_STORAGE",
        ACTION_UMS_CONNECTED = "android.intent.action.UMS_CONNECTED",
        ACTION_UMS_DISCONNECTED = "android.intent.action.UMS_DISCONNECTED",
        ACTION_MEDIA_REMOVED = "android.intent.action.MEDIA_REMOVED",
        ACTION_MEDIA_UNMOUNTED = "android.intent.action.MEDIA_UNMOUNTED",
        ACTION_MEDIA_CHECKING = "android.intent.action.MEDIA_CHECKING",
        ACTION_MEDIA_NOFS = "android.intent.action.MEDIA_NOFS",
        ACTION_MEDIA_MOUNTED = "android.intent.action.MEDIA_MOUNTED",
        ACTION_MEDIA_SHARED = "android.intent.action.MEDIA_SHARED",
        ACTION_MEDIA_UNSHARED = "android.intent.action.MEDIA_UNSHARED",
        ACTION_MEDIA_BAD_REMOVAL = "android.intent.action.MEDIA_BAD_REMOVAL",
        ACTION_MEDIA_UNMOUNTABLE = "android.intent.action.MEDIA_UNMOUNTABLE",
        ACTION_MEDIA_EJECT = "android.intent.action.MEDIA_EJECT",
        ACTION_MEDIA_SCANNER_STARTED = "android.intent.action.MEDIA_SCANNER_STARTED",
        ACTION_MEDIA_SCANNER_FINISHED = "android.intent.action.MEDIA_SCANNER_FINISHED",
        ACTION_MEDIA_SCANNER_SCAN_FILE = "android.intent.action.MEDIA_SCANNER_SCAN_FILE",
        ACTION_MEDIA_BUTTON = "android.intent.action.MEDIA_BUTTON",
        ACTION_CAMERA_BUTTON = "android.intent.action.CAMERA_BUTTON",
        ACTION_INPUT_METHOD_CHANGED = "android.intent.action.INPUT_METHOD_CHANGED",
        ACTION_AIRPLANE_MODE_CHANGED = "android.intent.action.AIRPLANE_MODE",
        ACTION_PROVIDER_CHANGED = "android.intent.action.PROVIDER_CHANGED",
        ACTION_HEADSET_PLUG = "android.intent.action.HEADSET_PLUG",
        ACTION_ADVANCED_SETTINGS_CHANGED = "android.intent.action.ADVANCED_SETTINGS",
        ACTION_APPLICATION_RESTRICTIONS_CHANGED = "android.intent.action.APPLICATION_RESTRICTIONS_CHANGED",
        ACTION_NEW_OUTGOING_CALL = "android.intent.action.NEW_OUTGOING_CALL",
        ACTION_REBOOT = "android.intent.action.REBOOT", ACTION_DOCK_EVENT = "android.intent.action.DOCK_EVENT",
        ACTION_IDLE_MAINTENANCE_START = "android.intent.action.ACTION_IDLE_MAINTENANCE_START",
        ACTION_IDLE_MAINTENANCE_END = "android.intent.action.ACTION_IDLE_MAINTENANCE_END",
        ACTION_MAIN_USER_LOCKSCREEN_KNOWLEDGE_FACTOR_CHANGED = "android.intent.action.MAIN_USER_LOCKSCREEN_KNOWLEDGE_FACTOR_CHANGED",
        ACTION_GET_RESTRICTION_ENTRIES = "android.intent.action.GET_RESTRICTION_ENTRIES",
        ACTION_USER_FOREGROUND = "android.intent.action.USER_FOREGROUND",
        ACTION_USER_BACKGROUND = "android.intent.action.USER_BACKGROUND",
        ACTION_USER_UNLOCKED = "android.intent.action.USER_UNLOCKED",
        ACTION_MANAGED_PROFILE_ADDED = "android.intent.action.MANAGED_PROFILE_ADDED",
        ACTION_MANAGED_PROFILE_REMOVED = "android.intent.action.MANAGED_PROFILE_REMOVED",
        ACTION_MANAGED_PROFILE_UNLOCKED = "android.intent.action.MANAGED_PROFILE_UNLOCKED",
        ACTION_MANAGED_PROFILE_AVAILABLE = "android.intent.action.MANAGED_PROFILE_AVAILABLE",
        ACTION_MANAGED_PROFILE_UNAVAILABLE = "android.intent.action.MANAGED_PROFILE_UNAVAILABLE",
        ACTION_DEVICE_LOCKED_CHANGED = "android.intent.action.DEVICE_LOCKED_CHANGED",
        ACTION_QUICK_CLOCK = "android.intent.action.QUICK_CLOCK",
        ACTION_GLOBAL_BUTTON = "android.intent.action.GLOBAL_BUTTON",
        ACTION_MEDIA_RESOURCE_GRANTED = "android.intent.action.MEDIA_RESOURCE_GRANTED",
        ACTION_OPEN_DOCUMENT = "android.intent.action.OPEN_DOCUMENT",
        ACTION_CREATE_DOCUMENT = "android.intent.action.CREATE_DOCUMENT",
        ACTION_OPEN_DOCUMENT_TREE = "android.intent.action.OPEN_DOCUMENT_TREE",
        ACTION_TRANSLATE = "android.intent.action.TRANSLATE", ACTION_DEFINE = "android.intent.action.DEFINE",
        ACTION_DYNAMIC_SENSOR_CHANGED = "android.intent.action.DYNAMIC_SENSOR_CHANGED",
        ACTION_OPEN_EYE_DROPPER = "android.intent.action.OPEN_EYE_DROPPER",
        ACTION_FACTORY_RESET = "android.intent.action.FACTORY_RESET",
        ACTION_PROCESS_TEXT = "android.intent.action.PROCESS_TEXT",
        EXTRA_PROCESS_TEXT = "android.intent.extra.PROCESS_TEXT",
        EXTRA_PROCESS_TEXT_READONLY = "android.intent.extra.PROCESS_TEXT_READONLY",
        ACTION_DOCK_IDLE = "android.intent.action.DOCK_IDLE", ACTION_DOCK_ACTIVE = "android.intent.action.DOCK_ACTIVE",
        ACTION_VIEW_LOCUS = "android.intent.action.VIEW_LOCUS", ACTION_CREATE_NOTE = "android.intent.action.CREATE_NOTE",
        EXTRA_USE_STYLUS_MODE = "android.intent.extra.USE_STYLUS_MODE",
        ACTION_LAUNCH_CAPTURE_CONTENT_ACTIVITY_FOR_NOTE = "android.intent.action.LAUNCH_CAPTURE_CONTENT_ACTIVITY_FOR_NOTE",
        EXTRA_CAPTURE_CONTENT_FOR_NOTE_STATUS_CODE = "android.intent.extra.CAPTURE_CONTENT_FOR_NOTE_STATUS_CODE",
        ACTION_PACKAGE_NEEDS_INTEGRITY_VERIFICATION = "android.intent.action.PACKAGE_NEEDS_INTEGRITY_VERIFICATION",
        ACTION_UNARCHIVE_PACKAGE = "android.intent.action.UNARCHIVE_PACKAGE",
        CATEGORY_DEFAULT = "android.intent.category.DEFAULT", CATEGORY_BROWSABLE = "android.intent.category.BROWSABLE",
        CATEGORY_VOICE = "android.intent.category.VOICE", CATEGORY_ALTERNATIVE = "android.intent.category.ALTERNATIVE",
        CATEGORY_SELECTED_ALTERNATIVE = "android.intent.category.SELECTED_ALTERNATIVE",
        CATEGORY_TAB = "android.intent.category.TAB", CATEGORY_LAUNCHER = "android.intent.category.LAUNCHER",
        CATEGORY_LEANBACK_LAUNCHER = "android.intent.category.LEANBACK_LAUNCHER",
        CATEGORY_CAR_LAUNCHER = "android.intent.category.CAR_LAUNCHER",
        CATEGORY_COMMUNAL_MODE = "android.intent.category.COMMUNAL_MODE",
        CATEGORY_LEANBACK_SETTINGS = "android.intent.category.LEANBACK_SETTINGS",
        CATEGORY_INFO = "android.intent.category.INFO", CATEGORY_HOME = "android.intent.category.HOME",
        CATEGORY_HOME_MAIN = "android.intent.category.HOME_MAIN",
        CATEGORY_SECONDARY_HOME = "android.intent.category.SECONDARY_HOME",
        CATEGORY_SETUP_WIZARD = "android.intent.category.SETUP_WIZARD",
        CATEGORY_LAUNCHER_APP = "android.intent.category.LAUNCHER_APP",
        CATEGORY_PREFERENCE = "android.intent.category.PREFERENCE",
        CATEGORY_DEVELOPMENT_PREFERENCE = "android.intent.category.DEVELOPMENT_PREFERENCE",
        CATEGORY_EMBED = "android.intent.category.EMBED", CATEGORY_APP_MARKET = "android.intent.category.APP_MARKET",
        CATEGORY_MONKEY = "android.intent.category.MONKEY", CATEGORY_TEST = "android.intent.category.TEST",
        CATEGORY_UNIT_TEST = "android.intent.category.UNIT_TEST",
        CATEGORY_SAMPLE_CODE = "android.intent.category.SAMPLE_CODE",
        CATEGORY_OPENABLE = "android.intent.category.OPENABLE",
        CATEGORY_TYPED_OPENABLE = "android.intent.category.TYPED_OPENABLE",
        CATEGORY_FRAMEWORK_INSTRUMENTATION_TEST = "android.intent.category.FRAMEWORK_INSTRUMENTATION_TEST",
        CATEGORY_CAR_DOCK = "android.intent.category.CAR_DOCK", CATEGORY_DESK_DOCK = "android.intent.category.DESK_DOCK",
        CATEGORY_LE_DESK_DOCK = "android.intent.category.LE_DESK_DOCK",
        CATEGORY_HE_DESK_DOCK = "android.intent.category.HE_DESK_DOCK",
        CATEGORY_CAR_MODE = "android.intent.category.CAR_MODE", CATEGORY_VR_HOME = "android.intent.category.VR_HOME",
        CATEGORY_ACCESSIBILITY_SHORTCUT_TARGET = "android.intent.category.ACCESSIBILITY_SHORTCUT_TARGET",
        CATEGORY_APP_BROWSER = "android.intent.category.APP_BROWSER",
        CATEGORY_APP_CALCULATOR = "android.intent.category.APP_CALCULATOR",
        CATEGORY_APP_CALENDAR = "android.intent.category.APP_CALENDAR",
        CATEGORY_APP_CONTACTS = "android.intent.category.APP_CONTACTS",
        CATEGORY_APP_EMAIL = "android.intent.category.APP_EMAIL",
        CATEGORY_APP_GALLERY = "android.intent.category.APP_GALLERY",
        CATEGORY_APP_MAPS = "android.intent.category.APP_MAPS",
        CATEGORY_APP_MESSAGING = "android.intent.category.APP_MESSAGING",
        CATEGORY_APP_MUSIC = "android.intent.category.APP_MUSIC",
        CATEGORY_APP_FILES = "android.intent.category.APP_FILES",
        CATEGORY_APP_WEATHER = "android.intent.category.APP_WEATHER",
        CATEGORY_APP_FITNESS = "android.intent.category.APP_FITNESS", EXTRA_TEMPLATE = "android.intent.extra.TEMPLATE",
        EXTRA_TEXT = "android.intent.extra.TEXT", EXTRA_HTML_TEXT = "android.intent.extra.HTML_TEXT",
        EXTRA_STREAM = "android.intent.extra.STREAM", EXTRA_EMAIL = "android.intent.extra.EMAIL",
        EXTRA_CC = "android.intent.extra.CC", EXTRA_BCC = "android.intent.extra.BCC",
        EXTRA_SUBJECT = "android.intent.extra.SUBJECT", EXTRA_INTENT = "android.intent.extra.INTENT",
        EXTRA_TASK_ID = "android.intent.extra.TASK_ID", EXTRA_ATTRIBUTION_TAGS = "android.intent.extra.ATTRIBUTION_TAGS",
        EXTRA_START_TIME = "android.intent.extra.START_TIME", EXTRA_END_TIME = "android.intent.extra.END_TIME",
        EXTRA_SHOWING_ATTRIBUTION = "android.intent.extra.SHOWING_ATTRIBUTION",
        EXTRA_ALTERNATE_INTENTS = "android.intent.extra.ALTERNATE_INTENTS",
        EXTRA_EXCLUDE_COMPONENTS = "android.intent.extra.EXCLUDE_COMPONENTS",
        EXTRA_CHOOSER_TARGETS = "android.intent.extra.CHOOSER_TARGETS",
        EXTRA_CHOOSER_REFINEMENT_INTENT_SENDER = "android.intent.extra.CHOOSER_REFINEMENT_INTENT_SENDER",
        EXTRA_CHOOSER_CUSTOM_ACTIONS = "android.intent.extra.CHOOSER_CUSTOM_ACTIONS",
        EXTRA_CHOOSER_MODIFY_SHARE_ACTION = "android.intent.extra.CHOOSER_MODIFY_SHARE_ACTION",
        EXTRA_CHOOSER_CONTENT_TYPE_HINT = "android.intent.extra.CHOOSER_CONTENT_TYPE_HINT",
        EXTRA_CHOOSER_ADDITIONAL_CONTENT_URI = "android.intent.extra.CHOOSER_ADDITIONAL_CONTENT_URI",
        EXTRA_CHOOSER_FOCUSED_ITEM_POSITION = "android.intent.extra.CHOOSER_FOCUSED_ITEM_POSITION",
        EXTRA_CONTENT_ANNOTATIONS = "android.intent.extra.CONTENT_ANNOTATIONS",
        EXTRA_RESULT_RECEIVER = "android.intent.extra.RESULT_RECEIVER", EXTRA_TITLE = "android.intent.extra.TITLE",
        EXTRA_INITIAL_INTENTS = "android.intent.extra.INITIAL_INTENTS",
        EXTRA_METADATA_TEXT = "android.intent.extra.METADATA_TEXT",
        EXTRA_VERSION_CODE = "android.intent.extra.VERSION_CODE",
        EXTRA_LONG_VERSION_CODE = "android.intent.extra.LONG_VERSION_CODE",
        EXTRA_REPLACEMENT_EXTRAS = "android.intent.extra.REPLACEMENT_EXTRAS",
        EXTRA_CHOSEN_COMPONENT_INTENT_SENDER = "android.intent.extra.CHOSEN_COMPONENT_INTENT_SENDER",
        EXTRA_CHOSEN_COMPONENT = "android.intent.extra.CHOSEN_COMPONENT",
        EXTRA_KEY_EVENT = "android.intent.extra.KEY_EVENT", EXTRA_KEY_CONFIRM = "android.intent.extra.KEY_CONFIRM",
        EXTRA_DONT_KILL_APP = "android.intent.extra.DONT_KILL_APP",
        EXTRA_USER_INITIATED = "android.intent.extra.USER_INITIATED",
        EXTRA_PHONE_NUMBER = "android.intent.extra.PHONE_NUMBER", EXTRA_UID = "android.intent.extra.UID",
        EXTRA_PACKAGES = "android.intent.extra.PACKAGES", EXTRA_DATA_REMOVED = "android.intent.extra.DATA_REMOVED",
        EXTRA_REMOVED_FOR_ALL_USERS = "android.intent.extra.REMOVED_FOR_ALL_USERS",
        EXTRA_REPLACING = "android.intent.extra.REPLACING", EXTRA_ARCHIVAL = "android.intent.extra.ARCHIVAL",
        EXTRA_ALARM_COUNT = "android.intent.extra.ALARM_COUNT", EXTRA_DOCK_STATE = "android.intent.extra.DOCK_STATE",
        METADATA_DOCK_HOME = "android.dock_home", EXTRA_BUG_REPORT = "android.intent.extra.BUG_REPORT",
        EXTRA_CHANGED_COMPONENT_NAME = "android.intent.extra.changed_component_name",
        EXTRA_CHANGED_COMPONENT_NAME_LIST = "android.intent.extra.changed_component_name_list",
        EXTRA_CHANGED_PACKAGE_LIST = "android.intent.extra.changed_package_list",
        EXTRA_LOCAL_ONLY = "android.intent.extra.LOCAL_ONLY",
        EXTRA_ALLOW_MULTIPLE = "android.intent.extra.ALLOW_MULTIPLE", EXTRA_USER = "android.intent.extra.USER",
        EXTRA_RESTRICTIONS_LIST = "android.intent.extra.restrictions_list",
        EXTRA_RESTRICTIONS_BUNDLE = "android.intent.extra.restrictions_bundle",
        EXTRA_RESTRICTIONS_INTENT = "android.intent.extra.restrictions_intent",
        EXTRA_MIME_TYPES = "android.intent.extra.MIME_TYPES",
        EXTRA_SHUTDOWN_USERSPACE_ONLY = "android.intent.extra.SHUTDOWN_USERSPACE_ONLY",
        EXTRA_TIME = "android.intent.extra.TIME", EXTRA_TIMEZONE = "time-zone",
        EXTRA_REASON = "android.intent.extra.REASON", EXTRA_INDEX = "android.intent.extra.INDEX",
        EXTRA_QUIET_MODE = "android.intent.extra.QUIET_MODE", EXTRA_CONTENT_QUERY = "android.intent.extra.CONTENT_QUERY",
        EXTRA_AUTO_LAUNCH_SINGLE_CHOICE = "android.intent.extra.AUTO_LAUNCH_SINGLE_CHOICE",
        EXTRA_LOCUS_ID = "android.intent.extra.LOCUS_ID",
        EXTRA_VISIBILITY_ALLOW_LIST = "android.intent.extra.VISIBILITY_ALLOW_LIST",
        EXTRA_COLOR = "android.intent.extra.COLOR";
    public static final int EXTRA_DOCK_STATE_UNDOCKED = 0, EXTRA_DOCK_STATE_DESK = 1, EXTRA_DOCK_STATE_CAR = 2,
        EXTRA_DOCK_STATE_LE_DESK = 3, EXTRA_DOCK_STATE_HE_DESK = 4, FLAG_GRANT_READ_URI_PERMISSION = 1,
        FLAG_GRANT_WRITE_URI_PERMISSION = 2, FLAG_FROM_BACKGROUND = 4, FLAG_DEBUG_LOG_RESOLUTION = 8,
        FLAG_EXCLUDE_STOPPED_PACKAGES = 16, FLAG_INCLUDE_STOPPED_PACKAGES = 32,
        FLAG_GRANT_PERSISTABLE_URI_PERMISSION = 64, FLAG_GRANT_PREFIX_URI_PERMISSION = 128, FLAG_DIRECT_BOOT_AUTO = 256,
        FLAG_DEBUG_TRIAGED_MISSING = 256, FLAG_IGNORE_EPHEMERAL = -2147483648, FLAG_ACTIVITY_NO_HISTORY = 1073741824,
        FLAG_ACTIVITY_SINGLE_TOP = 536870912, FLAG_ACTIVITY_NEW_TASK = 268435456,
        FLAG_ACTIVITY_MULTIPLE_TASK = 134217728, FLAG_ACTIVITY_CLEAR_TOP = 67108864,
        FLAG_ACTIVITY_FORWARD_RESULT = 33554432, FLAG_ACTIVITY_PREVIOUS_IS_TOP = 16777216,
        FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS = 8388608, FLAG_ACTIVITY_BROUGHT_TO_FRONT = 4194304,
        FLAG_ACTIVITY_RESET_TASK_IF_NEEDED = 2097152, FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY = 1048576,
        FLAG_ACTIVITY_CLEAR_WHEN_TASK_RESET = 524288, FLAG_ACTIVITY_NEW_DOCUMENT = 524288,
        FLAG_ACTIVITY_NO_USER_ACTION = 262144, FLAG_ACTIVITY_REORDER_TO_FRONT = 131072,
        FLAG_ACTIVITY_NO_ANIMATION = 65536, FLAG_ACTIVITY_CLEAR_TASK = 32768, FLAG_ACTIVITY_TASK_ON_HOME = 16384,
        FLAG_ACTIVITY_RETAIN_IN_RECENTS = 8192, FLAG_ACTIVITY_LAUNCH_ADJACENT = 4096,
        FLAG_ACTIVITY_MATCH_EXTERNAL = 2048, FLAG_ACTIVITY_REQUIRE_NON_BROWSER = 1024,
        FLAG_ACTIVITY_REQUIRE_DEFAULT = 512, FLAG_RECEIVER_REGISTERED_ONLY = 1073741824,
        FLAG_RECEIVER_REPLACE_PENDING = 536870912, FLAG_RECEIVER_FOREGROUND = 268435456,
        FLAG_RECEIVER_OFFLOAD = -2147483648, FLAG_RECEIVER_OFFLOAD_FOREGROUND = 2048, FLAG_RECEIVER_NO_ABORT = 134217728,
        FLAG_RECEIVER_REGISTERED_ONLY_BEFORE_BOOT = 67108864, FLAG_RECEIVER_BOOT_UPGRADE = 33554432,
        FLAG_RECEIVER_INCLUDE_BACKGROUND = 16777216, FLAG_RECEIVER_EXCLUDE_BACKGROUND = 8388608,
        FLAG_RECEIVER_FROM_SHELL = 4194304, FLAG_RECEIVER_VISIBLE_TO_INSTANT_APPS = 2097152, URI_INTENT_SCHEME = 1,
        URI_ANDROID_APP_SCHEME = 2, URI_ALLOW_UNSAFE = 4, FILL_IN_ACTION = 1, FILL_IN_DATA = 2, FILL_IN_CATEGORIES = 4,
        FILL_IN_COMPONENT = 8, FILL_IN_PACKAGE = 16, FILL_IN_SOURCE_BOUNDS = 32, FILL_IN_SELECTOR = 64,
        FILL_IN_CLIP_DATA = 128, FILL_IN_IDENTIFIER = 256;

    public static final Parcelable.Creator<Intent> CREATOR = new Parcelable.Creator<Intent>() {
        public Intent createFromParcel(Parcel in) { return new Intent(in); }
        public Intent[] newArray(int size) { return new Intent[size]; }
    };

    /** A picture among the resources of some app, for its shortcut. */
    public static class ShortcutIconResource implements Parcelable {
        public static final Parcelable.Creator<ShortcutIconResource> CREATOR = new Parcelable.Creator<ShortcutIconResource>() {
            public ShortcutIconResource createFromParcel(Parcel in) {
                ShortcutIconResource out = new ShortcutIconResource();
                out.packageName = in.readString();
                out.resourceName = in.readString();
                return out;
            }

            public ShortcutIconResource[] newArray(int size) { return new ShortcutIconResource[size]; }
        };

        public String packageName, resourceName;

        public static ShortcutIconResource fromContext(Context context, int id) {
            ShortcutIconResource out = new ShortcutIconResource();
            out.packageName = context.getPackageName();
            out.resourceName = context.getResources().getResourceName(id);
            return out;
        }

        public int describeContents() { return 0; }

        public void writeToParcel(Parcel out, int flags) {
            out.writeString(packageName);
            out.writeString(resourceName);
        }

        public String toString() { return resourceName; }
    }

    public static final class FilterComparison {
        private final Intent intent;

        public FilterComparison(Intent intent) {
            this.intent = intent;
        }

        public Intent getIntent() { return intent; }
        public boolean equals(Object other) { return other instanceof FilterComparison && ((FilterComparison) other).intent.filterEquals(intent); }
        public int hashCode() { return intent.filterHashCode(); }
    }

    private String action, type, pack, identifier;
    private Uri data;
    private ComponentName component;
    private int flags;
    private LinkedHashSet<String> categories;
    private Bundle extras;
    private Rect bounds;
    private Intent selector;
    private ClipData clip;

    public Intent() {}

    public Intent(Intent other) {
        set(other);
    }

    public Intent(String action) {
        this.action = action;
    }

    public Intent(String action, Uri data) {
        this.action = action;
        this.data = data;
    }

    public Intent(Context context, Class<?> type) {
        component = new ComponentName(context, type);
    }

    public Intent(String action, Uri data, Context context, Class<?> type) {
        this(action, data);
        component = new ComponentName(context, type);
    }

    protected Intent(Parcel in) {
        readFromParcel(in);
    }

    private void set(Intent other) {
        action = other.action;
        type = other.type;
        pack = other.pack;
        identifier = other.identifier;
        data = other.data;
        component = other.component;
        flags = other.flags;
        categories = other.categories == null ? null : new LinkedHashSet<>(other.categories);
        extras = other.extras == null ? null : new Bundle(other.extras);
        bounds = other.bounds == null ? null : new Rect(other.bounds);
        selector = other.selector == null ? null : new Intent(other.selector);
        clip = other.clip == null ? null : new ClipData(other.clip);
    }

    public Object clone() { return new Intent(this); }

    public Intent cloneFilter() {
        Intent out = new Intent(this);
        out.extras = null;
        out.bounds = null;
        out.clip = null;
        out.flags = 0;
        return out;
    }

    public static Intent createChooser(Intent target, CharSequence title) { return createChooser(target, title, null); }

    public static Intent createChooser(Intent target, CharSequence title, IntentSender sender) {
        Intent out = new Intent(ACTION_CHOOSER).putExtra(EXTRA_INTENT, target);
        if (title != null) out.putExtra(EXTRA_TITLE, title);
        if (sender != null) out.putExtra("android.intent.extra.CHOSEN_COMPONENT_INTENT_SENDER", sender);
        int grants = target.flags & (FLAG_GRANT_READ_URI_PERMISSION | FLAG_GRANT_WRITE_URI_PERMISSION | FLAG_GRANT_PERSISTABLE_URI_PERMISSION | FLAG_GRANT_PREFIX_URI_PERMISSION);
        if (grants != 0) {
            ClipData clip = target.clip;
            if (clip == null && target.data != null) {
                String[] types = target.type == null ? new String[0] : new String[] {target.type};
                clip = new ClipData(null, types, new ClipData.Item(target.data));
            }
            if (clip != null) {
                out.setClipData(clip);
                out.addFlags(grants);
            }
        }
        return out;
    }

    public static Intent makeMainActivity(ComponentName name) { return new Intent(ACTION_MAIN).setComponent(name).addCategory(CATEGORY_LAUNCHER); }
    public static Intent makeRestartActivityTask(ComponentName name) { return makeMainActivity(name).addFlags(FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_CLEAR_TASK); }

    public static Intent makeMainSelectorActivity(String action, String category) {
        Intent out = new Intent(ACTION_MAIN).addCategory(CATEGORY_LAUNCHER);
        out.setSelector(new Intent(action).addCategory(category));
        return out;
    }

    public static String normalizeMimeType(String type) {
        if (type == null) return null;
        type = type.trim().toLowerCase(Locale.ROOT);
        int end = type.indexOf(';');
        return end < 0 ? type : type.substring(0, end);
    }

    public String getAction() { return action; }
    public Uri getData() { return data; }
    public String getDataString() { return data == null ? null : data.toString(); }
    public String getScheme() { return data == null ? null : data.getScheme(); }
    public String getType() { return type; }
    public String getIdentifier() { return identifier; }
    public boolean hasCategory(String category) { return categories != null && categories.contains(category); }
    public Set<String> getCategories() { return categories; }
    public Intent getSelector() { return selector; }
    public ClipData getClipData() { return clip; }
    public int getFlags() { return flags; }
    public String getPackage() { return pack; }
    public ComponentName getComponent() { return component; }
    public Rect getSourceBounds() { return bounds; }

    public String resolveType(Context context) { return resolveType(context.getContentResolver()); }

    public String resolveType(ContentResolver resolver) {
        if (type != null) return type;
        return data != null && "content".equals(data.getScheme()) ? resolver.getType(data) : null;
    }

    public String resolveTypeIfNeeded(ContentResolver resolver) { return component != null ? type : resolveType(resolver); }

    public ComponentName resolveActivity(PackageManager manager) {
        if (component != null) return component;
        ResolveInfo found = manager.resolveActivity(this, PackageManager.MATCH_DEFAULT_ONLY);
        return found == null ? null : new ComponentName(found.activityInfo.packageName, found.activityInfo.name);
    }

    public ActivityInfo resolveActivityInfo(PackageManager manager, int flags) {
        try {
            if (component != null) return manager.getActivityInfo(component, flags);
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
        ResolveInfo found = manager.resolveActivity(this, PackageManager.MATCH_DEFAULT_ONLY | flags);
        return found == null ? null : found.activityInfo;
    }

    public Intent setAction(String action) {
        this.action = action;
        return this;
    }

    public Intent setData(Uri data) {
        this.data = data;
        type = null;
        return this;
    }

    public Intent setType(String type) {
        data = null;
        this.type = type;
        return this;
    }

    public Intent setDataAndType(Uri data, String type) {
        this.data = data;
        this.type = type;
        return this;
    }

    public Intent setDataAndNormalize(Uri data) { return setData(data.normalizeScheme()); }
    public Intent setTypeAndNormalize(String type) { return setType(normalizeMimeType(type)); }
    public Intent setDataAndTypeAndNormalize(Uri data, String type) { return setDataAndType(data.normalizeScheme(), normalizeMimeType(type)); }

    public Intent setIdentifier(String identifier) {
        this.identifier = identifier;
        return this;
    }

    public Intent addCategory(String category) {
        if (categories == null) categories = new LinkedHashSet<>();
        categories.add(category);
        return this;
    }

    public void removeCategory(String category) {
        if (categories == null) return;
        categories.remove(category);
        if (categories.isEmpty()) categories = null;
    }

    public void setSelector(Intent selector) {
        if (selector == this) throw new IllegalArgumentException("Intent being set as a selector of itself");
        if (selector != null && pack != null) throw new IllegalArgumentException("Can't set selector when package name is already set");
        this.selector = selector;
    }

    public void setClipData(ClipData clip) { this.clip = clip; }
    public void setSourceBounds(Rect bounds) { this.bounds = bounds == null ? null : new Rect(bounds); }

    public Intent setFlags(int flags) {
        this.flags = flags;
        return this;
    }

    public Intent addFlags(int flags) {
        this.flags |= flags;
        return this;
    }

    public void removeFlags(int flags) { this.flags &= ~flags; }

    public Intent setPackage(String pack) {
        if (pack != null && selector != null) throw new IllegalArgumentException("Can't set package name when selector is already set");
        this.pack = pack;
        return this;
    }

    public Intent setComponent(ComponentName component) {
        this.component = component;
        return this;
    }

    public Intent setClassName(Context context, String name) { return setComponent(new ComponentName(context, name)); }
    public Intent setClassName(String pack, String name) { return setComponent(new ComponentName(pack, name)); }
    public Intent setClass(Context context, Class<?> type) { return setComponent(new ComponentName(context, type)); }

    private static final Bundle NONE = new Bundle();

    private Bundle read() { return extras == null ? NONE : extras; }

    private Bundle write() {
        if (extras == null) extras = new Bundle();
        return extras;
    }

    public void setExtrasClassLoader(ClassLoader loader) { if (extras != null) extras.setClassLoader(loader); }
    public boolean hasExtra(String name) { return extras != null && extras.containsKey(name); }
    public boolean hasFileDescriptors() { return false; }
    public Bundle getExtras() { return extras == null ? null : new Bundle(extras); }
    public boolean getBooleanExtra(String name, boolean or) { return read().getBoolean(name, or); }
    public byte getByteExtra(String name, byte or) { return read().getByte(name, or); }
    public short getShortExtra(String name, short or) { return read().getShort(name, or); }
    public char getCharExtra(String name, char or) { return read().getChar(name, or); }
    public int getIntExtra(String name, int or) { return read().getInt(name, or); }
    public long getLongExtra(String name, long or) { return read().getLong(name, or); }
    public float getFloatExtra(String name, float or) { return read().getFloat(name, or); }
    public double getDoubleExtra(String name, double or) { return read().getDouble(name, or); }
    public String getStringExtra(String name) { return read().getString(name); }
    public CharSequence getCharSequenceExtra(String name) { return read().getCharSequence(name); }
    public <T extends Parcelable> T getParcelableExtra(String name) { return read().getParcelable(name); }
    public <T> T getParcelableExtra(String name, Class<T> type) { return read().getParcelable(name, type); }
    public Parcelable[] getParcelableArrayExtra(String name) { return read().getParcelableArray(name); }
    public <T> T[] getParcelableArrayExtra(String name, Class<T> type) { return (T[]) read().getParcelableArray(name); }
    public <T extends Parcelable> ArrayList<T> getParcelableArrayListExtra(String name) { return read().getParcelableArrayList(name); }
    public <T> ArrayList<T> getParcelableArrayListExtra(String name, Class<? extends T> type) { return (ArrayList<T>) read().getParcelableArrayList(name); }
    public Serializable getSerializableExtra(String name) { return read().getSerializable(name); }
    public <T extends Serializable> T getSerializableExtra(String name, Class<T> type) { return type.isInstance(read().get(name)) ? (T) read().get(name) : null; }
    public ArrayList<Integer> getIntegerArrayListExtra(String name) { return read().getIntegerArrayList(name); }
    public ArrayList<String> getStringArrayListExtra(String name) { return read().getStringArrayList(name); }
    public ArrayList<CharSequence> getCharSequenceArrayListExtra(String name) { return read().getCharSequenceArrayList(name); }
    public boolean[] getBooleanArrayExtra(String name) { return read().getBooleanArray(name); }
    public byte[] getByteArrayExtra(String name) { return read().getByteArray(name); }
    public short[] getShortArrayExtra(String name) { return read().getShortArray(name); }
    public char[] getCharArrayExtra(String name) { return read().getCharArray(name); }
    public int[] getIntArrayExtra(String name) { return read().getIntArray(name); }
    public long[] getLongArrayExtra(String name) { return read().getLongArray(name); }
    public float[] getFloatArrayExtra(String name) { return read().getFloatArray(name); }
    public double[] getDoubleArrayExtra(String name) { return read().getDoubleArray(name); }
    public String[] getStringArrayExtra(String name) { return read().getStringArray(name); }
    public CharSequence[] getCharSequenceArrayExtra(String name) { return read().getCharSequenceArray(name); }
    public Bundle getBundleExtra(String name) { return read().getBundle(name); }

    public Intent putExtra(String name, boolean value) { write().putBoolean(name, value); return this; }
    public Intent putExtra(String name, byte value) { write().putByte(name, value); return this; }
    public Intent putExtra(String name, char value) { write().putChar(name, value); return this; }
    public Intent putExtra(String name, short value) { write().putShort(name, value); return this; }
    public Intent putExtra(String name, int value) { write().putInt(name, value); return this; }
    public Intent putExtra(String name, long value) { write().putLong(name, value); return this; }
    public Intent putExtra(String name, float value) { write().putFloat(name, value); return this; }
    public Intent putExtra(String name, double value) { write().putDouble(name, value); return this; }
    public Intent putExtra(String name, String value) { write().putString(name, value); return this; }
    public Intent putExtra(String name, CharSequence value) { write().putCharSequence(name, value); return this; }
    public Intent putExtra(String name, Parcelable value) { write().putParcelable(name, value); return this; }
    public Intent putExtra(String name, Parcelable[] value) { write().putParcelableArray(name, value); return this; }
    public Intent putExtra(String name, Serializable value) { write().putSerializable(name, value); return this; }
    public Intent putExtra(String name, boolean[] value) { write().putBooleanArray(name, value); return this; }
    public Intent putExtra(String name, byte[] value) { write().putByteArray(name, value); return this; }
    public Intent putExtra(String name, short[] value) { write().putShortArray(name, value); return this; }
    public Intent putExtra(String name, char[] value) { write().putCharArray(name, value); return this; }
    public Intent putExtra(String name, int[] value) { write().putIntArray(name, value); return this; }
    public Intent putExtra(String name, long[] value) { write().putLongArray(name, value); return this; }
    public Intent putExtra(String name, float[] value) { write().putFloatArray(name, value); return this; }
    public Intent putExtra(String name, double[] value) { write().putDoubleArray(name, value); return this; }
    public Intent putExtra(String name, String[] value) { write().putStringArray(name, value); return this; }
    public Intent putExtra(String name, CharSequence[] value) { write().putCharSequenceArray(name, value); return this; }
    public Intent putExtra(String name, Bundle value) { write().putBundle(name, value); return this; }
    public Intent putParcelableArrayListExtra(String name, ArrayList<? extends Parcelable> value) { write().putParcelableArrayList(name, value); return this; }
    public Intent putIntegerArrayListExtra(String name, ArrayList<Integer> value) { write().putIntegerArrayList(name, value); return this; }
    public Intent putStringArrayListExtra(String name, ArrayList<String> value) { write().putStringArrayList(name, value); return this; }
    public Intent putCharSequenceArrayListExtra(String name, ArrayList<CharSequence> value) { write().putCharSequenceArrayList(name, value); return this; }

    public Intent putExtras(Intent other) {
        if (other.extras != null) write().putAll(other.extras);
        return this;
    }

    public Intent putExtras(Bundle other) {
        write().putAll(other);
        return this;
    }

    public Intent replaceExtras(Intent other) { return replaceExtras(other.extras); }

    public Intent replaceExtras(Bundle other) {
        extras = other == null ? null : new Bundle(other);
        return this;
    }

    public void removeExtra(String name) {
        if (extras == null) return;
        extras.remove(name);
        if (extras.isEmpty()) extras = null;
    }

    /** Takes from another intent what is missing here, or what the flags allow to replace. Returns what was taken. */
    public int fillIn(Intent other, int flags) {
        int out = 0;
        if (other.action != null && (action == null || (flags & FILL_IN_ACTION) != 0)) {
            action = other.action;
            out |= FILL_IN_ACTION;
        }
        if ((other.data != null || other.type != null) && (data == null && type == null || (flags & FILL_IN_DATA) != 0)) {
            data = other.data;
            type = other.type;
            out |= FILL_IN_DATA;
        }
        if (other.identifier != null && (identifier == null || (flags & FILL_IN_IDENTIFIER) != 0)) {
            identifier = other.identifier;
            out |= FILL_IN_IDENTIFIER;
        }
        if (other.categories != null && (categories == null || (flags & FILL_IN_CATEGORIES) != 0)) {
            categories = new LinkedHashSet<>(other.categories);
            out |= FILL_IN_CATEGORIES;
        }
        if (other.pack != null && selector == null && (pack == null || (flags & FILL_IN_PACKAGE) != 0)) {
            pack = other.pack;
            out |= FILL_IN_PACKAGE;
        }
        if (other.selector != null && (flags & FILL_IN_SELECTOR) != 0 && pack == null) {
            selector = new Intent(other.selector);
            out |= FILL_IN_SELECTOR;
        }
        if (other.clip != null && (clip == null || (flags & FILL_IN_CLIP_DATA) != 0)) {
            clip = other.clip;
            out |= FILL_IN_CLIP_DATA;
        }
        if (other.component != null && (flags & FILL_IN_COMPONENT) != 0) {
            component = other.component;
            out |= FILL_IN_COMPONENT;
        }
        if (other.bounds != null && (bounds == null || (flags & FILL_IN_SOURCE_BOUNDS) != 0)) {
            bounds = new Rect(other.bounds);
            out |= FILL_IN_SOURCE_BOUNDS;
        }
        this.flags |= other.flags;
        if (other.extras != null) {
            Bundle both = new Bundle(other.extras);
            if (extras != null) both.putAll(extras);
            extras = both;
        }
        return out;
    }

    public boolean filterEquals(Intent other) {
        return other != null && Objects.equals(action, other.action) && Objects.equals(data, other.data) && Objects.equals(type, other.type)
            && Objects.equals(identifier, other.identifier) && Objects.equals(pack, other.pack) && Objects.equals(component, other.component)
            && Objects.equals(categories, other.categories);
    }

    public int filterHashCode() { return Objects.hash(action, data, type, identifier, pack, component, categories); }

    public String toString() {
        StringBuilder out = new StringBuilder("Intent {");
        if (action != null) out.append(" act=").append(action);
        if (categories != null) out.append(" cat=").append(categories);
        if (data != null) out.append(" dat=").append(data);
        if (type != null) out.append(" typ=").append(type);
        if (flags != 0) out.append(" flg=0x").append(Integer.toHexString(flags));
        if (pack != null) out.append(" pkg=").append(pack);
        if (component != null) out.append(" cmp=").append(component.flattenToShortString());
        if (clip != null) out.append(" clip=").append(clip);
        if (extras != null) out.append(" (has extras)");
        return out.append(" }").toString();
    }

    public String toURI() { return toUri(0); }

    public String toUri(int flags) {
        StringBuilder out = new StringBuilder();
        String scheme = null;
        if (data != null) {
            String text = data.toString();
            if ((flags & URI_INTENT_SCHEME) != 0 && data.getScheme() != null) {
                scheme = data.getScheme();
                text = text.substring(scheme.length() + 1);
            }
            out.append((flags & URI_INTENT_SCHEME) != 0 ? "intent:" : "").append(text);
        } else if ((flags & URI_INTENT_SCHEME) != 0) {
            out.append("intent:");
        }
        out.append("#Intent;");
        parts(out, scheme);
        if (selector != null) {
            out.append("SEL;");
            selector.parts(out, selector.getScheme());
        }
        return out.append("end").toString();
    }

    private static void part(StringBuilder out, String name, String value) { if (value != null) out.append(name).append('=').append(Uri.encode(value, "/")).append(';'); }

    private void parts(StringBuilder out, String scheme) {
        part(out, "scheme", scheme);
        part(out, "action", action);
        if (categories != null) for (String one : categories) part(out, "category", one);
        part(out, "type", type);
        part(out, "identifier", identifier);
        if (flags != 0) out.append("launchFlags=0x").append(Integer.toHexString(flags)).append(';');
        part(out, "package", pack);
        part(out, "component", component == null ? null : component.flattenToShortString());
        part(out, "sourceBounds", bounds == null ? null : bounds.flattenToString());
        if (extras == null) return;
        for (String key : extras.keySet()) {
            Object value = extras.get(key);
            char kind = value instanceof String ? 'S' : value instanceof Boolean ? 'B' : value instanceof Byte ? 'b' : value instanceof Character ? 'c'
                : value instanceof Double ? 'd' : value instanceof Float ? 'f' : value instanceof Integer ? 'i' : value instanceof Long ? 'l' : value instanceof Short ? 's' : 0;
            if (kind != 0) out.append(kind).append('.').append(Uri.encode(key)).append('=').append(Uri.encode(value.toString())).append(';');
        }
    }

    public static Intent getIntent(String uri) throws URISyntaxException { return parseUri(uri, 0); }

    public static Intent getIntentOld(String uri) throws URISyntaxException {
        if (uri.indexOf('#') >= 0 && uri.contains("#Intent;")) return parseUri(uri, 0);
        return new Intent(ACTION_VIEW, Uri.parse(uri));
    }

    public static Intent parseUri(String uri, int flags) throws URISyntaxException {
        int at = uri.lastIndexOf("#Intent;");
        boolean own = uri.startsWith("intent:");
        if ((flags & URI_INTENT_SCHEME) != 0 && !own) return new Intent(ACTION_VIEW, Uri.parse(uri));
        if (at < 0) return new Intent(ACTION_VIEW, Uri.parse(uri));
        Intent out = new Intent(ACTION_VIEW), now = out;
        String data = uri.substring(own ? 7 : 0, at), scheme = null;
        for (at += 8; !uri.startsWith("end", at); ) {
            int end = uri.indexOf(';', at);
            if (end < 0) throw new URISyntaxException(uri, "uri end not found", at);
            String part = uri.substring(at, end);
            at = end + 1;
            int mark = part.indexOf('=');
            String name = mark < 0 ? part : part.substring(0, mark), value = mark < 0 ? "" : Uri.decode(part.substring(mark + 1));
            if (name.equals("SEL")) {
                now = new Intent();
            } else if (name.equals("action")) {
                now.setAction(value);
            } else if (name.equals("category")) {
                now.addCategory(value);
            } else if (name.equals("type")) {
                now.type = value;
            } else if (name.equals("identifier")) {
                now.identifier = value;
            } else if (name.equals("launchFlags")) {
                now.flags = Integer.decode(value);
            } else if (name.equals("package")) {
                now.pack = value;
            } else if (name.equals("component")) {
                now.component = ComponentName.unflattenFromString(value);
            } else if (name.equals("scheme")) {
                if (now == out) scheme = value;
                else now.data = Uri.parse(value + ":");
            } else if (name.equals("sourceBounds")) {
                now.bounds = rect(value);
            } else if (name.length() > 2 && name.charAt(1) == '.') {
                String key = Uri.decode(name.substring(2));
                try {
                    switch (name.charAt(0)) {
                        case 'S': now.putExtra(key, value); break;
                        case 'B': now.putExtra(key, Boolean.parseBoolean(value)); break;
                        case 'b': now.putExtra(key, Byte.parseByte(value)); break;
                        case 'c': now.putExtra(key, value.charAt(0)); break;
                        case 'd': now.putExtra(key, Double.parseDouble(value)); break;
                        case 'f': now.putExtra(key, Float.parseFloat(value)); break;
                        case 'i': now.putExtra(key, Integer.parseInt(value)); break;
                        case 'l': now.putExtra(key, Long.parseLong(value)); break;
                        case 's': now.putExtra(key, Short.parseShort(value)); break;
                        default: throw new URISyntaxException(uri, "unknown EXTRA type", at);
                    }
                } catch (RuntimeException e) {
                    throw new URISyntaxException(uri, "bad value of " + key, at);
                }
            } else {
                throw new URISyntaxException(uri, "unknown Intent part " + name, at);
            }
        }
        if (now != out) out.selector = now;
        if (scheme != null) data = scheme + ":" + data;
        if (!data.isEmpty()) out.data = Uri.parse(data);
        return out;
    }

    private static final int[] TAG = {android.R.attr.action, android.R.attr.data, android.R.attr.mimeType, android.R.attr.targetPackage, android.R.attr.targetClass,
        android.R.attr.identifier}, NAME = {android.R.attr.name};

    /** Reads `<intent>` from XML. */
    public static Intent parseIntent(Resources resources, XmlPullParser parser, AttributeSet set) throws XmlPullParserException, IOException {
        Intent out = new Intent();
        TypedArray look = resources.obtainAttributes(set, TAG);
        out.setAction(look.getString(0));
        String data = look.getString(1);
        out.setDataAndType(data == null ? null : Uri.parse(data), look.getString(2));
        if (look.getString(3) != null && look.getString(4) != null) {
            out.setComponent(new ComponentName(look.getString(3), look.getString(4)));
        } else {
            out.setPackage(look.getString(3));
        }
        out.setIdentifier(look.getString(5));
        look.recycle();
        int depth = parser.getDepth();
        for (int type = parser.next(); type != XmlPullParser.END_DOCUMENT && (type != XmlPullParser.END_TAG || parser.getDepth() > depth); type = parser.next()) {
            if (type != XmlPullParser.START_TAG) continue;
            if (parser.getName().equals("categories")) {
                look = resources.obtainAttributes(set, NAME);
                if (look.getString(0) != null) out.addCategory(look.getString(0));
                look.recycle();
            } else if (parser.getName().equals("extra")) {
                resources.parseBundleExtra("extra", set, out.write());
            }
        }
        return out;
    }

    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeValue(new Intent(this)); }
    public void readFromParcel(Parcel in) { set((Intent) in.readValue(null)); }

    private static Rect rect(String text) {
        String[] parts = text.trim().split("\\s+");
        return parts.length != 4 ? null : new Rect(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2]), Integer.parseInt(parts[3]));
    }
}
