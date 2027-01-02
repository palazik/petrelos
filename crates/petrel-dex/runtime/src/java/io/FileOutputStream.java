// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

public class FileOutputStream extends OutputStream {
    private final String path;
    private long at;
    private boolean closed;

    public FileOutputStream(File file) throws FileNotFoundException {
        this(file, false);
    }

    public FileOutputStream(String path) throws FileNotFoundException {
        this(new File(path), false);
    }

    public FileOutputStream(String path, boolean append) throws FileNotFoundException {
        this(new File(path), append);
    }

    public FileOutputStream(File file, boolean append) throws FileNotFoundException {
        path = file.getPath();
        petrel.Files.create(path, append);
        if (append) at = petrel.Files.length(path);
    }

    public FileOutputStream(FileDescriptor file) {
        path = file.path;
        if (file.append) at = Math.max(0, petrel.Files.length(path));
    }

    public void write(byte[] bytes, int start, int count) throws IOException {
        if (closed) throw new IOException("Stream Closed");
        petrel.Files.write(path, at, bytes, start, count);
        at += count;
    }

    public void write(int value) throws IOException { write(new byte[] {(byte) value}, 0, 1); }
    public void close() throws IOException {
        if (closed) return;
        closed = true;
        petrel.Files.close(path);
    }

    public final FileDescriptor getFD() { return new FileDescriptor(path, true); }
    public java.nio.channels.FileChannel getChannel() { return petrel.Channel.of(path, at, false, true); }
}
