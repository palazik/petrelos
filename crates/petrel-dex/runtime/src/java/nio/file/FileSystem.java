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
    public Iterable<FileStore> getFileStores() { return java.util.Collections.emptyList(); }

    public PathMatcher getPathMatcher(String how) {
        int colon = how.indexOf(':');
        if (colon <= 0) throw new IllegalArgumentException();
        String kind = how.substring(0, colon), rest = how.substring(colon + 1);
        if (!kind.equalsIgnoreCase("glob") && !kind.equalsIgnoreCase("regex")) throw new UnsupportedOperationException("Syntax '" + kind + "' not recognized");
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile(kind.equalsIgnoreCase("glob") ? Files.petrelGlob(rest) : rest);
        return path -> pattern.matcher(path.toString()).matches();
    }
}
