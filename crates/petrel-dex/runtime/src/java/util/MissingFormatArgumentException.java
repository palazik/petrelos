// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public class MissingFormatArgumentException extends IllegalFormatException {
    private final String mark;
    public MissingFormatArgumentException(String mark) { this.mark = Objects.requireNonNull(mark); }
    public String getFormatSpecifier() { return mark; }
    public String getMessage() { return "Format specifier '" + mark + "'"; }
}
