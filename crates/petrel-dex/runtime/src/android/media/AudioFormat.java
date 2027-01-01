// SPDX-License-Identifier: GPL-3.0-or-later
package android.media;

public final class AudioFormat {
    public static final int ENCODING_INVALID = 0, ENCODING_DEFAULT = 1, ENCODING_PCM_16BIT = 2, ENCODING_PCM_8BIT = 3,
        ENCODING_PCM_FLOAT = 4, ENCODING_AC3 = 5, ENCODING_MP3 = 9, ENCODING_AAC_LC = 10, ENCODING_PCM_24BIT_PACKED = 21,
        ENCODING_PCM_32BIT = 22, CHANNEL_CONFIGURATION_INVALID = 0, CHANNEL_CONFIGURATION_DEFAULT = 1,
        CHANNEL_CONFIGURATION_MONO = 2, CHANNEL_CONFIGURATION_STEREO = 3, CHANNEL_INVALID = 0, CHANNEL_OUT_DEFAULT = 1,
        CHANNEL_OUT_FRONT_LEFT = 4, CHANNEL_OUT_FRONT_RIGHT = 8, CHANNEL_OUT_FRONT_CENTER = 16,
        CHANNEL_OUT_LOW_FREQUENCY = 32, CHANNEL_OUT_BACK_LEFT = 64, CHANNEL_OUT_BACK_RIGHT = 128,
        CHANNEL_OUT_FRONT_LEFT_OF_CENTER = 256, CHANNEL_OUT_FRONT_RIGHT_OF_CENTER = 512, CHANNEL_OUT_BACK_CENTER = 1024,
        CHANNEL_OUT_SIDE_LEFT = 2048, CHANNEL_OUT_SIDE_RIGHT = 4096, CHANNEL_OUT_LOW_FREQUENCY_2 = 33554432,
        CHANNEL_OUT_FRONT_WIDE_LEFT = 67108864, CHANNEL_OUT_FRONT_WIDE_RIGHT = 134217728, CHANNEL_OUT_MONO = 4,
        CHANNEL_OUT_STEREO = 12, CHANNEL_OUT_QUAD = 204, CHANNEL_OUT_QUAD_SIDE = 6156, CHANNEL_OUT_5POINT1 = 252,
        CHANNEL_OUT_5POINT1_SIDE = 6204, CHANNEL_OUT_5POINT1POINT2 = 3145980, CHANNEL_OUT_5POINT1POINT4 = 737532,
        SAMPLE_RATE_UNSPECIFIED = 0, CHANNEL_IN_DEFAULT = 1, CHANNEL_IN_LEFT = 4, CHANNEL_IN_RIGHT = 8,
        CHANNEL_IN_LEFT_PROCESSED = 64, CHANNEL_IN_RIGHT_PROCESSED = 128, CHANNEL_IN_MONO = 16, CHANNEL_IN_STEREO = 12;

    public static class Builder {
        private int encoding = ENCODING_PCM_16BIT, rate, mask;
        public Builder() {}
        public Builder(AudioFormat from) { encoding = from.encoding; rate = from.rate; mask = from.mask; }
        public AudioFormat build() { return new AudioFormat(encoding, rate, mask); }
        public Builder setEncoding(int encoding) { this.encoding = encoding; return this; }
        public Builder setSampleRate(int rate) { this.rate = rate; return this; }
        public Builder setChannelMask(int mask) { this.mask = mask; return this; }
        public Builder setChannelIndexMask(int mask) { return this; }
    }

    final int encoding, rate, mask;
    AudioFormat(int encoding, int rate, int mask) { this.encoding = encoding; this.rate = rate; this.mask = mask; }
    public int getEncoding() { return encoding; }
    public int getSampleRate() { return rate; }
    public int getChannelMask() { return mask; }
    public int getChannelIndexMask() { return 0; }
    public int getChannelCount() { return Integer.bitCount(mask); }
    static int bytes(int encoding) { return encoding == ENCODING_PCM_8BIT ? 1 : encoding == ENCODING_PCM_FLOAT ? 4 : 2; }
    public int getFrameSizeInBytes() { return Math.max(1, getChannelCount()) * bytes(encoding); }
}
