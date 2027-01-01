// SPDX-License-Identifier: GPL-3.0-or-later
package android.media;

import android.os.Parcel;
import android.os.Parcelable;

public final class AudioAttributes implements Parcelable {
    public static final int CONTENT_TYPE_UNKNOWN = 0, CONTENT_TYPE_SPEECH = 1, CONTENT_TYPE_MUSIC = 2,
        CONTENT_TYPE_MOVIE = 3, CONTENT_TYPE_SONIFICATION = 4, CONTENT_TYPE_ULTRASOUND = 1997, USAGE_UNKNOWN = 0,
        USAGE_MEDIA = 1, USAGE_VOICE_COMMUNICATION = 2, USAGE_VOICE_COMMUNICATION_SIGNALLING = 3, USAGE_ALARM = 4,
        USAGE_NOTIFICATION = 5, USAGE_NOTIFICATION_RINGTONE = 6, USAGE_NOTIFICATION_COMMUNICATION_REQUEST = 7,
        USAGE_NOTIFICATION_COMMUNICATION_INSTANT = 8, USAGE_NOTIFICATION_COMMUNICATION_DELAYED = 9,
        USAGE_NOTIFICATION_EVENT = 10, USAGE_ASSISTANCE_ACCESSIBILITY = 11, USAGE_ASSISTANCE_NAVIGATION_GUIDANCE = 12,
        USAGE_ASSISTANCE_SONIFICATION = 13, USAGE_GAME = 14, USAGE_VIRTUAL_SOURCE = 15, USAGE_ASSISTANT = 16,
        USAGE_CALL_ASSISTANT = 17, USAGE_EMERGENCY = 1000, USAGE_SAFETY = 1001, USAGE_VEHICLE_STATUS = 1002,
        USAGE_ANNOUNCEMENT = 1003, USAGE_SPEAKER_CLEANUP = 1004, FLAG_AUDIBILITY_ENFORCED = 1, FLAG_HW_AV_SYNC = 16,
        FLAG_HW_HOTWORD = 32, FLAG_LOW_LATENCY = 256, ALLOW_CAPTURE_BY_ALL = 1, ALLOW_CAPTURE_BY_SYSTEM = 2,
        ALLOW_CAPTURE_BY_NONE = 3;
    public static final Parcelable.Creator<AudioAttributes> CREATOR = new Parcelable.Creator<AudioAttributes>() {
        public AudioAttributes createFromParcel(Parcel in) { return new AudioAttributes(in.readInt(), in.readInt(), in.readInt()); }
        public AudioAttributes[] newArray(int size) { return new AudioAttributes[size]; }
    };

    public static class Builder {
        private int usage, content, flags;
        public Builder() {}
        public Builder(AudioAttributes from) { usage = from.usage; content = from.content; flags = from.flags; }
        public AudioAttributes build() { return new AudioAttributes(usage, content, flags); }
        public Builder setUsage(int usage) { this.usage = usage; return this; }
        public Builder setContentType(int type) { content = type; return this; }
        public Builder setFlags(int flags) { this.flags = flags; return this; }
        public Builder setAllowedCapturePolicy(int policy) { return this; }
        public Builder setHapticChannelsMuted(boolean on) { return this; }

        public Builder setLegacyStreamType(int type) {
            usage = type == AudioManager.STREAM_ALARM ? USAGE_ALARM : type == AudioManager.STREAM_RING ? USAGE_NOTIFICATION_RINGTONE : type == AudioManager.STREAM_NOTIFICATION ? USAGE_NOTIFICATION
                : type == AudioManager.STREAM_VOICE_CALL ? USAGE_VOICE_COMMUNICATION : type == AudioManager.STREAM_SYSTEM ? USAGE_ASSISTANCE_SONIFICATION : USAGE_MEDIA;
            return this;
        }
    }

    private final int usage, content, flags;
    AudioAttributes(int usage, int content, int flags) { this.usage = usage; this.content = content; this.flags = flags; }
    public int getUsage() { return usage; }
    public int getContentType() { return content; }
    public int getFlags() { return flags; }
    public int getAllowedCapturePolicy() { return 1; }

    public int getVolumeControlStream() {
        return usage == USAGE_ALARM ? AudioManager.STREAM_ALARM : usage == USAGE_NOTIFICATION_RINGTONE ? AudioManager.STREAM_RING : usage == USAGE_NOTIFICATION ? AudioManager.STREAM_NOTIFICATION
            : usage == USAGE_VOICE_COMMUNICATION ? AudioManager.STREAM_VOICE_CALL : usage == USAGE_ASSISTANCE_SONIFICATION ? AudioManager.STREAM_SYSTEM : AudioManager.STREAM_MUSIC;
    }

    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeInt(usage); out.writeInt(content); out.writeInt(this.flags); }
    public boolean equals(Object o) { return o instanceof AudioAttributes && ((AudioAttributes) o).usage == usage && ((AudioAttributes) o).content == content && ((AudioAttributes) o).flags == flags; }
    public int hashCode() { return (usage * 31 + content) * 31 + flags; }
}
