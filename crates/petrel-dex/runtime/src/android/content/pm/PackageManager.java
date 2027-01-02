// SPDX-License-Identifier: GPL-3.0-or-later
package android.content.pm;

import android.content.ComponentName;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Resources;
import android.content.res.XmlResourceParser;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.UserHandle;
import java.util.List;

/** What is installed. An app here only sees itself: `petrel.Packages` is the real one. */
public abstract class PackageManager {
    public static final int GET_ACTIVITIES = 1, GET_RECEIVERS = 2, GET_SERVICES = 4, GET_PROVIDERS = 8,
        GET_INSTRUMENTATION = 16, GET_INTENT_FILTERS = 32, GET_SIGNATURES = 64, GET_RESOLVED_FILTER = 64,
        GET_META_DATA = 128, GET_GIDS = 256, GET_DISABLED_COMPONENTS = 512, MATCH_DISABLED_COMPONENTS = 512,
        GET_SHARED_LIBRARY_FILES = 1024, GET_URI_PERMISSION_PATTERNS = 2048, GET_PERMISSIONS = 4096,
        GET_UNINSTALLED_PACKAGES = 8192, MATCH_UNINSTALLED_PACKAGES = 8192, GET_CONFIGURATIONS = 16384,
        GET_DISABLED_UNTIL_USED_COMPONENTS = 32768, MATCH_DISABLED_UNTIL_USED_COMPONENTS = 32768,
        MATCH_DEFAULT_ONLY = 65536, MATCH_ALL = 131072, MATCH_DIRECT_BOOT_UNAWARE = 262144,
        MATCH_DIRECT_BOOT_AWARE = 524288, MATCH_SYSTEM_ONLY = 1048576, GET_SIGNING_CERTIFICATES = 134217728,
        MATCH_DIRECT_BOOT_AUTO = 268435456, MATCH_APEX = 1073741824, GET_ATTRIBUTIONS = -2147483648,
        PERMISSION_GRANTED = 0, PERMISSION_DENIED = -1, SIGNATURE_MATCH = 0, SIGNATURE_NEITHER_SIGNED = 1,
        SIGNATURE_FIRST_NOT_SIGNED = -1, SIGNATURE_SECOND_NOT_SIGNED = -2, SIGNATURE_NO_MATCH = -3,
        SIGNATURE_UNKNOWN_PACKAGE = -4, COMPONENT_ENABLED_STATE_DEFAULT = 0, COMPONENT_ENABLED_STATE_ENABLED = 1,
        COMPONENT_ENABLED_STATE_DISABLED = 2, COMPONENT_ENABLED_STATE_DISABLED_USER = 3,
        COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED = 4, DONT_KILL_APP = 1, INSTALL_REASON_UNKNOWN = 0,
        INSTALL_REASON_POLICY = 1, INSTALL_REASON_DEVICE_RESTORE = 2, INSTALL_REASON_DEVICE_SETUP = 3,
        INSTALL_REASON_USER = 4, INSTALL_REASON_ROLLBACK = 5, INSTALL_SCENARIO_DEFAULT = 0, INSTALL_SCENARIO_FAST = 1,
        INSTALL_SCENARIO_BULK = 2, INSTALL_SCENARIO_BULK_SECONDARY = 3, VERSION_CODE_HIGHEST = -1,
        CERT_INPUT_RAW_X509 = 0, CERT_INPUT_SHA256 = 1;
    public static final long GET_ATTRIBUTIONS_LONG = 2147483648L, MAXIMUM_VERIFICATION_TIMEOUT = 3600000L;
    public static final String FEATURE_AUDIO_LOW_LATENCY = "android.hardware.audio.low_latency",
        FEATURE_AUDIO_OUTPUT = "android.hardware.audio.output", FEATURE_AUDIO_PRO = "android.hardware.audio.pro",
        FEATURE_AUDIO_SPATIAL_HEADTRACKING_LOW_LATENCY = "android.hardware.audio.spatial.headtracking.low_latency",
        FEATURE_BLUETOOTH = "android.hardware.bluetooth", FEATURE_BLUETOOTH_LE = "android.hardware.bluetooth_le",
        FEATURE_BLUETOOTH_LE_CHANNEL_SOUNDING = "android.hardware.bluetooth_le.channel_sounding",
        FEATURE_CAMERA = "android.hardware.camera", FEATURE_CAMERA_AUTOFOCUS = "android.hardware.camera.autofocus",
        FEATURE_CAMERA_ANY = "android.hardware.camera.any", FEATURE_CAMERA_EXTERNAL = "android.hardware.camera.external",
        FEATURE_CAMERA_FLASH = "android.hardware.camera.flash", FEATURE_CAMERA_FRONT = "android.hardware.camera.front",
        FEATURE_CAMERA_LEVEL_FULL = "android.hardware.camera.level.full",
        FEATURE_CAMERA_CAPABILITY_MANUAL_SENSOR = "android.hardware.camera.capability.manual_sensor",
        FEATURE_CAMERA_CAPABILITY_MANUAL_POST_PROCESSING = "android.hardware.camera.capability.manual_post_processing",
        FEATURE_CAMERA_CAPABILITY_RAW = "android.hardware.camera.capability.raw",
        FEATURE_CAMERA_AR = "android.hardware.camera.ar",
        FEATURE_CAMERA_CONCURRENT = "android.hardware.camera.concurrent",
        FEATURE_CONSUMER_IR = "android.hardware.consumerir", FEATURE_CONTEXT_HUB = "android.hardware.context_hub",
        FEATURE_CTS = "android.software.cts", FEATURE_CAR_TEMPLATES_HOST = "android.software.car.templates_host",
        FEATURE_CAR_TEMPLATES_HOST_MEDIA = "android.software.car.templates_host.media",
        FEATURE_CAR_SPLITSCREEN_MULTITASKING = "android.software.car.splitscreen_multitasking",
        FEATURE_CAR_DISPLAY_COMPATIBILITY = "android.software.car.display_compatibility",
        FEATURE_IDENTITY_CREDENTIAL_HARDWARE = "android.hardware.identity_credential",
        FEATURE_IDENTITY_CREDENTIAL_HARDWARE_DIRECT_ACCESS = "android.hardware.identity_credential_direct_access",
        FEATURE_LOCATION = "android.hardware.location", FEATURE_LOCATION_GPS = "android.hardware.location.gps",
        FEATURE_LOCATION_NETWORK = "android.hardware.location.network", FEATURE_FELICA = "android.hardware.felica",
        FEATURE_RAM_LOW = "android.hardware.ram.low", FEATURE_RAM_NORMAL = "android.hardware.ram.normal",
        FEATURE_MICROPHONE = "android.hardware.microphone", FEATURE_NFC = "android.hardware.nfc",
        FEATURE_NFC_HCE = "android.hardware.nfc.hce", FEATURE_NFC_HOST_CARD_EMULATION = "android.hardware.nfc.hce",
        FEATURE_NFC_HOST_CARD_EMULATION_NFCF = "android.hardware.nfc.hcef",
        FEATURE_NFC_OFF_HOST_CARD_EMULATION_UICC = "android.hardware.nfc.uicc",
        FEATURE_NFC_OFF_HOST_CARD_EMULATION_ESE = "android.hardware.nfc.ese",
        FEATURE_NFC_CHARGING = "android.hardware.nfc.charging", FEATURE_NFC_BEAM = "android.sofware.nfc.beam",
        FEATURE_NFC_ANY = "android.hardware.nfc.any",
        FEATURE_SDK_SANDBOX_WORK_PROFILE_INSTALL = "android.software.sdksandbox.sdk_install_work_profile",
        FEATURE_SE_OMAPI_UICC = "android.hardware.se.omapi.uicc", FEATURE_SE_OMAPI_ESE = "android.hardware.se.omapi.ese",
        FEATURE_SE_OMAPI_SD = "android.hardware.se.omapi.sd",
        FEATURE_SECURITY_MODEL_COMPATIBLE = "android.hardware.security.model.compatible",
        FEATURE_OPENGLES_EXTENSION_PACK = "android.hardware.opengles.aep",
        FEATURE_VIRTUALIZATION_FRAMEWORK = "android.software.virtualization_framework",
        FEATURE_VULKAN_HARDWARE_LEVEL = "android.hardware.vulkan.level",
        FEATURE_VULKAN_HARDWARE_COMPUTE = "android.hardware.vulkan.compute",
        FEATURE_VULKAN_HARDWARE_VERSION = "android.hardware.vulkan.version",
        FEATURE_VULKAN_DEQP_LEVEL = "android.software.vulkan.deqp.level",
        FEATURE_OPENGLES_DEQP_LEVEL = "android.software.opengles.deqp.level",
        FEATURE_BROADCAST_RADIO = "android.hardware.broadcastradio",
        FEATURE_SECURE_LOCK_SCREEN = "android.software.secure_lock_screen",
        FEATURE_SENSOR_ACCELEROMETER = "android.hardware.sensor.accelerometer",
        FEATURE_SENSOR_BAROMETER = "android.hardware.sensor.barometer",
        FEATURE_SENSOR_COMPASS = "android.hardware.sensor.compass",
        FEATURE_SENSOR_GYROSCOPE = "android.hardware.sensor.gyroscope",
        FEATURE_SENSOR_ACCELEROMETER_LIMITED_AXES = "android.hardware.sensor.accelerometer_limited_axes",
        FEATURE_SENSOR_GYROSCOPE_LIMITED_AXES = "android.hardware.sensor.gyroscope_limited_axes",
        FEATURE_SENSOR_ACCELEROMETER_LIMITED_AXES_UNCALIBRATED = "android.hardware.sensor.accelerometer_limited_axes_uncalibrated",
        FEATURE_SENSOR_GYROSCOPE_LIMITED_AXES_UNCALIBRATED = "android.hardware.sensor.gyroscope_limited_axes_uncalibrated",
        FEATURE_SENSOR_LIGHT = "android.hardware.sensor.light",
        FEATURE_SENSOR_PROXIMITY = "android.hardware.sensor.proximity",
        FEATURE_SENSOR_STEP_COUNTER = "android.hardware.sensor.stepcounter",
        FEATURE_SENSOR_STEP_DETECTOR = "android.hardware.sensor.stepdetector",
        FEATURE_SENSOR_HEART_RATE = "android.hardware.sensor.heartrate",
        FEATURE_SENSOR_HEART_RATE_ECG = "android.hardware.sensor.heartrate.ecg",
        FEATURE_SENSOR_RELATIVE_HUMIDITY = "android.hardware.sensor.relative_humidity",
        FEATURE_SENSOR_AMBIENT_TEMPERATURE = "android.hardware.sensor.ambient_temperature",
        FEATURE_SENSOR_HINGE_ANGLE = "android.hardware.sensor.hinge_angle",
        FEATURE_SENSOR_HEADING = "android.hardware.sensor.heading",
        FEATURE_SENSOR_DYNAMIC_HEAD_TRACKER = "android.hardware.sensor.dynamic.head_tracker",
        FEATURE_HIFI_SENSORS = "android.hardware.sensor.hifi_sensors",
        FEATURE_ASSIST_GESTURE = "android.hardware.sensor.assist", FEATURE_TELEPHONY = "android.hardware.telephony",
        FEATURE_TELEPHONY_CDMA = "android.hardware.telephony.cdma",
        FEATURE_TELEPHONY_GSM = "android.hardware.telephony.gsm",
        FEATURE_TELEPHONY_CARRIERLOCK = "android.hardware.telephony.carrierlock",
        FEATURE_TELEPHONY_EUICC = "android.hardware.telephony.euicc",
        FEATURE_TELEPHONY_EUICC_MEP = "android.hardware.telephony.euicc.mep",
        FEATURE_TELEPHONY_MBMS = "android.hardware.telephony.mbms",
        FEATURE_TELEPHONY_IMS = "android.hardware.telephony.ims",
        FEATURE_TELEPHONY_IMS_SINGLE_REGISTRATION = "android.hardware.telephony.ims.singlereg",
        FEATURE_TELECOM = "android.software.telecom", FEATURE_TELEPHONY_CALLING = "android.hardware.telephony.calling",
        FEATURE_TELEPHONY_DATA = "android.hardware.telephony.data",
        FEATURE_TELEPHONY_MESSAGING = "android.hardware.telephony.messaging",
        FEATURE_TELEPHONY_RADIO_ACCESS = "android.hardware.telephony.radio.access",
        FEATURE_TELEPHONY_SATELLITE = "android.hardware.telephony.satellite",
        FEATURE_TELEPHONY_SUBSCRIPTION = "android.hardware.telephony.subscription",
        FEATURE_THREAD_NETWORK = "android.hardware.thread_network", FEATURE_UWB = "android.hardware.uwb",
        FEATURE_USB_HOST = "android.hardware.usb.host", FEATURE_USB_ACCESSORY = "android.hardware.usb.accessory",
        FEATURE_SIP = "android.software.sip", FEATURE_SIP_VOIP = "android.software.sip.voip",
        FEATURE_CONNECTION_SERVICE = "android.software.connectionservice",
        FEATURE_TOUCHSCREEN = "android.hardware.touchscreen",
        FEATURE_TOUCHSCREEN_MULTITOUCH = "android.hardware.touchscreen.multitouch",
        FEATURE_TOUCHSCREEN_MULTITOUCH_DISTINCT = "android.hardware.touchscreen.multitouch.distinct",
        FEATURE_TOUCHSCREEN_MULTITOUCH_JAZZHAND = "android.hardware.touchscreen.multitouch.jazzhand",
        FEATURE_FAKETOUCH = "android.hardware.faketouch",
        FEATURE_FAKETOUCH_MULTITOUCH_DISTINCT = "android.hardware.faketouch.multitouch.distinct",
        FEATURE_FAKETOUCH_MULTITOUCH_JAZZHAND = "android.hardware.faketouch.multitouch.jazzhand",
        FEATURE_FINGERPRINT = "android.hardware.fingerprint", FEATURE_FACE = "android.hardware.biometrics.face",
        FEATURE_IRIS = "android.hardware.biometrics.iris", FEATURE_SCREEN_PORTRAIT = "android.hardware.screen.portrait",
        FEATURE_SCREEN_LANDSCAPE = "android.hardware.screen.landscape",
        FEATURE_LIVE_WALLPAPER = "android.software.live_wallpaper", FEATURE_APP_WIDGETS = "android.software.app_widgets",
        FEATURE_CANT_SAVE_STATE = "android.software.cant_save_state",
        FEATURE_GAME_SERVICE = "android.software.game_service",
        FEATURE_VOICE_RECOGNIZERS = "android.software.voice_recognizers",
        FEATURE_HOME_SCREEN = "android.software.home_screen", FEATURE_INPUT_METHODS = "android.software.input_methods",
        FEATURE_DEVICE_ADMIN = "android.software.device_admin", FEATURE_LEANBACK = "android.software.leanback",
        FEATURE_LEANBACK_ONLY = "android.software.leanback_only", FEATURE_LIVE_TV = "android.software.live_tv",
        FEATURE_WIFI = "android.hardware.wifi", FEATURE_WIFI_DIRECT = "android.hardware.wifi.direct",
        FEATURE_WIFI_AWARE = "android.hardware.wifi.aware", FEATURE_WIFI_PASSPOINT = "android.hardware.wifi.passpoint",
        FEATURE_WIFI_RTT = "android.hardware.wifi.rtt", FEATURE_LOWPAN = "android.hardware.lowpan",
        FEATURE_AUTOMOTIVE = "android.hardware.type.automotive", FEATURE_TELEVISION = "android.hardware.type.television",
        FEATURE_WATCH = "android.hardware.type.watch", FEATURE_EMBEDDED = "android.hardware.type.embedded",
        FEATURE_PC = "android.hardware.type.pc", FEATURE_XR_PERIPHERAL = "android.hardware.type.xr_peripheral",
        FEATURE_PRINTING = "android.software.print",
        FEATURE_COMPANION_DEVICE_SETUP = "android.software.companion_device_setup",
        FEATURE_BACKUP = "android.software.backup",
        FEATURE_FREEFORM_WINDOW_MANAGEMENT = "android.software.freeform_window_management",
        FEATURE_PICTURE_IN_PICTURE = "android.software.picture_in_picture",
        FEATURE_EXPANDED_PICTURE_IN_PICTURE = "android.software.expanded_picture_in_picture",
        FEATURE_ACTIVITIES_ON_SECONDARY_DISPLAYS = "android.software.activities_on_secondary_displays",
        FEATURE_MANAGED_USERS = "android.software.managed_users",
        FEATURE_MANAGED_PROFILES = "android.software.managed_users",
        FEATURE_VERIFIED_BOOT = "android.software.verified_boot",
        FEATURE_SECURELY_REMOVES_USERS = "android.software.securely_removes_users",
        FEATURE_FILE_BASED_ENCRYPTION = "android.software.file_based_encryption",
        FEATURE_ADOPTABLE_STORAGE = "android.software.adoptable_storage", FEATURE_WEBVIEW = "android.software.webview",
        FEATURE_ETHERNET = "android.hardware.ethernet", FEATURE_HDMI_CEC = "android.hardware.hdmi.cec",
        FEATURE_GAMEPAD = "android.hardware.gamepad", FEATURE_MIDI = "android.software.midi",
        FEATURE_VR_MODE = "android.software.vr.mode",
        FEATURE_VR_MODE_HIGH_PERFORMANCE = "android.hardware.vr.high_performance",
        FEATURE_AUTOFILL = "android.software.autofill", FEATURE_VR_HEADTRACKING = "android.hardware.vr.headtracking",
        FEATURE_HARDWARE_KEYSTORE = "android.hardware.hardware_keystore",
        FEATURE_STRONGBOX_KEYSTORE = "android.hardware.strongbox_keystore",
        FEATURE_SLICES_DISABLED = "android.software.slices_disabled",
        FEATURE_DEVICE_UNIQUE_ATTESTATION = "android.hardware.device_unique_attestation",
        FEATURE_DEVICE_ID_ATTESTATION = "android.software.device_id_attestation",
        FEATURE_IPSEC_TUNNELS = "android.software.ipsec_tunnels",
        FEATURE_IPSEC_TUNNEL_MIGRATION = "android.software.ipsec_tunnel_migration",
        FEATURE_CONTROLS = "android.software.controls", FEATURE_REBOOT_ESCROW = "android.hardware.reboot_escrow",
        FEATURE_INCREMENTAL_DELIVERY = "android.software.incremental_delivery",
        FEATURE_EROFS_LEGACY = "android.software.erofs_legacy", FEATURE_EROFS = "android.software.erofs",
        FEATURE_TUNER = "android.hardware.tv.tuner", FEATURE_APP_ENUMERATION = "android.software.app_enumeration",
        FEATURE_KEYSTORE_SINGLE_USE_KEY = "android.hardware.keystore.single_use_key",
        FEATURE_KEYSTORE_LIMITED_USE_KEY = "android.hardware.keystore.limited_use_key",
        FEATURE_KEYSTORE_APP_ATTEST_KEY = "android.hardware.keystore.app_attest_key",
        FEATURE_APP_COMPAT_OVERRIDES = "android.software.app_compat_overrides",
        FEATURE_COMMUNAL_MODE = "android.software.communal_mode",
        FEATURE_DREAM_OVERLAY = "android.software.dream_overlay",
        FEATURE_WINDOW_MAGNIFICATION = "android.software.window_magnification",
        FEATURE_CREDENTIALS = "android.software.credentials", FEATURE_DEVICE_LOCK = "android.software.device_lock",
        FEATURE_WALLET_LOCATION_BASED_SUGGESTIONS = "android.software.wallet_location_based_suggestions",
        FEATURE_ROTARY_ENCODER_LOW_RES = "android.hardware.rotaryencoder.lowres",
        FEATURE_CONTEXTUAL_SEARCH_HELPER = "android.software.contextualsearch",
        FEATURE_XR_INPUT_CONTROLLER = "android.hardware.xr.input.controller",
        FEATURE_XR_INPUT_HAND_TRACKING = "android.hardware.xr.input.hand_tracking",
        FEATURE_XR_INPUT_EYE_TRACKING = "android.hardware.xr.input.eye_tracking",
        FEATURE_XR_API_OPENXR = "android.software.xr.api.openxr",
        FEATURE_XR_API_SPATIAL = "android.software.xr.api.spatial";

