// SPDX-License-Identifier: GPL-3.0-or-later
package android.media;

/** A stream of sound from an app. There is no device for it, so it never becomes ready. */
public class AudioTrack {
    public static final int PLAYSTATE_STOPPED = 1, PLAYSTATE_PAUSED = 2, PLAYSTATE_PLAYING = 3, MODE_STATIC = 0,
        MODE_STREAM = 1, STATE_UNINITIALIZED = 0, STATE_INITIALIZED = 1, STATE_NO_STATIC_DATA = 2, SUCCESS = 0, ERROR = -1,
        ERROR_BAD_VALUE = -2, ERROR_INVALID_OPERATION = -3, ERROR_DEAD_OBJECT = -6, ERROR_WOULD_BLOCK = -7,
        WRITE_BLOCKING = 0, WRITE_NON_BLOCKING = 1;
    public static class Builder {
        public Builder setAudioAttributes(AudioAttributes attributes) { return this; }
        public Builder setAudioFormat(AudioFormat format) { return this; }
        public Builder setBufferSizeInBytes(int size) { return this; }
        public Builder setTransferMode(int mode) { return this; }
        public Builder setSessionId(int id) { return this; }
        public Builder setPerformanceMode(int mode) { return this; }
        public AudioTrack build() { throw new UnsupportedOperationException("Cannot create AudioTrack"); }
    }

    private final int rate;
    public AudioTrack(int stream, int rate, int channels, int format, int size, int mode) { this.rate = rate; }
    public AudioTrack(int stream, int rate, int channels, int format, int size, int mode, int session) { this.rate = rate; }
    public AudioTrack(AudioAttributes attributes, AudioFormat format, int size, int mode, int session) { rate = format.getSampleRate(); }
    public int getSampleRate() { return rate; }
    public static int getMinBufferSize(int rate, int channels, int format) { return rate / 25 * Integer.bitCount(channels) * AudioFormat.bytes(format); }
    public static int getNativeOutputSampleRate(int stream) { return 48000; }
    public static float getMaxVolume() { return 1; }
    public static float getMinVolume() { return 0; }
    public int getState() { return STATE_UNINITIALIZED; }
    public int getPlayState() { return PLAYSTATE_STOPPED; }
    public void play() { throw new IllegalStateException("play() called on uninitialized AudioTrack."); }
    public void pause() { throw new IllegalStateException("pause() called on uninitialized AudioTrack."); }
    public void stop() { throw new IllegalStateException("stop() called on uninitialized AudioTrack."); }
    public int write(byte[] data, int from, int size) { return ERROR_INVALID_OPERATION; }
    public int write(short[] data, int from, int size) { return ERROR_INVALID_OPERATION; }
    public int write(float[] data, int from, int size, int mode) { return ERROR_INVALID_OPERATION; }
    public int write(java.nio.ByteBuffer data, int size, int mode) { return ERROR_INVALID_OPERATION; }
    public void flush() {}
    public void release() {}
    public int setVolume(float volume) { return ERROR_INVALID_OPERATION; }
    public int setStereoVolume(float left, float right) { return ERROR_INVALID_OPERATION; }
    public int getPlaybackHeadPosition() { return 0; }
    public int getAudioSessionId() { return 1; }
}
