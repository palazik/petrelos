// SPDX-License-Identifier: GPL-3.0-or-later
package android.media;

/** There is no microphone for apps yet. */
public class AudioRecord {
    public static final int STATE_UNINITIALIZED = 0, STATE_INITIALIZED = 1, RECORDSTATE_STOPPED = 1,
        RECORDSTATE_RECORDING = 3, SUCCESS = 0, ERROR = -1, ERROR_BAD_VALUE = -2, ERROR_INVALID_OPERATION = -3,
        ERROR_DEAD_OBJECT = -6, READ_BLOCKING = 0, READ_NON_BLOCKING = 1;
    public static class Builder {
        public Builder setAudioSource(int source) { return this; }
        public Builder setAudioFormat(AudioFormat format) { return this; }
        public Builder setBufferSizeInBytes(int size) { return this; }
        public AudioRecord build() { throw new UnsupportedOperationException("Cannot create AudioRecord"); }
    }

    public AudioRecord(int source, int rate, int channels, int format, int size) {}
    public static int getMinBufferSize(int rate, int channels, int format) { return ERROR; }
    public int getState() { return STATE_UNINITIALIZED; }
    public int getRecordingState() { return RECORDSTATE_STOPPED; }
    public int getSampleRate() { return 0; }
    public void startRecording() { throw new IllegalStateException("startRecording() called on an uninitialized AudioRecord."); }
    public void stop() { throw new IllegalStateException("stop() called on an uninitialized AudioRecord."); }
    public int read(byte[] out, int from, int size) { return ERROR_INVALID_OPERATION; }
    public int read(short[] out, int from, int size) { return ERROR_INVALID_OPERATION; }
    public void release() {}
}
