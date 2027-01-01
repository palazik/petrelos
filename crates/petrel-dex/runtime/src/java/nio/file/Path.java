// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.file;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;

public interface Path extends Comparable<Path>, Iterable<Path> {
    static Path of(String first, String... more) { return Paths.get(first, more); }
    static Path of(java.net.URI uri) { return Paths.get(uri); }

    FileSystem getFileSystem();
    boolean isAbsolute();
    Path getRoot();
    Path getFileName();
    Path getParent();
    int getNameCount();
    Path getName(int index);
    Path subpath(int from, int to);
    boolean startsWith(Path other);
    boolean endsWith(Path other);
    Path normalize();
    Path resolve(Path other);
    Path relativize(Path other);
    java.net.URI toUri();
    Path toAbsolutePath();
    Path toRealPath(LinkOption... options) throws IOException;
    default boolean startsWith(String other) { return startsWith(Paths.get(other)); }
    default boolean endsWith(String other) { return endsWith(Paths.get(other)); }
    default Path resolve(String other) { return resolve(Paths.get(other)); }
    default Path resolveSibling(Path other) { return getParent() == null ? other : getParent().resolve(other); }
    default Path resolveSibling(String other) { return resolveSibling(Paths.get(other)); }
    default File toFile() { return new File(toString()); }

    default Iterator<Path> iterator() {
        ArrayList<Path> all = new ArrayList<>();
        for (int i = 0; i < getNameCount(); i++) all.add(getName(i));
        return all.iterator();
    }
}
