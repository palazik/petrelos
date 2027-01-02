// SPDX-License-Identifier: GPL-3.0-or-later
package android.hardware;

import android.os.Parcel;
import android.os.Parcelable;

/** Memory that an app shares with the graphics chip. Apps don't get at the chip here, so no kind of it is supported, and none is ever made. */
public final class HardwareBuffer implements Parcelable, AutoCloseable {
    public static final int RGBA_8888 = 1, RGBX_8888 = 2, RGB_888 = 3, RGB_565 = 4, RGBA_FP16 = 22, RGBA_1010102 = 43,
        BLOB = 33, YCBCR_420_888 = 35, D_16 = 48, D_24 = 49, DS_24UI8 = 50, D_FP32 = 51, DS_FP32UI8 = 52, S_UI8 = 53,
        YCBCR_P010 = 54, YCBCR_P210 = 60, R_8 = 56, R_16 = 57, RG_1616 = 58, RGBA_10101010 = 59, R_12 = 61, R_14 = 62,
        RG_1212 = 63, RG_1414 = 64, RGBA_12121212 = 65, RGBA_14141414 = 66, BGRA_1010102 = 67, BGRX_1010102 = 68;
    public static final long USAGE_CPU_READ_RARELY = 2l, USAGE_CPU_READ_OFTEN = 3l, USAGE_CPU_WRITE_RARELY = 32l,
        USAGE_CPU_WRITE_OFTEN = 48l, USAGE_GPU_SAMPLED_IMAGE = 256l, USAGE_GPU_COLOR_OUTPUT = 512l,
        USAGE_COMPOSER_OVERLAY = 2048l, USAGE_PROTECTED_CONTENT = 16384l, USAGE_VIDEO_ENCODE = 65536l,
        USAGE_SENSOR_DIRECT_DATA = 8388608l, USAGE_GPU_DATA_BUFFER = 16777216l, USAGE_GPU_CUBE_MAP = 33554432l,
        USAGE_GPU_MIPMAP_COMPLETE = 67108864l, USAGE_FRONT_BUFFER = 4294967296l;
    public static final Parcelable.Creator<HardwareBuffer> CREATOR = new Parcelable.Creator<HardwareBuffer>() {
        public HardwareBuffer createFromParcel(Parcel in) { return (HardwareBuffer) in.readValue(null); }
        public HardwareBuffer[] newArray(int size) { return new HardwareBuffer[size]; }
    };
    private int width, height, format, layers;
    private long usage;
    private boolean closed;

    private HardwareBuffer() {}

    private static void check(int width, int height, int format, int layers) {
        if (width <= 0) throw new IllegalArgumentException("Invalid width " + width);
        if (height <= 0) throw new IllegalArgumentException("Invalid height " + height);
        if (layers <= 0) throw new IllegalArgumentException("Invalid layer count " + layers);
        if (format == BLOB && height != 1) throw new IllegalArgumentException("Height must be 1 when using the BLOB format");
    }

    public static boolean isSupported(int width, int height, int format, int layers, long usage) {
        check(width, height, format, layers);
        return false;
    }

    public static HardwareBuffer create(int width, int height, int format, int layers, long usage) {
        check(width, height, format, layers);
        throw new IllegalArgumentException("Unable to create a HardwareBuffer, either the dimensions passed were too large, too many image layers were requested, or an invalid set of usage flags or invalid format was passed");
    }

    private <T> T open(T value) {
        if (closed) throw new IllegalStateException("This HardwareBuffer has been closed and its properties cannot be accessed.");
        return value;
    }

    public int getWidth() { return open(width); }
    public int getHeight() { return open(height); }
    public int getFormat() { return open(format); }
    public int getLayers() { return open(layers); }
    public long getUsage() { return open(usage); }
    public void close() { closed = true; }
    public boolean isClosed() { return closed; }
    public int describeContents() { return CONTENTS_FILE_DESCRIPTOR; }
    public void writeToParcel(Parcel out, int flags) { out.writeValue(open(this)); }
}
