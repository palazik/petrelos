// SPDX-License-Identifier: GPL-3.0-or-later
package android.media;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.view.Surface;
import android.view.SurfaceHolder;
import java.io.FileDescriptor;
import java.io.IOException;
import java.util.Map;

/** Plays sounds and films, once PetrelOS can. Until then getting ready fails, as it does for a file that cannot be played. */
public class MediaPlayer {
    public static final int VIDEO_SCALING_MODE_SCALE_TO_FIT = 1, VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING = 2,
        SEEK_PREVIOUS_SYNC = 0, SEEK_NEXT_SYNC = 1, SEEK_CLOSEST_SYNC = 2, SEEK_CLOSEST = 3, MEDIA_ERROR_UNKNOWN = 1,
        MEDIA_ERROR_SERVER_DIED = 100, MEDIA_ERROR_NOT_VALID_FOR_PROGRESSIVE_PLAYBACK = 200, MEDIA_ERROR_IO = -1004,
        MEDIA_ERROR_MALFORMED = -1007, MEDIA_ERROR_UNSUPPORTED = -1010, MEDIA_ERROR_TIMED_OUT = -110,
        MEDIA_ERROR_SYSTEM = -2147483648, MEDIA_INFO_UNKNOWN = 1, MEDIA_INFO_STARTED_AS_NEXT = 2,
        MEDIA_INFO_VIDEO_RENDERING_START = 3, MEDIA_INFO_VIDEO_TRACK_LAGGING = 700, MEDIA_INFO_BUFFERING_START = 701,
        MEDIA_INFO_BUFFERING_END = 702, MEDIA_INFO_NETWORK_BANDWIDTH = 703, MEDIA_INFO_BAD_INTERLEAVING = 800,
        MEDIA_INFO_NOT_SEEKABLE = 801, MEDIA_INFO_METADATA_UPDATE = 802, MEDIA_INFO_EXTERNAL_METADATA_UPDATE = 803,
        MEDIA_INFO_AUDIO_NOT_PLAYING = 804, MEDIA_INFO_VIDEO_NOT_PLAYING = 805, MEDIA_INFO_TIMED_TEXT_ERROR = 900,
        MEDIA_INFO_UNSUPPORTED_SUBTITLE = 901, MEDIA_INFO_SUBTITLE_TIMED_OUT = 902;
    public interface OnPreparedListener { void onPrepared(MediaPlayer player); }
    public interface OnCompletionListener { void onCompletion(MediaPlayer player); }
    public interface OnErrorListener { boolean onError(MediaPlayer player, int what, int extra); }
    public interface OnInfoListener { boolean onInfo(MediaPlayer player, int what, int extra); }
    public interface OnBufferingUpdateListener { void onBufferingUpdate(MediaPlayer player, int percent); }
    public interface OnSeekCompleteListener { void onSeekComplete(MediaPlayer player); }
    public interface OnVideoSizeChangedListener { void onVideoSizeChanged(MediaPlayer player, int width, int height); }

    private OnErrorListener errors;
    private OnCompletionListener completion;
    /** From `create`: it is ready, but what it plays cannot be heard, so it is over at once. */
    private boolean silent;

    private static MediaPlayer silent() {
        android.util.Log.w("MediaPlayer", "PetrelOS cannot play sound yet");
        MediaPlayer out = new MediaPlayer();
        out.silent = true;
        return out;
    }

    public MediaPlayer() {}
    public MediaPlayer(Context context) {}
    public static MediaPlayer create(Context context, int id) { return silent(); }
    public static MediaPlayer create(Context context, int id, AudioAttributes attributes, int session) { return silent(); }
    public static MediaPlayer create(Context context, Uri uri) { return silent(); }
    public static MediaPlayer create(Context context, Uri uri, SurfaceHolder holder) { return silent(); }
    public void setDataSource(String path) throws IOException {}
    public void setDataSource(FileDescriptor file) throws IOException {}
    public void setDataSource(FileDescriptor file, long from, long length) throws IOException {}
    public void setDataSource(AssetFileDescriptor file) throws IOException {}
    public void setDataSource(MediaDataSource source) {}
    public void setDataSource(Context context, Uri uri) throws IOException {}
    public void setDataSource(Context context, Uri uri, Map<String, String> headers) throws IOException {}
    public void prepare() throws IOException { if (!silent) throw new IOException("PetrelOS cannot play sound yet"); }

    public void prepareAsync() {
        new Handler(Looper.myLooper() == null ? Looper.getMainLooper() : Looper.myLooper()).post(() -> {
            if ((errors == null || !errors.onError(this, MEDIA_ERROR_UNKNOWN, MEDIA_ERROR_UNSUPPORTED)) && completion != null) completion.onCompletion(this);
        });
    }

    private static IllegalStateException early() { return new IllegalStateException("The player is not prepared"); }

    public void start() {
        if (!silent) throw early();
        new Handler(Looper.myLooper() == null ? Looper.getMainLooper() : Looper.myLooper()).post(() -> {
            if (completion != null) completion.onCompletion(this);
        });
    }

    public void stop() { if (!silent) throw early(); }
    public void pause() { if (!silent) throw early(); }
    public void seekTo(int at) { if (!silent) throw early(); }
    public void seekTo(long at, int mode) { if (!silent) throw early(); }
    public boolean isPlaying() { return false; }
    public int getCurrentPosition() { return 0; }
    public int getDuration() { return -1; }
    public int getVideoWidth() { return 0; }
    public int getVideoHeight() { return 0; }
    public void reset() {}
    public void release() { errors = null; completion = null; }
    public void setDisplay(SurfaceHolder holder) {}
    public void setSurface(Surface surface) {}
    public void setVolume(float left, float right) {}
    public void setLooping(boolean on) {}
    public boolean isLooping() { return false; }
    public void setAudioStreamType(int type) {}
    public void setAudioAttributes(AudioAttributes attributes) {}
    public void setAudioSessionId(int id) {}
    public int getAudioSessionId() { return 1; }
    public void setScreenOnWhilePlaying(boolean on) {}
    public void setWakeMode(Context context, int mode) {}
    public void setNextMediaPlayer(MediaPlayer next) {}
    public void setVideoScalingMode(int mode) {}
    public void setPlaybackParams(PlaybackParams params) {}
    public PlaybackParams getPlaybackParams() { return new PlaybackParams(); }
    public void setOnPreparedListener(OnPreparedListener one) {}
    public void setOnCompletionListener(OnCompletionListener one) { completion = one; }
    public void setOnErrorListener(OnErrorListener one) { errors = one; }
    public void setOnInfoListener(OnInfoListener one) {}
    public void setOnBufferingUpdateListener(OnBufferingUpdateListener one) {}
    public void setOnSeekCompleteListener(OnSeekCompleteListener one) {}
    public void setOnVideoSizeChangedListener(OnVideoSizeChangedListener one) {}
}
