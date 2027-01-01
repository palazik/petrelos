// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.file;

import java.io.IOException;
import java.nio.file.attribute.BasicFileAttributes;

public class SimpleFileVisitor<T> implements FileVisitor<T> {
    protected SimpleFileVisitor() {}
    public FileVisitResult preVisitDirectory(T folder, BasicFileAttributes about) throws IOException { return FileVisitResult.CONTINUE; }
    public FileVisitResult visitFile(T file, BasicFileAttributes about) throws IOException { return FileVisitResult.CONTINUE; }
    public FileVisitResult visitFileFailed(T file, IOException why) throws IOException { throw why; }

    public FileVisitResult postVisitDirectory(T folder, IOException why) throws IOException {
        if (why != null) throw why;
        return FileVisitResult.CONTINUE;
    }
}
