// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.file;

import java.io.File;

/** A path. It is a file with other names for what can be asked. */
public final class Path implements Comparable<Path> {
    private final File file;

    Path(File file) {
        this.file = file;
    }

    private static Path of(File file) { return file == null ? null : new Path(file); }

    public File toFile() { return file; }
    public Path getFileName() { return new Path(new File(file.getName())); }
    public Path getParent() { return of(file.getParentFile()); }
    public Path resolve(String other) { return other.startsWith("/") ? new Path(new File(other)) : new Path(new File(file, other)); }
    public Path resolve(Path other) { return resolve(other.toString()); }
    public Path resolveSibling(String other) { return new Path(new File(file.getParent(), other)); }
    public Path toAbsolutePath() { return new Path(file.getAbsoluteFile()); }
    public Path normalize() { return file.isAbsolute() ? new Path(new File(petrel.Files.plain(file.getPath()))) : this; }
    public boolean isAbsolute() { return file.isAbsolute(); }
    public boolean startsWith(Path other) { return (file + "/").startsWith(other + "/"); }
    public boolean endsWith(String other) { return ("/" + file).endsWith("/" + other); }
    public java.net.URI toUri() { return file.toURI(); }
    public int compareTo(Path other) { return file.compareTo(other.file); }
    public boolean equals(Object other) { return other instanceof Path && ((Path) other).file.equals(file); }
    public int hashCode() { return file.hashCode(); }
    public String toString() { return file.getPath(); }
}
