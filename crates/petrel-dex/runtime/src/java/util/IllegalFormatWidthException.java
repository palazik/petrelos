// SPDX-License-Identifier: GPL-3.0-or-later
package java.util;

public class IllegalFormatWidthException extends IllegalFormatException {
    private final int width;
    public IllegalFormatWidthException(int width) { this.width = width; }
    public int getWidth() { return width; }
    public String getMessage() { return Integer.toString(width); }
}
