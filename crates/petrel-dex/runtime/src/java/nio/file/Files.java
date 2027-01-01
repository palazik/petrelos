// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.file;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.util.Arrays;
import java.util.List;

public final class Files {
    private Files() {}

    private static File there(Path path) throws IOException {
        if (!path.toFile().exists()) throw new NoSuchFileException(path.toString());
        return path.toFile();
    }

    public static boolean exists(Path path, LinkOption... options) { return path.toFile().exists(); }
    public static boolean notExists(Path path, LinkOption... options) { return !path.toFile().exists(); }
    public static boolean isDirectory(Path path, LinkOption... options) { return path.toFile().isDirectory(); }
    public static boolean isRegularFile(Path path, LinkOption... options) { return path.toFile().isFile(); }
    public static long size(Path path) throws IOException { return there(path).length(); }
    public static InputStream newInputStream(Path path, OpenOption... options) throws IOException { return new FileInputStream(there(path)); }
    public static byte[] readAllBytes(Path path) throws IOException { return petrel.Files.all(there(path).getPath()); }
    public static BufferedReader newBufferedReader(Path path) throws IOException { return new BufferedReader(new InputStreamReader(newInputStream(path))); }
    public static boolean deleteIfExists(Path path) { return path.toFile().delete(); }

    public static OutputStream newOutputStream(Path path, OpenOption... options) throws IOException {
        return new FileOutputStream(path.toFile(), Arrays.asList(options).contains(StandardOpenOption.APPEND));
    }

    public static Path write(Path path, byte[] bytes, OpenOption... options) throws IOException {
        OutputStream out = newOutputStream(path, options);
        out.write(bytes);
        out.close();
        return path;
    }

    public static List<String> readAllLines(Path path) throws IOException { return newBufferedReader(path).lines().toList(); }

    public static List<String> readAllLines(Path path, Charset charset) throws IOException {
        return new BufferedReader(new InputStreamReader(newInputStream(path), charset)).lines().toList();
    }

    public static Path createDirectories(Path path) throws IOException {
        if (!path.toFile().isDirectory() && !path.toFile().mkdirs()) throw new IOException(path.toString());
        return path;
    }

    public static Path createFile(Path path) throws IOException {
        if (!path.toFile().createNewFile()) throw new IOException(path + ": file exists");
        return path;
    }

    public static void delete(Path path) throws IOException {
        if (!there(path).delete()) throw new IOException(path.toString());
    }

    public static Path copy(Path from, Path to, CopyOption... options) throws IOException {
        if (exists(to) && !Arrays.asList(options).contains(StandardCopyOption.REPLACE_EXISTING)) throw new IOException(to + ": file exists");
        return write(to, readAllBytes(from));
    }

    public static long copy(InputStream from, Path to, CopyOption... options) throws IOException {
        byte[] bytes = from.readAllBytes();
        write(to, bytes);
        return bytes.length;
    }

    public static Path move(Path from, Path to, CopyOption... options) throws IOException {
        if (!there(from).renameTo(to.toFile())) throw new IOException(from + " -> " + to);
        return to;
    }
}
