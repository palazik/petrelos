// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

import java.util.ArrayList;

public class File implements Serializable, Comparable<File> {
    public static final char separatorChar = '/';
    public static final String separator = "/";
    public static final char pathSeparatorChar = ':';
    public static final String pathSeparator = ":";

    private static int count;

    private final String path;

    public File(String path) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < path.length(); i++) {
            if (path.charAt(i) != '/' || i == 0 || path.charAt(i - 1) != '/') out.append(path.charAt(i));
        }
        if (out.length() > 1 && out.charAt(out.length() - 1) == '/') out.setLength(out.length() - 1);
        this.path = out.toString();
    }

    public File(String folder, String name) {
        this(folder == null ? name : folder.isEmpty() ? "/" + name : folder + "/" + name);
    }

    public File(File folder, String name) {
        this(folder == null ? null : folder.path, name);
    }

    public File(java.net.URI uri) {
        this(uri.getPath());
    }

    public String getPath() { return path; }
    public String toString() { return path; }
    public boolean isAbsolute() { return path.startsWith("/"); }
    public String getAbsolutePath() { return isAbsolute() ? path : "/" + path; }
    public File getAbsoluteFile() { return new File(getAbsolutePath()); }
    public String getCanonicalPath() throws IOException { return petrel.Files.plain(getAbsolutePath()); }
    public File getCanonicalFile() throws IOException { return new File(getCanonicalPath()); }
    public String getName() { return path.substring(path.lastIndexOf('/') + 1); }
    public java.net.URI toURI() { return java.net.URI.create("file:" + getAbsolutePath()); }
    public java.nio.file.Path toPath() { return java.nio.file.Paths.get(path); }

    public String getParent() {
        int cut = path.lastIndexOf('/');
        if (cut < 0 || path.length() == 1) return null;
        return cut == 0 ? "/" : path.substring(0, cut);
    }

    public File getParentFile() {
        String parent = getParent();
        return parent == null ? null : new File(parent);
    }

    public boolean exists() { return petrel.Files.exists(path); }
    public boolean isDirectory() { return petrel.Files.isFolder(path); }
    public boolean isFile() { return petrel.Files.length(path) >= 0; }
    public boolean isHidden() { return getName().startsWith("."); }
    public boolean canRead() { return exists(); }
    public boolean canWrite() { return petrel.Files.isOurs(path) && exists(); }
    public boolean canExecute() { return isDirectory(); }
    public long length() { return Math.max(0, petrel.Files.length(path)); }
    public long lastModified() { return petrel.Files.time(path); }
    public boolean setLastModified(long time) { return petrel.Files.setTime(path, time); }
    public boolean setReadable(boolean on) { return true; }
    public boolean setReadable(boolean on, boolean owner) { return true; }
    public boolean setWritable(boolean on) { return true; }
    public boolean setWritable(boolean on, boolean owner) { return true; }
    public boolean setExecutable(boolean on) { return false; }
    public boolean setExecutable(boolean on, boolean owner) { return false; }
    public boolean setReadOnly() { return true; }
    public long getFreeSpace() { return petrel.Files.room(); }
    public long getUsableSpace() { return petrel.Files.room(); }
    public long getTotalSpace() { return petrel.Files.ROOM; }
    public boolean mkdir() { return petrel.Files.makeFolder(path, false); }
    public boolean mkdirs() { return petrel.Files.makeFolder(path, true); }
    public boolean delete() { return petrel.Files.delete(path); }
    public void deleteOnExit() {}
    public boolean renameTo(File other) { return petrel.Files.rename(path, other.path); }
    public String[] list() { return petrel.Files.list(path); }

    public boolean createNewFile() throws IOException {
        if (exists()) return false;
        petrel.Files.create(path, true);
        return true;
    }

    public static File createTempFile(String start, String end) throws IOException {
        return createTempFile(start, end, null);
    }

    public static File createTempFile(String start, String end, File folder) throws IOException {
        if (start.length() < 3) throw new IllegalArgumentException("Prefix string too short");
        if (folder == null) folder = new File(petrel.Files.CACHE);
        File file;
        do {
            file = new File(folder, start + System.currentTimeMillis() + count++ + (end == null ? ".tmp" : end));
        } while (!file.createNewFile());
        return file;
    }

    public String[] list(FilenameFilter filter) {
        String[] names = list();
        if (names == null || filter == null) return names;
        ArrayList<String> out = new ArrayList<>();
        for (String name : names) if (filter.accept(this, name)) out.add(name);
        return out.toArray(new String[0]);
    }

    private static File[] files(ArrayList<File> all) {
        return all.toArray(new File[all.size()]);
    }

    public File[] listFiles() {
        return listFiles((FilenameFilter) null);
    }

    public File[] listFiles(FilenameFilter filter) {
        String[] names = list(filter);
        if (names == null) return null;
        ArrayList<File> out = new ArrayList<>();
        for (String name : names) out.add(new File(this, name));
        return files(out);
    }

    public File[] listFiles(FileFilter filter) {
        File[] all = listFiles();
        if (all == null || filter == null) return all;
        ArrayList<File> out = new ArrayList<>();
        for (File file : all) if (filter.accept(file)) out.add(file);
        return files(out);
    }

    public static File[] listRoots() { return new File[] {new File("/")}; }
    public int compareTo(File other) { return path.compareTo(other.path); }
    public boolean equals(Object other) { return other instanceof File && ((File) other).path.equals(path); }
    public int hashCode() { return path.hashCode() ^ 1234321; }
    @Deprecated public java.net.URL toURL() throws java.net.MalformedURLException { return new java.net.URL("file", "", getAbsolutePath()); }
}
