// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.file;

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
        if (type != BasicFileAttributes.class) throw new UnsupportedOperationException();
        return (A) new BasicFileAttributes() {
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
        if (type != BasicFileAttributeView.class) return null;
        return (V) new BasicFileAttributeView() {
            public String name() { return "basic"; }
            public BasicFileAttributes readAttributes() throws IOException { return Files.readAttributes(path, BasicFileAttributes.class); }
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

    /** Names like `*.{txt,md}`. */
    public static DirectoryStream<Path> newDirectoryStream(Path folder, String glob) throws IOException {
        StringBuilder out = new StringBuilder();
        boolean choice = false;
        for (char c : glob.toCharArray()) {
            if (c == '*') out.append("[^/]*");
            else if (c == '?') out.append("[^/]");
            else if (c == '{' || c == '}') { out.append(c == '{' ? "(?:" : ")"); choice = c == '{'; }
            else if (c == ',' && choice) out.append('|');
            else if (c == '[' || c == ']' || Character.isLetterOrDigit(c)) out.append(c);
            else out.append('\\').append(c);
        }
        String pattern = out.toString();
        return newDirectoryStream(folder, one -> one.getFileName().toString().matches(pattern));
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
}
