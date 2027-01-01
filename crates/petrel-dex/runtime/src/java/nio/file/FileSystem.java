// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.file;

public abstract class FileSystem implements java.io.Closeable {
    protected FileSystem() {}
    public abstract boolean isOpen();
    public abstract boolean isReadOnly();
    public abstract String getSeparator();
    public abstract Path getPath(String first, String... more);
    public abstract Iterable<Path> getRootDirectories();
    public abstract java.util.Set<String> supportedFileAttributeViews();
}
