// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public class IllegalFormatConversionException extends IllegalFormatException {
    private final char kind;
    private final Class<?> type;

    public IllegalFormatConversionException(char kind, Class<?> type) {
        this.kind = kind;
        this.type = Objects.requireNonNull(type);
    }

    public char getConversion() { return kind; }
    public Class<?> getArgumentClass() { return type; }
    public String getMessage() { return kind + " != " + type.getName(); }
}
