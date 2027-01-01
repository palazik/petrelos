// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.channels;

/** Nobody else can reach the files of an app, so there is nothing to lock. */
public class FileLock implements AutoCloseable {
    private final FileChannel channel;
    private boolean released;

    public FileLock(FileChannel petrelChannel) {
        channel = petrelChannel;
    }

    public final FileChannel channel() { return channel; }
    public boolean isValid() { return !released; }
    public boolean isShared() { return false; }
    public void release() { released = true; }
    public final void close() { release(); }
}
