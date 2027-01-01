// SPDX-License-Identifier: GPL-3.0-or-later
package android.system;

public final class StructStat {
    public final long st_dev, st_ino, st_nlink, st_rdev, st_size, st_atime, st_mtime, st_ctime, st_blksize, st_blocks;
    public final int st_mode, st_uid, st_gid;

    public StructStat(long dev, long ino, int mode, long nlink, int uid, int gid, long rdev, long size, long atime, long mtime, long ctime, long blksize, long blocks) {
        st_dev = dev;
        st_ino = ino;
        st_mode = mode;
        st_nlink = nlink;
        st_uid = uid;
        st_gid = gid;
        st_rdev = rdev;
        st_size = size;
        st_atime = atime;
        st_mtime = mtime;
        st_ctime = ctime;
        st_blksize = blksize;
        st_blocks = blocks;
    }
}
