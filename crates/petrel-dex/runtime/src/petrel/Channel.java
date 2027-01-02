// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;

/** A channel to a file of the app. */
public final class Channel extends FileChannel {
    private final String path;
    private long at;
    private final boolean readable, writable;

    private boolean after, leaves;

    private Channel(String path, long at, boolean readable, boolean writable) {
        this.path = path;
        this.at = at;
        this.readable = readable;
        this.writable = writable;
    }

    public static FileChannel of(String path, long at, boolean readable, boolean writable) {
        return new Channel(path, at, readable, writable);
    }

    /** As `Files.newByteChannel` opens it: perhaps writing only to the end, or gone when it is closed. */
    public static FileChannel of(String path, boolean readable, boolean writable, boolean after, boolean leaves) {
        Channel out = new Channel(path, 0, readable, writable);
        out.after = after;
        out.leaves = leaves;
        return out;
    }

    private void open() throws IOException { if (!isOpen()) throw new java.nio.channels.ClosedChannelException(); }

    public int read(ByteBuffer out) throws IOException {
        int n = read(out, at);
        if (n > 0) at += n;
        return n;
    }

    public int read(ByteBuffer out, long from) throws IOException {
        open();
        if (!readable) throw new java.nio.channels.NonReadableChannelException();
        byte[] part = new byte[out.remaining()];
        int n = Files.read(path, from, part, 0, part.length);
        if (n > 0) out.put(part, 0, n);
        return n;
    }

    public int write(ByteBuffer in) throws IOException {
        if (after) at = size();
        int n = write(in, at);
        at += n;
        return n;
    }

    public int write(ByteBuffer in, long to) throws IOException {
        open();
        if (!writable) throw new java.nio.channels.NonWritableChannelException();
        byte[] part = new byte[in.remaining()];
        in.get(part);
        Files.write(path, to, part, 0, part.length);
        return part.length;
    }

    public long position() { return at; }
    public long size() { return Math.max(0, Files.length(path)); }
    public void force(boolean all) {}

    public FileChannel position(long place) {
        at = place;
        return this;
    }

    public FileChannel truncate(long size) throws IOException {
        if (size < size()) Files.cut(path, size);
        return this;
    }

    public MappedByteBuffer map(MapMode mode, long start, long size) throws IOException {
        if (mode == MapMode.READ_WRITE) throw new UnsupportedOperationException("writing to a mapped file is not supported");
        ByteBuffer part = ByteBuffer.allocate((int) Math.min(size, Files.ROOM));
        read(part, start);
        part.rewind();
        return MappedByteBuffer.petrelOf(part.array());
    }

    public FileLock lock(long start, long size, boolean shared) { return FileLock.petrelOf(this, start, size, shared); }
    public FileLock tryLock(long start, long size, boolean shared) { return lock(start, size, shared); }
    protected void implCloseChannel() throws IOException {
        if (writable) Files.close(path);
        if (leaves) new java.io.File(path).delete();
    }
}
