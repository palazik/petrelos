// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.file;

import java.nio.file.attribute.FileOwnerAttributeView;
import java.nio.file.attribute.GroupPrincipal;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFileAttributes;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.UserPrincipal;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.attribute.BasicFileAttributeView;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileAttribute;
import java.nio.file.attribute.FileAttributeView;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

public final class Files {
    private Files() {}

    private static File there(Path path) throws IOException {
        if (!path.toFile().exists()) throw new NoSuchFileException(path.toString());
        return path.toFile();
    }

    private static boolean has(OpenOption[] options, OpenOption one) { return Arrays.asList(options).contains(one); }

    public static boolean exists(Path path, LinkOption... options) { return path.toFile().exists(); }
    public static boolean notExists(Path path, LinkOption... options) { return !path.toFile().exists(); }
    public static boolean isDirectory(Path path, LinkOption... options) { return path.toFile().isDirectory(); }
    public static boolean isRegularFile(Path path, LinkOption... options) { return path.toFile().isFile(); }
    public static boolean isSymbolicLink(Path path) { return false; }
    public static boolean isReadable(Path path) { return path.toFile().canRead(); }
    public static boolean isWritable(Path path) { return path.toFile().canWrite(); }
    public static boolean isExecutable(Path path) { return path.toFile().canExecute(); }
    public static boolean isHidden(Path path) { return path.toFile().isHidden(); }
    public static long size(Path path) throws IOException { return there(path).length(); }

    public static boolean isSameFile(Path a, Path b) throws IOException {
        return a.equals(b) || there(a).getCanonicalPath().equals(there(b).getCanonicalPath());
    }

    public static InputStream newInputStream(Path path, OpenOption... options) throws IOException { return new FileInputStream(there(path)); }
    public static byte[] readAllBytes(Path path) throws IOException { return petrel.Files.all(there(path).getPath()); }
    public static String readString(Path path) throws IOException { return new String(readAllBytes(path), StandardCharsets.UTF_8); }
    public static String readString(Path path, Charset charset) throws IOException { return new String(readAllBytes(path), charset); }
    public static BufferedReader newBufferedReader(Path path) throws IOException { return newBufferedReader(path, StandardCharsets.UTF_8); }
    public static BufferedReader newBufferedReader(Path path, Charset charset) throws IOException { return new BufferedReader(new InputStreamReader(newInputStream(path), charset)); }
    public static BufferedWriter newBufferedWriter(Path path, OpenOption... options) throws IOException { return newBufferedWriter(path, StandardCharsets.UTF_8, options); }
    public static BufferedWriter newBufferedWriter(Path path, Charset charset, OpenOption... options) throws IOException { return new BufferedWriter(new OutputStreamWriter(newOutputStream(path, options), charset)); }

    public static OutputStream newOutputStream(Path path, OpenOption... options) throws IOException {
        if (has(options, StandardOpenOption.CREATE_NEW) && exists(path)) throw new FileAlreadyExistsException(path.toString());
        boolean makes = options.length == 0 || has(options, StandardOpenOption.CREATE) || has(options, StandardOpenOption.CREATE_NEW);
        if (!makes) there(path);
        Path folder = path.toAbsolutePath().getParent();
        if (folder != null && !isDirectory(folder)) throw new NoSuchFileException(path.toString());
        return new FileOutputStream(path.toFile(), has(options, StandardOpenOption.APPEND));
    }

    public static Path write(Path path, byte[] bytes, OpenOption... options) throws IOException {
        try (OutputStream out = newOutputStream(path, options)) {
            out.write(bytes);
        }
        return path;
    }

    public static Path writeString(Path path, CharSequence text, OpenOption... options) throws IOException { return write(path, text.toString().getBytes(StandardCharsets.UTF_8), options); }
    public static Path writeString(Path path, CharSequence text, Charset charset, OpenOption... options) throws IOException { return write(path, text.toString().getBytes(charset), options); }
    public static Path write(Path path, Iterable<? extends CharSequence> lines, OpenOption... options) throws IOException { return write(path, lines, StandardCharsets.UTF_8, options); }

    public static Path write(Path path, Iterable<? extends CharSequence> lines, Charset charset, OpenOption... options) throws IOException {
        StringBuilder out = new StringBuilder();
        for (CharSequence line : lines) out.append(line).append('\n');
        return writeString(path, out, charset, options);
    }

    public static List<String> readAllLines(Path path) throws IOException { return readAllLines(path, StandardCharsets.UTF_8); }

