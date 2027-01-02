// SPDX-License-Identifier: GPL-3.0-or-later
package android.media.session;

import android.app.PendingIntent;
import android.content.Context;
import android.media.AudioAttributes;
import android.media.MediaMetadata;
import android.media.Rating;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.ResultReceiver;
import android.view.KeyEvent;
import java.util.List;

public final class MediaController {
    public abstract static class Callback {
        public Callback() {}
        public void onSessionDestroyed() {}
        public void onSessionEvent(String event, Bundle extras) {}
        public void onPlaybackStateChanged(PlaybackState now) {}
        public void onMetadataChanged(MediaMetadata now) {}
        public void onQueueChanged(List<MediaSession.QueueItem> now) {}
        public void onQueueTitleChanged(CharSequence now) {}
        public void onExtrasChanged(Bundle now) {}
        public void onAudioInfoChanged(PlaybackInfo now) {}
    }

    public static final class PlaybackInfo {
        public static final int PLAYBACK_TYPE_LOCAL = 1, PLAYBACK_TYPE_REMOTE = 2;
        PlaybackInfo() {}
        public int getPlaybackType() { return PLAYBACK_TYPE_LOCAL; }
        public int getVolumeControl() { return 2; }
        public int getMaxVolume() { return 15; }
        public int getCurrentVolume() { return 7; }
        public AudioAttributes getAudioAttributes() { return new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build(); }
    }

    public final class TransportControls {
        TransportControls() {}
        private void tell(java.util.function.Consumer<MediaSession.Callback> what) { if (of.callback != null) new Handler(android.os.Looper.getMainLooper()).post(() -> { if (of.callback != null) what.accept(of.callback); }); }
        public void prepare() { tell(MediaSession.Callback::onPrepare); }
        public void play() { tell(MediaSession.Callback::onPlay); }
        public void pause() { tell(MediaSession.Callback::onPause); }
        public void stop() { tell(MediaSession.Callback::onStop); }
        public void fastForward() { tell(MediaSession.Callback::onFastForward); }
        public void rewind() { tell(MediaSession.Callback::onRewind); }
        public void skipToNext() { tell(MediaSession.Callback::onSkipToNext); }
        public void skipToPrevious() { tell(MediaSession.Callback::onSkipToPrevious); }
        public void seekTo(long at) { tell(one -> one.onSeekTo(at)); }
        public void setRating(Rating rating) { tell(one -> one.onSetRating(rating)); }
        public void playFromMediaId(String id, Bundle extras) { tell(one -> one.onPlayFromMediaId(id, extras)); }
        public void playFromSearch(String query, Bundle extras) { tell(one -> one.onPlayFromSearch(query, extras)); }
        public void playFromUri(Uri uri, Bundle extras) { tell(one -> one.onPlayFromUri(uri, extras)); }
        public void prepareFromMediaId(String id, Bundle extras) { tell(one -> one.onPrepareFromMediaId(id, extras)); }
        public void prepareFromSearch(String query, Bundle extras) { tell(one -> one.onPrepareFromSearch(query, extras)); }
        public void prepareFromUri(Uri uri, Bundle extras) { tell(one -> one.onPrepareFromUri(uri, extras)); }
        public void skipToQueueItem(long id) { tell(one -> one.onSkipToQueueItem(id)); }
        public void sendCustomAction(String action, Bundle extras) { tell(one -> one.onCustomAction(action, extras)); }
        public void sendCustomAction(PlaybackState.CustomAction action, Bundle extras) { sendCustomAction(action.getAction(), extras); }
    }

    private final MediaSession of;
    private final TransportControls controls = new TransportControls();
    public MediaController(Context context, MediaSession.Token token) { of = token.of; }
    public TransportControls getTransportControls() { return controls; }

    public boolean dispatchMediaButtonEvent(KeyEvent event) {
        if (event.getAction() != KeyEvent.ACTION_DOWN) return false;
        switch (event.getKeyCode()) {
            case KeyEvent.KEYCODE_MEDIA_PLAY: controls.play(); return true;
            case KeyEvent.KEYCODE_MEDIA_PAUSE: controls.pause(); return true;
            case KeyEvent.KEYCODE_MEDIA_NEXT: controls.skipToNext(); return true;
            case KeyEvent.KEYCODE_MEDIA_PREVIOUS: controls.skipToPrevious(); return true;
            case KeyEvent.KEYCODE_MEDIA_STOP: controls.stop(); return true;
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE: case KeyEvent.KEYCODE_HEADSETHOOK:
                if (of.state != null && of.state.getState() == PlaybackState.STATE_PLAYING) controls.pause();
                else controls.play();
                return true;
        }
        return false;
    }

    public PlaybackState getPlaybackState() { return of.state; }
    public MediaMetadata getMetadata() { return of.metadata; }
    public List<MediaSession.QueueItem> getQueue() { return of.queue; }
    public CharSequence getQueueTitle() { return of.queueTitle; }
    public Bundle getExtras() { return of.extras; }
    public int getRatingType() { return of.rating; }
    public long getFlags() { return of.flags; }
    public PlaybackInfo getPlaybackInfo() { return new PlaybackInfo(); }
    public PendingIntent getSessionActivity() { return of.activity; }
    public MediaSession.Token getSessionToken() { return of.token; }
    public void setVolumeTo(int value, int flags) {}
    public void adjustVolume(int way, int flags) {}
    public void registerCallback(Callback one) { of.watchers.add(one); }
    public void registerCallback(Callback one, Handler handler) { of.watchers.add(one); }
    public void unregisterCallback(Callback one) { of.watchers.remove(one); }
    public void sendCommand(String command, Bundle args, ResultReceiver back) { if (of.callback != null) of.callback.onCommand(command, args, back); }
    public String getPackageName() { return of.name; }
    public String getTag() { return of.tag; }
}
