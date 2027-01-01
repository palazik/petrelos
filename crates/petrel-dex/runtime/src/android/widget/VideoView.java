// SPDX-License-Identifier: GPL-3.0-or-later
package android.widget;

import android.app.AlertDialog;
import android.content.Context;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;
import android.util.AttributeSet;
import android.util.Log;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import java.io.IOException;
import java.util.Map;

public class VideoView extends SurfaceView implements MediaController.MediaPlayerControl {
    private static final int ERROR = -1, IDLE = 0, PREPARING = 1, PREPARED = 2, PLAYING = 3, PAUSED = 4, COMPLETED = 5;

    private Uri uri;
    private Map<String, String> headers;
    private int state = IDLE, wanted = IDLE, width, height, buffered, seek, session;
    private SurfaceHolder surface;
    private MediaPlayer player;
    private MediaController controller;
    private AudioAttributes sound = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build();
    private MediaPlayer.OnPreparedListener onPrepared;
    private MediaPlayer.OnCompletionListener onCompletion;
    private MediaPlayer.OnErrorListener onError;
    private MediaPlayer.OnInfoListener onInfo;

    public VideoView(Context context) { this(context, null); }
    public VideoView(Context context, AttributeSet attrs) { this(context, attrs, 0); }
    public VideoView(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0); }

    public VideoView(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        getHolder().addCallback(new SurfaceHolder.Callback() {
            @Override public void surfaceCreated(SurfaceHolder holder) {
                surface = holder;
                open();
            }

            @Override public void surfaceChanged(SurfaceHolder holder, int format, int w, int h) {
                if (player == null || wanted != PLAYING || width != w || height != h) return;
                if (seek != 0) seekTo(seek);
                start();
            }

            @Override public void surfaceDestroyed(SurfaceHolder holder) {
                surface = null;
                if (controller != null) controller.hide();
                release(true);
            }
        });
        setFocusable(true);
        setFocusableInTouchMode(true);
        requestFocus();
    }

    /** As large as it can be with the shape of the film. */
    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int wide = getDefaultSize(width, widthMeasureSpec), high = getDefaultSize(height, heightMeasureSpec);
        if (width > 0 && height > 0) {
            boolean fixedWide = MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.EXACTLY, fixedHigh = MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.EXACTLY;
            int byWidth = (int) ((long) wide * height / width), byHeight = (int) ((long) high * width / height);
            if (fixedWide && fixedHigh) {
                if (byWidth > high) wide = byHeight;
                else high = byWidth;
            } else if (fixedWide) {
                high = MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.AT_MOST ? Math.min(byWidth, high) : byWidth;
            } else if (fixedHigh) {
                wide = MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.AT_MOST ? Math.min(byHeight, wide) : byHeight;
            } else {
                int mostWide = MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.AT_MOST ? MeasureSpec.getSize(widthMeasureSpec) : Integer.MAX_VALUE;
                int mostHigh = MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.AT_MOST ? MeasureSpec.getSize(heightMeasureSpec) : Integer.MAX_VALUE;
                float scale = Math.min(1, Math.min(mostWide / (float) width, mostHigh / (float) height));
                wide = (int) (width * scale);
                high = (int) (height * scale);
            }
        }
        setMeasuredDimension(wide, high);
    }

    public int resolveAdjustedSize(int desiredSize, int measureSpec) { return getDefaultSize(desiredSize, measureSpec); }
    public void setVideoPath(String path) { setVideoURI(Uri.parse(path)); }
    public void setVideoURI(Uri uri) { setVideoURI(uri, null); }

    public void setVideoURI(Uri uri, Map<String, String> headers) {
        this.uri = uri;
        this.headers = headers;
        seek = 0;
        open();
        requestLayout();
        invalidate();
    }

    public void setAudioFocusRequest(int focusGain) {}

    public void setAudioAttributes(AudioAttributes attributes) {
        if (attributes == null) throw new IllegalArgumentException("Illegal null AudioAttributes");
        sound = attributes;
    }

    public void stopPlayback() { release(true); }

    private void release(boolean forgets) {
        if (player == null) return;
        player.reset();
        player.release();
        player = null;
        state = IDLE;
        if (forgets) wanted = IDLE;
    }

    private void open() {
        if (uri == null || surface == null) return;
        release(false);
        try {
            player = new MediaPlayer();
            if (session != 0) player.setAudioSessionId(session);
            else session = player.getAudioSessionId();
            player.setOnPreparedListener(this::prepared);
            player.setOnVideoSizeChangedListener((from, w, h) -> sized(from.getVideoWidth(), from.getVideoHeight()));
            player.setOnCompletionListener(from -> {
                state = wanted = COMPLETED;
                if (controller != null) controller.hide();
                if (onCompletion != null) onCompletion.onCompletion(player);
            });
            player.setOnErrorListener((from, what, extra) -> failed(what, extra));
            player.setOnInfoListener((from, what, extra) -> onInfo == null || onInfo.onInfo(from, what, extra));
            player.setOnBufferingUpdateListener((from, percent) -> buffered = percent);
            buffered = 0;
            player.setDataSource(getContext(), uri, headers);
            player.setDisplay(surface);
            player.setAudioAttributes(sound);
            player.setScreenOnWhilePlaying(true);
            player.prepareAsync();
            state = PREPARING;
            attach();
        } catch (IOException | IllegalArgumentException e) {
            Log.w("VideoView", "Unable to open content: " + uri, e);
            failed(MediaPlayer.MEDIA_ERROR_UNKNOWN, 0);
        }
    }

    private void prepared(MediaPlayer from) {
        state = PREPARED;
        if (onPrepared != null) onPrepared.onPrepared(from);
        if (controller != null) controller.setEnabled(true);
        sized(from.getVideoWidth(), from.getVideoHeight());
        if (seek != 0) seekTo(seek);
        if (wanted == PLAYING) {
            start();
            if (controller != null) controller.show();
        }
    }

    private void sized(int w, int h) {
        if (w == 0 || h == 0) return;
        width = w;
        height = h;
        getHolder().setFixedSize(w, h);
        requestLayout();
    }

    private boolean failed(int what, int extra) {
        state = wanted = ERROR;
        if (controller != null) controller.hide();
        if (onError != null && onError.onError(player, what, extra) || getWindowToken() == null) return true;
        new AlertDialog.Builder(getContext()).setMessage("Can't play this video.").setPositiveButton("OK", (dialog, which) -> {
            if (onCompletion != null) onCompletion.onCompletion(player);
        }).setCancelable(false).show();
        return true;
    }

    public void setMediaController(MediaController controller) {
        if (this.controller != null) this.controller.hide();
        this.controller = controller;
        attach();
    }

    private void attach() {
        if (player == null || controller == null) return;
        controller.setMediaPlayer(this);
        controller.setAnchorView(getParent() instanceof View ? (View) getParent() : this);
        controller.setEnabled(ready());
    }

    public void setOnPreparedListener(MediaPlayer.OnPreparedListener l) { onPrepared = l; }
    public void setOnCompletionListener(MediaPlayer.OnCompletionListener l) { onCompletion = l; }
    public void setOnErrorListener(MediaPlayer.OnErrorListener l) { onError = l; }
    public void setOnInfoListener(MediaPlayer.OnInfoListener l) { onInfo = l; }

    private boolean ready() { return player != null && state != ERROR && state != IDLE && state != PREPARING; }

    private void controls() {
        if (controller.isShowing()) controller.hide();
        else controller.show();
    }

    @Override public boolean onTouchEvent(MotionEvent ev) {
        if (ev.getAction() == MotionEvent.ACTION_DOWN && ready() && controller != null) controls();
        return super.onTouchEvent(ev);
    }

    @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
        boolean other = keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN
            || keyCode == KeyEvent.KEYCODE_VOLUME_MUTE || keyCode == KeyEvent.KEYCODE_MENU || keyCode == KeyEvent.KEYCODE_CALL || keyCode == KeyEvent.KEYCODE_ENDCALL;
        if (!other && ready() && controller != null) {
            boolean toggles = keyCode == KeyEvent.KEYCODE_HEADSETHOOK || keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE;
            if (toggles || keyCode == KeyEvent.KEYCODE_MEDIA_PLAY || keyCode == KeyEvent.KEYCODE_MEDIA_STOP || keyCode == KeyEvent.KEYCODE_MEDIA_PAUSE) {
                if (isPlaying() && keyCode != KeyEvent.KEYCODE_MEDIA_PLAY) {
                    pause();
                    controller.show();
                } else if (!isPlaying() && (toggles || keyCode == KeyEvent.KEYCODE_MEDIA_PLAY)) {
                    start();
                    controller.hide();
                }
                return true;
            }
            controls();
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override public void start() {
        if (ready()) {
            player.start();
            state = PLAYING;
        }
        wanted = PLAYING;
    }

    @Override public void pause() {
        if (ready() && player.isPlaying()) {
            player.pause();
            state = PAUSED;
        }
        wanted = PAUSED;
    }

    public void suspend() { release(false); }
    public void resume() { open(); }
    @Override public int getDuration() { return ready() ? player.getDuration() : -1; }
    @Override public int getCurrentPosition() { return ready() ? player.getCurrentPosition() : 0; }

    @Override public void seekTo(int msec) {
        if (ready()) player.seekTo(msec);
        seek = ready() ? 0 : msec;
    }

    @Override public boolean isPlaying() { return ready() && player.isPlaying(); }
    @Override public int getBufferPercentage() { return player != null ? buffered : 0; }
    @Override public boolean canPause() { return true; }
    @Override public boolean canSeekBackward() { return true; }
    @Override public boolean canSeekForward() { return true; }

    @Override public int getAudioSessionId() {
        if (session == 0) {
            MediaPlayer one = new MediaPlayer();
            session = one.getAudioSessionId();
            one.release();
        }
        return session;
    }

    @Override public CharSequence getAccessibilityClassName() { return "android.widget.VideoView"; }
}