    public static List<String> readAllLines(Path path, Charset charset) throws IOException {
        ArrayList<String> out = new ArrayList<>();
        try (BufferedReader in = newBufferedReader(path, charset)) {
            for (String line; (line = in.readLine()) != null; ) out.add(line);
        }
        return out;
    }

    public static Stream<String> lines(Path path) throws IOException { return readAllLines(path).stream(); }
    public static Stream<String> lines(Path path, Charset charset) throws IOException { return readAllLines(path, charset).stream(); }

    public static Path createDirectory(Path path, FileAttribute<?>... attributes) throws IOException {
        if (exists(path)) throw new FileAlreadyExistsException(path.toString());
        if (!path.toFile().mkdir()) throw new AccessDeniedException(path.toString());
        return path;
    }

    public static Path createDirectories(Path path, FileAttribute<?>... attributes) throws IOException {
        if (exists(path) && !isDirectory(path)) throw new FileAlreadyExistsException(path.toString());
        if (!isDirectory(path) && !path.toFile().mkdirs()) throw new AccessDeniedException(path.toString());
        return path;
    }

    public static Path createFile(Path path, FileAttribute<?>... attributes) throws IOException {
        if (!path.toFile().createNewFile()) throw new FileAlreadyExistsException(path.toString());
        return path;
    }

    public static Path createTempFile(String start, String end, FileAttribute<?>... attributes) throws IOException { return File.createTempFile((start == null ? "" : start) + "tmp", end).toPath(); }
    public static Path createTempFile(Path folder, String start, String end, FileAttribute<?>... attributes) throws IOException { return File.createTempFile((start == null ? "" : start) + "tmp", end, folder.toFile()).toPath(); }

    public static Path createTempDirectory(String start, FileAttribute<?>... attributes) throws IOException {
        Path file = createTempFile(start, "");
        delete(file);
        return createDirectory(file);
    }

    public static Path createTempDirectory(Path folder, String start, FileAttribute<?>... attributes) throws IOException {
        Path file = createTempFile(folder, start, "");
        delete(file);
        return createDirectory(file);
    }

    public static Path createLink(Path link, Path to) throws IOException { throw new UnsupportedOperationException("There are no links"); }
    public static Path createSymbolicLink(Path link, Path to, FileAttribute<?>... attributes) throws IOException { throw new UnsupportedOperationException("There are no links"); }
    public static Path readSymbolicLink(Path link) throws IOException { throw new FileSystemException(link.toString(), null, "it is not a link"); }

    public static void delete(Path path) throws IOException {
        if (there(path).delete()) return;
        String[] inside = path.toFile().list();
        if (inside != null && inside.length > 0) throw new DirectoryNotEmptyException(path.toString());
        throw new AccessDeniedException(path.toString());
    }

    public static boolean deleteIfExists(Path path) throws IOException {
        if (!exists(path)) return false;
        delete(path);
        return true;
    }

    private static void makeRoom(Path to, CopyOption... options) throws IOException {
        if (!exists(to)) return;
        if (!Arrays.asList(options).contains(StandardCopyOption.REPLACE_EXISTING) && !Arrays.asList(options).contains(StandardCopyOption.ATOMIC_MOVE)) throw new FileAlreadyExistsException(to.toString());
        delete(to);
    }

    public static Path copy(Path from, Path to, CopyOption... options) throws IOException {
        there(from);
        if (from.equals(to)) return to;
        makeRoom(to, options);
        return isDirectory(from) ? createDirectory(to) : write(to, readAllBytes(from));
    }

    public static long copy(InputStream from, Path to, CopyOption... options) throws IOException {
        makeRoom(to, options);
        byte[] bytes = from.readAllBytes();
        write(to, bytes);
        return bytes.length;
    }

    public static long copy(Path from, OutputStream to) throws IOException {
        byte[] bytes = readAllBytes(from);
        to.write(bytes);
        return bytes.length;
    }

    public static Path move(Path from, Path to, CopyOption... options) throws IOException {
        there(from);
        if (from.equals(to)) return to;
        makeRoom(to, options);
        if (!from.toFile().renameTo(to.toFile())) throw new FileSystemException(from.toString(), to.toString(), "it cannot be moved");
        return to;
    }

    public static FileTime getLastModifiedTime(Path path, LinkOption... options) throws IOException { return FileTime.fromMillis(there(path).lastModified()); }

    public static Path setLastModifiedTime(Path path, FileTime time) throws IOException {
        there(path).setLastModified(time.toMillis());
        return path;
    }

