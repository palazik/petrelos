// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public class IllegalFormatCodePointException extends IllegalFormatException {
    private final int point;
    public IllegalFormatCodePointException(int point) { this.point = point; }
    public int getCodePoint() { return point; }
    public String getMessage() { return String.format("Code point = 0x%x", point); }
}
