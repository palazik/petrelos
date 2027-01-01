// SPDX-License-Identifier: GPL-3.0-or-later
package android.app;

import android.os.Parcel;
import android.os.Parcelable;
import java.util.ArrayList;
import java.util.List;

public final class NotificationChannelGroup implements Parcelable {
    public static final Parcelable.Creator<NotificationChannelGroup> CREATOR = new Parcelable.Creator<NotificationChannelGroup>() {
        public NotificationChannelGroup createFromParcel(Parcel in) { return (NotificationChannelGroup) in.readValue(null); }
        public NotificationChannelGroup[] newArray(int size) { return new NotificationChannelGroup[size]; }
    };

    private final String id;
    private final CharSequence name;
    private String description;

    public NotificationChannelGroup(String id, CharSequence name) {
        this.id = id;
        this.name = name;
    }

    public String getId() { return id; }
    public CharSequence getName() { return name; }
    public String getDescription() { return description; }
    public void setDescription(String text) { description = text; }
    public boolean isBlocked() { return false; }

    public List<NotificationChannel> getChannels() {
        ArrayList<NotificationChannel> out = new ArrayList<>();
        for (NotificationChannel one : NotificationManager.petrelGet().getNotificationChannels()) if (id.equals(one.getGroup())) out.add(one);
        return out;
    }

    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeValue(this); }
}
