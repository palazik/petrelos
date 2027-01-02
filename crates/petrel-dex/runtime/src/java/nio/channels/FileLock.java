// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.channels;

/** Nobody else can reach the files of an app, so there is nothing to lock. */
public class FileLock implements AutoCloseable {
    private final FileChannel channel;
    private final long start, size;
    private final boolean shared;
    private boolean released;

    protected FileLock(FileChannel channel, long start, long size, boolean shared) {
        this.channel = channel;
        this.start = start;
        this.size = size;
        this.shared = shared;
    }

    public static FileLock petrelOf(FileChannel channel, long start, long size, boolean shared) { return new FileLock(channel, start, size, shared); }
    public final long position() { return start; }
    public final long size() { return size; }
    public final boolean overlaps(long from, long count) { return from < start + size && start < from + count; }
    public Channel acquiredBy() { return channel; }

    public final FileChannel channel() { return channel; }
    public boolean isValid() { return !released && channel.isOpen(); }
    public final boolean isShared() { return shared; }
    public void release() { released = true; }
    public final void close() { release(); }
}
