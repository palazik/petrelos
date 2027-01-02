// SPDX-License-Identifier: GPL-3.0-or-later
package java.io;

public class FileWriter extends OutputStreamWriter {
    public FileWriter(File file) throws IOException {
        super(new FileOutputStream(file));
    }

    public FileWriter(File file, boolean append) throws IOException {
        super(new FileOutputStream(file, append));
    }

    public FileWriter(String path) throws IOException {
        super(new FileOutputStream(path));
    }

    public FileWriter(String path, boolean append) throws IOException {
        super(new FileOutputStream(path, append));
    }

    public FileWriter(FileDescriptor file) {
        super(new FileOutputStream(file));
    }
    public FileWriter(String path, java.nio.charset.Charset charset) throws IOException { super(new FileOutputStream(path), charset); }
    public FileWriter(String path, java.nio.charset.Charset charset, boolean more) throws IOException { super(new FileOutputStream(path, more), charset); }
    public FileWriter(File file, java.nio.charset.Charset charset) throws IOException { super(new FileOutputStream(file), charset); }
    public FileWriter(File file, java.nio.charset.Charset charset, boolean more) throws IOException { super(new FileOutputStream(file, more), charset); }
}
