// SPDX-License-Identifier: GPL-3.0-or-later
package android.util;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;

/** Writes beside the file first, so that there is always a whole one. */
public class AtomicFile {
    private final File file, next;

    public AtomicFile(File file) {
        this.file = file;
        next = new File(file.getPath() + ".new");
    }

    public File getBaseFile() { return file; }
    public FileOutputStream startWrite() throws IOException { return new FileOutputStream(next); }
    public FileInputStream openRead() throws FileNotFoundException { return new FileInputStream(file); }
    public byte[] readFully() throws IOException { return petrel.Files.all(file.getPath()); }

    public void finishWrite(FileOutputStream out) {
        next.renameTo(file);
    }

    public void failWrite(FileOutputStream out) { next.delete(); }

    public void delete() {
        file.delete();
        next.delete();
    }
}
