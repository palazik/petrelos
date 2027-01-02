// SPDX-License-Identifier: GPL-3.0-or-later
package android.media;

import android.content.ComponentName;
import android.os.Handler;
import android.view.KeyEvent;

/** PetrelOS has no sound yet. Volumes can be set and are remembered while the app runs. */
public class AudioManager {
    public static final int STREAM_VOICE_CALL = 0, STREAM_SYSTEM = 1, STREAM_RING = 2, STREAM_MUSIC = 3, STREAM_ALARM = 4, STREAM_NOTIFICATION = 5, STREAM_DTMF = 8, STREAM_ACCESSIBILITY = 10,
        USE_DEFAULT_STREAM_TYPE = Integer.MIN_VALUE, ADJUST_RAISE = 1, ADJUST_LOWER = -1, ADJUST_SAME = 0, ADJUST_MUTE = -100, ADJUST_UNMUTE = 100, ADJUST_TOGGLE_MUTE = 101,
        FLAG_SHOW_UI = 1, FLAG_ALLOW_RINGER_MODES = 2, FLAG_PLAY_SOUND = 4, FLAG_REMOVE_SOUND_AND_VIBRATE = 8, FLAG_VIBRATE = 16, RINGER_MODE_SILENT = 0, RINGER_MODE_VIBRATE = 1, RINGER_MODE_NORMAL = 2,
        MODE_INVALID = -2, MODE_CURRENT = -1, MODE_NORMAL = 0, MODE_RINGTONE = 1, MODE_IN_CALL = 2, MODE_IN_COMMUNICATION = 3, FX_KEY_CLICK = 0, FX_FOCUS_NAVIGATION_UP = 1, FX_FOCUS_NAVIGATION_DOWN = 2,
        FX_FOCUS_NAVIGATION_LEFT = 3, FX_FOCUS_NAVIGATION_RIGHT = 4, FX_KEYPRESS_STANDARD = 5, FX_KEYPRESS_SPACEBAR = 6, FX_KEYPRESS_DELETE = 7, FX_KEYPRESS_RETURN = 8, FX_KEYPRESS_INVALID = 9,
        AUDIOFOCUS_NONE = 0, AUDIOFOCUS_GAIN = 1, AUDIOFOCUS_GAIN_TRANSIENT = 2, AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK = 3, AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE = 4, AUDIOFOCUS_LOSS = -1,
        AUDIOFOCUS_LOSS_TRANSIENT = -2, AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK = -3, AUDIOFOCUS_REQUEST_FAILED = 0, AUDIOFOCUS_REQUEST_GRANTED = 1, AUDIOFOCUS_REQUEST_DELAYED = 2,
        GET_DEVICES_INPUTS = 1, GET_DEVICES_OUTPUTS = 2, GET_DEVICES_ALL = 3, AUDIO_SESSION_ID_GENERATE = 0, SCO_AUDIO_STATE_ERROR = -1, SCO_AUDIO_STATE_DISCONNECTED = 0, SCO_AUDIO_STATE_CONNECTED = 1,
        SCO_AUDIO_STATE_CONNECTING = 2, ERROR = -1, ERROR_DEAD_OBJECT = -6;
    public static final String ACTION_AUDIO_BECOMING_NOISY = "android.media.AUDIO_BECOMING_NOISY", ACTION_HEADSET_PLUG = "android.intent.action.HEADSET_PLUG",
        ACTION_SCO_AUDIO_STATE_UPDATED = "android.media.ACTION_SCO_AUDIO_STATE_UPDATED", RINGER_MODE_CHANGED_ACTION = "android.media.RINGER_MODE_CHANGED", EXTRA_RINGER_MODE = "android.media.EXTRA_RINGER_MODE",
        EXTRA_SCO_AUDIO_STATE = "android.media.extra.SCO_AUDIO_STATE", PROPERTY_OUTPUT_SAMPLE_RATE = "android.media.property.OUTPUT_SAMPLE_RATE",
        PROPERTY_OUTPUT_FRAMES_PER_BUFFER = "android.media.property.OUTPUT_FRAMES_PER_BUFFER";
    public interface OnAudioFocusChangeListener { void onAudioFocusChange(int change); }

    private final int[] volumes = new int[16];
    private int mode, ringer = RINGER_MODE_NORMAL;
    private OnAudioFocusChangeListener holder;

