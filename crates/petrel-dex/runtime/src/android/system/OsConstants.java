// SPDX-License-Identifier: GPL-3.0-or-later
package android.system;

public final class OsConstants {
    private OsConstants() {}

    public static final int EPERM = 1, ENOENT = 2, EINTR = 4, EIO = 5, EBADF = 9, EAGAIN = 11, ENOMEM = 12, EACCES = 13, EEXIST = 17, ENOTDIR = 20, EISDIR = 21, EINVAL = 22, EFBIG = 27,
        ENOSPC = 28, ESPIPE = 29, EROFS = 30, EPIPE = 32, ENOSYS = 38, ENETUNREACH = 101, ECONNRESET = 104, ETIMEDOUT = 110, ECONNREFUSED = 111;
    public static final int S_IFMT = 0170000, S_IFDIR = 0040000, S_IFREG = 0100000, S_IFLNK = 0120000, S_IRWXU = 0700, S_IRUSR = 0400, S_IWUSR = 0200, S_IXUSR = 0100;
    public static final int O_RDONLY = 0, O_WRONLY = 1, O_RDWR = 2, O_CREAT = 0100, O_EXCL = 0200, O_TRUNC = 01000, O_APPEND = 02000;
    public static final int SEEK_SET = 0, SEEK_CUR = 1, SEEK_END = 2, F_OK = 0, X_OK = 1, W_OK = 2, R_OK = 4, STDIN_FILENO = 0, STDOUT_FILENO = 1, STDERR_FILENO = 2;
    public static final int _SC_CLK_TCK = 6, _SC_PAGESIZE = 39, _SC_PAGE_SIZE = 40, _SC_NPROCESSORS_CONF = 96, _SC_NPROCESSORS_ONLN = 97;

    public static boolean S_ISDIR(int mode) { return (mode & S_IFMT) == S_IFDIR; }
    public static boolean S_ISREG(int mode) { return (mode & S_IFMT) == S_IFREG; }
    public static boolean S_ISLNK(int mode) { return (mode & S_IFMT) == S_IFLNK; }

    public static String errnoName(int errno) {
        switch (errno) {
            case EPERM: return "EPERM";
            case ENOENT: return "ENOENT";
            case EBADF: return "EBADF";
            case EACCES: return "EACCES";
            case EEXIST: return "EEXIST";
            case EINVAL: return "EINVAL";
            case ENOSPC: return "ENOSPC";
            case ESPIPE: return "ESPIPE";
            default: return null;
        }
    }
}
