// SPDX-License-Identifier: GPL-3.0-or-later
package android.content.pm;

import android.os.Parcel;
import android.os.Parcelable;

public class ServiceInfo extends ComponentInfo implements Parcelable {
    public static final int FLAG_STOP_WITH_TASK = 1, FLAG_ISOLATED_PROCESS = 2, FLAG_EXTERNAL_SERVICE = 4,
        FLAG_USE_APP_ZYGOTE = 8, FLAG_ALLOW_SHARED_ISOLATED_PROCESS = 16, FLAG_VISIBLE_TO_INSTANT_APP = 1048576,
        FLAG_SYSTEM_USER_ONLY = 536870912, FLAG_SINGLE_USER = 1073741824, FOREGROUND_SERVICE_TYPE_NONE = 0,
        FOREGROUND_SERVICE_TYPE_DATA_SYNC = 1, FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK = 2,
        FOREGROUND_SERVICE_TYPE_PHONE_CALL = 4, FOREGROUND_SERVICE_TYPE_LOCATION = 8,
        FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE = 16, FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION = 32,
        FOREGROUND_SERVICE_TYPE_CAMERA = 64, FOREGROUND_SERVICE_TYPE_MICROPHONE = 128,
        FOREGROUND_SERVICE_TYPE_HEALTH = 256, FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING = 512,
        FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED = 1024, FOREGROUND_SERVICE_TYPE_SHORT_SERVICE = 2048,
        FOREGROUND_SERVICE_TYPE_FILE_MANAGEMENT = 4096, FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING = 8192,
        FOREGROUND_SERVICE_TYPE_SPECIAL_USE = 1073741824, FOREGROUND_SERVICE_TYPES_MAX_INDEX = 30,
        FOREGROUND_SERVICE_TYPE_MANIFEST = -1;
    public static final Parcelable.Creator<ServiceInfo> CREATOR = new Parcelable.Creator<ServiceInfo>() {
        public ServiceInfo createFromParcel(Parcel in) { return (ServiceInfo) in.readValue(null); }
        public ServiceInfo[] newArray(int size) { return new ServiceInfo[size]; }
    };

    public String permission;
    public int flags;
    /** What the manifest says about its kind. */
    public int petrelType;

    public ServiceInfo() {}

    public ServiceInfo(ServiceInfo other) {
        super(other);
        permission = other.permission;
        flags = other.flags;
        petrelType = other.petrelType;
    }

    public int getForegroundServiceType() { return petrelType; }
    public void dump(android.util.Printer printer, String prefix) { printer.println(prefix + this); }
    public int describeContents() { return 0; }
    public String toString() { return "ServiceInfo{" + name + "}"; }
}
