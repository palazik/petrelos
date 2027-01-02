// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public class DuplicateFormatFlagsException extends IllegalFormatException {
    private final String flags;
    public DuplicateFormatFlagsException(String flags) { this.flags = Objects.requireNonNull(flags); }
    public String getFlags() { return flags; }
    public String getMessage() { return "Flags = '" + flags + "'"; }
}
