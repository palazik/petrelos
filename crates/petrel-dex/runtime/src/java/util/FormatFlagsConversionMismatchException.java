// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public class FormatFlagsConversionMismatchException extends IllegalFormatException {
    private final String flags;
    private final char kind;

    public FormatFlagsConversionMismatchException(String flags, char kind) {
        this.flags = Objects.requireNonNull(flags);
        this.kind = kind;
    }

    public String getFlags() { return flags; }
    public char getConversion() { return kind; }
    public String getMessage() { return "Conversion = " + kind + ", Flags = " + flags; }
}
