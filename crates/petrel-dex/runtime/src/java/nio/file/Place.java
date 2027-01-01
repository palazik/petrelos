// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.file;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.List;

/** A path as the list of its names. */
final class Place implements Path {
    private final boolean whole;
    private final List<String> names;

    private Place(boolean whole, List<String> names) {
        this.whole = whole;
        this.names = names;
    }

    static Place of(String path) {
        ArrayList<String> names = new ArrayList<>();
        for (String name : path.split("/")) if (!name.isEmpty()) names.add(name);
        boolean whole = path.startsWith("/");
        if (!whole && names.isEmpty()) names.add("");
        return new Place(whole, names);
    }

    private static Place of(Path path) { return path instanceof Place ? (Place) path : of(path.toString()); }
    private boolean isNothing() { return !whole && names.size() == 1 && names.get(0).isEmpty(); }

    public FileSystem getFileSystem() { return FileSystems.getDefault(); }
    public boolean isAbsolute() { return whole; }
    public Path getRoot() { return whole ? of("/") : null; }
    public Path getFileName() { return names.isEmpty() ? null : getName(names.size() - 1); }
    public Path getParent() { return names.isEmpty() || !whole && names.size() == 1 ? null : new Place(whole, names.subList(0, names.size() - 1)); }
    public int getNameCount() { return names.size(); }

    public Path getName(int index) {
        if (index < 0 || index >= names.size()) throw new IllegalArgumentException();
        return new Place(false, names.subList(index, index + 1));
    }

    public Path subpath(int from, int to) {
        if (from < 0 || to > names.size() || from >= to) throw new IllegalArgumentException();
        return new Place(false, names.subList(from, to));
    }

    public boolean startsWith(Path path) {
        Place other = of(path);
        return whole == other.whole && names.size() >= other.names.size() && names.subList(0, other.names.size()).equals(other.names);
    }

    public boolean endsWith(Path path) {
        Place other = of(path);
        int more = names.size() - other.names.size();
        return other.whole ? equals(other) : more >= 0 && names.subList(more, names.size()).equals(other.names);
    }

    public Path normalize() {
        ArrayList<String> out = new ArrayList<>();
        for (String name : names) {
            if (name.equals(".")) continue;
            if (!name.equals("..")) out.add(name);
            else if (!out.isEmpty() && !out.get(out.size() - 1).equals("..")) out.remove(out.size() - 1);
            else if (!whole) out.add(name);
        }
        if (!whole && out.isEmpty()) out.add("");
        return new Place(whole, out);
    }

    public Path resolve(Path path) {
        Place other = of(path);
        if (other.whole || isNothing()) return other;
        if (other.isNothing()) return this;
        ArrayList<String> out = new ArrayList<>(names);
        out.addAll(other.names);
        return new Place(whole, out);
    }

    public Path relativize(Path path) {
        Place other = of(path);
        if (whole != other.whole) throw new IllegalArgumentException("'other' is different type of Path");
        if (isNothing()) return other;
        int same = 0;
        while (same < names.size() && same < other.names.size() && names.get(same).equals(other.names.get(same))) same++;
        ArrayList<String> out = new ArrayList<>();
        for (int i = same; i < names.size(); i++) out.add("..");
        if (!other.isNothing()) out.addAll(other.names.subList(same, other.names.size()));
        if (out.isEmpty()) out.add("");
        return new Place(false, out);
    }

    public java.net.URI toUri() { return toFile().toURI(); }
    public Path toAbsolutePath() { return whole ? this : of("/" + this); }

    public Path toRealPath(LinkOption... options) throws IOException {
        if (!toFile().exists()) throw new NoSuchFileException(toString());
        return toAbsolutePath().normalize();
    }

    public int compareTo(Path other) { return toString().compareTo(other.toString()); }
    public boolean equals(Object other) { return other instanceof Place && ((Place) other).whole == whole && ((Place) other).names.equals(names); }
    public int hashCode() { return names.hashCode() * 2 + (whole ? 1 : 0); }
    public String toString() { return (whole ? "/" : "") + String.join("/", names); }
}
