// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.channels;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.MappedByteBuffer;

public abstract class FileChannel extends java.nio.channels.spi.AbstractInterruptibleChannel implements SeekableByteChannel, GatheringByteChannel, ScatteringByteChannel {
    public static class MapMode {
        public static final MapMode READ_ONLY = new MapMode();
        public static final MapMode READ_WRITE = new MapMode();
        public static final MapMode PRIVATE = new MapMode();

        private MapMode() {}
    }

    protected FileChannel() {}

    public abstract int read(ByteBuffer out) throws IOException;
    public abstract int read(ByteBuffer out, long from) throws IOException;
    public abstract int write(ByteBuffer in) throws IOException;
    public abstract int write(ByteBuffer in, long to) throws IOException;
    public abstract long position() throws IOException;
    public abstract FileChannel position(long place) throws IOException;
    public abstract long size() throws IOException;
    public abstract FileChannel truncate(long size) throws IOException;
    public abstract void force(boolean all) throws IOException;
    public abstract MappedByteBuffer map(MapMode mode, long start, long size) throws IOException;
    public abstract FileLock lock(long start, long size, boolean shared) throws IOException;
    public abstract FileLock tryLock(long start, long size, boolean shared) throws IOException;
    public final FileLock lock() throws IOException { return lock(0, Long.MAX_VALUE, false); }
    public final FileLock tryLock() throws IOException { return tryLock(0, Long.MAX_VALUE, false); }

    public static FileChannel open(java.nio.file.Path path, java.util.Set<? extends java.nio.file.OpenOption> options, java.nio.file.attribute.FileAttribute<?>... attributes) throws IOException { return open(path, options.toArray(new java.nio.file.OpenOption[0])); }
    public static FileChannel open(java.nio.file.Path path, java.nio.file.OpenOption... options) throws IOException { return java.nio.file.Files.petrelOpen(path, options); }
    public final long read(ByteBuffer[] out) throws IOException { return read(out, 0, out.length); }
    public final long write(ByteBuffer[] in) throws IOException { return write(in, 0, in.length); }

    public long read(ByteBuffer[] out, int from, int count) throws IOException {
        long all = 0;
        for (int i = from; i < from + count; i++) {
            if (!out[i].hasRemaining()) continue;
            int done = read(out[i]);
            if (done < 0) return all == 0 ? -1 : all;
            all += done;
            if (out[i].hasRemaining()) break;
        }
        return all;
    }

    public long write(ByteBuffer[] in, int from, int count) throws IOException {
        long all = 0;
        for (int i = from; i < from + count; i++) all += write(in[i]);
        return all;
    }

    public long transferTo(long from, long count, WritableByteChannel out) throws IOException {
        long done = 0;
        while (done < count) {
            ByteBuffer part = ByteBuffer.allocate((int) Math.min(8192, count - done));
            if (read(part, from + done) <= 0) break;
            part.flip();
            done += out.write(part);
        }
        return done;
    }

    public long transferFrom(ReadableByteChannel in, long to, long count) throws IOException {
        long done = 0;
        while (done < count) {
            ByteBuffer part = ByteBuffer.allocate((int) Math.min(8192, count - done));
            if (in.read(part) <= 0) break;
            part.flip();
            done += write(part, to + done);
        }
        return done;
    }
}