    public static <A extends BasicFileAttributes> A readAttributes(Path path, Class<A> type, LinkOption... options) throws IOException {
        File file = there(path);
        if (type != BasicFileAttributes.class && type != PosixFileAttributes.class) throw new UnsupportedOperationException();
        return (A) new PosixFileAttributes() {
            public UserPrincipal owner() { return APP; }
            public GroupPrincipal group() { return APP; }
            public Set<PosixFilePermission> permissions() { return petrelAllowed(file); }
            public FileTime lastModifiedTime() { return FileTime.fromMillis(file.lastModified()); }
            public FileTime lastAccessTime() { return lastModifiedTime(); }
            public FileTime creationTime() { return lastModifiedTime(); }
            public boolean isRegularFile() { return file.isFile(); }
            public boolean isDirectory() { return file.isDirectory(); }
            public boolean isSymbolicLink() { return false; }
            public boolean isOther() { return false; }
            public long size() { return file.length(); }
            public Object fileKey() { return null; }
        };
    }

    public static <V extends FileAttributeView> V getFileAttributeView(Path path, Class<V> type, LinkOption... options) {
        if (type != BasicFileAttributeView.class && type != PosixFileAttributeView.class && type != FileOwnerAttributeView.class) return null;
        return (V) new PosixFileAttributeView() {
            public String name() { return type == BasicFileAttributeView.class ? "basic" : type == PosixFileAttributeView.class ? "posix" : "owner"; }
            public PosixFileAttributes readAttributes() throws IOException { return Files.readAttributes(path, PosixFileAttributes.class); }
            public void setPermissions(Set<PosixFilePermission> all) throws IOException { setPosixFilePermissions(path, all); }
            public void setGroup(GroupPrincipal group) {}
            public UserPrincipal getOwner() { return APP; }
            public void setOwner(UserPrincipal owner) {}
            public void setTimes(FileTime changed, FileTime read, FileTime made) throws IOException { if (changed != null) setLastModifiedTime(path, changed); }
        };
    }

    private static List<Path> inside(Path folder) throws IOException {
        File[] files = there(folder).listFiles();
        if (files == null) throw new NotDirectoryException(folder.toString());
        ArrayList<Path> out = new ArrayList<>();
        for (File file : files) out.add(folder.resolve(file.getName()));
        return out;
    }

    private static DirectoryStream<Path> stream(List<Path> all) {
        return new DirectoryStream<Path>() {
            public Iterator<Path> iterator() { return all.iterator(); }
            public void close() {}
        };
    }

    public static DirectoryStream<Path> newDirectoryStream(Path folder) throws IOException { return stream(inside(folder)); }

    public static DirectoryStream<Path> newDirectoryStream(Path folder, DirectoryStream.Filter<? super Path> filter) throws IOException {
        ArrayList<Path> out = new ArrayList<>();
        for (Path one : inside(folder)) if (filter.accept(one)) out.add(one);
        return stream(out);
    }

    /** Names like `*.{txt,md}` as a regular expression. */
    static String petrelGlob(String glob) {
        StringBuilder out = new StringBuilder();
        boolean choice = false;
        for (int i = 0; i < glob.length(); i++) {
            char c = glob.charAt(i);
            if (c == '*') {
                boolean deep = i + 1 < glob.length() && glob.charAt(i + 1) == '*';
                if (deep) i++;
                out.append(deep ? ".*" : "[^/]*");
            } else if (c == '?') {
                out.append("[^/]");
            } else if (c == '{' || c == '}') {
                out.append(c == '{' ? "(?:" : ")");
                choice = c == '{';
            } else if (c == ',' && choice) {
                out.append('|');
            } else if (c == '[') {
                int end = glob.indexOf(']', i + 2);
                if (end < 0) throw new java.util.regex.PatternSyntaxException("Missing ']'", glob, i);
                String inside = glob.substring(i + 1, end);
                out.append('[').append(inside.startsWith("!") ? "^" + inside.substring(1).replace("\\", "\\\\") : inside.replace("\\", "\\\\")).append(']');
                i = end;
            } else if (Character.isLetterOrDigit(c)) {
                out.append(c);
            } else {
                if (c == '\\' && i + 1 < glob.length()) c = glob.charAt(++i);
                out.append(Character.isLetterOrDigit(c) ? "" : "\\").append(c);
            }
        }
        return out.toString();
    }

    public static DirectoryStream<Path> newDirectoryStream(Path folder, String glob) throws IOException {
        if (glob.equals("*")) return newDirectoryStream(folder);
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile(petrelGlob(glob));
        return newDirectoryStream(folder, path -> pattern.matcher(path.getFileName().toString()).matches());
    }

