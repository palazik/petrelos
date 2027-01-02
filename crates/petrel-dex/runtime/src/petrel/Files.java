// SPDX-License-Identifier: GPL-3.0-or-later
package petrel;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.TreeSet;

/**
 * Paths of an app, on top of its store. The store has names and no folders: a file in the app's own folder
 * is there by its short name, and everything else by its whole path. A folder that was made has a name that
 * ends with a slash.
 */
public final class Files {
    public static final String HOME = "/data/data/" + Host.info(Host.PACKAGE);
    public static final String PRIVATE = HOME + "/files";
    public static final String CACHE = HOME + "/cache";
    public static final String SHARED = "/storage/emulated/0";
    public static final long ROOM = 16 << 20;

    private Files() {}

    public static void check(int length, int start, int count) {
        if ((start | count) < 0 || start > length - count) {
            throw new IndexOutOfBoundsException("length=" + length + "; from " + start + ", count " + count);
        }
    }

    /** A path without `.`, `..` and the names that Android has twice. */
    public static String plain(String path) {
        java.util.ArrayList<String> parts = new java.util.ArrayList<>();
        for (String part : path.split("/")) {
            if (part.equals("..")) {
                if (!parts.isEmpty()) parts.remove(parts.size() - 1);
            } else if (!part.isEmpty() && !part.equals(".")) {
                parts.add(part);
            }
        }
        StringBuilder out = new StringBuilder();
        for (String part : parts) out.append('/').append(part);
        String plain = out.length() == 0 ? "/" : out.toString();
        if (plain.startsWith("/data/user/0/")) plain = "/data/data/" + plain.substring(13);
        if (plain.equals("/sdcard") || plain.startsWith("/sdcard/")) plain = SHARED + plain.substring(7);
        return plain;
    }

    /** What the store calls it. */
    private static String name(String path) {
        path = plain(path);
        return path.startsWith(PRIVATE + "/") ? path.substring(PRIVATE.length() + 1) : path;
    }

    public static boolean isOurs(String path) {
        path = plain(path);
        return path.equals(HOME) || path.startsWith(HOME + "/") || path.equals(SHARED) || path.startsWith(SHARED + "/");
    }

    /** These folders are always there, and the ones above them. */
    private static boolean isFixed(String path) {
        return (PRIVATE + "/").startsWith(path + "/") || path.equals(CACHE) || (SHARED + "/").startsWith(path + "/")
            || path.equals("/");
    }

    /** Files inside the APK have paths that start with this. They can be read like all others. */
    public static final String PACKED = "apk:";
    private static String lastPacked;
    private static byte[] lastBytes;

    private static synchronized byte[] packed(String path) {
        if (!path.equals(lastPacked)) {
            lastBytes = Host.packed(path.substring(PACKED.length()));
            lastPacked = path;
        }
        return lastBytes;
    }

    public static long length(String path) {
        if (path.startsWith(Documents.PLACE)) return Documents.length(path);
        if (path.startsWith(Pipes.PLACE)) return -1;
        if (path.startsWith(PACKED)) {
            byte[] bytes = packed(path);
            return bytes == null ? -1 : bytes.length;
        }
        return Host.fileLength(name(path));
    }

    public static boolean isFolder(String path) {
        path = plain(path);
        if (isFixed(path)) return true;
        return Host.fileLength(name(path) + "/") >= 0 || Host.fileNames(name(path) + "/").length > 0;
    }

    public static boolean exists(String path) {
        return length(path) >= 0 || isFolder(path);
    }

    public static long time(String path) {
        return Host.fileTime(length(path) >= 0 ? name(path) : name(path) + "/");
    }

    public static boolean setTime(String path, long time) {
        if (!exists(path)) return false;
        Host.setFileTime(length(path) >= 0 ? name(path) : name(path) + "/", time);
        return true;
    }

    /** Checks that a file can be read. */
    public static void open(String path) throws FileNotFoundException {
        if (path.startsWith(Documents.PLACE)) Documents.open(path);
        if (length(path) >= 0) return;
        String why = isFolder(path) ? "EISDIR (Is a directory)" : "ENOENT (No such file or directory)";
        throw new FileNotFoundException(path + ": open failed: " + why);
    }

    /** Makes a file if there is none, and empties it if it is not kept. */
    public static void create(String path, boolean keep) throws FileNotFoundException {
        if (path.startsWith(Documents.PLACE)) {
            Documents.create(path, keep);
            return;
        }
        String why = null;
        String parent = new java.io.File(plain(path)).getParent();
        if (isFolder(path)) why = "EISDIR (Is a directory)";
        else if (!isOurs(path)) why = "EACCES (Permission denied)";
        else if (!isFolder(parent)) why = "ENOENT (No such file or directory)";
        if (why != null) throw new FileNotFoundException(path + ": open failed: " + why);
        try {
            if (length(path) < 0) Host.fileWrite(name(path), 0, new byte[0], 0, 0);
            else if (!keep) Host.fileCut(name(path), 0);
        } catch (Exception e) {
            throw new FileNotFoundException(path + ": open failed: ENOSPC (No space left on device)");
        }
    }

