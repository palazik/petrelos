// SPDX-License-Identifier: GPL-3.0-or-later
package android.media.session;

import android.os.Bundle;
import android.os.Parcel;
import android.os.Parcelable;
import android.os.SystemClock;
import java.util.ArrayList;
import java.util.List;

public final class PlaybackState implements Parcelable {
    public static final int STATE_NONE = 0, STATE_STOPPED = 1, STATE_PAUSED = 2, STATE_PLAYING = 3,
        STATE_FAST_FORWARDING = 4, STATE_REWINDING = 5, STATE_BUFFERING = 6, STATE_ERROR = 7, STATE_CONNECTING = 8,
        STATE_SKIPPING_TO_PREVIOUS = 9, STATE_SKIPPING_TO_NEXT = 10, STATE_SKIPPING_TO_QUEUE_ITEM = 11;
    public static final long ACTION_STOP = 1l, ACTION_PAUSE = 2l, ACTION_PLAY = 4l, ACTION_REWIND = 8l,
        ACTION_SKIP_TO_PREVIOUS = 16l, ACTION_SKIP_TO_NEXT = 32l, ACTION_FAST_FORWARD = 64l, ACTION_SET_RATING = 128l,
        ACTION_SEEK_TO = 256l, ACTION_PLAY_PAUSE = 512l, ACTION_PLAY_FROM_MEDIA_ID = 1024l, ACTION_PLAY_FROM_SEARCH = 2048l,
        ACTION_SKIP_TO_QUEUE_ITEM = 4096l, ACTION_PLAY_FROM_URI = 8192l, ACTION_PREPARE = 16384l,
        ACTION_PREPARE_FROM_MEDIA_ID = 32768l, ACTION_PREPARE_FROM_SEARCH = 65536l, ACTION_PREPARE_FROM_URI = 131072l,
        ACTION_SET_PLAYBACK_SPEED = 4194304l, PLAYBACK_POSITION_UNKNOWN = -1l;
    public static final Parcelable.Creator<PlaybackState> CREATOR = new Parcelable.Creator<PlaybackState>() {
        public PlaybackState createFromParcel(Parcel in) { return new Builder().setState(in.readInt(), in.readLong(), in.readFloat(), in.readLong()).setActions(in.readLong()).build(); }
        public PlaybackState[] newArray(int size) { return new PlaybackState[size]; }
    };

    public static final class CustomAction implements Parcelable {
        public static final Parcelable.Creator<CustomAction> CREATOR = new Parcelable.Creator<CustomAction>() {
            public CustomAction createFromParcel(Parcel in) { return new CustomAction(in.readString(), in.readString(), in.readInt(), in.readBundle()); }
            public CustomAction[] newArray(int size) { return new CustomAction[size]; }
        };

        public static final class Builder {
            private final String action;
            private final CharSequence name;
            private final int icon;
            private Bundle extras;
            public Builder(String action, CharSequence name, int icon) { this.action = action; this.name = name; this.icon = icon; }
            public Builder setExtras(Bundle extras) { this.extras = extras; return this; }
            public CustomAction build() { return new CustomAction(action, name, icon, extras); }
        }

        private final String action;
        private final CharSequence name;
        private final int icon;
        private final Bundle extras;
        CustomAction(String action, CharSequence name, int icon, Bundle extras) { this.action = action; this.name = name; this.icon = icon; this.extras = extras; }
        public String getAction() { return action; }
        public CharSequence getName() { return name; }
        public int getIcon() { return icon; }
        public Bundle getExtras() { return extras; }
        public int describeContents() { return 0; }
        public void writeToParcel(Parcel out, int flags) { out.writeString(action); out.writeString(name.toString()); out.writeInt(icon); out.writeBundle(extras); }
    }

    public static final class Builder {
        private final PlaybackState out = new PlaybackState();
        public Builder() {}

        public Builder(PlaybackState from) {
            out.state = from.state;
            out.position = from.position;
            out.buffered = from.buffered;
            out.speed = from.speed;
            out.time = from.time;
            out.actions = from.actions;
            out.custom.addAll(from.custom);
            out.error = from.error;
            out.item = from.item;
            out.extras = from.extras;
        }

        public Builder setState(int state, long position, float speed, long time) { out.state = state; out.position = position; out.speed = speed; out.time = time; return this; }
        public Builder setState(int state, long position, float speed) { return setState(state, position, speed, SystemClock.elapsedRealtime()); }
        public Builder setActions(long actions) { out.actions = actions; return this; }
        public Builder addCustomAction(String action, String name, int icon) { return addCustomAction(new CustomAction(action, name, icon, null)); }
        public Builder addCustomAction(CustomAction action) { out.custom.add(action); return this; }
        public Builder setBufferedPosition(long at) { out.buffered = at; return this; }
        public Builder setActiveQueueItemId(long id) { out.item = id; return this; }
        public Builder setErrorMessage(CharSequence text) { out.error = text; return this; }
        public Builder setExtras(Bundle extras) { out.extras = extras; return this; }
        public PlaybackState build() { return new Builder(out).out; }
    }

    private int state;
    private long position, buffered, time, actions, item = -1;
    private float speed;
    private final List<CustomAction> custom = new ArrayList<>();
    private CharSequence error;
    private Bundle extras;
    private PlaybackState() {}
    public int getState() { return state; }
    public long getPosition() { return position; }
    public long getBufferedPosition() { return buffered; }
    public float getPlaybackSpeed() { return speed; }
    public long getActions() { return actions; }
    public List<CustomAction> getCustomActions() { return custom; }
    public CharSequence getErrorMessage() { return error; }
    public long getLastPositionUpdateTime() { return time; }
    public long getActiveQueueItemId() { return item; }
    public Bundle getExtras() { return extras; }
    public boolean isActive() { return state >= STATE_PLAYING && state != STATE_ERROR; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel out, int flags) { out.writeInt(state); out.writeLong(position); out.writeFloat(speed); out.writeLong(time); out.writeLong(actions); }
}
