// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.file;

public class FileSystemLoopException extends FileSystemException {
    public FileSystemLoopException(String file) { super(file); }
    public FileSystemLoopException(String file, String other, String reason) { super(file, other, reason); }
}
