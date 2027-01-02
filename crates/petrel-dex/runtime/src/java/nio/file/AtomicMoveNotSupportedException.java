// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.file;

public class AtomicMoveNotSupportedException extends FileSystemException {
    public AtomicMoveNotSupportedException(String from, String to, String reason) { super(from, to, reason); }
}
