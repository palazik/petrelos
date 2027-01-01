// SPDX-License-Identifier: GPL-3.0-or-later
package android.media;

import android.app.PendingIntent;
import android.graphics.Bitmap;
import android.os.Looper;

public class RemoteControlClient {
    public static final int PLAYSTATE_STOPPED = 1, PLAYSTATE_PAUSED = 2, PLAYSTATE_PLAYING = 3,
        PLAYSTATE_FAST_FORWARDING = 4, PLAYSTATE_REWINDING = 5, PLAYSTATE_SKIPPING_FORWARDS = 6,
        PLAYSTATE_SKIPPING_BACKWARDS = 7, PLAYSTATE_BUFFERING = 8, PLAYSTATE_ERROR = 9, PLAYSTATE_NONE = 0,
        FLAG_KEY_MEDIA_PREVIOUS = 1, FLAG_KEY_MEDIA_REWIND = 2, FLAG_KEY_MEDIA_PLAY = 4, FLAG_KEY_MEDIA_PLAY_PAUSE = 8,
        FLAG_KEY_MEDIA_PAUSE = 16, FLAG_KEY_MEDIA_STOP = 32, FLAG_KEY_MEDIA_FAST_FORWARD = 64, FLAG_KEY_MEDIA_NEXT = 128,
        FLAG_KEY_MEDIA_POSITION_UPDATE = 256, FLAG_KEY_MEDIA_RATING = 512, FLAGS_KEY_MEDIA_NONE = 0,
        FLAG_INFORMATION_REQUEST_METADATA = 1, FLAG_INFORMATION_REQUEST_KEY_MEDIA = 2,
        FLAG_INFORMATION_REQUEST_PLAYSTATE = 4, FLAG_INFORMATION_REQUEST_ALBUM_ART = 8;
    public class MetadataEditor {
        public static final int BITMAP_KEY_ARTWORK = 100;
        public MetadataEditor putString(int key, String value) { return this; }
        public MetadataEditor putLong(int key, long value) { return this; }
        public MetadataEditor putBitmap(int key, Bitmap value) { return this; }
        public void clear() {}
        public void apply() {}
    }
    public RemoteControlClient(PendingIntent intent) {}
    public RemoteControlClient(PendingIntent intent, Looper looper) {}
    public MetadataEditor editMetadata(boolean fresh) { return new MetadataEditor(); }
    public void setPlaybackState(int state) {}
    public void setPlaybackState(int state, long at, float speed) {}
    public void setTransportControlFlags(int flags) {}
}
