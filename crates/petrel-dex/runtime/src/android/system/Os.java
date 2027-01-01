// SPDX-License-Identifier: GPL-3.0-or-later
package android.system;

import java.io.File;
import java.io.FileDescriptor;

/** The few calls that make sense without a system below. */
public final class Os {
    private Os() {}

    public static StructStat stat(String path) throws ErrnoException {
        File file = new File(path);
        if (!file.exists()) throw new ErrnoException("stat", OsConstants.ENOENT);
        int mode = file.isDirectory() ? OsConstants.S_IFDIR | 0700 : OsConstants.S_IFREG | 0600;
        return new StructStat(0, 0, mode, 1, 10000, 10000, 0, file.length(), file.lastModified() / 1000, file.lastModified() / 1000, file.lastModified() / 1000, 4096, (file.length() + 511) / 512);
    }

    public static StructStat lstat(String path) throws ErrnoException { return stat(path); }
    /** There are no links. */
    public static String readlink(String path) throws ErrnoException { throw new ErrnoException("readlink", new File(path).exists() ? OsConstants.EINVAL : OsConstants.ENOENT); }
    public static void symlink(String from, String to) throws ErrnoException { throw new ErrnoException("symlink", OsConstants.EPERM); }
    public static void link(String from, String to) throws ErrnoException { throw new ErrnoException("link", OsConstants.EPERM); }
    public static void chmod(String path, int mode) throws ErrnoException { if (!new File(path).exists()) throw new ErrnoException("chmod", OsConstants.ENOENT); }
    public static void mkdir(String path, int mode) throws ErrnoException { if (!new File(path).mkdir()) throw new ErrnoException("mkdir", OsConstants.EACCES); }
    public static void remove(String path) throws ErrnoException { if (!new File(path).delete()) throw new ErrnoException("remove", OsConstants.ENOENT); }
    public static void unlink(String path) throws ErrnoException { remove(path); }
    public static void rename(String from, String to) throws ErrnoException { if (!new File(from).renameTo(new File(to))) throw new ErrnoException("rename", OsConstants.EACCES); }
    public static boolean access(String path, int mode) throws ErrnoException { if (!new File(path).exists()) throw new ErrnoException("access", OsConstants.ENOENT); return true; }
    public static String getenv(String name) { return System.getenv(name); }
    public static void setenv(String name, String value, boolean over) {}
    public static int getpid() { return android.os.Process.myPid(); }
    public static int gettid() { return android.os.Process.myTid(); }
    public static int getuid() { return android.os.Process.myUid(); }
    public static long sysconf(int name) { return name == OsConstants._SC_NPROCESSORS_CONF || name == OsConstants._SC_NPROCESSORS_ONLN ? 1 : name == OsConstants._SC_PAGESIZE ? 4096 : -1; }
    public static void fsync(FileDescriptor file) {}
    public static void fdatasync(FileDescriptor file) {}
    public static void close(FileDescriptor file) {}
    public static FileDescriptor dup(FileDescriptor file) throws ErrnoException { return file; }
    public static long lseek(FileDescriptor file, long offset, int from) throws ErrnoException { throw new ErrnoException("lseek", OsConstants.ESPIPE); }
    public static String strerror(int errno) { return OsConstants.errnoName(errno); }
}
