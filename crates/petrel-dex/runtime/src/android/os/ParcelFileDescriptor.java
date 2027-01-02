// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

import java.io.File;
import java.io.FileDescriptor;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.net.DatagramSocket;
import java.net.Socket;
import petrel.Files;
import petrel.Pipes;

/** An open file, known by its name. */
public class ParcelFileDescriptor implements Parcelable, java.io.Closeable {
    public static final int MODE_READ_ONLY = 0x10000000, MODE_WRITE_ONLY = 0x20000000, MODE_READ_WRITE = 0x30000000,
        MODE_CREATE = 0x08000000, MODE_TRUNCATE = 0x04000000, MODE_APPEND = 0x02000000, MODE_WORLD_READABLE = 1, MODE_WORLD_WRITEABLE = 2;
    public static final Parcelable.Creator<ParcelFileDescriptor> CREATOR = new Parcelable.Creator<ParcelFileDescriptor>() {
        public ParcelFileDescriptor createFromParcel(Parcel in) { return (ParcelFileDescriptor) in.readValue(null); }
        public ParcelFileDescriptor[] newArray(int size) { return new ParcelFileDescriptor[size]; }
    };

    public interface OnCloseListener {
        void onClose(IOException error);
    }

    public static class FileDescriptorDetachedException extends IOException {
        public FileDescriptorDetachedException() { super("Remote side is detached"); }
    }

    public static class AutoCloseInputStream extends FileInputStream {
        private final ParcelFileDescriptor file;

        public AutoCloseInputStream(ParcelFileDescriptor file) {
            super(file.getFileDescriptor());
            this.file = file;
        }

        public void close() throws IOException {
            super.close();
            file.close();
        }
    }

    public static class AutoCloseOutputStream extends FileOutputStream {
        private final ParcelFileDescriptor file;

        public AutoCloseOutputStream(ParcelFileDescriptor file) {
            super(file.getFileDescriptor());
            this.file = file;
        }

        public void close() throws IOException {
            super.close();
            file.close();
        }
    }

    private final String path;
    private final boolean append;
    private Handler handler;
    private OnCloseListener listener;
    private boolean closed;

    private ParcelFileDescriptor(String path, boolean append) {
        this.path = path;
        this.append = append;
    }

    public ParcelFileDescriptor(ParcelFileDescriptor other) {
        this(other.path, other.append);
    }

    public static ParcelFileDescriptor open(File file, int mode) throws FileNotFoundException {
        if ((mode & MODE_WRITE_ONLY) == 0 || (mode & MODE_CREATE) == 0) Files.open(file.getPath());
        if ((mode & MODE_WRITE_ONLY) != 0) Files.create(file.getPath(), (mode & MODE_TRUNCATE) == 0);
        return new ParcelFileDescriptor(file.getPath(), (mode & MODE_APPEND) != 0);
    }

    public static ParcelFileDescriptor open(File file, int mode, Handler handler, OnCloseListener listener) throws IOException {
        if (handler == null) throw new IllegalArgumentException("Handler must not be null");
        if (listener == null) throw new IllegalArgumentException("Listener must not be null");
        return wrap(open(file, mode), handler, listener);
    }

    public static ParcelFileDescriptor wrap(ParcelFileDescriptor file, Handler handler, OnCloseListener listener) throws IOException {
        ParcelFileDescriptor out = new ParcelFileDescriptor(file);
        out.handler = handler;
        out.listener = listener;
        return out;
    }

    public static ParcelFileDescriptor dup(FileDescriptor file) throws IOException {
        if (!file.valid()) throw new IOException("dup failed: EBADF (Bad file descriptor)");
        return new ParcelFileDescriptor(file.petrelPath(), false);
    }

    public ParcelFileDescriptor dup() throws IOException { return new ParcelFileDescriptor(this); }
    // Connections are not files here, and have no numbers.
    public static ParcelFileDescriptor fromFd(int number) throws IOException { throw new IOException("dup failed: EBADF (Bad file descriptor)"); }
    public static ParcelFileDescriptor adoptFd(int number) { throw new petrel.Missing("ParcelFileDescriptor.adoptFd"); }
    public static ParcelFileDescriptor fromSocket(Socket socket) { throw new petrel.Missing("ParcelFileDescriptor.fromSocket"); }

    /** There is no socket for datagrams that is open, so there is nothing to give. */
    public static ParcelFileDescriptor fromDatagramSocket(DatagramSocket socket) {
        if (socket.isClosed()) throw new IllegalArgumentException("The socket is closed");
        throw new petrel.Missing("ParcelFileDescriptor.fromDatagramSocket");
    }

    /** Where to read, and where to write. */
    public static ParcelFileDescriptor[] createPipe() throws IOException {
        String[] ends = Pipes.make();
        return new ParcelFileDescriptor[] {new ParcelFileDescriptor(ends[0], false), new ParcelFileDescriptor(ends[1], false)};
    }

    public static ParcelFileDescriptor[] createReliablePipe() throws IOException { return createPipe(); }

    public static int parseMode(String mode) {
        if (mode.equals("r")) return MODE_READ_ONLY;
        if (mode.equals("w") || mode.equals("wt")) return MODE_WRITE_ONLY | MODE_CREATE | MODE_TRUNCATE;
        if (mode.equals("wa")) return MODE_WRITE_ONLY | MODE_CREATE | MODE_APPEND;
        if (mode.equals("rw")) return MODE_READ_WRITE | MODE_CREATE;
        if (mode.equals("rwt")) return MODE_READ_WRITE | MODE_CREATE | MODE_TRUNCATE;
        throw new IllegalArgumentException("Bad mode '" + mode + "'");
    }

    private void check() { if (closed) throw new IllegalStateException("Already closed"); }

    public FileDescriptor getFileDescriptor() { return new FileDescriptor(path, append); }
    /** How long it is, or -1 for what is no file. */
    public long getStatSize() { return Files.length(path); }

    public int getFd() {
        check();
        return 100;
    }

    public int detachFd() {
        check();
        closed = true;
        return 100;
    }

    public void close() throws IOException { end(null); }
    public void closeWithError(String text) throws IOException {
        if (text == null) throw new IllegalArgumentException("Message must not be null");
        end(new IOException(text));
    }

    private void end(IOException error) throws IOException {
        if (closed) return;
        closed = true;
        Files.close(path);
        if (listener != null) handler.post(() -> listener.onClose(error));
    }

    public boolean canDetectErrors() { return false; }
    public void checkError() throws IOException {}
    public String toString() { return "{ParcelFileDescriptor: " + path + "}"; }
    public int describeContents() { return CONTENTS_FILE_DESCRIPTOR; }
    public void writeToParcel(Parcel out, int flags) { out.writeValue(this); }
}