    public static class NameNotFoundException extends android.util.AndroidException {
        public NameNotFoundException() {}

        public NameNotFoundException(String name) {
            super(name);
        }
    }

    public static final class PackageInfoFlags {
        private final long value;

        private PackageInfoFlags(long value) {
            this.value = value;
        }

        public static PackageInfoFlags of(long value) { return new PackageInfoFlags(value); }
        public long getValue() { return value; }
    }

    public static final class ApplicationInfoFlags {
        private final long value;

        private ApplicationInfoFlags(long value) {
            this.value = value;
        }

        public static ApplicationInfoFlags of(long value) { return new ApplicationInfoFlags(value); }
        public long getValue() { return value; }
    }

    public static final class ComponentInfoFlags {
        private final long value;

        private ComponentInfoFlags(long value) {
            this.value = value;
        }

        public static ComponentInfoFlags of(long value) { return new ComponentInfoFlags(value); }
        public long getValue() { return value; }
    }

    public static final class ResolveInfoFlags {
        private final long value;

        private ResolveInfoFlags(long value) {
            this.value = value;
        }

        public static ResolveInfoFlags of(long value) { return new ResolveInfoFlags(value); }
        public long getValue() { return value; }
    }

    public abstract PackageInfo getPackageInfo(String name, int flags) throws NameNotFoundException;
    public PackageInfo getPackageInfo(String name, PackageInfoFlags flags) throws NameNotFoundException { return getPackageInfo(name, (int) flags.value); }
    public PackageInfo getPackageInfo(VersionedPackage pack, int flags) throws NameNotFoundException { return getPackageInfo(pack.getPackageName(), flags); }
    public abstract ApplicationInfo getApplicationInfo(String name, int flags) throws NameNotFoundException;
    public ApplicationInfo getApplicationInfo(String name, ApplicationInfoFlags flags) throws NameNotFoundException { return getApplicationInfo(name, (int) flags.value); }
    public abstract ActivityInfo getActivityInfo(ComponentName name, int flags) throws NameNotFoundException;
    public ActivityInfo getActivityInfo(ComponentName name, ComponentInfoFlags flags) throws NameNotFoundException { return getActivityInfo(name, (int) flags.value); }
    public abstract ActivityInfo getReceiverInfo(ComponentName name, int flags) throws NameNotFoundException;
    public ActivityInfo getReceiverInfo(ComponentName name, ComponentInfoFlags flags) throws NameNotFoundException { return getReceiverInfo(name, (int) flags.value); }
    public abstract ServiceInfo getServiceInfo(ComponentName name, int flags) throws NameNotFoundException;
    public ServiceInfo getServiceInfo(ComponentName name, ComponentInfoFlags flags) throws NameNotFoundException { return getServiceInfo(name, (int) flags.value); }
    public abstract ProviderInfo getProviderInfo(ComponentName name, int flags) throws NameNotFoundException;
    public ProviderInfo getProviderInfo(ComponentName name, ComponentInfoFlags flags) throws NameNotFoundException { return getProviderInfo(name, (int) flags.value); }
    public abstract Intent getLaunchIntentForPackage(String name);
    public abstract Intent getLeanbackLaunchIntentForPackage(String name);
    public abstract int[] getPackageGids(String name) throws NameNotFoundException;
    public int[] getPackageGids(String name, int flags) throws NameNotFoundException { return getPackageGids(name); }
    public abstract int getPackageUid(String name, int flags) throws NameNotFoundException;
    public abstract String[] currentToCanonicalPackageNames(String[] names);
    public abstract String[] canonicalToCurrentPackageNames(String[] names);
    public abstract PermissionInfo getPermissionInfo(String name, int flags) throws NameNotFoundException;
    public abstract List<PermissionInfo> queryPermissionsByGroup(String group, int flags) throws NameNotFoundException;
    public abstract PermissionGroupInfo getPermissionGroupInfo(String name, int flags) throws NameNotFoundException;
    public abstract List<PermissionGroupInfo> getAllPermissionGroups(int flags);
    public abstract List<PackageInfo> getInstalledPackages(int flags);
    public List<PackageInfo> getInstalledPackages(PackageInfoFlags flags) { return getInstalledPackages((int) flags.value); }
    public abstract List<PackageInfo> getPackagesHoldingPermissions(String[] permissions, int flags);
    public abstract List<ApplicationInfo> getInstalledApplications(int flags);
    public List<ApplicationInfo> getInstalledApplications(ApplicationInfoFlags flags) { return getInstalledApplications((int) flags.value); }
    public abstract int checkPermission(String permission, String pack);
    public boolean isPermissionRevokedByPolicy(String permission, String pack) { return false; }
    public abstract boolean addPermission(PermissionInfo info);
    public abstract boolean addPermissionAsync(PermissionInfo info);
    public abstract void removePermission(String name);
    public abstract int checkSignatures(String a, String b);
    public abstract int checkSignatures(int a, int b);
    public boolean hasSigningCertificate(String pack, byte[] certificate, int type) { return false; }
    public boolean hasSigningCertificate(int uid, byte[] certificate, int type) { return false; }
    public abstract String[] getPackagesForUid(int uid);
    public abstract String getNameForUid(int uid);
    public boolean isInstantApp() { return false; }
    public boolean isInstantApp(String pack) { return false; }
    public int getInstantAppCookieMaxBytes() { return 16384; }
    public byte[] getInstantAppCookie() { return new byte[0]; }
    public void clearInstantAppCookie() {}
    public void updateInstantAppCookie(byte[] cookie) {}
    public abstract String[] getSystemSharedLibraryNames();
    public abstract FeatureInfo[] getSystemAvailableFeatures();
    public abstract boolean hasSystemFeature(String name);
    public boolean hasSystemFeature(String name, int version) { return version <= 0 && hasSystemFeature(name); }
    public abstract ResolveInfo resolveActivity(Intent intent, int flags);
    public ResolveInfo resolveActivity(Intent intent, ResolveInfoFlags flags) { return resolveActivity(intent, (int) flags.value); }
    public abstract List<ResolveInfo> queryIntentActivities(Intent intent, int flags);
    public List<ResolveInfo> queryIntentActivities(Intent intent, ResolveInfoFlags flags) { return queryIntentActivities(intent, (int) flags.value); }
    public abstract List<ResolveInfo> queryIntentActivityOptions(ComponentName caller, Intent[] specifics, Intent intent, int flags);
    public abstract List<ResolveInfo> queryBroadcastReceivers(Intent intent, int flags);
    public List<ResolveInfo> queryBroadcastReceivers(Intent intent, ResolveInfoFlags flags) { return queryBroadcastReceivers(intent, (int) flags.value); }
    public abstract ResolveInfo resolveService(Intent intent, int flags);
    public ResolveInfo resolveService(Intent intent, ResolveInfoFlags flags) { return resolveService(intent, (int) flags.value); }
    public abstract List<ResolveInfo> queryIntentServices(Intent intent, int flags);
    public List<ResolveInfo> queryIntentServices(Intent intent, ResolveInfoFlags flags) { return queryIntentServices(intent, (int) flags.value); }
    public abstract List<ResolveInfo> queryIntentContentProviders(Intent intent, int flags);
    public abstract ProviderInfo resolveContentProvider(String authority, int flags);
    public ProviderInfo resolveContentProvider(String authority, ComponentInfoFlags flags) { return resolveContentProvider(authority, (int) flags.value); }
    public abstract List<ProviderInfo> queryContentProviders(String process, int uid, int flags);
    public abstract InstrumentationInfo getInstrumentationInfo(ComponentName name, int flags) throws NameNotFoundException;
    public abstract List<InstrumentationInfo> queryInstrumentation(String pack, int flags);
    public abstract Drawable getDrawable(String pack, int id, ApplicationInfo info);
    public abstract Drawable getActivityIcon(ComponentName name) throws NameNotFoundException;
    public abstract Drawable getActivityIcon(Intent intent) throws NameNotFoundException;
    public abstract Drawable getActivityBanner(ComponentName name) throws NameNotFoundException;
    public abstract Drawable getActivityBanner(Intent intent) throws NameNotFoundException;
    public abstract Drawable getDefaultActivityIcon();
    public abstract Drawable getApplicationIcon(ApplicationInfo info);
    public abstract Drawable getApplicationIcon(String name) throws NameNotFoundException;
    public abstract Drawable getApplicationBanner(ApplicationInfo info);
    public abstract Drawable getApplicationBanner(String name) throws NameNotFoundException;
    public abstract Drawable getActivityLogo(ComponentName name) throws NameNotFoundException;
    public abstract Drawable getActivityLogo(Intent intent) throws NameNotFoundException;
    public abstract Drawable getApplicationLogo(ApplicationInfo info);
    public abstract Drawable getApplicationLogo(String name) throws NameNotFoundException;
    public abstract Drawable getUserBadgedIcon(Drawable icon, UserHandle user);
    public abstract Drawable getUserBadgedDrawableForDensity(Drawable drawable, UserHandle user, Rect place, int density);
    public abstract CharSequence getUserBadgedLabel(CharSequence label, UserHandle user);
    public abstract CharSequence getText(String pack, int id, ApplicationInfo info);
    public abstract XmlResourceParser getXml(String pack, int id, ApplicationInfo info);
    public abstract CharSequence getApplicationLabel(ApplicationInfo info);
    public abstract Resources getResourcesForActivity(ComponentName name) throws NameNotFoundException;
    public abstract Resources getResourcesForApplication(ApplicationInfo info) throws NameNotFoundException;
    public abstract Resources getResourcesForApplication(String name) throws NameNotFoundException;
    public PackageInfo getPackageArchiveInfo(String path, int flags) { return null; }
    public abstract void verifyPendingInstall(int id, int code);
    public abstract void extendVerificationTimeout(int id, int code, long millis);
    public abstract void setInstallerPackageName(String target, String installer);
    public abstract String getInstallerPackageName(String name);
    public InstallSourceInfo getInstallSourceInfo(String name) throws NameNotFoundException { return new InstallSourceInfo(); }
    public boolean canRequestPackageInstalls() { return false; }
    public boolean isPackageSuspended() { return false; }
    public boolean isDeviceUpgrading() { return false; }
    public boolean isSafeMode() { return false; }
    public CharSequence getBackgroundPermissionOptionLabel() { return "Allow all the time"; }
    public abstract void addPackageToPreferred(String name);
    public abstract void removePackageFromPreferred(String name);
    public abstract List<PackageInfo> getPreferredPackages(int flags);
    public abstract void addPreferredActivity(IntentFilter filter, int match, ComponentName[] set, ComponentName activity);
    public abstract void clearPackagePreferredActivities(String name);
    public abstract int getPreferredActivities(List<IntentFilter> filters, List<ComponentName> activities, String name);
    public abstract void setComponentEnabledSetting(ComponentName name, int state, int flags);
    public abstract int getComponentEnabledSetting(ComponentName name);
    public abstract void setApplicationEnabledSetting(String name, int state, int flags);
    public abstract int getApplicationEnabledSetting(String name);
    /** No permission is taken away here because an app was not used, so every app is spared. */
    public boolean isAutoRevokeWhitelisted() { return true; }
}
