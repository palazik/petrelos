// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.channels;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.MappedByteBuffer;

public abstract class FileChannel extends java.nio.channels.spi.AbstractInterruptibleChannel implements SeekableByteChannel {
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
    public abstract FileLock lock() throws IOException;
    public abstract FileLock tryLock() throws IOException;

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
