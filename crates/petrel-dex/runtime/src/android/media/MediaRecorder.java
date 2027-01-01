// SPDX-License-Identifier: GPL-3.0-or-later
package android.media;

import java.io.File;
import java.io.FileDescriptor;
import java.io.IOException;

/** There is no microphone and no camera for apps yet. */
public class MediaRecorder {
    public static final int MEDIA_RECORDER_ERROR_UNKNOWN = 1, MEDIA_ERROR_SERVER_DIED = 100, MEDIA_RECORDER_INFO_UNKNOWN = 1,
        MEDIA_RECORDER_INFO_MAX_DURATION_REACHED = 800, MEDIA_RECORDER_INFO_MAX_FILESIZE_REACHED = 801,
        MEDIA_RECORDER_INFO_MAX_FILESIZE_APPROACHING = 802, MEDIA_RECORDER_INFO_NEXT_OUTPUT_FILE_STARTED = 803;
    public static final class AudioSource { private AudioSource() {} public static final int DEFAULT = 0, MIC = 1, VOICE_UPLINK = 2, VOICE_DOWNLINK = 3, VOICE_CALL = 4, CAMCORDER = 5, VOICE_RECOGNITION = 6, VOICE_COMMUNICATION = 7, UNPROCESSED = 9; }
    public static final class VideoSource { private VideoSource() {} public static final int DEFAULT = 0, CAMERA = 1, SURFACE = 2; }
    public static final class OutputFormat { private OutputFormat() {} public static final int DEFAULT = 0, THREE_GPP = 1, MPEG_4 = 2, RAW_AMR = 3, AMR_NB = 3, AMR_WB = 4, AAC_ADTS = 6, WEBM = 9, OGG = 11; }
    public static final class AudioEncoder { private AudioEncoder() {} public static final int DEFAULT = 0, AMR_NB = 1, AMR_WB = 2, AAC = 3, HE_AAC = 4, AAC_ELD = 5, VORBIS = 6, OPUS = 7; }
    public static final class VideoEncoder { private VideoEncoder() {} public static final int DEFAULT = 0, H263 = 1, H264 = 2, MPEG_4_SP = 3, VP8 = 4, HEVC = 5; }
    public interface OnErrorListener { void onError(MediaRecorder recorder, int what, int extra); }
    public interface OnInfoListener { void onInfo(MediaRecorder recorder, int what, int extra); }
    public void setAudioSource(int source) { throw new RuntimeException("setAudioSource failed."); }
    public void setVideoSource(int source) { throw new RuntimeException("setVideoSource failed."); }
    public void setOutputFormat(int format) {}
    public void setAudioEncoder(int encoder) {}
    public void setVideoEncoder(int encoder) {}
    public void setAudioEncodingBitRate(int rate) {}
    public void setAudioSamplingRate(int rate) {}
    public void setAudioChannels(int count) {}
    public void setMaxDuration(int millis) {}
    public void setMaxFileSize(long bytes) {}
    public void setOutputFile(String path) {}
    public void setOutputFile(File file) {}
    public void setOutputFile(FileDescriptor file) {}
    public void setOnErrorListener(OnErrorListener one) {}
    public void setOnInfoListener(OnInfoListener one) {}
    public int getMaxAmplitude() { return 0; }
    public void prepare() throws IOException { throw new IOException("There is no microphone"); }
    public void start() { throw new IllegalStateException(); }
    public void stop() { throw new IllegalStateException(); }
    public void pause() { throw new IllegalStateException(); }
    public void resume() { throw new IllegalStateException(); }
    public void reset() {}
    public void release() {}
}
