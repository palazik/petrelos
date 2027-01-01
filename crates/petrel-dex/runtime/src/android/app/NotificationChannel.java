// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

import android.media.AudioAttributes;
import android.net.Uri;
import android.os.Parcel;
import android.os.Parcelable;

public final class NotificationChannel implements Parcelable {
    public static final String DEFAULT_CHANNEL_ID = "miscellaneous";
    public static final Parcelable.Creator<NotificationChannel> CREATOR = new Parcelable.Creator<NotificationChannel>() {
        public NotificationChannel createFromParcel(Parcel in) { return (NotificationChannel) in.readValue(null); }
        public NotificationChannel[] newArray(int size) { return new NotificationChannel[size]; }
    };

    private final String id;
    private CharSequence name;
    private String description, group, parent, conversation;
    private int importance, lockscreen = -1000, light;
    private boolean lights, vibration, badge = true, bypass, bubbles;
    private long[] pattern;
    private Uri sound;
    private AudioAttributes attributes;

    public NotificationChannel(String id, CharSequence name, int importance) {
        this.id = id;
        this.name = name;
        this.importance = importance;
    }

    public String getId() { return id; }
    public CharSequence getName() { return name; }
    public void setName(CharSequence name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String text) { description = text; }
    public String getGroup() { return group; }
    public void setGroup(String id) { group = id; }
    public int getImportance() { return importance; }
    public void setImportance(int importance) { this.importance = importance; }
    public boolean hasUserSetImportance() { return false; }
    public boolean hasUserSetSound() { return false; }
    public int getLockscreenVisibility() { return lockscreen; }
    public void setLockscreenVisibility(int visibility) { lockscreen = visibility; }
    public boolean canShowBadge() { return badge; }
    public void setShowBadge(boolean on) { badge = on; }
    public boolean canBypassDnd() { return bypass; }
    public void setBypassDnd(boolean on) { bypass = on; }
    public boolean canBubble() { return bubbles; }
    public void setAllowBubbles(boolean on) { bubbles = on; }
    public boolean isBlockable() { return false; }
    public void setBlockable(boolean on) {}
    public boolean shouldShowLights() { return lights; }
    public void enableLights(boolean on) { lights = on; }
    public int getLightColor() { return light; }
    public void setLightColor(int color) { light = color; }
    public boolean shouldVibrate() { return vibration; }
    public void enableVibration(boolean on) { vibration = on; }
    public long[] getVibrationPattern() { return pattern; }

    public void setVibrationPattern(long[] pattern) {
        vibration = pattern != null && pattern.length > 0;
        this.pattern = pattern;
    }

    public Uri getSound() { return sound; }
    public AudioAttributes getAudioAttributes() { return attributes; }

    public void setSound(Uri sound, AudioAttributes attributes) {
        this.sound = sound;
        this.attributes = attributes;
    }

    public void setConversationId(String parent, String conversation) {
        this.parent = parent;
        this.conversation = conversation;
    }

    public String getParentChannelId() { return parent; }
    public String getConversationId() { return conversation; }
    public boolean isImportantConversation() { return false; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeValue(this); }
}
