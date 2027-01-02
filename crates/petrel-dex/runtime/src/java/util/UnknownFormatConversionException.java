// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public class UnknownFormatConversionException extends IllegalFormatException {
    private final String kind;
    public UnknownFormatConversionException(String kind) { this.kind = Objects.requireNonNull(kind); }
    public String getConversion() { return kind; }
    public String getMessage() { return "Conversion = '" + kind + "'"; }
}
