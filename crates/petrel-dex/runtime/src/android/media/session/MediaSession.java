// SPDX-License-Identifier: GPL-3.0-or-later
package android.media.session;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.MediaDescription;
import android.media.MediaMetadata;
import android.media.Rating;
import android.media.VolumeProvider;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Parcel;
import android.os.Parcelable;
import android.os.ResultReceiver;
import java.util.ArrayList;
import java.util.List;

/** What an app plays, for those who show it and have buttons for it. It is only known inside of the app. */
public final class MediaSession {
    public static final int FLAG_HANDLES_MEDIA_BUTTONS = 1, FLAG_HANDLES_TRANSPORT_CONTROLS = 2;

    public static final class Token implements Parcelable {
        public static final Parcelable.Creator<Token> CREATOR = new Parcelable.Creator<Token>() {
            public Token createFromParcel(Parcel in) { return ALL.get(in.readInt()).token; }
            public Token[] newArray(int size) { return new Token[size]; }
        };
        final MediaSession of;
        Token(MediaSession of) { this.of = of; }
        public int describeContents() { return 0; }
        public void writeToParcel(Parcel out, int flags) { out.writeInt(ALL.indexOf(of)); }
    }

    public static final class QueueItem implements Parcelable {
        public static final int UNKNOWN_ID = -1;
        public static final Parcelable.Creator<QueueItem> CREATOR = new Parcelable.Creator<QueueItem>() {
            public QueueItem createFromParcel(Parcel in) { return new QueueItem(MediaDescription.CREATOR.createFromParcel(in), in.readLong()); }
            public QueueItem[] newArray(int size) { return new QueueItem[size]; }
        };
        private final MediaDescription description;
        private final long id;
        public QueueItem(MediaDescription description, long id) { this.description = description; this.id = id; }
        public MediaDescription getDescription() { return description; }
        public long getQueueId() { return id; }
        public int describeContents() { return 0; }
        public void writeToParcel(Parcel out, int flags) { description.writeToParcel(out, flags); out.writeLong(id); }
    }

    public abstract static class Callback {
        public Callback() {}
        public void onCommand(String a, android.os.Bundle b, android.os.ResultReceiver c) {}
        public boolean onMediaButtonEvent(android.content.Intent a) { return false; }
        public void onPrepare() {}
        public void onPrepareFromMediaId(String a, android.os.Bundle b) {}
        public void onPrepareFromSearch(String a, android.os.Bundle b) {}
        public void onPrepareFromUri(android.net.Uri a, android.os.Bundle b) {}
        public void onPlay() {}
        public void onPlayFromSearch(String a, android.os.Bundle b) {}
        public void onPlayFromMediaId(String a, android.os.Bundle b) {}
        public void onPlayFromUri(android.net.Uri a, android.os.Bundle b) {}
        public void onSkipToQueueItem(long a) {}
        public void onPause() {}
        public void onSkipToNext() {}
        public void onSkipToPrevious() {}
        public void onFastForward() {}
        public void onRewind() {}
        public void onStop() {}
        public void onSeekTo(long a) {}
        public void onSetRating(android.media.Rating a) {}
        public void onSetPlaybackSpeed(float a) {}
        public void onCustomAction(String a, android.os.Bundle b) {}
    }

    private static final ArrayList<MediaSession> ALL = new ArrayList<>();
    final Token token = new Token(this);
    final ArrayList<MediaController.Callback> watchers = new ArrayList<>();
    final String name, tag;
    Callback callback;
    PlaybackState state;
    MediaMetadata metadata;
    List<QueueItem> queue;
    CharSequence queueTitle;
    Bundle extras;
    PendingIntent activity;
    int rating;
    long flags;
    private boolean active;

    public MediaSession(Context context, String tag) {
        this.tag = tag;
        name = context.getPackageName();
        ALL.add(this);
    }

    public MediaSession(Context context, String tag, Bundle info) { this(context, tag); }
    public void setCallback(Callback one) { callback = one; }
    public void setCallback(Callback one, Handler handler) { callback = one; }
    public void setSessionActivity(PendingIntent intent) { activity = intent; }
    public void setMediaButtonReceiver(PendingIntent intent) {}
    public void setFlags(int flags) { this.flags = flags; }
    public void setPlaybackToLocal(AudioAttributes attributes) {}
    public void setPlaybackToRemote(VolumeProvider volume) {}
    public void setActive(boolean on) { active = on; }
    public boolean isActive() { return active; }
    private MediaController.Callback[] watchers() { return watchers.toArray(new MediaController.Callback[0]); }
    public void sendSessionEvent(String event, Bundle extras) { for (MediaController.Callback one : watchers()) one.onSessionEvent(event, extras); }
    public void release() { active = false; for (MediaController.Callback one : watchers()) one.onSessionDestroyed(); }
    public Token getSessionToken() { return token; }
    public MediaController getController() { return new MediaController(null, token); }
    public void setPlaybackState(PlaybackState now) { state = now; for (MediaController.Callback one : watchers()) one.onPlaybackStateChanged(now); }
    public void setMetadata(MediaMetadata now) { metadata = now; for (MediaController.Callback one : watchers()) one.onMetadataChanged(now); }
    public void setQueue(List<QueueItem> now) { queue = now; for (MediaController.Callback one : watchers()) one.onQueueChanged(now); }
    public void setQueueTitle(CharSequence now) { queueTitle = now; for (MediaController.Callback one : watchers()) one.onQueueTitleChanged(now); }
    public void setRatingType(int type) { rating = type; }
    public void setExtras(Bundle now) { extras = now; for (MediaController.Callback one : watchers()) one.onExtrasChanged(now); }
}
