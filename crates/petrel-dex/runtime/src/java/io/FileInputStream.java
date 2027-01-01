// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

public class FileInputStream extends InputStream {
    private final String path;
    private long at;
    private boolean closed;

    public FileInputStream(File file) throws FileNotFoundException {
        path = file.getPath();
        petrel.Files.open(path);
    }

    public FileInputStream(String path) throws FileNotFoundException {
        this(new File(path));
    }

    public FileInputStream(FileDescriptor file) {
        path = file.path;
    }

    public int read(byte[] out, int start, int count) throws IOException {
        if (closed) throw new IOException("Stream Closed");
        int n = petrel.Files.read(path, at, out, start, count);
        if (n > 0) at += n;
        return n;
    }

    public int read() throws IOException {
        byte[] one = new byte[1];
        return read(one, 0, 1) < 0 ? -1 : one[0] & 255;
    }

    public int available() { return (int) Math.max(0, petrel.Files.length(path) - at); }
    public void close() throws IOException { closed = true; }
    public final FileDescriptor getFD() { return new FileDescriptor(path, false); }
    public java.nio.channels.FileChannel getChannel() { return petrel.Channel.of(path, at, true, false); }

    public long skip(long count) {
        long n = Math.max(0, Math.min(count, available()));
        at += n;
        return n;
    }
}