    public static Stream<Path> list(Path folder) throws IOException { return inside(folder).stream(); }
    public static Stream<Path> walk(Path start, FileVisitOption... options) throws IOException { return walk(start, Integer.MAX_VALUE, options); }

    public static Stream<Path> walk(Path start, int deep, FileVisitOption... options) throws IOException {
        ArrayList<Path> out = new ArrayList<>();
        collect(there(start).toPath() == null ? start : start, deep, out);
        return out.stream();
    }

    private static void collect(Path path, int deep, List<Path> out) throws IOException {
        out.add(path);
        if (deep > 0 && isDirectory(path)) for (Path one : inside(path)) collect(one, deep - 1, out);
    }

    public static Path walkFileTree(Path start, FileVisitor<? super Path> visitor) throws IOException { return walkFileTree(start, null, Integer.MAX_VALUE, visitor); }

    public static Path walkFileTree(Path start, Set<FileVisitOption> options, int deep, FileVisitor<? super Path> visitor) throws IOException {
        visit(start, deep, visitor);
        return start;
    }

    private static FileVisitResult visit(Path path, int deep, FileVisitor<? super Path> visitor) throws IOException {
        BasicFileAttributes about;
        try {
            about = readAttributes(path, BasicFileAttributes.class);
        } catch (IOException e) {
            return visitor.visitFileFailed(path, e);
        }
        if (!about.isDirectory() || deep <= 0) return visitor.visitFile(path, about);
        FileVisitResult result = visitor.preVisitDirectory(path, about);
        if (result == FileVisitResult.SKIP_SUBTREE) return FileVisitResult.CONTINUE;
        if (result != FileVisitResult.CONTINUE) return result;
        for (Path one : inside(path)) {
            result = visit(one, deep - 1, visitor);
            if (result == FileVisitResult.TERMINATE) return result;
            if (result == FileVisitResult.SKIP_SIBLINGS) break;
        }
        return visitor.postVisitDirectory(path, null);
    }

    public static String probeContentType(Path path) { return java.net.URLConnection.guessContentTypeFromName(path.toString()); }

    /** Everything belongs to the app. */
    private static final class App implements GroupPrincipal {
        public String getName() { return "app"; }
        public String toString() { return "app"; }
    }

    private static final App APP = new App();

    private static Set<PosixFilePermission> petrelAllowed(File file) {
        Set<PosixFilePermission> out = java.util.EnumSet.noneOf(PosixFilePermission.class);
        if (file.canRead()) out.add(PosixFilePermission.OWNER_READ);
        if (file.canWrite()) out.add(PosixFilePermission.OWNER_WRITE);
        if (file.isDirectory() || file.canExecute()) out.add(PosixFilePermission.OWNER_EXECUTE);
        return out;
    }

    public static Set<PosixFilePermission> getPosixFilePermissions(Path path, LinkOption... options) throws IOException { return petrelAllowed(there(path)); }

    public static Path setPosixFilePermissions(Path path, Set<PosixFilePermission> all) throws IOException {
        there(path).setWritable(all.contains(PosixFilePermission.OWNER_WRITE));
        return path;
    }

    public static UserPrincipal getOwner(Path path, LinkOption... options) throws IOException { there(path); return APP; }
    public static Path setOwner(Path path, UserPrincipal owner) throws IOException { there(path); return path; }

    private static java.util.Map<String, Object> petrelAttributes(Path path) throws IOException {
        PosixFileAttributes all = readAttributes(path, PosixFileAttributes.class);
        java.util.Map<String, Object> out = new java.util.LinkedHashMap<>();
        out.put("lastAccessTime", all.lastAccessTime());
        out.put("lastModifiedTime", all.lastModifiedTime());
        out.put("size", all.size());
        out.put("creationTime", all.creationTime());
        out.put("isSymbolicLink", false);
        out.put("isRegularFile", all.isRegularFile());
        out.put("fileKey", null);
        out.put("isOther", false);
        out.put("isDirectory", all.isDirectory());
        return out;
    }

    public static java.util.Map<String, Object> readAttributes(Path path, String names, LinkOption... options) throws IOException {
        int colon = names.indexOf(':');
        String view = colon < 0 ? "basic" : names.substring(0, colon);
        java.util.Map<String, Object> all = petrelAttributes(path);
        if (view.equals("posix") || view.equals("unix")) {
            all.put("permissions", getPosixFilePermissions(path));
            all.put("owner", APP);
            all.put("group", APP);
        } else if (view.equals("owner")) {
            all.clear();
            all.put("owner", APP);
        } else if (!view.equals("basic")) {
            throw new UnsupportedOperationException("View '" + view + "' not available");
        }
        java.util.Map<String, Object> out = new java.util.HashMap<>();
        for (String name : names.substring(colon + 1).split(",")) {
            if (name.equals("*")) return all;
            if (!all.containsKey(name)) throw new IllegalArgumentException("'" + name + "' not recognized");
            out.put(name, all.get(name));
        }
        return out;
    }

