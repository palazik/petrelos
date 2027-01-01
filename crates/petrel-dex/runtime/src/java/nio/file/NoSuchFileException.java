// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.file;

public class NoSuchFileException extends java.io.IOException {
    public NoSuchFileException(String file) {
        super(file);
    }
}