    public static int read(String path, long at, byte[] out, int start, int count) throws IOException {
        check(out.length, start, count);
        if (count == 0) return 0;
        if (path.startsWith(Documents.PLACE)) return Documents.read(path, at, out, start, count);
        if (path.startsWith(Pipes.PLACE)) return Pipes.read(path, out, start, count);
        if (path.startsWith(PACKED)) {
            byte[] bytes = packed(path);
            int n = bytes == null ? 0 : (int) Math.min(count, bytes.length - at);
            if (n <= 0) return -1;
            System.arraycopy(bytes, (int) at, out, start, n);
            return n;
        }
        return Host.fileRead(name(path), at, out, start, count);
    }

    public static void write(String path, long at, byte[] bytes, int start, int count) throws IOException {
        check(bytes.length, start, count);
        if (path.startsWith(Documents.PLACE)) {
            Documents.write(path, at, bytes, start, count);
            return;
        }
        if (path.startsWith(Pipes.PLACE)) {
            Pipes.write(path, bytes, start, count);
            return;
        }
        // A file that was deleted while it was open stays deleted.
        if (length(path) < 0) return;
        Host.fileWrite(name(path), at, bytes, start, count);
    }

    public static void cut(String path, long length) throws IOException {
        if (length(path) < length) write(path, length, new byte[0], 0, 0);
        if (path.startsWith(Documents.PLACE)) Documents.cut(path, length);
        else Host.fileCut(name(path), length);
    }

    /** Somebody is done with a file. */
    public static void close(String path) throws IOException {
        if (path == null) return;
        if (path.startsWith(Documents.PLACE)) Documents.close(path);
        if (path.startsWith(Pipes.PLACE)) Pipes.close(path);
    }

    public static byte[] all(String path) throws IOException {
        open(path);
        byte[] out = new byte[(int) length(path)];
        read(path, 0, out, 0, out.length);
        return out;
    }

    public static boolean makeFolder(String path, boolean parents) {
        if (!isOurs(path) || exists(path)) return false;
        String parent = new java.io.File(plain(path)).getParent();
        if (!isFolder(parent)) {
            if (!parents) return false;
            makeFolder(parent, true);
        }
        try {
            write(name(path) + "/");
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static void write(String name) {
        Host.fileWrite(name, 0, new byte[0], 0, 0);
    }

    /** Keeps a folder that would be gone with its last file, because only the names of its files say it is there. */
    private static void keep(String folder) {
        if (isFixed(folder) || !isFolder(folder)) return;
        if (Host.fileLength(name(folder) + "/") < 0) write(name(folder) + "/");
    }

    public static boolean delete(String path) {
        path = plain(path);
        if (length(path) >= 0) {
            keep(new java.io.File(path).getParent());
            return Host.fileDelete(name(path));
        }
        if (!isFolder(path) || isFixed(path) || list(path).length > 0) return false;
        Host.fileDelete(name(path) + "/");
        return true;
    }

    public static boolean rename(String from, String to) {
        if (!exists(from) || !isOurs(to) || !isFolder(new java.io.File(plain(to)).getParent())) return false;
        if (length(from) >= 0) return !isFolder(to) && Host.fileRename(name(from), name(to));
        if (exists(to)) return false;
        String start = name(from) + "/";
        for (String file : Host.fileNames(start)) Host.fileRename(file, name(to) + "/" + file.substring(start.length()));
        if (Host.fileLength(start) >= 0) Host.fileRename(start, name(to) + "/");
        return true;
    }

    /** The names in a folder, or null if it is none. */
    public static String[] list(String path) {
        path = plain(path);
        if (!isFolder(path)) return null;
        TreeSet<String> names = new TreeSet<>();
        String folder = path.equals("/") ? "/" : path + "/";
        for (String fixed : new String[] {PRIVATE, CACHE, SHARED}) add(names, folder, fixed);
        if (path.equals(PRIVATE)) {
            for (String file : Host.fileNames("")) if (!file.startsWith("/")) add(names, "", file);
        } else {
            String start = name(folder);
            if (!start.endsWith("/")) start += "/";
            for (String file : Host.fileNames(start)) add(names, start, file);
        }
        return names.toArray(new String[0]);
    }

    private static void add(TreeSet<String> names, String folder, String file) {
        if (!file.startsWith(folder) || file.length() == folder.length()) return;
        int end = file.indexOf('/', folder.length());
        names.add(file.substring(folder.length(), end < 0 ? file.length() : end));
    }

    public static long room() {
        long used = 0;
        for (String file : Host.fileNames("")) used += Math.max(0, Host.fileLength(file));
        return Math.max(0, ROOM - used);
    }

    /** Java's own UTF-8, where each half of a large letter is written by itself, and zero as two bytes. */
    public static byte[] toJavaBytes(String text) {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c != 0 && c < 0x80) {
                out.write(c);
            } else if (c < 0x800) {
                out.write(0xc0 | c >> 6);
                out.write(0x80 | c & 63);
            } else {
                out.write(0xe0 | c >> 12);
                out.write(0x80 | c >> 6 & 63);
                out.write(0x80 | c & 63);
            }
        }
        return out.toByteArray();
    }

    public static String fromJavaBytes(byte[] bytes) throws java.io.UTFDataFormatException {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < bytes.length; ) {
            int first = bytes[i++] & 255;
            int more = first < 0x80 ? 0 : first >> 5 == 6 ? 1 : first >> 4 == 14 ? 2 : -1;
            if (more < 0 || i + more > bytes.length) throw new java.io.UTFDataFormatException("bad byte at " + i);
            int c = more == 0 ? first : first & (more == 1 ? 31 : 15);
            for (; more > 0; more--) c = c << 6 | bytes[i++] & 63;
            out.append((char) c);
        }
        return out.toString();
    }
}
