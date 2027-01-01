// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.file;

import java.io.IOException;
import java.nio.file.attribute.BasicFileAttributes;

public interface FileVisitor<T> {
    FileVisitResult preVisitDirectory(T folder, BasicFileAttributes about) throws IOException;
    FileVisitResult visitFile(T file, BasicFileAttributes about) throws IOException;
    FileVisitResult visitFileFailed(T file, IOException why) throws IOException;
    FileVisitResult postVisitDirectory(T folder, IOException why) throws IOException;
}
