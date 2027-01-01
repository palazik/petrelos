// SPDX-License-Identifier: GPL-3.0-or-later
package java.nio.file;

public class FileSystemException extends java.io.IOException {
    private final String file, other;

    public FileSystemException(String file) { this(file, null, null); }

    public FileSystemException(String file, String other, String reason) {
        super(reason);
        this.file = file;
        this.other = other;
    }

    public String getFile() { return file; }
    public String getOtherFile() { return other; }
    public String getReason() { return super.getMessage(); }

    public String getMessage() {
        StringBuilder out = new StringBuilder(file == null ? "" : file);
        if (other != null) out.append(" -> ").append(other);
        if (getReason() != null) out.append(": ").append(getReason());
        return out.toString();
    }
}
