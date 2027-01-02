// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

import java.io.File;
import java.io.FileDescriptor;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;

public class ParcelFileDescriptor implements Parcelable, java.io.Closeable {
    public static final int MODE_READ_ONLY = 0x10000000, MODE_WRITE_ONLY = 0x20000000, MODE_READ_WRITE = 0x30000000,
        MODE_CREATE = 0x08000000, MODE_TRUNCATE = 0x04000000, MODE_APPEND = 0x02000000;

    public static class AutoCloseInputStream extends FileInputStream {
        public AutoCloseInputStream(ParcelFileDescriptor file) {
            super(file.getFileDescriptor());
        }
    }

    public static class AutoCloseOutputStream extends FileOutputStream {
        public AutoCloseOutputStream(ParcelFileDescriptor file) {
            super(file.getFileDescriptor());
        }
    }

    private final File file;
    private final boolean append;

    private ParcelFileDescriptor(File file, boolean append) {
        this.file = file;
        this.append = append;
    }

    public static ParcelFileDescriptor open(File file, int mode) throws FileNotFoundException {
        if ((mode & MODE_WRITE_ONLY) == 0) petrel.Files.open(file.getPath());
        else petrel.Files.create(file.getPath(), (mode & MODE_TRUNCATE) == 0);
        return new ParcelFileDescriptor(file, (mode & MODE_APPEND) != 0);
    }

    public static int parseMode(String mode) {
        if (mode.equals("r")) return MODE_READ_ONLY;
        if (mode.equals("rw")) return MODE_READ_WRITE | MODE_CREATE;
        if (mode.equals("wa")) return MODE_WRITE_ONLY | MODE_CREATE | MODE_APPEND;
        return MODE_WRITE_ONLY | MODE_CREATE | MODE_TRUNCATE;
    }

    public FileDescriptor getFileDescriptor() { return new FileDescriptor(file.getPath(), append); }
    public long getStatSize() { return file.length(); }
    public int getFd() { return 100; }
    public int detachFd() { return 100; }
    public void close() throws IOException { petrel.Files.close(file.getPath()); }
    public int describeContents() { return CONTENTS_FILE_DESCRIPTOR; }
    public void writeToParcel(Parcel out, int flags) { out.writeParcelable(this, flags); }
}
