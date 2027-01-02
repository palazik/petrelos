// SPDX-License-Identifier: GPL-3.0-or-later
package android.media;

import android.app.PendingIntent;
import android.graphics.Bitmap;
import android.os.Looper;

/** For controls outside of an app, like those of a headset or a locked screen. There are none here, so nobody reads it. */
public class RemoteControlClient {
    public static final int PLAYSTATE_STOPPED = 1, PLAYSTATE_PAUSED = 2, PLAYSTATE_PLAYING = 3,
        PLAYSTATE_FAST_FORWARDING = 4, PLAYSTATE_REWINDING = 5, PLAYSTATE_SKIPPING_FORWARDS = 6,
        PLAYSTATE_SKIPPING_BACKWARDS = 7, PLAYSTATE_BUFFERING = 8, PLAYSTATE_ERROR = 9, PLAYSTATE_NONE = 0,
        FLAG_KEY_MEDIA_PREVIOUS = 1, FLAG_KEY_MEDIA_REWIND = 2, FLAG_KEY_MEDIA_PLAY = 4, FLAG_KEY_MEDIA_PLAY_PAUSE = 8,
        FLAG_KEY_MEDIA_PAUSE = 16, FLAG_KEY_MEDIA_STOP = 32, FLAG_KEY_MEDIA_FAST_FORWARD = 64, FLAG_KEY_MEDIA_NEXT = 128,
        FLAG_KEY_MEDIA_POSITION_UPDATE = 256, FLAG_KEY_MEDIA_RATING = 512, FLAGS_KEY_MEDIA_NONE = 0,
        FLAG_INFORMATION_REQUEST_METADATA = 1, FLAG_INFORMATION_REQUEST_KEY_MEDIA = 2,
        FLAG_INFORMATION_REQUEST_PLAYSTATE = 4, FLAG_INFORMATION_REQUEST_ALBUM_ART = 8;

    public interface OnGetPlaybackPositionListener { long onGetPlaybackPosition(); }
    public interface OnMetadataUpdateListener { void onMetadataUpdate(int key, Object value); }
    public interface OnPlaybackPositionUpdateListener { void onPlaybackPositionUpdate(long at); }

    public class MetadataEditor extends MediaMetadataEditor {
        public static final int BITMAP_KEY_ARTWORK = 100;
        MetadataEditor() {}
        public synchronized MetadataEditor putString(int key, String value) { super.putString(key, value); return this; }
        public synchronized MetadataEditor putLong(int key, long value) { super.putLong(key, value); return this; }
        public synchronized MetadataEditor putBitmap(int key, Bitmap value) { super.putBitmap(key, value); return this; }
        public synchronized MetadataEditor putObject(int key, Object value) { super.putObject(key, value); return this; }
        public synchronized void clear() { super.clear(); }
        public synchronized void apply() { open(); applied = true; now = this; }
    }

    /** A new editor begins with what was there, if it is asked to. */
    private MetadataEditor now;
    public RemoteControlClient(PendingIntent intent) {}
    public RemoteControlClient(PendingIntent intent, Looper looper) {}
    public MetadataEditor editMetadata(boolean fresh) { MetadataEditor out = new MetadataEditor(); if (!fresh && now != null) out.take(now); return out; }
    public void setOnGetPlaybackPositionListener(OnGetPlaybackPositionListener one) {}
    public void setPlaybackPositionUpdateListener(OnPlaybackPositionUpdateListener one) {}
    public void setMetadataUpdateListener(OnMetadataUpdateListener one) {}
    public void setPlaybackState(int state) {}
    public void setPlaybackState(int state, long at, float speed) {}
    public void setTransportControlFlags(int flags) {}
}