    AudioManager() { java.util.Arrays.fill(volumes, 7); }
    public int getStreamMaxVolume(int stream) { return 15; }
    public int getStreamMinVolume(int stream) { return 0; }
    public int getStreamVolume(int stream) { return stream < 0 || stream >= volumes.length ? 0 : volumes[stream]; }
    public void setStreamVolume(int stream, int volume, int flags) { if (stream >= 0 && stream < volumes.length) volumes[stream] = Math.max(0, Math.min(15, volume)); }
    public void adjustStreamVolume(int stream, int way, int flags) { setStreamVolume(stream, getStreamVolume(stream) + (way == ADJUST_RAISE ? 1 : way == ADJUST_LOWER ? -1 : 0), flags); }
    public void adjustVolume(int way, int flags) { adjustStreamVolume(STREAM_MUSIC, way, flags); }
    public void adjustSuggestedStreamVolume(int way, int stream, int flags) { adjustStreamVolume(stream == USE_DEFAULT_STREAM_TYPE ? STREAM_MUSIC : stream, way, flags); }
    public void dispatchMediaKeyEvent(KeyEvent event) {}
    public boolean isVolumeFixed() { return false; }
    public boolean isStreamMute(int stream) { return getStreamVolume(stream) == 0; }
    public void setStreamMute(int stream, boolean on) {}
    public int getRingerMode() { return ringer; }
    public void setRingerMode(int mode) { ringer = mode; }
    public int getMode() { return mode; }
    public void setMode(int mode) { this.mode = mode; }
    public boolean isMusicActive() { return false; }
    public boolean isSpeakerphoneOn() { return false; }
    public void setSpeakerphoneOn(boolean on) {}
    public boolean isMicrophoneMute() { return true; }
    public void setMicrophoneMute(boolean on) {}
    public boolean isBluetoothScoOn() { return false; }
    public void setBluetoothScoOn(boolean on) {}
    public boolean isBluetoothScoAvailableOffCall() { return false; }
    public void startBluetoothSco() {}
    public void stopBluetoothSco() {}
    public boolean isBluetoothA2dpOn() { return false; }
    public boolean isWiredHeadsetOn() { return false; }
    public AudioDeviceInfo[] getDevices(int flags) { return new AudioDeviceInfo[0]; }
    public void registerAudioDeviceCallback(AudioDeviceCallback one, Handler handler) {}
    public void unregisterAudioDeviceCallback(AudioDeviceCallback one) {}
    public int generateAudioSessionId() { return 1; }
    public String getProperty(String name) { return PROPERTY_OUTPUT_SAMPLE_RATE.equals(name) ? "48000" : PROPERTY_OUTPUT_FRAMES_PER_BUFFER.equals(name) ? "192" : null; }
    public String getParameters(String keys) { return ""; }
    public void setParameters(String keys) {}
    public void playSoundEffect(int what) {}
    public void playSoundEffect(int what, float volume) {}
    public void loadSoundEffects() {}
    public void unloadSoundEffects() {}
    public void registerMediaButtonEventReceiver(ComponentName one) {}
    public void unregisterMediaButtonEventReceiver(ComponentName one) {}
    public void registerMediaButtonEventReceiver(android.app.PendingIntent one) {}
    public void unregisterMediaButtonEventReceiver(android.app.PendingIntent one) {}
    public void registerRemoteControlClient(RemoteControlClient one) {}
    public void unregisterRemoteControlClient(RemoteControlClient one) {}

    public int requestAudioFocus(OnAudioFocusChangeListener one, int stream, int gain) {
        OnAudioFocusChangeListener old = holder;
        holder = one;
        if (old != null && old != one) old.onAudioFocusChange(gain == AUDIOFOCUS_GAIN ? AUDIOFOCUS_LOSS : AUDIOFOCUS_LOSS_TRANSIENT);
        return AUDIOFOCUS_REQUEST_GRANTED;
    }

    public int requestAudioFocus(AudioFocusRequest request) { return requestAudioFocus(request.listener, STREAM_MUSIC, request.getFocusGain()); }
    public int abandonAudioFocus(OnAudioFocusChangeListener one) { if (holder == one) holder = null; return AUDIOFOCUS_REQUEST_GRANTED; }
    public int abandonAudioFocusRequest(AudioFocusRequest request) { return abandonAudioFocus(request.listener); }
}
