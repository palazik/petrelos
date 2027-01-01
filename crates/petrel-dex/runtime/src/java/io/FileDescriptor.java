// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

/** Stands for an open file. It knows its path, because nothing else is behind it. */
public final class FileDescriptor {
    final String path;
    final boolean append;

    public FileDescriptor() {
        this(null, false);
    }

    public FileDescriptor(String petrelPath, boolean append) {
        path = petrelPath;
        this.append = append;
    }

    public String petrelPath() { return path; }
    public void sync() {}
    public boolean valid() { return path != null; }
}