    public static Object getAttribute(Path path, String name, LinkOption... options) throws IOException {
        if (name.indexOf('*') >= 0 || name.indexOf(',') >= 0) throw new IllegalArgumentException(name);
        return readAttributes(path, name, options).get(name.substring(name.indexOf(':') + 1));
    }

    @SuppressWarnings("unchecked") public static Path setAttribute(Path path, String name, Object value, LinkOption... options) throws IOException {
        String plain = name.substring(name.indexOf(':') + 1);
        if (plain.equals("lastModifiedTime")) setLastModifiedTime(path, (FileTime) value);
        else if (plain.equals("permissions")) setPosixFilePermissions(path, (Set<PosixFilePermission>) value);
        else if (!plain.equals("lastAccessTime") && !plain.equals("creationTime") && !plain.equals("owner") && !plain.equals("group")) throw new IllegalArgumentException("'" + plain + "' not recognized");
        return path;
    }

    public static FileStore getFileStore(Path path) throws IOException {
        File file = there(path);
        return new FileStore() {
            public String name() { return "petrel"; }
            public String type() { return "petrel"; }
            public boolean isReadOnly() { return false; }
            public long getTotalSpace() { return file.getTotalSpace(); }
            public long getUsableSpace() { return file.getUsableSpace(); }
            public long getUnallocatedSpace() { return file.getFreeSpace(); }
            public boolean supportsFileAttributeView(Class<? extends FileAttributeView> type) { return type == BasicFileAttributeView.class || type == PosixFileAttributeView.class; }
            public boolean supportsFileAttributeView(String name) { return name.equals("basic") || name.equals("posix"); }

            public Object getAttribute(String name) {
                if (name.equals("totalSpace")) return getTotalSpace();
                if (name.equals("usableSpace")) return getUsableSpace();
                if (name.equals("unallocatedSpace")) return getUnallocatedSpace();
                throw new UnsupportedOperationException("'" + name + "' not recognized");
            }
        };
    }

    public static long mismatch(Path a, Path b) throws IOException {
        byte[] one = readAllBytes(a), two = readAllBytes(b);
        for (int i = 0; i < one.length && i < two.length; i++) if (one[i] != two[i]) return i;
        return one.length == two.length ? -1 : Math.min(one.length, two.length);
    }

    public static Stream<Path> find(Path start, int deep, java.util.function.BiPredicate<Path, BasicFileAttributes> test, FileVisitOption... options) throws IOException {
        return walk(start, deep, options).filter(path -> {
            try {
                return test.test(path, readAttributes(path, BasicFileAttributes.class));
            } catch (IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        });
    }

    public static java.nio.channels.FileChannel petrelOpen(Path path, OpenOption... options) throws IOException {
        List<OpenOption> all = Arrays.asList(options);
        boolean after = all.contains(StandardOpenOption.APPEND), writes = after || all.contains(StandardOpenOption.WRITE), reads = all.contains(StandardOpenOption.READ) || !writes;
        if (reads && after) throw new IllegalArgumentException("READ + APPEND not allowed");
        if (after && all.contains(StandardOpenOption.TRUNCATE_EXISTING)) throw new IllegalArgumentException("APPEND + TRUNCATE_EXISTING not allowed");
        File file = path.toFile();
        boolean there = file.exists();
        if (writes && all.contains(StandardOpenOption.CREATE_NEW)) {
            createFile(path);
        } else if (!there) {
            if (!writes || !all.contains(StandardOpenOption.CREATE)) throw new NoSuchFileException(path.toString());
            createFile(path);
        } else if (writes && all.contains(StandardOpenOption.TRUNCATE_EXISTING)) {
            petrel.Files.cut(file.getPath(), 0);
        }
        if (writes) petrel.Files.create(file.getPath(), true);
        return petrel.Channel.of(file.getPath(), reads, writes, after, all.contains(StandardOpenOption.DELETE_ON_CLOSE));
    }

    public static java.nio.channels.SeekableByteChannel newByteChannel(Path path, OpenOption... options) throws IOException { return petrelOpen(path, options); }
    public static java.nio.channels.SeekableByteChannel newByteChannel(Path path, Set<? extends OpenOption> options, FileAttribute<?>... attributes) throws IOException { return petrelOpen(path, options.toArray(new OpenOption[0])); }
}
