// SPDX-License-Identifier: GPL-3.0-or-later
package android.content.res;

import android.os.Bundle;
import android.os.Parcel;
import android.os.ParcelFileDescriptor;
import android.os.Parcelable;
import java.io.FileDescriptor;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;

/** A part of a file. */
public class AssetFileDescriptor implements Parcelable, java.io.Closeable {
    public static final long UNKNOWN_LENGTH = -1;
    public static final Parcelable.Creator<AssetFileDescriptor> CREATOR = new Parcelable.Creator<AssetFileDescriptor>() {
        public AssetFileDescriptor createFromParcel(Parcel in) { return new AssetFileDescriptor(in.readParcelable(null), in.readLong(), in.readLong()); }
        public AssetFileDescriptor[] newArray(int size) { return new AssetFileDescriptor[size]; }
    };

    /** Ends where the part ends. */
    private static class Part extends FileInputStream {
        private long left;

        Part(AssetFileDescriptor file) throws IOException {
            super(file.getFileDescriptor());
            super.skip(file.start);
            left = file.getLength();
            if (left < 0) left = Long.MAX_VALUE;
        }

        public int read(byte[] out, int from, int count) throws IOException {
            if (left <= 0) return count == 0 ? 0 : -1;
            int n = super.read(out, from, (int) Math.min(left, count));
            if (n > 0) left -= n;
            return n;
        }

        public int available() { return (int) Math.min(left, super.available()); }

        public long skip(long count) {
            long n = super.skip(Math.min(left, count));
            left -= n;
            return n;
        }
    }

    public static class AutoCloseInputStream extends Part {
        public AutoCloseInputStream(AssetFileDescriptor file) throws IOException {
            super(file);
        }
    }

    public static class AutoCloseOutputStream extends FileOutputStream {
        public AutoCloseOutputStream(AssetFileDescriptor file) throws IOException {
            super(file.getFileDescriptor());
        }
    }

    private final ParcelFileDescriptor file;
    private final long start, length;
    private final Bundle extras;

    public AssetFileDescriptor(ParcelFileDescriptor file, long start, long length) {
        this(file, start, length, null);
    }

    public AssetFileDescriptor(ParcelFileDescriptor file, long start, long length, Bundle extras) {
        if (file == null) throw new IllegalArgumentException("fd must not be null");
        if (length < 0 && start != 0) throw new IllegalArgumentException("startOffset must be 0 when using UNKNOWN_LENGTH");
        this.file = file;
        this.start = start;
        this.length = length;
        this.extras = extras;
    }

    public ParcelFileDescriptor getParcelFileDescriptor() { return file; }
    public FileDescriptor getFileDescriptor() { return file.getFileDescriptor(); }
    public long getStartOffset() { return start; }
    public Bundle getExtras() { return extras; }
    public long getDeclaredLength() { return length; }
    public void close() throws IOException { file.close(); }
    public FileInputStream createInputStream() throws IOException { return new AutoCloseInputStream(this); }
    public FileOutputStream createOutputStream() throws IOException { return new AutoCloseOutputStream(this); }
    public String toString() { return "{AssetFileDescriptor: " + file + " start=" + start + " len=" + length + "}"; }
    public int describeContents() { return file.describeContents(); }

    public long getLength() {
        if (length >= 0) return length;
        long size = file.getStatSize();
        return size >= 0 ? size : UNKNOWN_LENGTH;
    }

    public void writeToParcel(Parcel out, int flags) {
        out.writeParcelable(file, flags);
        out.writeLong(start);
        out.writeLong(length);
    }
}
