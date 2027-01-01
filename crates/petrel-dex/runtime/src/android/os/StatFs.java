// SPDX-License-Identifier: GPL-3.0-or-later
package android.os;

public class StatFs {
    public StatFs(String path) {}

    public void restat(String path) {}
    public int getBlockSize() { return 4096; }
    public long getBlockSizeLong() { return 4096; }
    public int getBlockCount() { return (int) getBlockCountLong(); }
    public long getBlockCountLong() { return petrel.Files.ROOM / 4096; }
    public int getAvailableBlocks() { return (int) getAvailableBlocksLong(); }
    public long getAvailableBlocksLong() { return petrel.Files.room() / 4096; }
    public long getFreeBlocksLong() { return getAvailableBlocksLong(); }
    public long getAvailableBytes() { return petrel.Files.room(); }
    public long getTotalBytes() { return petrel.Files.ROOM; }
}
